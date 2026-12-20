package com.cinevault.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Immutable
private data class LanguageOption(
    val code: String?,
    val label: String
)

@Immutable
private data class MoodGenreHub(
    val id: String,
    val title: String,
    val movieGenres: String,
    val tvGenres: String,
    val icon: ImageVector,
    val accentHex: Long
)

private val languageOptions = listOf(
    LanguageOption(null, "All Languages"),
    LanguageOption("en", "English"),
    LanguageOption("hi", "Hindi"),
    LanguageOption("ko", "Korean"),
    LanguageOption("ja", "Japanese"),
    LanguageOption("es", "Spanish"),
    LanguageOption("fr", "French"),
    LanguageOption("ta", "Tamil"),
    LanguageOption("bn", "Bengali"),
    LanguageOption("te", "Telugu"),
    LanguageOption("de", "German"),
    LanguageOption("zh", "Mandarin"),
    LanguageOption("it", "Italian"),
    LanguageOption("tr", "Turkish")
)

private val moodGenreHubs = listOf(
    MoodGenreHub("action", "Action & Thrills", "28", "10759", Icons.Default.LocalFireDepartment, 0xFFE53935),
    MoodGenreHub("comedy", "Feel-Good Comedy", "35", "35", Icons.Default.Mood, 0xFFFFB300),
    MoodGenreHub("scifi", "Sci-Fi Worlds", "878", "10765", Icons.Default.RocketLaunch, 0xFF00ACC1),
    MoodGenreHub("suspense", "Dark Suspense", "53", "80|9648", Icons.Default.Visibility, 0xFF8E24AA),
    MoodGenreHub("drama", "Prestige Drama", "18", "18", Icons.Default.TheaterComedy, 0xFFE50914),
    MoodGenreHub("animation", "Anime & Animation", "16", "16", Icons.Default.AutoAwesome, 0xFFFB8C00),
    MoodGenreHub("horror", "Late-Night Horror", "27", "9648|10765", Icons.Default.NightsStay, 0xFFC62828),
    MoodGenreHub("crime", "Crime & Mystery", "80|9648", "80|9648", Icons.Default.Gavel, 0xFF5C6BC0),
    MoodGenreHub("romance", "Romantic Nights", "10749", "10749|18", Icons.Default.Favorite, 0xFFEC407A),
    MoodGenreHub("documentary", "Documentaries", "99", "99", Icons.Default.Public, 0xFF43A047),
    MoodGenreHub("family", "Family Favorites", "10751", "10751", Icons.Default.ChildCare, 0xFF29B6F6),
    MoodGenreHub("history", "History & War", "36|10752", "10768", Icons.Default.HistoryEdu, 0xFF8D6E63)
)

private val browseTypes = listOf(
    "all" to "All",
    "movie" to "Movies",
    "tv" to "Series"
)

private val browseSorts = listOf(
    "popular" to "Popular",
    "top_rated" to "Top Rated",
    "newest" to "Newest"
)

@Composable
fun BrowseScreen(
    onOpenDetail: (MediaItem) -> Unit,
    onMoveToTopNav: () -> Boolean = { false },
    focusContentTrigger: Int = 0
) {
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val scope = rememberCoroutineScope()

    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()
    val progressById = remember(continueWatching) { continueWatching.associateBy { it.tmdbId } }

    var selectedType by remember { mutableStateOf("all") }
    var selectedSort by remember { mutableStateOf("popular") }
    var selectedLang by remember { mutableStateOf<String?>(null) }
    var selectedHubId by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var canLoadMore by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }

    val gridState = rememberLazyGridState()
    val firstFilterFocus = remember { FocusRequester() }
    val selectedHub = remember(selectedHubId) { moodGenreHubs.firstOrNull { it.id == selectedHubId } }
    val selectedLangLabel = remember(selectedLang) {
        languageOptions.firstOrNull { it.code == selectedLang }?.label
    }
    val hasActiveFilters = selectedType != "all" || selectedSort != "popular" || selectedLang != null || selectedHubId != null

    LaunchedEffect(focusContentTrigger) {
        if (focusContentTrigger > 0) {
            runCatching { firstFilterFocus.requestFocus() }
        }
    }

    LaunchedEffect(selectedType, selectedSort, selectedLang, selectedHubId, retryToken) {
        isLoading = true
        errorMessage = null
        currentPage = 1
        try {
            val fetched = tmdb.discover(
                mediaType = selectedType,
                languageCode = selectedLang,
                movieGenreIds = selectedHub?.movieGenres,
                tvGenreIds = selectedHub?.tvGenres,
                sortMode = selectedSort,
                page = 1
            )
            results = fetched
            canLoadMore = fetched.size >= 16
            if (gridState.firstVisibleItemIndex > 0) {
                gridState.scrollToItem(0)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            canLoadMore = false
            errorMessage = e.localizedMessage ?: "Unable to load titles."
        }
        isLoading = false
    }

    fun loadNextPage() {
        if (isLoading || isLoadingMore || !canLoadMore) return
        val nextPage = currentPage + 1
        val typeSnap = selectedType
        val sortSnap = selectedSort
        val langSnap = selectedLang
        val hubSnap = selectedHub
        isLoadingMore = true
        scope.launch {
            try {
                val more = tmdb.discover(
                    mediaType = typeSnap,
                    languageCode = langSnap,
                    movieGenreIds = hubSnap?.movieGenres,
                    tvGenreIds = hubSnap?.tvGenres,
                    sortMode = sortSnap,
                    page = nextPage
                )
                if (selectedType == typeSnap && selectedSort == sortSnap && selectedLang == langSnap && selectedHubId == hubSnap?.id) {
                    val existingKeys = results.mapTo(HashSet(results.size)) { "${it.mediaType ?: "m"}:${it.id}" }
                    val uniqueMore = more.filter { existingKeys.add("${it.mediaType ?: "m"}:${it.id}") }
                    results = results + uniqueMore
                    currentPage = nextPage
                    canLoadMore = more.size >= 16 && uniqueMore.isNotEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                canLoadMore = false
            }
            isLoadingMore = false
        }
    }

    fun resetFilters() {
        selectedType = "all"
        selectedSort = "popular"
        selectedLang = null
        selectedHubId = null
    }

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 48.dp
    val summaryText = remember(selectedType, selectedSort, selectedLangLabel, selectedHub) {
        buildList {
            when (selectedType) {
                "movie" -> add("Movies")
                "tv" -> add("Series")
                else -> add("Movies & Series")
            }
            if (selectedLangLabel != null && selectedLang != null) add(selectedLangLabel)
            selectedHub?.let { add(it.title) }
            add(
                when (selectedSort) {
                    "top_rated" -> "Top Rated"
                    "newest" -> "Newest"
                    else -> "Popular"
                }
            )
        }.joinToString(" · ")
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = if (isMobile) 108.dp else 144.dp),
        contentPadding = PaddingValues(
            start = hPad,
            end = hPad,
            top = if (isMobile) 18.dp else 12.dp,
            bottom = if (isMobile) 24.dp else 36.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
    ) {
        item(key = "browse_header", span = { GridItemSpan(maxLineSpan) }, contentType = "browse_header") {
            Column(verticalArrangement = Arrangement.spacedBy(if (isMobile) 10.dp else 14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = CineAccentRed,
                                modifier = Modifier.size(if (isMobile) 20.dp else 24.dp)
                            )
                            Text(
                                text = "Browse by Language & Mood",
                                color = CineTextPrimary,
                                fontSize = if (isMobile) 20.sp else 26.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summaryText,
                            color = CineTextSecondary,
                            fontSize = if (isMobile) 12.sp else 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (hasActiveFilters) {
                        CineTVButton(
                            text = "Reset",
                            onClick = ::resetFilters
                        )
                    }
                }

                // Type & Sort chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                            onMoveToTopNav()
                        } else {
                            false
                        }
                    }
                ) {
                    items(browseTypes, key = { "type_${it.first}" }, contentType = { "type_chip" }) { (id, label) ->
                        CineChip(
                            text = label,
                            isSelected = selectedType == id,
                            onClick = { selectedType = id },
                            modifier = if (id == "all") Modifier.focusRequester(firstFilterFocus) else Modifier
                        )
                    }
                    item(key = "sort_divider", contentType = "divider") {
                        Text(
                            text = "•",
                            color = CineTextSecondary.copy(alpha = 0.5f),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(browseSorts, key = { "sort_${it.first}" }, contentType = { "sort_chip" }) { (id, label) ->
                        CineChip(
                            text = label,
                            isSelected = selectedSort == id,
                            onClick = { selectedSort = id }
                        )
                    }
                }

                // Original Language quick filters
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = CineAccentRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Original Language",
                            color = CineTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            items = languageOptions,
                            key = { "lang_${it.code ?: "all"}" },
                            contentType = { "lang_chip" }
                        ) { option ->
                            CineChip(
                                text = option.label,
                                isSelected = selectedLang == option.code,
                                onClick = { selectedLang = option.code }
                            )
                        }
                    }
                }

                // Mood & Genre Hubs
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Mood & Genre Hubs",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(
                            items = moodGenreHubs,
                            key = { "hub_${it.id}" },
                            contentType = { "mood_hub" }
                        ) { hub ->
                            MoodGenreHubCard(
                                hub = hub,
                                isSelected = selectedHubId == hub.id,
                                compact = isMobile,
                                onClick = {
                                    selectedHubId = if (selectedHubId == hub.id) null else hub.id
                                }
                            )
                        }
                    }
                }
            }
        }

        when {
            isLoading -> {
                items(
                    count = if (isMobile) 9 else 12,
                    key = { "browse_skeleton_$it" },
                    contentType = { "browse_skeleton" }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CineCard)
                            .border(1.dp, CineBorder.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    )
                }
            }

            errorMessage != null -> {
                item(key = "browse_error", span = { GridItemSpan(maxLineSpan) }, contentType = "browse_state") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = CineAccentRed,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            color = CineTextSecondary,
                            fontSize = 15.sp
                        )
                        CineTVButton(
                            text = "Retry",
                            isPrimary = true,
                            onClick = { retryToken++ }
                        )
                    }
                }
            }

            results.isEmpty() -> {
                item(key = "browse_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "browse_state") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = null,
                            tint = CineTextSecondary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No titles match these filters.",
                            color = CineTextSecondary,
                            fontSize = 15.sp
                        )
                        if (hasActiveFilters) {
                            CineTVButton(
                                text = "Reset Filters",
                                isPrimary = true,
                                onClick = ::resetFilters
                            )
                        }
                    }
                }
            }

            else -> {
                items(
                    items = results,
                    key = { "browse_${it.mediaType ?: "m"}_${it.id}" },
                    contentType = { "browse_poster_${it.mediaType ?: "m"}" }
                ) { item ->
                    val typeKey = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
                    MoviePosterCardTV(
                        item = item,
                        cardKey = "browse_${typeKey}_${item.id}",
                        libraryEntry = entries["$typeKey:${item.id}"],
                        progressItem = progressById[item.id],
                        onClick = { onOpenDetail(item) }
                    )
                }

                if (canLoadMore) {
                    item(key = "browse_load_more", span = { GridItemSpan(maxLineSpan) }, contentType = "browse_footer") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp)
                        ) {
                            if (isLoadingMore) {
                                CircularProgressIndicator(
                                    color = CineAccentRed,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                CineTVButton(
                                    text = "Load More",
                                    onClick = ::loadNextPage
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodGenreHubCard(
    hub: MoodGenreHub,
    isSelected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(hub.accentHex)
    val shape = RoundedCornerShape(8.dp)
    val brush = remember(isSelected, hub.accentHex) {
        Brush.horizontalGradient(
            colors = if (isSelected) {
                listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.18f))
            } else {
                listOf(accent.copy(alpha = 0.18f), CineCard)
            }
        )
    }

    CineInteractiveSurface(
        onClick = onClick,
        shape = shape,
        containerColor = if (isSelected) accent.copy(alpha = 0.25f) else CineCard,
        focusedContainerColor = if (isSelected) accent.copy(alpha = 0.36f) else CineSurface,
        borderWidth = if (isSelected) 2.dp else 1.dp,
        borderColor = if (isSelected) Color.White else accent.copy(alpha = 0.45f),
        glowColor = Color.White,
        focusedScale = 1.04f,
        focusedElevation = 0.dp,
        cornerRadius = 8.dp,
        pulseGlow = false,
        modifier = Modifier
            .width(if (compact) 152.dp else 174.dp)
            .height(if (compact) 54.dp else 60.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(brush)
                .padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = hub.icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else accent,
                modifier = Modifier.size(if (compact) 18.dp else 20.dp)
            )
            Text(
                text = hub.title,
                color = if (isSelected) Color.White else CineTextPrimary,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                lineHeight = 16.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
