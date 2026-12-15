package com.cinevault.tv.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MovieDetail
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.model.PosterGradientPalette
import com.cinevault.tv.network.HomeFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class HomeRow(
    val title: String,
    val items: List<MediaItem>
)

@Immutable
data class HomeUiState(
    val feed: HomeFeed? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val activeFilter: String = "all",
    val heroIndex: Int = 0,
    val heroPalette: PosterGradientPalette = PosterGradientPalette.CineGoldFallback,
    val rows: List<HomeRow> = emptyList(),
    val recentMediaItems: List<MediaItem> = emptyList(),
    val progressByTmdbId: Map<Int, PlaybackProgressItem> = emptyMap(),
    val isKeyMissing: Boolean = false
)

class HomeViewModel : ViewModel() {
    private val app = CineVaultApplication.instance
    private val tmdb = app.tmdbService
    private val store = app.libraryStore

    private val _feed = MutableStateFlow<HomeFeed?>(tmdb.currentCachedHomeFeed())
    private val _isLoading = MutableStateFlow(_feed.value == null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _activeFilter = MutableStateFlow("all")
    private val _heroIndex = MutableStateFlow(0)
    private val _heroPalette = MutableStateFlow(PosterGradientPalette.CineGoldFallback)

    private val _pendingFocusRestoreKey = MutableStateFlow<String?>(null)
    val pendingFocusRestoreKey: StateFlow<String?> = _pendingFocusRestoreKey.asStateFlow()

    private val _activeSharedCardKey = MutableStateFlow<String?>(null)
    val activeSharedCardKey: StateFlow<String?> = _activeSharedCardKey.asStateFlow()

    private var lastLoadedApiKey: String? = null

    private data class FeedDataState(
        val feed: HomeFeed?,
        val isLoading: Boolean,
        val errorMessage: String?,
        val activeFilter: String
    )

    private val feedDataFlow = combine(
        _feed,
        _isLoading,
        _errorMessage,
        _activeFilter
    ) { feed, isLoading, errorMessage, activeFilter ->
        FeedDataState(feed, isLoading, errorMessage, activeFilter)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        feedDataFlow,
        _heroIndex,
        _heroPalette,
        store.recentHistory,
        store.continueWatching
    ) { feedState, heroIdx, palette, recentHistory, continueWatching ->
        val feed = feedState.feed
        val filter = feedState.activeFilter
        val rows = if (feed != null) buildFilteredRows(filter, feed) else emptyList()
        val recentItems = if (filter == "all" && recentHistory.isNotEmpty()) {
            recentHistory.map { it.toMediaItem() }
        } else {
            emptyList()
        }
        val progressMap = continueWatching.associateBy { it.tmdbId }
        val err = feedState.errorMessage
        HomeUiState(
            feed = feed,
            isLoading = feedState.isLoading,
            errorMessage = err,
            activeFilter = filter,
            heroIndex = heroIdx,
            heroPalette = palette,
            rows = rows,
            recentMediaItems = recentItems,
            progressByTmdbId = progressMap,
            isKeyMissing = !tmdb.hasKey || err.orEmpty().contains("401") || err.orEmpty().contains("API key")
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = HomeUiState(
                feed = _feed.value,
                isLoading = _isLoading.value
            )
        )

    init {
        viewModelScope.launch {
            tmdb.userApiKey.collect { key ->
                if (lastLoadedApiKey != key || _feed.value == null) {
                    lastLoadedApiKey = key
                    loadFeed(forceRefresh = false)
                }
            }
        }
    }

    fun loadFeed(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val cached = if (!forceRefresh) tmdb.currentCachedHomeFeed() else null
            if (cached != null) {
                _feed.value = cached
                _isLoading.value = false
                _errorMessage.value = null
                return@launch
            }
            if (_feed.value == null || forceRefresh) {
                _isLoading.value = true
            }
            _errorMessage.value = null
            try {
                val result = tmdb.fetchHomeFeed(forceRefresh = forceRefresh)
                _feed.value = result
                if (_heroIndex.value >= result.heroes.size) {
                    _heroIndex.value = 0
                }
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "Failed to load TMDB feed."
            }
            _isLoading.value = false
        }
    }

    fun selectFilter(filterId: String) {
        _activeFilter.value = filterId
    }

    fun nextHero() {
        val count = _feed.value?.heroes?.size ?: 0
        if (count > 1) {
            _heroIndex.value = (_heroIndex.value + 1) % count
        }
    }

    fun prevHero() {
        val count = _feed.value?.heroes?.size ?: 0
        if (count > 1) {
            _heroIndex.value = (_heroIndex.value - 1 + count) % count
        }
    }

    fun updateHeroPalette(palette: PosterGradientPalette) {
        _heroPalette.value = palette
    }

    fun recordCardSelection(cardKey: String) {
        _activeSharedCardKey.value = cardKey
        _pendingFocusRestoreKey.value = cardKey
    }

    fun clearPendingFocusRestore() {
        _pendingFocusRestoreKey.value = null
    }

    fun activeHero(): MovieDetail? {
        val heroes = _feed.value?.heroes.orEmpty()
        return heroes.getOrNull(_heroIndex.value)
    }

    private fun buildFilteredRows(activeFilter: String, currentFeed: HomeFeed): List<HomeRow> = buildList {
        if ((activeFilter == "all" || activeFilter == "action") && currentFeed.actionMovies.isNotEmpty()) {
            add(HomeRow("Action & Adrenaline", currentFeed.actionMovies))
        }
        if ((activeFilter == "all" || activeFilter == "scifi") && currentFeed.sciFiMovies.isNotEmpty()) {
            add(HomeRow("Sci-Fi & Cyberpunk", currentFeed.sciFiMovies))
        }
        if ((activeFilter == "all" || activeFilter == "animation") && currentFeed.animationMovies.isNotEmpty()) {
            add(HomeRow("Animation & Anime Hits", currentFeed.animationMovies))
        }
        if ((activeFilter == "all" || activeFilter == "thriller") && currentFeed.thrillerMovies.isNotEmpty()) {
            add(HomeRow("Crime & Mind-Bending Thrillers", currentFeed.thrillerMovies))
        }
        if ((activeFilter == "all" || activeFilter == "comedy") && currentFeed.comedyMovies.isNotEmpty()) {
            add(HomeRow("Comedy Spotlight", currentFeed.comedyMovies))
        }
        if ((activeFilter == "all" || activeFilter == "horror") && currentFeed.horrorMovies.isNotEmpty()) {
            add(HomeRow("Horror & Suspense", currentFeed.horrorMovies))
        }
        if (activeFilter in setOf("all", "action", "scifi", "thriller") && currentFeed.trending.isNotEmpty()) {
            add(HomeRow("Trending This Week", currentFeed.trending))
        }
        if (activeFilter in setOf("all", "action", "comedy") && currentFeed.popularMovies.isNotEmpty()) {
            add(HomeRow("Popular Movies", currentFeed.popularMovies))
        }
        if (activeFilter in setOf("all", "animation") && currentFeed.popularTV.isNotEmpty()) {
            add(HomeRow("Popular TV Shows", currentFeed.popularTV))
        }
        if (activeFilter in setOf("all", "horror") && currentFeed.nowPlaying.isNotEmpty()) {
            add(HomeRow("Now Playing in Theaters", currentFeed.nowPlaying))
        }
        if ((activeFilter == "all" || activeFilter == "top") && currentFeed.topRated.isNotEmpty()) {
            add(HomeRow("Top Rated Movies", currentFeed.topRated))
        }
        if ((activeFilter == "all" || activeFilter == "top") && currentFeed.topTV.isNotEmpty()) {
            add(HomeRow("Top Rated TV Shows", currentFeed.topTV))
        }
    }
}
