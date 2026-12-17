package com.cinevault.tv.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.PlaybackProgressItem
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

enum class HomeCategory(val label: String) {
    HOME("Home"),
    SHOWS("Shows"),
    MOVIES("Movies")
}

@Immutable
data class HomeRow(
    val id: String,
    val title: String,
    val items: List<MediaItem>,
    val isContinueWatching: Boolean = false
)

@Immutable
data class HomeUiState(
    val feed: HomeFeed? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val category: HomeCategory = HomeCategory.HOME,
    val rows: List<HomeRow> = emptyList(),
    val progressByKey: Map<String, PlaybackProgressItem> = emptyMap(),
    val isKeyMissing: Boolean = false
)

class HomeViewModel : ViewModel() {
    private val app = CineVaultApplication.instance
    private val tmdb = app.tmdbService
    private val store = app.libraryStore

    private val _feed = MutableStateFlow<HomeFeed?>(tmdb.currentCachedHomeFeed())
    private val _isLoading = MutableStateFlow(_feed.value == null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _category = MutableStateFlow(HomeCategory.HOME)

    private val _pendingFocusRestoreKey = MutableStateFlow<String?>(null)
    val pendingFocusRestoreKey: StateFlow<String?> = _pendingFocusRestoreKey.asStateFlow()

    private var lastLoadedApiKey: String? = null

    private data class FeedDataState(
        val feed: HomeFeed?,
        val isLoading: Boolean,
        val errorMessage: String?,
        val category: HomeCategory
    )

    private data class LibrarySignals(
        val watchlistItems: List<MediaItem>,
        val recentItems: List<MediaItem>,
        val continueWatching: List<PlaybackProgressItem>,
        val progressByKey: Map<String, PlaybackProgressItem>,
        val dismissedIds: Set<String>
    )

    private val feedDataFlow = combine(
        _feed,
        _isLoading,
        _errorMessage,
        _category
    ) { feed, isLoading, errorMessage, category ->
        FeedDataState(feed, isLoading, errorMessage, category)
    }

    private val librarySignalsFlow = combine(
        store.entries,
        store.recentHistory,
        store.continueWatching,
        store.dismissedIds
    ) { entries, recentHistory, continueWatching, dismissedIds ->
        val watchlist = entries.values
            .asSequence()
            .filter { it.isWatchlist }
            .sortedByDescending { it.updatedAtMillis }
            .map { it.toMediaItem() }
            .toList()
        val recent = recentHistory
            .map { it.toMediaItem() }
            .filterNot { dismissedIds.contains(store.keyFor(it)) }
        LibrarySignals(
            watchlistItems = watchlist,
            recentItems = recent,
            continueWatching = continueWatching,
            progressByKey = continueWatching.associateBy { "${it.resolvedMediaType.rawValue}:${it.tmdbId}" },
            dismissedIds = dismissedIds
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        feedDataFlow,
        librarySignalsFlow
    ) { feedState, signals ->
        val feed = feedState.feed
        val category = feedState.category
        val rows = if (feed != null) {
            buildCategoryRows(category, feed, signals)
        } else {
            emptyList()
        }
        val err = feedState.errorMessage
        HomeUiState(
            feed = feed,
            isLoading = feedState.isLoading,
            errorMessage = err,
            category = category,
            rows = rows,
            progressByKey = signals.progressByKey,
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

    fun selectCategory(category: HomeCategory) {
        if (_category.value != category) {
            _category.value = category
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
                _feed.value = tmdb.fetchHomeFeed(forceRefresh = forceRefresh)
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "Failed to load TMDB feed."
            }
            _isLoading.value = false
        }
    }

    fun recordCardSelection(cardKey: String) {
        _pendingFocusRestoreKey.value = cardKey
    }

    fun clearPendingFocusRestore() {
        _pendingFocusRestoreKey.value = null
    }

    private fun buildCategoryRows(
        category: HomeCategory,
        feed: HomeFeed,
        signals: LibrarySignals
    ): List<HomeRow> = buildList {
        val prefix = category.name.lowercase()
        val dismissed = signals.dismissedIds

        fun matchesCategory(type: MediaType): Boolean = when (category) {
            HomeCategory.HOME -> type != MediaType.PERSON
            HomeCategory.SHOWS -> type == MediaType.TV
            HomeCategory.MOVIES -> type == MediaType.MOVIE
        }

        fun addRow(
            slug: String,
            title: String,
            source: List<MediaItem>,
            isContinueWatching: Boolean = false,
            skipDismissed: Boolean = false
        ) {
            val cleaned = source
                .asSequence()
                .filter { matchesCategory(it.resolvedMediaType) }
                .filter { skipDismissed || !dismissed.contains(store.keyFor(it)) }
                .distinctBy { "${it.resolvedMediaType.rawValue}:${it.id}" }
                .toList()
            if (cleaned.isNotEmpty()) {
                add(
                    HomeRow(
                        id = "${prefix}_$slug",
                        title = title,
                        items = cleaned,
                        isContinueWatching = isContinueWatching
                    )
                )
            }
        }

        val cwItems = signals.continueWatching
            .filter { matchesCategory(it.resolvedMediaType) }
            .map { it.toMediaItem() }
        addRow("continue_watching", "Continue Watching", cwItems, isContinueWatching = true, skipDismissed = true)
        addRow("my_list", "My List", signals.watchlistItems, skipDismissed = true)

        when (category) {
            HomeCategory.HOME -> {
                addRow("trending", "Trending Now", feed.trending)
                addRow("popular_movies", "Popular Movies", feed.popularMovies)
                addRow("popular_tv", "Popular TV Shows", feed.popularTV)
                addRow("comedy_movies", "Comedy Movies", feed.comedyMovies)
                addRow("action_movies", "Action & Adrenaline", feed.actionMovies)
                addRow("tv_dramas", "TV Dramas", feed.dramaTV)
                addRow("thriller_movies", "Crime & Thrillers", feed.thrillerMovies)
                addRow("scifi_movies", "Sci-Fi & Cyberpunk", feed.sciFiMovies)
                addRow("animation_movies", "Animation & Anime", feed.animationMovies)
                addRow("horror_movies", "Horror & Suspense", feed.horrorMovies)
                addRow("now_playing", "Now Playing in Theaters", feed.nowPlaying)
                addRow("top_rated_movies", "Top Rated Movies", feed.topRated)
                addRow("top_rated_tv", "Top Rated TV Shows", feed.topTV)
                addRow("recent_browsing", "Continue Browsing", signals.recentItems)
            }
            HomeCategory.SHOWS -> {
                val trendingShows = feed.trendingTV.ifEmpty {
                    feed.trending.filter { it.resolvedMediaType == MediaType.TV }
                }
                addRow("trending_tv", "Trending TV Shows", trendingShows)
                addRow("popular_tv", "Popular TV Shows", feed.popularTV)
                addRow("tv_dramas", "TV Dramas", feed.dramaTV)
                addRow("tv_comedies", "TV Comedies", feed.comedyTV)
                addRow("tv_scifi", "Sci-Fi & Fantasy TV", feed.sciFiTV)
                addRow("tv_crime", "Crime & Mystery TV", feed.crimeTV)
                addRow("top_rated_tv", "Top Rated TV Shows", feed.topTV)
            }
            HomeCategory.MOVIES -> {
                val trendingMovies = feed.trending.filter { it.resolvedMediaType == MediaType.MOVIE }
                addRow("trending_movies", "Trending Movies", trendingMovies)
                addRow("now_playing", "Now Playing in Theaters", feed.nowPlaying)
                addRow("popular_movies", "Popular Movies", feed.popularMovies)
                addRow("action_movies", "Action & Adrenaline", feed.actionMovies)
                addRow("comedy_movies", "Comedy Movies", feed.comedyMovies)
                addRow("thriller_movies", "Crime & Thrillers", feed.thrillerMovies)
                addRow("scifi_movies", "Sci-Fi & Cyberpunk", feed.sciFiMovies)
                addRow("animation_movies", "Animation & Anime", feed.animationMovies)
                addRow("horror_movies", "Horror & Suspense", feed.horrorMovies)
                addRow("top_rated_movies", "Top Rated Movies", feed.topRated)
            }
        }
    }
}
