@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.screens

import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.data.TrailerSource
import com.cinevault.tv.model.CastMember
import com.cinevault.tv.model.EpisodeItem
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.MovieDetail
import com.cinevault.tv.model.ShowDetail
import com.cinevault.tv.model.VideoItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.components.CineSeasonDropdown
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.PosterFallbackBox
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PerfLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private val detailTrailerKeyCounter = AtomicLong(0L)

private enum class DetailSectionTab(val label: String) {
    EPISODES("EPISODES"),
    MORE_LIKE_THIS("MORE LIKE THIS"),
    TRAILERS("TRAILERS & MORE")
}

@OptIn(
    ExperimentalComposeUiApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun DetailScreen(
    item: MediaItem,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onOpenWatch: (WatchTarget) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenPerson: (Int) -> Unit = {},
    sharedTrailerPlayerHolder: TrailerPreviewPlayerHolder? = null,
    isOverlayPanel: Boolean = false,
    showCloseButton: Boolean = false,
    isRouteActive: Boolean = true
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val layoutStore = app.layoutModeStore
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val autoplayPreviews by layoutStore.autoplayPreviews.collectAsState()
    val isMuted by layoutStore.trailerMuted.collectAsState()
    val networkConnected by app.networkMonitor.isConnected.collectAsState()

    val localTrailerPlayerHolder = if (sharedTrailerPlayerHolder == null) {
        remember(context.applicationContext) {
            TrailerPreviewPlayerHolder(context.applicationContext) { app.baseOkHttpClient }
        }
    } else {
        null
    }
    val playerHolder = sharedTrailerPlayerHolder ?: localTrailerPlayerHolder!!
    DisposableEffect(localTrailerPlayerHolder) {
        onDispose { localTrailerPlayerHolder?.release() }
    }

    val isTV = item.resolvedMediaType == MediaType.TV
    val uniqueMediaKey = "${item.resolvedMediaType.rawValue}:${item.id}"
    val detailCardKey = remember(uniqueMediaKey) {
        "detail_${uniqueMediaKey}_${detailTrailerKeyCounter.incrementAndGet()}"
    }

    val initialMovieBundle = remember(uniqueMediaKey) { if (!isTV) tmdb.cachedMovieDetail(item.id) else null }
    val initialHeroMovie = remember(uniqueMediaKey) {
        if (!isTV && initialMovieBundle == null) tmdb.cachedHeroDetail(item.id) else null
    }
    val initialTVBundle = remember(uniqueMediaKey) { if (isTV) tmdb.cachedTVDetail(item.id) else null }

    var movieDetail by remember(uniqueMediaKey) {
        mutableStateOf<MovieDetail?>(initialMovieBundle?.detail ?: initialHeroMovie)
    }
    var showDetail by remember(uniqueMediaKey) { mutableStateOf<ShowDetail?>(initialTVBundle?.detail) }
    var cast by remember(uniqueMediaKey) {
        mutableStateOf<List<CastMember>>(initialMovieBundle?.cast ?: initialTVBundle?.cast ?: emptyList())
    }
    var trailer by remember(uniqueMediaKey) {
        mutableStateOf<VideoItem?>(initialMovieBundle?.trailer ?: initialTVBundle?.trailer)
    }
    var allVideos by remember(uniqueMediaKey) {
        mutableStateOf<List<VideoItem>>(initialMovieBundle?.videos ?: initialTVBundle?.videos ?: emptyList())
    }
    var manualTrailerVideo by remember(uniqueMediaKey) { mutableStateOf<VideoItem?>(null) }
    var recs by remember(uniqueMediaKey) {
        mutableStateOf(tmdb.cachedRecommendations(item.id, item.resolvedMediaType).orEmpty())
    }
    var isRecsLoaded by remember(uniqueMediaKey) { mutableStateOf(recs.isNotEmpty()) }
    var isDetailLoaded by remember(uniqueMediaKey) {
        mutableStateOf(initialMovieBundle != null || initialTVBundle != null)
    }
    var loadError by remember(uniqueMediaKey) { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var selectedTab by remember(uniqueMediaKey) {
        mutableStateOf(if (isTV) DetailSectionTab.EPISODES else DetailSectionTab.MORE_LIKE_THIS)
    }
    var selectedSeason by remember(uniqueMediaKey) { mutableIntStateOf(1) }
    var episodes by remember(uniqueMediaKey) { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var loadingEpisodes by remember(uniqueMediaKey) { mutableStateOf(false) }

    var isCastExpanded by remember(uniqueMediaKey) { mutableStateOf(false) }

    var isLifecycleResumed by remember { mutableStateOf(true) }
    var isLaunchingWatch by remember(uniqueMediaKey) { mutableStateOf(false) }

    val entryKey = store.keyFor(item)
    val targetTypeStr = if (isTV) "tv" else "movie"
    val currentEntryState = remember(store, entryKey) {
        store.entries.map { it[entryKey] }.distinctUntilChanged()
    }.collectAsState(initial = store.entryFor(item))
    val currentEntry = currentEntryState.value
    val activeProgressState = remember(store, item.id, targetTypeStr) {
        store.continueWatching
            .map { list -> list.firstOrNull { it.tmdbId == item.id && it.mediaType == targetTypeStr } }
            .distinctUntilChanged()
    }.collectAsState(
        initial = store.continueWatching.value.firstOrNull {
            it.tmdbId == item.id && it.mediaType == targetTypeStr
        }
    )
    val activeProgress = activeProgressState.value
    val isPartlyWatched = activeProgress != null && activeProgress.progressFraction in 0.02..0.92

    val detailListState = rememberLazyListState()
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val activeSharedCardKey = LocalActiveSharedCardKey.current

    val sharedPosterModifier = if (!isOverlayPanel && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "poster-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    // Load core title metadata progressively (no full-screen blocking spinner)
    LaunchedEffect(uniqueMediaKey, reloadNonce) {
        loadError = null
        store.recordViewed(item)
        try {
            if (!isTV) {
                val bundle = tmdb.fetchMovieDetail(item.id)
                movieDetail = bundle.detail
                cast = bundle.cast
                trailer = bundle.trailer
                allVideos = bundle.videos
            } else {
                val bundle = tmdb.fetchTVDetail(item.id)
                showDetail = bundle.detail
                cast = bundle.cast
                trailer = bundle.trailer
                allVideos = bundle.videos
                val firstSeason = activeProgress?.season
                    ?: bundle.detail.seasons?.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                    ?: 1
                selectedSeason = firstSeason
                loadingEpisodes = true
                episodes = runCatching { tmdb.fetchSeasonEpisodes(item.id, firstSeason) }.getOrDefault(emptyList())
                loadingEpisodes = false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.localizedMessage ?: "Failed to load details."
        }
        isDetailLoaded = true
    }

    LaunchedEffect(uniqueMediaKey, isDetailLoaded) {
        withFrameNanos { }
        PerfLogger.markDetailsVisible(item.id, item.resolvedMediaType.rawValue, loaded = isDetailLoaded)
    }

    // Lazily load "More Like This" after the page appears
    LaunchedEffect(uniqueMediaKey, reloadNonce) {
        if (recs.isNotEmpty() && reloadNonce == 0) {
            isRecsLoaded = true
            return@LaunchedEffect
        }
        isRecsLoaded = false
        withFrameNanos { }
        delay(140L)
        try {
            val fetched = tmdb.fetchRecommendations(item.id, item.resolvedMediaType)
            if (fetched.isNotEmpty() || reloadNonce > 0) {
                recs = fetched
            }
        } finally {
            isRecsLoaded = true
        }
    }

    // Pause trailer on lifecycle background and resume cleanly when returning
    DisposableEffect(lifecycleOwner, detailCardKey, playerHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleResumed = true
                    isLaunchingWatch = false
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isLifecycleResumed = false
                    playerHolder.pause(detailCardKey)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerHolder.stopAndDetach(detailCardKey)
        }
    }

    LaunchedEffect(isRouteActive) {
        if (isRouteActive) {
            isLaunchingWatch = false
        } else {
            playerHolder.pause(detailCardKey)
        }
    }

    fun launchWatch(season: Int?, episode: Int?, episodeTitle: String?, resumeSeconds: Double?) {
        isLaunchingWatch = true
        playerHolder.stopAndDetach(detailCardKey)
        onOpenWatch(
            WatchTarget(
                tmdbId = item.id,
                mediaType = if (isTV) MediaType.TV else MediaType.MOVIE,
                title = movieDetail?.title ?: showDetail?.name ?: item.displayTitle,
                year = movieDetail?.year ?: showDetail?.year ?: item.year,
                posterPath = movieDetail?.posterPath ?: showDetail?.posterPath ?: item.posterPath,
                backdropURL = movieDetail?.backdropURL ?: showDetail?.backdropURL ?: item.backdropURL,
                imdbId = movieDetail?.resolvedImdbId ?: showDetail?.resolvedImdbId,
                season = season,
                episode = episode,
                episodeTitle = episodeTitle,
                seasons = showDetail?.seasons.orEmpty(),
                initialStreamURL = activeProgress?.streamURLString?.takeIf {
                    resumeSeconds != null && it.isNotBlank()
                },
                initialStreamTitle = activeProgress?.streamTitle?.takeIf { resumeSeconds != null },
                resumeTimeSeconds = resumeSeconds
            )
        )
    }

    val youtubeVideos = remember(allVideos, trailer) {
        val combined = if (allVideos.isNotEmpty()) allVideos else listOfNotNull(trailer)
        combined.asSequence()
            .filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
            .distinctBy { it.key }
            .sortedWith(
                compareByDescending<VideoItem> { it.official == true }
                    .thenBy {
                        when (it.type.lowercase(Locale.US)) {
                            "trailer" -> 0
                            "teaser" -> 1
                            "clip" -> 2
                            "featurette" -> 3
                            else -> 4
                        }
                    }
            )
            .take(12)
            .toList()
    }

    val activeTrailerVideo = manualTrailerVideo ?: trailer
    val trailerSource: TrailerSource? = remember(activeTrailerVideo) {
        activeTrailerVideo?.takeIf { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
            ?.let { TrailerSource.YouTube(it.key) }
    }
    val activePlayerKey by playerHolder.activeCardKey.collectAsState()
    val isVideoReady by playerHolder.isVideoReady.collectAsState()
    val hasPlayerError by playerHolder.hasError.collectAsState()

    val isLowRam = remember(context) { TrailerRepository.isLowRamDevice(context) }
    val canAutoplayTrailer = remember(
        isRouteActive,
        isLifecycleResumed,
        isDetailLoaded,
        isLaunchingWatch,
        autoplayPreviews,
        manualTrailerVideo,
        networkConnected,
        isLowRam
    ) {
        isRouteActive &&
            isLifecycleResumed &&
            isDetailLoaded &&
            !isLaunchingWatch &&
            (autoplayPreviews || manualTrailerVideo != null) &&
            networkConnected &&
            !isLowRam &&
            (!app.networkMonitor.isMeteredOrDataSaver() || manualTrailerVideo != null)
    }

    val resolvedTitle = movieDetail?.title ?: showDetail?.name ?: item.displayTitle
    val resolvedOverview = (movieDetail?.overview ?: showDetail?.overview ?: item.overview)?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedArt = movieDetail?.cardBackdropURL ?: showDetail?.cardBackdropURL ?: item.cardBackdropURL ?: item.cardPosterURL
    val resolvedLogo = movieDetail?.logoURL ?: showDetail?.logoURL
    val resolvedYear = movieDetail?.year ?: showDetail?.year ?: item.year
    val resolvedRuntime = movieDetail?.formattedRuntime?.takeIf { it.isNotEmpty() }
        ?: showDetail?.numberOfSeasons?.takeIf { it > 0 }?.let { "$it Season${if (it == 1) "" else "s"}" }
        ?: ""
    val resolvedGenres = remember(movieDetail, showDetail, item.genreIds) {
        val loaded = (movieDetail?.genres ?: showDetail?.genres).orEmpty()
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
        if (loaded.isNotEmpty()) loaded else TrailerRepository.genreNamesFor(item.genreIds)
    }
    val resolvedCert = (movieDetail?.certification ?: showDetail?.certification)?.trim()?.takeIf { it.isNotEmpty() }
    val contentWarnings = (movieDetail?.contentWarnings ?: showDetail?.contentWarnings).orEmpty()
    val moodTags = remember(movieDetail, showDetail) {
        (movieDetail?.keywords ?: showDetail?.keywords).orEmpty()
            .take(5)
            .map(::formatMoodTag)
    }
    val resolvedRating = (movieDetail?.voteAverage ?: showDetail?.voteAverage ?: item.voteAverage)?.takeIf { it > 0.0 }
    val qualityBadge = remember(activeProgress?.streamTitle) {
        detectQualityBadge(activeProgress?.streamTitle)
    }
    val audioBadge = remember(activeProgress?.streamTitle) {
        detectAudioBadge(activeProgress?.streamTitle)
    }
    val seasonNumbers = remember(showDetail) {
        showDetail?.seasons.orEmpty()
            .map { it.seasonNumber }
            .filter { it > 0 }
            .distinct()
            .sorted()
            .ifEmpty {
                (showDetail?.numberOfSeasons ?: 0).takeIf { it > 0 }?.let { (1..it).toList() } ?: emptyList()
            }
    }

    val playFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val addFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val likeFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val muteFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val castMoreFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val tabFocusRequesters = remember(uniqueMediaKey) { DetailSectionTab.entries.associateWith { FocusRequester() } }
    val firstSeasonFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val firstRecFocusRequester = remember(uniqueMediaKey) { FocusRequester() }
    val firstTrailerFocusRequester = remember(uniqueMediaKey) { FocusRequester() }

    var isHeroComposed by remember(uniqueMediaKey) { mutableStateOf(false) }
    var isCastMoreComposed by remember(uniqueMediaKey) { mutableStateOf(false) }
    var isTabsComposed by remember(uniqueMediaKey) { mutableStateOf(false) }
    var isSeasonsComposed by remember(uniqueMediaKey) { mutableStateOf(false) }
    var isRecsComposed by remember(uniqueMediaKey) { mutableStateOf(false) }
    var isTrailersComposed by remember(uniqueMediaKey) { mutableStateOf(false) }

    val hasMuteButton = trailerSource != null && !hasPlayerError
    val showCastMoreButton = cast.size > 3
    val showSeasonsSection = isTV && seasonNumbers.isNotEmpty()
    val availableTabs = remember(isTV, showSeasonsSection, youtubeVideos, isDetailLoaded) {
        buildList {
            if (isTV && (showSeasonsSection || !isDetailLoaded)) add(DetailSectionTab.EPISODES)
            add(DetailSectionTab.MORE_LIKE_THIS)
            if (youtubeVideos.isNotEmpty() || !isDetailLoaded) add(DetailSectionTab.TRAILERS)
        }
    }
    LaunchedEffect(availableTabs) {
        if (selectedTab !in availableTabs) {
            selectedTab = availableTabs.firstOrNull() ?: DetailSectionTab.MORE_LIKE_THIS
        }
    }

    val activeTabFocusRequester = tabFocusRequesters.getValue(selectedTab)
    val heroOrDefault = if (isHeroComposed) playFocusRequester else FocusRequester.Default
    val firstContentBelowTabs = when (selectedTab) {
        DetailSectionTab.EPISODES -> if (showSeasonsSection && isSeasonsComposed) firstSeasonFocusRequester else FocusRequester.Default
        DetailSectionTab.MORE_LIKE_THIS -> if (recs.isNotEmpty() && isRecsComposed) firstRecFocusRequester else FocusRequester.Default
        DetailSectionTab.TRAILERS -> if (youtubeVideos.isNotEmpty() && isTrailersComposed) firstTrailerFocusRequester else FocusRequester.Default
    }
    val firstBelowHero = when {
        showCastMoreButton && isCastMoreComposed -> castMoreFocusRequester
        isTabsComposed -> activeTabFocusRequester
        else -> firstContentBelowTabs
    }
    val belowInfo = when {
        isTabsComposed -> activeTabFocusRequester
        else -> firstContentBelowTabs
    }
    val aboveTabs = when {
        showCastMoreButton && isCastMoreComposed -> castMoreFocusRequester
        else -> heroOrDefault
    }
    val aboveTabContent = when {
        isTabsComposed -> activeTabFocusRequester
        showCastMoreButton && isCastMoreComposed -> castMoreFocusRequester
        else -> heroOrDefault
    }

    // Place initial focus on Play whenever this Details page opens or returns to foreground at the top
    LaunchedEffect(uniqueMediaKey, isRouteActive) {
        if (!isRouteActive) return@LaunchedEffect
        for (attempt in 0 until 4) {
            withFrameNanos { }
            if (!isHeroComposed) {
                if (detailListState.firstVisibleItemIndex > 0) break
                delay(30L)
                continue
            }
            val focused = runCatching {
                playFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (focused) break
            delay(30L)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
    ) {
        val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
        val isCompactPhone = !isOverlayPanel && maxWidth < 600.dp
        val isTwoColumn = maxWidth >= 600.dp
        val hPad = when {
            isCompactPhone -> 16.dp
            isOverlayPanel -> 36.dp
            isMobile -> 28.dp
            else -> 48.dp
        }
        val vPad = when {
            isCompactPhone -> 16.dp
            isOverlayPanel -> 18.dp
            isMobile -> 20.dp
            else -> 27.dp
        }
        val heroHeight = (maxHeight * 0.46f).coerceIn(220.dp, 440.dp)
        val heroHeightPx = with(LocalDensity.current) { heroHeight.toPx() }

        val isScrolledPastHero by remember(heroHeightPx) {
            derivedStateOf {
                detailListState.firstVisibleItemIndex > 0 ||
                    detailListState.firstVisibleItemScrollOffset > heroHeightPx * 0.65f
            }
        }

        // Start trailer ~1s after backdrop is shown (or immediately when selected from Trailers tab)
        LaunchedEffect(detailCardKey, canAutoplayTrailer, isScrolledPastHero, trailerSource, manualTrailerVideo) {
            val source = trailerSource
            if (!canAutoplayTrailer || source == null) {
                if (isLaunchingWatch || (!autoplayPreviews && manualTrailerVideo == null) || source == null) {
                    playerHolder.stopAndDetach(detailCardKey)
                } else {
                    playerHolder.pause(detailCardKey)
                }
                return@LaunchedEffect
            }
            if (isScrolledPastHero) {
                playerHolder.pause(detailCardKey)
                return@LaunchedEffect
            }
            if (playerHolder.activeCardKey.value == detailCardKey && manualTrailerVideo == null) {
                playerHolder.resume(detailCardKey, muted = isMuted)
            } else {
                if (manualTrailerVideo == null) delay(1000L)
                if (!isScrolledPastHero && isLifecycleResumed && isRouteActive && !isLaunchingWatch) {
                    playerHolder.play(cardKey = detailCardKey, source = source, muted = isMuted)
                }
            }
        }

        LaunchedEffect(activePlayerKey, isMuted) {
            if (activePlayerKey == detailCardKey) {
                playerHolder.setMuted(isMuted)
            }
        }

        val shouldAttachVideo = isRouteActive &&
            isDetailLoaded &&
            !isLaunchingWatch &&
            (autoplayPreviews || manualTrailerVideo != null) &&
            trailerSource != null &&
            !hasPlayerError &&
            activePlayerKey == detailCardKey
        val isVideoShowing = shouldAttachVideo && isVideoReady && !isScrolledPastHero && canAutoplayTrailer

        val videoAlphaState = animateFloatAsState(
            targetValue = if (isVideoShowing) 1f else 0f,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            label = "detailHeroVideoAlpha"
        )

        // Slow zoom on the backdrop while there is no active trailer video
        val stillZoom = remember(uniqueMediaKey) { Animatable(1.0f) }
        LaunchedEffect(uniqueMediaKey, isVideoShowing, isRouteActive, isLifecycleResumed) {
            if (!isVideoShowing && isRouteActive && isLifecycleResumed) {
                stillZoom.animateTo(
                    targetValue = 1.07f,
                    animationSpec = tween(durationMillis = 10_000, easing = FastOutSlowInEasing)
                )
            } else {
                stillZoom.stop()
            }
        }

        val backdropRequest = remember(resolvedArt) {
            resolvedArt?.let { url ->
                ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .size(780, 439)
                    .scale(Scale.FILL)
                    .build()
            }
        }
        val logoRequest = remember(resolvedLogo) {
            resolvedLogo?.let { url ->
                ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .size(640, 220)
                    .build()
            }
        }

        fun scrollHeroIntoViewIfNeeded() {
            if (detailListState.firstVisibleItemIndex > 0 || detailListState.firstVisibleItemScrollOffset > 0) {
                scope.launch { detailListState.animateScrollToItem(0) }
            }
        }

        val recColumns = if (isCompactPhone) 2 else 3
        val recRows = remember(recs, recColumns) { recs.chunked(recColumns) }
        val trailerColumns = if (isCompactPhone) 1 else 2
        val trailerRows = remember(youtubeVideos, trailerColumns) { youtubeVideos.chunked(trailerColumns) }

        LazyColumn(
            state = detailListState,
            contentPadding = PaddingValues(bottom = vPad + 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactPhone) 12.dp else 16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Hero (~45% height)
            item(key = "hero", contentType = "hero") {
                DisposableEffect(Unit) {
                    isHeroComposed = true
                    onDispose { isHeroComposed = false }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = heroHeight)
                        .clipToBounds()
                ) {
                    // Backdrop with shared element transition and slow zoom
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .then(sharedPosterModifier)
                    ) {
                        if (backdropRequest != null) {
                            val painter = rememberAsyncImagePainter(model = backdropRequest)
                            if (painter.state is AsyncImagePainter.State.Error) {
                                PosterFallbackBox(title = resolvedTitle)
                            } else {
                                Image(
                                    painter = painter,
                                    contentDescription = resolvedTitle,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = stillZoom.value
                                            scaleY = stillZoom.value
                                        }
                                )
                            }
                        } else {
                            PosterFallbackBox(title = resolvedTitle)
                        }
                    }

                    // Shared trailer preview layer (crossfades in after ~1s once ready)
                    if (shouldAttachVideo && trailerSource != null) {
                        when (trailerSource) {
                            is TrailerSource.DirectStream -> {
                                AndroidView(
                                    factory = { ctx ->
                                        playerHolder.getOrCreateExoPlayerView(ctx).apply {
                                            isFocusable = false
                                            isFocusableInTouchMode = false
                                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                                        }
                                    },
                                    onRelease = { view -> (view.parent as? ViewGroup)?.removeView(view) },
                                    modifier = Modifier
                                        .matchParentSize()
                                        .focusProperties { canFocus = false }
                                        .graphicsLayer { alpha = videoAlphaState.value }
                                )
                            }
                            is TrailerSource.YouTube -> {
                                AndroidView(
                                    factory = { ctx ->
                                        playerHolder.getOrCreateYouTubePlayerView(ctx).apply {
                                            isFocusable = false
                                            isFocusableInTouchMode = false
                                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                                        }
                                    },
                                    onRelease = { view -> (view.parent as? ViewGroup)?.removeView(view) },
                                    modifier = Modifier
                                        .matchParentSize()
                                        .focusProperties { canFocus = false }
                                        .graphicsLayer { alpha = videoAlphaState.value }
                                )
                            }
                        }
                    }

                    // Soft left dark gradient for title & controls readability
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to CineObsidian.copy(alpha = 0.46f),
                                        0.42f to CineObsidian.copy(alpha = 0.18f),
                                        0.75f to Color.Transparent,
                                        1.0f to Color.Transparent
                                    )
                                )
                            )
                    )

                    // Smooth bottom dark gradient blending directly into CineObsidian
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.48f to Color.Transparent,
                                        0.78f to CineObsidian.copy(alpha = 0.72f),
                                        1.0f to CineObsidian
                                    )
                                )
                            )
                    )

                    // Close (X) button for mouse and touch (never takes TV D-pad focus)
                    if (showCloseButton) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = vPad, end = hPad)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CineObsidian.copy(alpha = 0.74f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                                .focusProperties { canFocus = false }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color.White.copy(alpha = 0.3f)),
                                    role = Role.Button,
                                    onClick = {
                                        playerHolder.stopAndDetach(detailCardKey)
                                        onBack()
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Bottom title logo/text and primary action bar
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = hPad, end = hPad, top = vPad + 24.dp, bottom = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomStart,
                            modifier = Modifier
                                .fillMaxWidth(if (isCompactPhone) 0.92f else 0.56f)
                                .heightIn(max = (heroHeight * 0.40f).coerceIn(58.dp, 112.dp))
                        ) {
                            if (logoRequest != null) {
                                val logoPainter = rememberAsyncImagePainter(model = logoRequest)
                                val isLogoReady = logoPainter.state is AsyncImagePainter.State.Success
                                val logoAlphaState = animateFloatAsState(
                                    targetValue = if (isLogoReady) 1f else 0f,
                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                    label = "detailLogoAlpha"
                                )
                                if (!isLogoReady) {
                                    DetailFallbackTitle(title = resolvedTitle, isCompact = isCompactPhone)
                                }
                                if (logoPainter.state !is AsyncImagePainter.State.Error) {
                                    Image(
                                        painter = logoPainter,
                                        contentDescription = resolvedTitle,
                                        contentScale = ContentScale.Fit,
                                        alignment = Alignment.BottomStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = (heroHeight * 0.38f).coerceIn(54.dp, 104.dp))
                                            .graphicsLayer { alpha = logoAlphaState.value }
                                    )
                                }
                            } else {
                                DetailFallbackTitle(title = resolvedTitle, isCompact = isCompactPhone)
                            }
                        }

                        val ctaText = if (isPartlyWatched && activeProgress != null) {
                            if (isTV && activeProgress.season != null && activeProgress.episode != null) {
                                "Resume S${activeProgress.season}E${activeProgress.episode}"
                            } else {
                                "Resume"
                            }
                        } else {
                            "Play"
                        }
                        val inWatchlist = currentEntry?.isWatchlist == true
                        val isLiked = currentEntry?.isFavorite == true

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.hasFocus) scrollHeroIntoViewIfNeeded() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                DetailPrimaryPlayButton(
                                    text = ctaText,
                                    onClick = {
                                        if (isTV) {
                                            val s = activeProgress?.season ?: selectedSeason
                                            val e = activeProgress?.episode
                                                ?: episodes.firstOrNull()?.episodeNumber
                                                ?: 1
                                            val epTitle = activeProgress?.episodeTitle
                                                ?: episodes.firstOrNull { it.episodeNumber == e }?.name
                                            launchWatch(
                                                season = s,
                                                episode = e,
                                                episodeTitle = epTitle,
                                                resumeSeconds = if (isPartlyWatched) activeProgress?.positionSeconds else null
                                            )
                                        } else {
                                            launchWatch(
                                                season = null,
                                                episode = null,
                                                episodeTitle = null,
                                                resumeSeconds = if (isPartlyWatched) activeProgress?.positionSeconds else null
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .widthIn(max = if (isCompactPhone) 180.dp else 260.dp)
                                        .focusRequester(playFocusRequester)
                                        .focusProperties {
                                            up = FocusRequester.Cancel
                                            left = FocusRequester.Cancel
                                            right = addFocusRequester
                                            down = firstBelowHero
                                        }
                                )

                                DetailHeroCircleButton(
                                    icon = if (inWatchlist) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = if (inWatchlist) "Remove from list" else "Add to list",
                                    isActive = inWatchlist,
                                    onClick = { store.toggleWatchlist(item) },
                                    modifier = Modifier
                                        .focusRequester(addFocusRequester)
                                        .focusProperties {
                                            up = FocusRequester.Cancel
                                            left = playFocusRequester
                                            right = likeFocusRequester
                                            down = firstBelowHero
                                        }
                                )

                                DetailHeroCircleButton(
                                    icon = if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = if (isLiked) "Remove like" else "Like",
                                    isActive = isLiked,
                                    onClick = { store.toggleFavorite(item) },
                                    modifier = Modifier
                                        .focusRequester(likeFocusRequester)
                                        .focusProperties {
                                            up = FocusRequester.Cancel
                                            left = addFocusRequester
                                            right = if (hasMuteButton) muteFocusRequester else FocusRequester.Cancel
                                            down = firstBelowHero
                                        }
                                )
                            }

                            if (hasMuteButton) {
                                Spacer(modifier = Modifier.width(12.dp))
                                DetailHeroCircleButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute trailer" else "Mute trailer",
                                    isActive = false,
                                    subtle = true,
                                    onClick = { layoutStore.setTrailerMuted(!isMuted) },
                                    modifier = Modifier
                                        .focusRequester(muteFocusRequester)
                                        .focusProperties {
                                            up = FocusRequester.Cancel
                                            left = likeFocusRequester
                                            right = FocusRequester.Cancel
                                            down = firstBelowHero
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Two-column Info section (60% left / 40% right; stacked on narrow phones)
            item(key = "info", contentType = "info") {
                @Composable
                fun LeftInfoColumn(modifier: Modifier = Modifier) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = modifier.animateContentSize(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                        )
                    ) {
                        // Row 1: year, runtime/seasons, quality badge, audio badge, subtle rating
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (resolvedYear.isNotEmpty()) {
                                Text(
                                    text = resolvedYear,
                                    color = CineTextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = resolvedRuntime.isNotEmpty(),
                                enter = fadeIn(tween(260, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(150)),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = resolvedRuntime,
                                    color = CineTextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            DetailSpecBadge(
                                text = qualityBadge,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            if (audioBadge != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = CineTextPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = audioBadge,
                                        color = CineTextPrimary.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (resolvedRating != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = CineAccentRed,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f", resolvedRating),
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Row 2: age rating and content warning
                        AnimatedVisibility(
                            visible = resolvedCert != null || contentWarnings.isNotEmpty(),
                            enter = fadeIn(tween(280, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(150))
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (resolvedCert != null) {
                                    DetailSpecBadge(
                                        text = resolvedCert.uppercase(Locale.US),
                                        highlighted = true,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                                if (contentWarnings.isNotEmpty()) {
                                    Text(
                                        text = contentWarnings.joinToString(", "),
                                        color = CineTextPrimary.copy(alpha = 0.90f),
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }

                        // Description (auto-expanded; text never focusable)
                        if (resolvedOverview != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = resolvedOverview,
                                color = CineTextPrimary.copy(alpha = 0.92f),
                                fontSize = 14.sp,
                                lineHeight = 21.sp
                            )
                        } else if (!isDetailLoaded && loadError == null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.95f)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CineSurface)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.86f)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CineCard)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.64f)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CineCard)
                                )
                            }
                        }

                        // Inline error/retry if network failed with no cached metadata
                        if (loadError != null && movieDetail == null && showDetail == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineCard)
                                    .border(1.dp, CineBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = CineAccentRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = loadError ?: "Unable to load details.",
                                    color = CineTextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                CineTVButton(
                                    text = "Retry",
                                    isPrimary = false,
                                    onClick = { reloadNonce++ }
                                )
                            }
                        }
                    }
                }

                @Composable
                fun RightMetaColumn(modifier: Modifier = Modifier) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = modifier.animateContentSize(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                        )
                    ) {
                        if (!isDetailLoaded && loadError == null && cast.isEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CineSurface)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.62f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CineCard)
                                )
                                if (resolvedGenres.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.72f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(CineCard)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = cast.isNotEmpty(),
                            enter = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(150))
                        ) {
                            val visibleActors = remember(cast, isCastExpanded) {
                                cast.take(if (isCastExpanded) 12 else 3)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.Start,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "Cast: ",
                                    color = CineTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                visibleActors.forEachIndexed { idx, member ->
                                    val needsComma = idx < visibleActors.lastIndex || showCastMoreButton
                                    Text(
                                        text = if (needsComma) "${member.name}, " else member.name,
                                        color = CineTextPrimary,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                                if (showCastMoreButton) {
                                    DisposableEffect(Unit) {
                                        isCastMoreComposed = true
                                        onDispose { isCastMoreComposed = false }
                                    }
                                    DetailInlineItalicToggle(
                                        text = if (isCastExpanded) "less" else "more",
                                        onClick = { isCastExpanded = !isCastExpanded },
                                        modifier = Modifier
                                            .align(Alignment.CenterVertically)
                                            .focusRequester(castMoreFocusRequester)
                                            .focusProperties {
                                                up = heroOrDefault
                                                left = FocusRequester.Cancel
                                                right = FocusRequester.Cancel
                                                down = belowInfo
                                            }
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = resolvedGenres.isNotEmpty(),
                            enter = fadeIn(tween(300, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(150))
                        ) {
                            DetailLabeledLine(
                                label = "Genres: ",
                                value = resolvedGenres.joinToString(", ")
                            )
                        }

                        AnimatedVisibility(
                            visible = moodTags.isNotEmpty(),
                            enter = fadeIn(tween(320, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(150))
                        ) {
                            DetailLabeledLine(
                                label = if (isTV) "This show is: " else "This film is: ",
                                value = moodTags.joinToString(", ")
                            )
                        }
                    }
                }

                if (isTwoColumn) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = hPad, end = hPad, top = 4.dp)
                    ) {
                        LeftInfoColumn(modifier = Modifier.weight(0.6f))
                        RightMetaColumn(modifier = Modifier.weight(0.4f))
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = hPad, end = hPad, top = 4.dp)
                    ) {
                        LeftInfoColumn(modifier = Modifier.fillMaxWidth())
                        RightMetaColumn(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 3. Netflix-style Section Tabs (Episodes / More Like This / Trailers & More)
            item(key = "detail_section_tabs", contentType = "detail_tabs") {
                DisposableEffect(Unit) {
                    isTabsComposed = true
                    onDispose { isTabsComposed = false }
                }
                DetailSectionTabsBar(
                    tabs = availableTabs,
                    selectedTab = selectedTab,
                    tabFocusRequesters = tabFocusRequesters,
                    onSelectTab = { selectedTab = it },
                    upRequester = aboveTabs,
                    downRequester = firstContentBelowTabs,
                    modifier = Modifier.padding(horizontal = hPad, vertical = 4.dp)
                )
            }

            when (selectedTab) {
                DetailSectionTab.EPISODES -> {
                    if (showSeasonsSection) {
                        item(key = "episodes_header", contentType = "episodes_header") {
                            DisposableEffect(Unit) {
                                isSeasonsComposed = true
                                onDispose { isSeasonsComposed = false }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad, vertical = 4.dp)
                            ) {
                                CineSeasonDropdown(
                                    seasonNumbers = seasonNumbers,
                                    selectedSeason = selectedSeason,
                                    onSelectSeason = { seasonNum ->
                                        selectedSeason = seasonNum
                                        scope.launch {
                                            loadingEpisodes = true
                                            episodes = runCatching {
                                                tmdb.fetchSeasonEpisodes(item.id, seasonNum)
                                            }.getOrDefault(emptyList())
                                            loadingEpisodes = false
                                        }
                                    },
                                    triggerFocusRequester = firstSeasonFocusRequester,
                                    isActive = isRouteActive,
                                    accentColor = CineAccentRed,
                                    triggerModifier = Modifier.focusProperties {
                                        up = aboveTabContent
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                    }
                                )
                                if (!loadingEpisodes && episodes.isNotEmpty()) {
                                    Text(
                                        text = "${episodes.size} Episode${if (episodes.size == 1) "" else "s"}",
                                        color = CineTextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (loadingEpisodes) {
                            item(key = "episodes_skeleton", contentType = "episodes_skeleton") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad, vertical = 4.dp)
                                ) {
                                    repeat(3) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(if (isCompactPhone) 132.dp else 176.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(CineCard)
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.55f)
                                                        .height(14.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(CineSurface)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.90f)
                                                        .height(12.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(CineCard)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (episodes.isNotEmpty()) {
                            itemsIndexed(
                                items = episodes,
                                key = { _, ep -> "ep_${item.id}_${ep.seasonNumber}_${ep.episodeNumber}" },
                                contentType = { _, _ -> "episode_row" }
                            ) { epIndex, ep ->
                                val epProgress = if (
                                    activeProgress?.season == ep.seasonNumber &&
                                    activeProgress.episode == ep.episodeNumber
                                ) {
                                    activeProgress.progressFraction
                                } else {
                                    0.0
                                }
                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad)) {
                                    EpisodeRowNetflix(
                                        ep = ep,
                                        progressFraction = epProgress,
                                        isCompact = isCompactPhone,
                                        onClick = {
                                            launchWatch(
                                                season = ep.seasonNumber,
                                                episode = ep.episodeNumber,
                                                episodeTitle = ep.name,
                                                resumeSeconds = if (epProgress in 0.02..0.92) {
                                                    activeProgress?.positionSeconds
                                                } else {
                                                    null
                                                }
                                            )
                                        },
                                        modifier = Modifier.focusProperties {
                                            if (epIndex == 0 && isSeasonsComposed) {
                                                up = firstSeasonFocusRequester
                                            }
                                            left = FocusRequester.Cancel
                                            right = FocusRequester.Cancel
                                        }
                                    )
                                    if (epIndex < episodes.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(Color.White.copy(alpha = 0.08f))
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "episodes_empty", contentType = "episodes_empty") {
                                Text(
                                    text = "No episode details available for Season $selectedSeason.",
                                    color = CineTextSecondary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = hPad, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                DetailSectionTab.MORE_LIKE_THIS -> {
                    if (recRows.isNotEmpty()) {
                        itemsIndexed(
                            items = recRows,
                            key = { _, row ->
                                "rec_row_${item.id}_${row.joinToString("_") { "${it.resolvedMediaType.rawValue}_${it.id}" }}"
                            },
                            contentType = { _, _ -> "more_like_this_row" }
                        ) { rowIndex, row ->
                            val rowVisibleState = remember(uniqueMediaKey, rowIndex) {
                                MutableTransitionState(false).apply { targetState = true }
                            }
                            AnimatedVisibility(
                                visibleState = rowVisibleState,
                                enter = fadeIn(tween(durationMillis = 320, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(180))
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 10.dp else 14.dp),
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                ) {
                                    row.forEachIndexed { colIndex, rec ->
                                        val stableKey = "rec_${item.id}_${rec.resolvedMediaType.rawValue}_${rec.id}"
                                        val recCardKey = "detail_$stableKey"
                                        val isFirstCard = rowIndex == 0 && colIndex == 0
                                        val isFirstRow = rowIndex == 0
                                        val isFirstCol = colIndex == 0
                                        val isLastInRow = colIndex == row.lastIndex

                                        key(stableKey) {
                                            if (isFirstCard) {
                                                DisposableEffect(Unit) {
                                                    isRecsComposed = true
                                                    onDispose { isRecsComposed = false }
                                                }
                                            }
                                            MoreLikeThisCardTV(
                                                item = rec,
                                                cardKey = recCardKey,
                                                onClick = {
                                                    activeSharedCardKey?.value = recCardKey
                                                    onOpenDetail(rec)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .then(
                                                        if (isFirstCard) Modifier.focusRequester(firstRecFocusRequester)
                                                        else Modifier
                                                    )
                                                    .focusProperties {
                                                        if (isFirstRow) {
                                                            up = aboveTabContent
                                                        }
                                                        if (isFirstCol) left = FocusRequester.Cancel
                                                        if (isLastInRow) right = FocusRequester.Cancel
                                                    }
                                            )
                                        }
                                    }
                                    repeat(recColumns - row.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else if (!isRecsLoaded && loadError == null && item.resolvedMediaType != MediaType.PERSON && tmdb.hasKey) {
                        item(key = "more_like_this_skeleton", contentType = "more_like_this_skeleton") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 10.dp else 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad, vertical = 4.dp)
                            ) {
                                repeat(recColumns) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(CineCard)
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "more_like_this_empty", contentType = "more_like_this_empty") {
                            Text(
                                text = "No similar titles found.",
                                color = CineTextSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = hPad, vertical = 12.dp)
                            )
                        }
                    }
                }

                DetailSectionTab.TRAILERS -> {
                    if (trailerRows.isNotEmpty()) {
                        itemsIndexed(
                            items = trailerRows,
                            key = { _, row -> "trailer_row_${item.id}_${row.joinToString("_") { it.id }}" },
                            contentType = { _, _ -> "trailer_row" }
                        ) { rowIndex, row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 10.dp else 16.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad)
                            ) {
                                row.forEachIndexed { colIndex, video ->
                                    val isFirstCard = rowIndex == 0 && colIndex == 0
                                    val isFirstRow = rowIndex == 0
                                    val isFirstCol = colIndex == 0
                                    val isLastInRow = colIndex == row.lastIndex

                                    key("trailer_${video.id}") {
                                        if (isFirstCard) {
                                            DisposableEffect(Unit) {
                                                isTrailersComposed = true
                                                onDispose { isTrailersComposed = false }
                                            }
                                        }
                                        TrailerCardNetflix(
                                            video = video,
                                            isPlaying = activeTrailerVideo?.key == video.key && isVideoShowing,
                                            onClick = {
                                                manualTrailerVideo = video
                                                layoutStore.setTrailerMuted(false)
                                                scope.launch { detailListState.animateScrollToItem(0) }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .then(
                                                    if (isFirstCard) Modifier.focusRequester(firstTrailerFocusRequester)
                                                    else Modifier
                                                )
                                                .focusProperties {
                                                    if (isFirstRow) up = aboveTabContent
                                                    if (isFirstCol) left = FocusRequester.Cancel
                                                    if (isLastInRow) right = FocusRequester.Cancel
                                                }
                                        )
                                    }
                                }
                                repeat(trailerColumns - row.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        item(key = "trailers_empty", contentType = "trailers_empty") {
                            Text(
                                text = if (isDetailLoaded) "No trailers available for this title." else "Loading trailers…",
                                color = CineTextSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = hPad, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailFallbackTitle(
    title: String,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = Color.White,
        fontSize = if (isCompact) 24.sp else 32.sp,
        lineHeight = if (isCompact) 30.sp else 38.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun DetailPrimaryPlayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "detailPlayScale"
    )
    val shape = RoundedCornerShape(4.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .zIndex(if (isFocused) 10f else 0f)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (isFocused) {
                    val baseRadius = 4.dp.toPx()
                    val gapExpand = 2.5.dp.toPx()
                    drawRoundRect(
                        color = CineObsidian,
                        topLeft = Offset(-gapExpand, -gapExpand),
                        size = Size(size.width + gapExpand * 2f, size.height + gapExpand * 2f),
                        cornerRadius = CornerRadius(baseRadius + gapExpand, baseRadius + gapExpand),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    val ringExpand = 5.dp.toPx()
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(-ringExpand, -ringExpand),
                        size = Size(size.width + ringExpand * 2f, size.height + ringExpand * 2f),
                        cornerRadius = CornerRadius(baseRadius + ringExpand, baseRadius + ringExpand),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(Color.White, shape)
            .onFocusChanged { isFocused = it.hasFocus }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = CineObsidian.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 26.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = CineObsidian,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = text,
                color = CineObsidian,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailHeroCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    subtle: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val restingBg = if (isActive) CineAccentRed else Color.Black.copy(alpha = 0.42f)
    val restingFg = if (isActive) Color.White else Color.White.copy(alpha = if (subtle) 0.72f else 0.94f)
    val restingBorder = when {
        isActive -> CineAccentRed
        subtle -> Color.White.copy(alpha = 0.34f)
        else -> Color.White.copy(alpha = 0.54f)
    }

    CineInteractiveSurface(
        onClick = onClick,
        shape = CircleShape,
        containerColor = restingBg,
        focusedContainerColor = if (isActive) CineAccentRed else Color.Black.copy(alpha = 0.68f),
        borderWidth = if (isFocused) 3.dp else 1.5.dp,
        borderColor = if (isFocused) Color.White else restingBorder,
        glowColor = Color.White,
        focusedScale = 1.05f,
        focusedElevation = 12.dp,
        restingElevation = 0.dp,
        isCircle = true,
        onFocusStateChange = { isFocused = it },
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isFocused && !isActive) Color.White else restingFg,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun DetailSpecBadge(
    text: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = if (highlighted) Color.White else CineTextSecondary,
        fontSize = if (highlighted) 11.sp else 10.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .border(
                width = 1.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.42f) else CineBorder,
                shape = RoundedCornerShape(3.dp)
            )
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

@Composable
private fun DetailLabeledLine(
    label: String,
    value: String
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = CineTextSecondary)) {
                append(label)
            }
            withStyle(SpanStyle(color = CineTextPrimary)) {
                append(value)
            }
        },
        fontSize = 13.sp,
        lineHeight = 19.sp
    )
}

@Composable
private fun DetailInlineItalicToggle(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "detailInlineToggleScale"
    )
    val shape = RoundedCornerShape(4.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .zIndex(if (isFocused) 8f else 0f)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (isFocused) {
                    val pad = 3.dp.toPx()
                    drawRoundRect(
                        color = CineSurface,
                        topLeft = Offset(-pad, -pad / 2f),
                        size = Size(size.width + pad * 2f, size.height + pad),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(-pad, -pad / 2f),
                        size = Size(size.width + pad * 2f, size.height + pad),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }
            .clip(shape)
            .onFocusChanged { isFocused = it.hasFocus }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MoreLikeThisCardTV(
    item: MediaItem,
    cardKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val entryKey = remember(item.id, item.resolvedMediaType) {
        "${item.resolvedMediaType.rawValue}:${item.id}"
    }
    val inWatchlist by remember(store, entryKey) {
        store.entries.map { it[entryKey]?.isWatchlist == true }.distinctUntilChanged()
    }.collectAsState(initial = store.entries.value[entryKey]?.isWatchlist == true)

    var isCardFocused by remember { mutableStateOf(false) }
    var isAddFocused by remember { mutableStateOf(false) }
    var enrichment by remember(cardKey) {
        mutableStateOf(tmdb.cachedQuickCardEnrichment(item.id, item.resolvedMediaType))
    }
    var runtimeFallback by remember(cardKey) {
        mutableStateOf(tmdb.cachedRuntimeOrSeasons(item.id, item.resolvedMediaType))
    }

    LaunchedEffect(item.id, item.resolvedMediaType) {
        if (enrichment == null) {
            delay(180L)
            val fetched = runCatching { tmdb.fetchQuickCardEnrichment(item.id, item.resolvedMediaType) }.getOrNull()
            if (fetched != null) {
                enrichment = fetched
            } else if (runtimeFallback == null) {
                runtimeFallback = tmdb.fetchRuntimeOrSeasons(item.id, item.resolvedMediaType)
            }
        }
    }

    val cardShape = RoundedCornerShape(4.dp)
    val artUrl = item.cardBackdropURL ?: enrichment?.backdropUrl ?: item.cardPosterURL
    val imageRequest = remember(artUrl) {
        artUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(520, 292)
                .scale(Scale.FILL)
                .build()
        }
    }
    val logoUrl = enrichment?.logoUrl
    val logoRequest = remember(logoUrl) {
        logoUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(400, 140)
                .build()
        }
    }

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val activeSharedCardKey = LocalActiveSharedCardKey.current
    val isSharedActive = activeSharedCardKey?.value == cardKey

    val sharedArtModifier = if (isSharedActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "poster-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    val cardSurfaceColor = Color(0xFF2F2F2F)
    val matchGreen = Color(0xFF46D369)
    val synopsisText = item.overview?.takeIf { it.isNotBlank() } ?: enrichment?.overview.orEmpty()
    val topRightText = enrichment?.runtimeOrSeasons ?: runtimeFallback ?: item.year.takeIf { it.isNotEmpty() }
    val matchPercent = item.voteAverage?.takeIf { it > 0.0 }?.let { (it * 10.0).toInt().coerceIn(50, 99) }
    val certBadge = enrichment?.certification?.takeIf { it.isNotBlank() } ?: "HD"

    val borderColor: Color by animateColorAsState(
        targetValue = if (isCardFocused || isAddFocused) Color.White else Color.Transparent,
        animationSpec = tween<Color>(durationMillis = 140),
        label = "mltBorderColor"
    )
    val borderWidth: Dp by animateDpAsState(
        targetValue = if (isCardFocused || isAddFocused) 2.dp else 0.dp,
        animationSpec = tween<Dp>(durationMillis = 140),
        label = "mltBorderWidth"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isCardFocused || isAddFocused) 6f else 0f)
            .clip(cardShape)
            .background(cardSurfaceColor)
            .let { if (borderWidth > 0.dp) it.border(borderWidth, borderColor, cardShape) else it }
    ) {
        // 16:9 Artwork with subtle red ribbon, top-right season/runtime, and title logo overlay
        CineInteractiveSurface(
            onClick = onClick,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
            containerColor = CineCard,
            focusedContainerColor = CineCard,
            borderWidth = 0.dp,
            borderColor = Color.Transparent,
            glowColor = Color.White,
            focusedScale = 1.0f,
            focusedElevation = 0.dp,
            restingElevation = 0.dp,
            cornerRadius = 0.dp,
            pulseGlow = false,
            onFocusStateChange = { isCardFocused = it },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .then(sharedArtModifier)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (imageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = imageRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        PosterFallbackBox(title = item.displayTitle)
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    PosterFallbackBox(title = item.displayTitle)
                }

                // Top and bottom scrims so duration text & title logo stay legible
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.56f),
                                    0.32f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.80f)
                                )
                            )
                        )
                )

                // Minimal red brand ribbon mark in top-left corner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 8.dp, top = 7.dp)
                        .width(3.5.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(CineAccentRed)
                )

                if (topRightText != null) {
                    Text(
                        text = topRightText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = 9.dp, vertical = 7.dp)
                    )
                }

                // Title logo overlay (or clean bold fallback title)
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    val logoPainter = logoRequest?.let { rememberAsyncImagePainter(model = it) }
                    if (logoPainter != null && logoPainter.state is AsyncImagePainter.State.Success) {
                        Image(
                            painter = logoPainter,
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .heightIn(max = 44.dp)
                        )
                    } else {
                        Text(
                            text = item.displayTitle,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 15.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Metadata + Add-to-List (+) + 3-4 line Synopsis (borderless, crisp Netflix spacing)
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Text(
                        text = if (matchPercent != null) "$matchPercent% Match" else "Recommended",
                        color = matchGreen,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = certBadge,
                            color = Color(0xFFE5E5E5),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.48f), RoundedCornerShape(2.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        if (item.year.isNotEmpty()) {
                            Text(
                                text = item.year,
                                color = Color(0xFFE5E5E5),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                CineInteractiveSurface(
                    onClick = { store.toggleWatchlist(item) },
                    shape = CircleShape,
                    containerColor = if (inWatchlist) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    focusedContainerColor = Color.White.copy(alpha = 0.24f),
                    borderWidth = if (isAddFocused) 2.dp else 1.25.dp,
                    borderColor = if (isAddFocused || inWatchlist) Color.White else Color.White.copy(alpha = 0.65f),
                    glowColor = Color.White,
                    focusedScale = 1.08f,
                    focusedElevation = 0.dp,
                    restingElevation = 0.dp,
                    isCircle = true,
                    pulseGlow = false,
                    onFocusStateChange = { isAddFocused = it },
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (inWatchlist) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = if (inWatchlist) "Remove from My List" else "Add to My List",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Text(
                text = synopsisText,
                color = Color(0xFFD2D2D2),
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                minLines = 3,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailSectionTabsBar(
    tabs: List<DetailSectionTab>,
    selectedTab: DetailSectionTab,
    tabFocusRequesters: Map<DetailSectionTab, FocusRequester>,
    onSelectTab: (DetailSectionTab) -> Unit,
    upRequester: FocusRequester,
    downRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.14f))
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = tab == selectedTab
                var isFocused by remember { mutableStateOf(false) }
                val requester = tabFocusRequesters.getValue(tab)
                val leftReq = if (index == 0) FocusRequester.Cancel else tabFocusRequesters.getValue(tabs[index - 1])
                val rightReq = if (index == tabs.lastIndex) FocusRequester.Cancel else tabFocusRequesters.getValue(tabs[index + 1])

                CineInteractiveSurface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(4.dp),
                    containerColor = Color.Transparent,
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    borderWidth = 0.dp,
                    borderColor = Color.Transparent,
                    glowColor = Color.Transparent,
                    focusedScale = 1.03f,
                    focusedElevation = 0.dp,
                    restingElevation = 0.dp,
                    cornerRadius = 4.dp,
                    pulseGlow = false,
                    onFocusStateChange = { isFocused = it },
                    modifier = Modifier
                        .focusRequester(requester)
                        .focusProperties {
                            up = upRequester
                            down = downRequester
                            left = leftReq
                            right = rightReq
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(if (isSelected) CineAccentRed else Color.Transparent)
                        )
                        Text(
                            text = tab.label,
                            color = if (isSelected || isFocused) Color.White else Color(0xFF999999),
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRowNetflix(
    ep: EpisodeItem,
    progressFraction: Double,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(6.dp)
    val thumbShape = RoundedCornerShape(4.dp)
    val episodeImageRequest = remember(ep.stillURL) {
        ep.stillURL?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(520, 292)
                .scale(Scale.FILL)
                .build()
        }
    }

    @Composable
    fun EpisodeThumb(thumbModifier: Modifier) {
        Box(
            modifier = thumbModifier
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .background(CineCard)
        ) {
            if (episodeImageRequest != null) {
                val painter = rememberAsyncImagePainter(model = episodeImageRequest)
                if (painter.state is AsyncImagePainter.State.Error) {
                    PosterFallbackBox()
                } else {
                    Image(
                        painter = painter,
                        contentDescription = ep.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                PosterFallbackBox()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))))
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (isCompact) 32.dp else 36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play episode",
                    tint = Color.White,
                    modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
                )
            }
            if (progressFraction in 0.02..0.92) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction.toFloat().coerceAtLeast(0.04f))
                            .background(CineAccentRed)
                    )
                }
            }
        }
    }

    CineInteractiveSurface(
        onClick = onClick,
        shape = rowShape,
        containerColor = Color.Transparent,
        focusedContainerColor = Color(0xFF202020),
        borderWidth = if (isFocused) 1.5.dp else 0.dp,
        borderColor = if (isFocused) Color.White else Color.Transparent,
        glowColor = Color.Transparent,
        focusedScale = 1.015f,
        focusedElevation = 0.dp,
        restingElevation = 0.dp,
        cornerRadius = 6.dp,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = modifier.fillMaxWidth()
    ) {
        if (isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EpisodeThumb(thumbModifier = Modifier.width(132.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${ep.episodeNumber}. ${ep.name}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ep.formattedRuntime.isNotEmpty()) {
                            Text(
                                text = ep.formattedRuntime,
                                color = Color(0xFF9A9A9A),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!ep.overview.isNullOrBlank()) {
                    Text(
                        text = ep.overview,
                        color = Color(0xFFB3B3B3),
                        fontSize = 12.5.sp,
                        lineHeight = 17.5.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp, horizontal = 10.dp)
            ) {
                Text(
                    text = ep.episodeNumber.toString(),
                    color = if (isFocused) Color.White else Color(0xFFB3B3B3),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(28.dp)
                )
                EpisodeThumb(thumbModifier = Modifier.width(176.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ep.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        if (ep.formattedRuntime.isNotEmpty()) {
                            Text(
                                text = ep.formattedRuntime,
                                color = Color(0xFFB3B3B3),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                    if (!ep.overview.isNullOrBlank()) {
                        Text(
                            text = ep.overview,
                            color = Color(0xFFB3B3B3),
                            fontSize = 13.sp,
                            lineHeight = 18.5.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrailerCardNetflix(
    video: VideoItem,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val thumbUrl = "https://img.youtube.com/vi/${video.key}/hqdefault.jpg"
    val imageRequest = remember(thumbUrl) {
        ImageRequest.Builder(context)
            .data(thumbUrl)
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .size(640, 360)
            .scale(Scale.FILL)
            .build()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        CineInteractiveSurface(
            onClick = onClick,
            shape = RoundedCornerShape(4.dp),
            containerColor = CineCard,
            focusedContainerColor = CineCard,
            borderWidth = if (isFocused || isPlaying) 2.dp else 0.dp,
            borderColor = if (isFocused) Color.White else if (isPlaying) CineAccentRed else Color.Transparent,
            glowColor = Color.Transparent,
            focusedScale = 1.03f,
            focusedElevation = 0.dp,
            restingElevation = 0.dp,
            cornerRadius = 4.dp,
            pulseGlow = false,
            onFocusStateChange = { isFocused = it },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val painter = rememberAsyncImagePainter(model = imageRequest)
                if (painter.state is AsyncImagePainter.State.Error) {
                    PosterFallbackBox(title = video.name)
                } else {
                    Image(
                        painter = painter,
                        contentDescription = video.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.52f))))
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) CineAccentRed else Color.Black.copy(alpha = 0.65f))
                        .border(1.5.dp, Color.White, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play ${video.name}",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = if (isPlaying) "PLAYING" else video.type.uppercase(Locale.US),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isPlaying) CineAccentRed else Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = video.name,
            color = if (isFocused || isPlaying) Color.White else Color(0xFFE5E5E5),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatMoodTag(raw: String): String =
    raw.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ") { word ->
            word.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
            }
        }

private fun detectQualityBadge(streamTitle: String?): String {
    val upper = streamTitle?.uppercase(Locale.US) ?: return "HD"
    return if (upper.contains("2160P") || upper.contains("4K") || upper.contains("UHD")) "4K" else "HD"
}

private fun detectAudioBadge(streamTitle: String?): String? {
    val upper = streamTitle?.uppercase(Locale.US) ?: return null
    return when {
        upper.contains("ATMOS") -> "Atmos"
        upper.contains("7.1") -> "7.1"
        upper.contains("5.1") || upper.contains("DDP5") || upper.contains("DD5") ||
            upper.contains("EAC3") || upper.contains("E-AC-3") || upper.contains("AC3") -> "5.1"
        upper.contains("2.0") -> "2.0"
        else -> null
    }
}
