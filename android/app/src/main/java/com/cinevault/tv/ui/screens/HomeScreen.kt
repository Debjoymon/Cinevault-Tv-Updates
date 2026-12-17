@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.model.LibraryEntry
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.MovieDetail
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.ContinueWatchingCardTV
import com.cinevault.tv.ui.components.ExpandableMovieCard
import com.cinevault.tv.ui.components.MoviePosterCardTV
import com.cinevault.tv.ui.components.SectionHeaderTV
import com.cinevault.tv.ui.components.TVStartBringIntoViewSpec
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PosterColorExtractor
import com.cinevault.tv.viewmodel.HomeViewModel
import kotlinx.coroutines.delay

private val homeGenreFilters = listOf(
    "all" to "All",
    "action" to "Action",
    "scifi" to "Sci-Fi",
    "animation" to "Animation",
    "thriller" to "Thrillers",
    "comedy" to "Comedy",
    "horror" to "Horror",
    "top" to "Top Rated"
)

@Composable
fun HomeScreen(
    onOpenDetail: (MediaItem) -> Unit,
    onOpenWatch: (WatchTarget) -> Unit,
    onOpenSeeAll: (String, List<MediaItem>) -> Unit,
    onOpenSettings: () -> Unit,
    onAccentChanged: (Color) -> Unit,
    sharedTrailerPlayerHolder: TrailerPreviewPlayerHolder? = null,
    isRouteActive: Boolean = true,
    homeViewModel: HomeViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val store = app.libraryStore

    val uiState by homeViewModel.uiState.collectAsState()
    val pendingFocusRestoreKey by homeViewModel.pendingFocusRestoreKey.collectAsState()
    val activeExpandedCardKey by homeViewModel.activeExpandedCardKey.collectAsState()
    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()
    val autoplayPreviews by app.layoutModeStore.autoplayPreviews.collectAsState()
    val networkConnected by app.networkMonitor.isConnected.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    var heroInteracting by remember { mutableStateOf(false) }
    var isRowBelowFocused by remember { mutableStateOf(false) }
    var isHeroTrailerPlaying by remember { mutableStateOf(false) }
    var pendingRemoveContinue by remember { mutableStateOf<PlaybackProgressItem?>(null) }

    val trailerRepository = remember { TrailerRepository(app.tmdbService) }
    val localTrailerPlayerHolder = if (sharedTrailerPlayerHolder == null) {
        remember(context.applicationContext) { TrailerPreviewPlayerHolder(context.applicationContext) }
    } else {
        null
    }
    val trailerPlayerHolder = sharedTrailerPlayerHolder ?: localTrailerPlayerHolder!!
    val isSharedHolder = sharedTrailerPlayerHolder != null

    val homeListState = rememberSaveable(key = "home_list_state", saver = LazyListState.Saver) { LazyListState() }
    val cwRowState = rememberSaveable(key = "cw_row_state", saver = LazyListState.Saver) { LazyListState() }
    val filterRowState = rememberSaveable(key = "filter_row_state", saver = LazyListState.Saver) { LazyListState() }
    val cardFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val activeSharedCardKey = LocalActiveSharedCardKey.current

    val focusRequesterForKey = remember {
        { key: String -> cardFocusRequesters.getOrPut(key) { FocusRequester() } }
    }

    fun openDetailFromHome(item: MediaItem, cardKey: String) {
        homeViewModel.setExpandedCardKey(null)
        trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
        activeSharedCardKey?.value = cardKey
        homeViewModel.recordCardSelection(cardKey)
        onOpenDetail(item)
    }

    val isParentScrolling by remember { derivedStateOf { homeListState.isScrollInProgress } }
    val autoplayAllowed = remember(
        autoplayPreviews,
        isRouteActive,
        networkConnected,
        isParentScrolling,
        isHeroTrailerPlaying
    ) {
        TrailerRepository.canAutoplay(
            context = context,
            autoplaySettingEnabled = autoplayPreviews && isRouteActive,
            networkMonitor = app.networkMonitor,
            isScrollingFast = isParentScrolling,
            isHeroTrailerPlaying = isHeroTrailerPlaying
        )
    }

    LaunchedEffect(isParentScrolling) {
        if (isParentScrolling) {
            homeViewModel.setExpandedCardKey(null)
            trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
        }
    }

    LaunchedEffect(isRouteActive) {
        if (!isRouteActive) {
            homeViewModel.setExpandedCardKey(null)
            trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
        }
    }

    DisposableEffect(lifecycleOwner, trailerPlayerHolder, isSharedHolder, isRouteActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (isRouteActive && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                homeViewModel.setExpandedCardKey(null)
                trailerPlayerHolder.pauseForLifecycle()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            homeViewModel.setExpandedCardKey(null)
            if (isSharedHolder) {
                trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
            }
        }
    }

    DisposableEffect(localTrailerPlayerHolder) {
        onDispose {
            localTrailerPlayerHolder?.release()
        }
    }

    val activeAccent by animateColorAsState(
        targetValue = uiState.heroPalette.accentColor,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "heroAccent"
    )
    val ambientPrimary by animateColorAsState(
        targetValue = uiState.heroPalette.primaryColor,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "ambientPrimary"
    )
    val ambientSecondary by animateColorAsState(
        targetValue = uiState.heroPalette.secondaryColor,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "ambientSecondary"
    )

    LaunchedEffect(activeAccent) {
        onAccentChanged(activeAccent)
    }

    val heroes by remember { derivedStateOf { uiState.feed?.heroes.orEmpty() } }
    val activeHero by remember { derivedStateOf { heroes.getOrNull(uiState.heroIndex) } }
    val hasContinueWatching by remember(continueWatching) {
        derivedStateOf { uiState.activeFilter == "all" && continueWatching.isNotEmpty() }
    }
    val hasRecentBrowsing by remember {
        derivedStateOf { uiState.activeFilter == "all" && uiState.recentMediaItems.isNotEmpty() }
    }

    LaunchedEffect(activeHero?.id) {
        val hero = activeHero ?: return@LaunchedEffect
        val art = hero.backdropURL ?: hero.textlessPosterURL ?: hero.posterURL
        val extracted = PosterColorExtractor.extractPalette(
            context = context,
            imageLoader = context.imageLoader,
            cacheKey = "movie:${hero.id}",
            url = art
        )
        if (extracted != null) {
            homeViewModel.updateHeroPalette(extracted)
        }
    }

    // Pause hero slideshow and animations when a row below has focus, user is interacting, or Details is open
    LaunchedEffect(heroes.size, uiState.heroIndex, heroInteracting, isRowBelowFocused, isRouteActive) {
        if (isRouteActive && heroes.size > 1 && !heroInteracting && !isRowBelowFocused) {
            delay(6500L)
            homeViewModel.nextHero()
        }
    }

    // Restore focus to the last clicked card on return from Details
    LaunchedEffect(pendingFocusRestoreKey, uiState.feed, isRouteActive) {
        val key = pendingFocusRestoreKey ?: return@LaunchedEffect
        if (isRouteActive && uiState.feed != null) {
            for (attempt in 0 until 6) {
                withFrameNanos { }
                val restored = runCatching {
                    val req = cardFocusRequesters[key] ?: return@runCatching false
                    req.requestFocus()
                    true
                }.getOrDefault(false)
                if (restored) break
                delay(40L)
            }
            homeViewModel.clearPendingFocusRestore()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .background(
                Brush.verticalGradient(
                    listOf(
                        ambientPrimary.copy(alpha = 0.85f),
                        ambientSecondary.copy(alpha = 0.45f),
                        CineObsidian
                    )
                )
            )
    ) {
        when {
            uiState.isLoading && uiState.feed == null -> HomeSkeletonTV()
            uiState.errorMessage != null && uiState.feed == null -> HomeErrorTV(
                message = uiState.errorMessage ?: "Unable to load feed",
                isKeyMissing = uiState.isKeyMissing,
                onOpenSettings = onOpenSettings,
                onRetry = { homeViewModel.loadFeed(forceRefresh = true) }
            )
            uiState.feed != null -> {
                val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
                val hPad = if (isMobile) 16.dp else 42.dp
                LazyColumn(
                    state = homeListState,
                    contentPadding = PaddingValues(bottom = if (isMobile) 24.dp else 48.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isMobile) 20.dp else 26.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (heroes.isNotEmpty() && activeHero != null) {
                        val heroItem = activeHero!!
                        val heroCardKey = "hero_${heroItem.id}"
                        item(key = "hero", contentType = "hero_carousel") {
                            HeroCarouselTV(
                                hero = heroItem,
                                heroCount = heroes.size,
                                currentIndex = uiState.heroIndex,
                                accentColor = activeAccent,
                                isMobile = isMobile,
                                isAutoPlaying = isRouteActive && !heroInteracting && !isRowBelowFocused,
                                detailsFocusRequester = focusRequesterForKey(heroCardKey),
                                onPrev = { homeViewModel.prevHero() },
                                onNext = { homeViewModel.nextHero() },
                                onFocusStateChange = { focused ->
                                    heroInteracting = focused
                                    if (focused) isRowBelowFocused = false
                                },
                                onPlay = {
                                    homeViewModel.setExpandedCardKey(null)
                                    trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
                                    onOpenWatch(
                                        WatchTarget(
                                            tmdbId = heroItem.id,
                                            mediaType = MediaType.MOVIE,
                                            title = heroItem.title,
                                            year = heroItem.year,
                                            posterPath = heroItem.posterPath,
                                            backdropURL = heroItem.backdropURL,
                                            imdbId = heroItem.resolvedImdbId
                                        )
                                    )
                                },
                                onDetails = {
                                    openDetailFromHome(
                                        MediaItem(
                                            id = heroItem.id,
                                            title = heroItem.title,
                                            overview = heroItem.overview,
                                            posterPath = heroItem.posterPath,
                                            backdropPath = heroItem.backdropPath,
                                            voteAverage = heroItem.voteAverage,
                                            releaseDate = heroItem.releaseDate,
                                            mediaType = "movie",
                                            genreIds = heroItem.genres?.map { it.id }
                                        ),
                                        heroCardKey
                                    )
                                }
                            )
                        }
                    }

                    // Genre Filter Chips
                    item(key = "filters", contentType = "filters") {
                        CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
                            LazyRow(
                                state = filterRowState,
                                contentPadding = PaddingValues(horizontal = hPad),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.onFocusChanged { if (it.hasFocus) isRowBelowFocused = true }
                            ) {
                                items(homeGenreFilters, key = { it.first }, contentType = { "genre_filter" }) { (id, label) ->
                                    CineChip(
                                        text = label,
                                        isSelected = uiState.activeFilter == id,
                                        accentColor = activeAccent,
                                        onClick = { homeViewModel.selectFilter(id) }
                                    )
                                }
                            }
                        }
                    }

                    // Continue Watching
                    if (hasContinueWatching) {
                        item(key = "continue_watching", contentType = "continue_watching") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.onFocusChanged { if (it.hasFocus) isRowBelowFocused = true }
                            ) {
                                SectionHeaderTV(
                                    title = "Continue Watching",
                                    icon = Icons.Default.PlayCircle,
                                    accentColor = activeAccent
                                )
                                CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
                                    LazyRow(
                                        state = cwRowState,
                                        contentPadding = PaddingValues(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 18.dp)
                                    ) {
                                        items(continueWatching, key = { it.id }, contentType = { "continue_watching_card" }) { progress ->
                                            val cwKey = "cw_${progress.id}"
                                            ContinueWatchingCardTV(
                                                item = progress,
                                                accentColor = activeAccent,
                                                focusRequester = focusRequesterForKey(cwKey),
                                                onFocused = { isRowBelowFocused = true },
                                                onResume = {
                                                    homeViewModel.recordCardSelection(cwKey)
                                                    onOpenWatch(progress.toWatchTarget())
                                                },
                                                onRemove = { pendingRemoveContinue = progress }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Continue Browsing
                    if (hasRecentBrowsing) {
                        item(key = "recent_browsing", contentType = "media_row") {
                            MediaRowTV(
                                title = "Continue Browsing",
                                items = uiState.recentMediaItems,
                                accentColor = activeAccent,
                                entries = entries,
                                progressByTmdbId = uiState.progressByTmdbId,
                                cardKeyPrefix = "recent",
                                focusRequesterForKey = focusRequesterForKey,
                                onSelectWithCardKey = ::openDetailFromHome,
                                onSeeAll = { onOpenSeeAll("Continue Browsing", uiState.recentMediaItems) },
                                onRowFocus = { isRowBelowFocused = true },
                                enableExpandableCards = true,
                                allowExpand = isRouteActive,
                                isParentScrolling = isParentScrolling,
                                isHeroTrailerPlaying = isHeroTrailerPlaying,
                                autoplayAllowed = autoplayAllowed,
                                activeExpandedCardKey = activeExpandedCardKey,
                                onExpandedCardKeyChanged = { homeViewModel.setExpandedCardKey(it) },
                                trailerRepository = trailerRepository,
                                trailerPlayerHolder = trailerPlayerHolder,
                                onPlayItem = { item ->
                                    homeViewModel.setExpandedCardKey(null)
                                    trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
                                    onOpenWatch(item.toWatchTarget(uiState.progressByTmdbId[item.id]))
                                },
                                onToggleWatchlist = { homeViewModel.toggleWatchlist(it) },
                                onToggleLike = { homeViewModel.toggleLike(it) },
                                onDismissItem = { homeViewModel.dismissItem(it) }
                            )
                        }
                    }

                    items(uiState.rows, key = { it.title }, contentType = { "media_row" }) { row ->
                        MediaRowTV(
                            title = row.title,
                            items = row.items,
                            accentColor = activeAccent,
                            entries = entries,
                            progressByTmdbId = uiState.progressByTmdbId,
                            cardKeyPrefix = "row_${row.title}",
                            focusRequesterForKey = focusRequesterForKey,
                            onSelectWithCardKey = ::openDetailFromHome,
                            onSeeAll = { onOpenSeeAll(row.title, row.items) },
                            onRowFocus = { isRowBelowFocused = true },
                            enableExpandableCards = true,
                            allowExpand = isRouteActive,
                            isParentScrolling = isParentScrolling,
                            isHeroTrailerPlaying = isHeroTrailerPlaying,
                            autoplayAllowed = autoplayAllowed,
                            activeExpandedCardKey = activeExpandedCardKey,
                            onExpandedCardKeyChanged = { homeViewModel.setExpandedCardKey(it) },
                            trailerRepository = trailerRepository,
                            trailerPlayerHolder = trailerPlayerHolder,
                            onPlayItem = { item ->
                                homeViewModel.setExpandedCardKey(null)
                                trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
                                onOpenWatch(item.toWatchTarget(uiState.progressByTmdbId[item.id]))
                            },
                            onToggleWatchlist = { homeViewModel.toggleWatchlist(it) },
                            onToggleLike = { homeViewModel.toggleLike(it) },
                            onDismissItem = { homeViewModel.dismissItem(it) }
                        )
                    }
                }
            }
        }
    }

    pendingRemoveContinue?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingRemoveContinue = null },
            containerColor = CineCard,
            titleContentColor = CineTextPrimary,
            textContentColor = CineTextSecondary,
            title = { Text("Remove from Continue Watching?") },
            text = { Text("Remove ${item.title} from your Continue Watching row?") },
            confirmButton = {
                TextButton(onClick = {
                    store.removeContinueWatching(item.id)
                    pendingRemoveContinue = null
                }) {
                    Text("Remove", color = Color(0xFFCF6679))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveContinue = null }) {
                    Text("Cancel", color = CineGold)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun HeroCarouselTV(
    hero: MovieDetail,
    heroCount: Int,
    currentIndex: Int,
    accentColor: Color,
    isMobile: Boolean,
    isAutoPlaying: Boolean,
    detailsFocusRequester: FocusRequester,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onFocusStateChange: (Boolean) -> Unit,
    onPlay: () -> Unit,
    onDetails: () -> Unit
) {
    val context = LocalContext.current
    val hPad = if (isMobile) 16.dp else 42.dp
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val activeSharedCardKey = LocalActiveSharedCardKey.current
    val isHeroSharedActive = activeSharedCardKey?.value == "hero_${hero.id}"

    val sharedHeroImageModifier = if (isHeroSharedActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "poster-${hero.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    val sharedHeroTitleModifier = if (isHeroSharedActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "title-${hero.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isMobile) 360.dp else 420.dp)
            .onFocusChanged { onFocusStateChange(it.hasFocus) }
            .pointerInput(heroCount) {
                if (heroCount <= 1) return@pointerInput
                var dragTotal = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragTotal = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
                    onDragEnd = {
                        if (dragTotal < -60f) onNext()
                        else if (dragTotal > 60f) onPrev()
                    }
                )
            }
    ) {
        Crossfade(
            targetState = hero,
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            label = "heroBackdropCrossfade",
            modifier = Modifier
                .fillMaxSize()
                .then(sharedHeroImageModifier)
        ) { currentHero ->
            val artUrl = currentHero.backdropURL ?: currentHero.textlessPosterURL ?: currentHero.posterURL
            val zoomScale = remember(currentHero.id) { Animatable(1.0f) }
            LaunchedEffect(currentHero.id, isAutoPlaying) {
                if (isAutoPlaying) {
                    zoomScale.animateTo(
                        targetValue = 1.08f,
                        animationSpec = tween(durationMillis = 7500, easing = FastOutSlowInEasing)
                    )
                } else {
                    zoomScale.stop()
                }
            }

            val heroImageRequest = remember(artUrl) {
                artUrl?.let { url ->
                    ImageRequest.Builder(context)
                        .data(url)
                        .crossfade(true)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                if (heroImageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = heroImageRequest)
                    Image(
                        painter = painter,
                        contentDescription = currentHero.title,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CineCard)
                            .graphicsLayer {
                                scaleX = zoomScale.value
                                scaleY = zoomScale.value
                            }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(CineCard))
                }
            }
        }

        // Left gradient behind text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to CineObsidian.copy(alpha = 0.98f),
                            0.35f to CineObsidian.copy(alpha = 0.92f),
                            0.60f to CineObsidian.copy(alpha = 0.65f),
                            0.80f to CineObsidian.copy(alpha = 0.20f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )

        // Bottom gradient fading into CineObsidian
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.40f to Color.Transparent,
                            0.68f to CineObsidian.copy(alpha = 0.70f),
                            0.90f to CineObsidian,
                            1.0f to CineObsidian
                        )
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(if (isMobile) 10.dp else 12.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(
                    if (isMobile) {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad, vertical = 20.dp)
                    } else {
                        Modifier
                            .fillMaxWidth(0.65f)
                            .padding(start = 42.dp, bottom = 32.dp)
                    }
                )
        ) {
            Box(modifier = sharedHeroTitleModifier) {
                val logoUrl = hero.logoURL
                val logoRequest = remember(logoUrl) {
                    logoUrl?.let { url ->
                        ImageRequest.Builder(context)
                            .data(url)
                            .crossfade(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .size(560, 180)
                            .build()
                    }
                }
                if (logoRequest != null) {
                    val logoPainter = rememberAsyncImagePainter(model = logoRequest)
                    if (logoPainter.state is AsyncImagePainter.State.Error) {
                        HeroTitleText(hero.title, isMobile = isMobile)
                    } else {
                        Image(
                            painter = logoPainter,
                            contentDescription = hero.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .height(if (isMobile) 62.dp else 78.dp)
                                .fillMaxWidth(if (isMobile) 0.85f else 0.75f)
                        )
                    }
                } else {
                    HeroTitleText(hero.title, isMobile = isMobile)
                }
            }

            val metaItems = remember(hero) {
                buildList {
                    val rating = hero.voteAverage ?: 0.0
                    if (rating > 0.0) {
                        add("★ " + String.format(java.util.Locale.US, "%.1f", rating))
                    }
                    if (hero.year.isNotBlank()) {
                        add(hero.year)
                    }
                    if (hero.formattedRuntime.isNotBlank()) {
                        add(hero.formattedRuntime)
                    }
                    val genreList = hero.genres.orEmpty().map { it.name }.filter { it.isNotBlank() }.take(3)
                    addAll(genreList)
                }
            }

            if (metaItems.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    metaItems.forEachIndexed { index, itemText ->
                        val isRating = itemText.startsWith("★")
                        Text(
                            text = itemText,
                            color = if (isRating) CineGold else CineTextPrimary.copy(alpha = 0.88f),
                            fontSize = if (isMobile) 13.sp else 14.sp,
                            fontWeight = if (isRating) FontWeight.Bold else FontWeight.Medium
                        )
                        if (index < metaItems.lastIndex) {
                            Text(
                                text = "•",
                                color = CineTextSecondary.copy(alpha = 0.70f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (!hero.overview.isNullOrBlank()) {
                Text(
                    text = hero.overview,
                    color = Color(0xFFE2E2EA),
                    fontSize = if (isMobile) 14.sp else 15.5.sp,
                    lineHeight = if (isMobile) 20.sp else 22.sp,
                    letterSpacing = 0.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                CineTVButton(
                    text = "Watch Now",
                    icon = Icons.Default.PlayArrow,
                    isPrimary = true,
                    accentColor = accentColor,
                    onClick = onPlay,
                    modifier = Modifier.onKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionLeft) {
                            if (heroCount > 1) {
                                onPrev()
                                true
                            } else false
                        } else false
                    }
                )
                CineTVButton(
                    text = "Details",
                    icon = Icons.Default.Info,
                    isPrimary = false,
                    accentColor = accentColor,
                    onClick = onDetails,
                    modifier = Modifier
                        .focusRequester(detailsFocusRequester)
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionRight) {
                                if (heroCount > 1) {
                                    onNext()
                                    true
                                } else false
                            } else false
                        }
                )

                if (heroCount > 1) {
                    Spacer(modifier = Modifier.width(6.dp))
                    HeroSlideProgressDots(
                        heroCount = heroCount,
                        currentIndex = currentIndex,
                        accentColor = accentColor,
                        isAutoPlaying = isAutoPlaying,
                        slideDurationMs = 6500L,
                        onPrev = onPrev,
                        onNext = onNext
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlideProgressDots(
    heroCount: Int,
    currentIndex: Int,
    accentColor: Color,
    isAutoPlaying: Boolean,
    slideDurationMs: Long = 6500L,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val progressAnim = remember(currentIndex) { Animatable(0f) }

    LaunchedEffect(currentIndex, isAutoPlaying) {
        if (isAutoPlaying) {
            if (progressAnim.value >= 0.99f) {
                progressAnim.snapTo(0f)
            }
            val remainingMs = ((1f - progressAnim.value) * slideDurationMs).toInt().coerceAtLeast(100)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing)
            )
        } else {
            progressAnim.stop()
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CineObsidian.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .onKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        Key.DirectionLeft -> {
                            onPrev()
                            true
                        }
                        Key.DirectionRight -> {
                            onNext()
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        repeat(heroCount) { idx ->
            val active = idx == currentIndex
            if (active) {
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressAnim.value)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
            }
        }
    }
}

@Composable
private fun HeroTitleText(title: String, isMobile: Boolean = false) {
    Text(
        text = title,
        color = CineTextPrimary,
        fontSize = if (isMobile) 26.sp else 34.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MediaRowTV(
    title: String,
    items: List<MediaItem>,
    accentColor: Color,
    entries: Map<String, LibraryEntry>,
    progressByTmdbId: Map<Int, PlaybackProgressItem> = emptyMap(),
    cardKeyPrefix: String = title,
    focusRequesterForKey: ((String) -> FocusRequester)? = null,
    onSelect: ((MediaItem) -> Unit)? = null,
    onSelectWithCardKey: ((MediaItem, String) -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
    onRowFocus: (() -> Unit)? = null,
    enableExpandableCards: Boolean = false,
    allowExpand: Boolean = true,
    isParentScrolling: Boolean = false,
    isHeroTrailerPlaying: Boolean = false,
    autoplayAllowed: Boolean = false,
    activeExpandedCardKey: String? = null,
    onExpandedCardKeyChanged: ((String?) -> Unit)? = null,
    trailerRepository: TrailerRepository? = null,
    trailerPlayerHolder: TrailerPreviewPlayerHolder? = null,
    onPlayItem: ((MediaItem) -> Unit)? = null,
    onToggleWatchlist: ((MediaItem) -> Unit)? = null,
    onToggleLike: ((MediaItem) -> Unit)? = null,
    onDismissItem: ((MediaItem) -> Unit)? = null
) {
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val rowState = rememberSaveable(key = "row_${cardKeyPrefix}_$title", saver = LazyListState.Saver) { LazyListState() }
    val isScrolling by remember(isParentScrolling) {
        derivedStateOf { isParentScrolling || rowState.isScrollInProgress }
    }

    val firstItemFocusRequester = remember(items, cardKeyPrefix, focusRequesterForKey) {
        val first = items.firstOrNull() ?: return@remember null
        val typeKey = if (first.resolvedMediaType == MediaType.TV) "tv" else "movie"
        val firstKey = "${cardKeyPrefix}_${typeKey}_${first.id}"
        focusRequesterForKey?.invoke(firstKey)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.onFocusChanged { if (it.hasFocus) onRowFocus?.invoke() }
    ) {
        SectionHeaderTV(title = title, onSeeAll = onSeeAll, accentColor = accentColor)
        CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = if (isMobile) 16.dp else 42.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                modifier = if (firstItemFocusRequester != null) {
                    Modifier.focusRestorer(fallback = firstItemFocusRequester)
                } else {
                    Modifier.focusRestorer()
                }
            ) {
                items(
                    items = items,
                    key = { "${it.mediaType ?: "m"}-${it.id}" },
                    contentType = { "media_poster" }
                ) { item ->
                    val typeKey = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
                    val entry = entries["$typeKey:${item.id}"]
                    val progress = progressByTmdbId[item.id]
                    val cardKey = "${cardKeyPrefix}_${typeKey}_${item.id}"
                    if (enableExpandableCards &&
                        trailerRepository != null &&
                        trailerPlayerHolder != null &&
                        onExpandedCardKeyChanged != null
                    ) {
                        ExpandableMovieCard(
                            item = item,
                            cardKey = cardKey,
                            accentColor = accentColor,
                            libraryEntry = entry,
                            progressItem = progress,
                            isScrolling = isScrolling,
                            isHeroTrailerPlaying = isHeroTrailerPlaying,
                            autoplayAllowed = autoplayAllowed,
                            activeExpandedCardKey = activeExpandedCardKey,
                            onExpandedCardKeyChanged = onExpandedCardKeyChanged,
                            trailerRepository = trailerRepository,
                            playerHolder = trailerPlayerHolder,
                            allowExpand = allowExpand,
                            focusRequester = focusRequesterForKey?.invoke(cardKey),
                            onFocused = onRowFocus,
                            onOpenDetail = { selectedItem, selectedKey ->
                                if (onSelectWithCardKey != null) {
                                    onSelectWithCardKey(selectedItem, selectedKey)
                                } else {
                                    onSelect?.invoke(selectedItem)
                                }
                            },
                            onPlay = { selectedItem -> onPlayItem?.invoke(selectedItem) },
                            onToggleWatchlist = { selectedItem -> onToggleWatchlist?.invoke(selectedItem) },
                            onToggleLike = { selectedItem -> onToggleLike?.invoke(selectedItem) },
                            onDismissItem = { selectedItem -> onDismissItem?.invoke(selectedItem) }
                        )
                    } else {
                        MoviePosterCardTV(
                            item = item,
                            cardKey = cardKey,
                            focusRequester = focusRequesterForKey?.invoke(cardKey),
                            onFocused = onRowFocus,
                            accentColor = accentColor,
                            libraryEntry = entry,
                            progressItem = progress,
                            onClick = {
                                if (onSelectWithCardKey != null) {
                                    onSelectWithCardKey(item, cardKey)
                                } else {
                                    onSelect?.invoke(item)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSkeletonTV() {
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 42.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isMobile) 340.dp else 380.dp)
                .background(CineSurface)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = hPad)
        ) {
            repeat(if (isMobile) 3 else 6) {
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CineCard)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = hPad)
        ) {
            repeat(if (isMobile) 3 else 6) {
                Box(
                    modifier = Modifier
                        .width(if (isMobile) 122.dp else 148.dp)
                        .height(if (isMobile) 183.dp else 222.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineCard)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeErrorTV(
    message: String,
    isKeyMissing: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(if (isMobile) 24.dp else 48.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Icon(
                imageVector = if (isKeyMissing) Icons.Default.Key else Icons.Default.WifiOff,
                contentDescription = null,
                tint = CineGold,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = if (isKeyMissing) "TMDB Configuration Needed" else "Unable to Load Feed",
                color = CineTextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                color = CineTextSecondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isKeyMissing) {
                    CineTVButton(
                        text = "Open Settings & Add Key",
                        isPrimary = true,
                        onClick = onOpenSettings
                    )
                }
                CineTVButton(
                    text = "Retry",
                    isPrimary = !isKeyMissing,
                    onClick = onRetry
                )
            }
        }
    }
}
