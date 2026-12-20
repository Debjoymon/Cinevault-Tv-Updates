package com.cinevault.tv.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.EpisodeItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.OfflineDownloadState
import com.cinevault.tv.model.ParsedStream
import com.cinevault.tv.model.PosterGradientPalette
import com.cinevault.tv.model.StreamItem
import com.cinevault.tv.model.SubtitleTrackItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.network.AddonService
import com.cinevault.tv.player.SourceFilterEngine
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.components.CineSeasonDropdown
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.player.ExoPlayerScreen
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PosterColorExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchScreen(
    target: WatchTarget,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val downloadManager = app.downloadManager
    val sourceFilterStore = app.sourceFilterStore
    val scope = rememberCoroutineScope()

    val addons by store.addons.collectAsState()
    val downloads by downloadManager.downloads.collectAsState()
    val sourceFilterConfig by sourceFilterStore.config.collectAsState()

    var imdbId by remember(target.id) { mutableStateOf(target.imdbId) }
    var selectedSeason by remember(target.id) {
        mutableIntStateOf(
            target.season ?: target.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber ?: 1
        )
    }
    var selectedEpisode by remember(target.id) { mutableIntStateOf(target.episode ?: 1) }
    var loadedSeasons by remember(target.id) { mutableStateOf(target.seasons) }
    var episodes by remember(target.id) { mutableStateOf<List<EpisodeItem>>(emptyList()) }

    var streams by remember(target.id) { mutableStateOf<List<ParsedStream>>(emptyList()) }
    var subtitles by remember(target.id) { mutableStateOf<List<SubtitleTrackItem>>(emptyList()) }
    var addonErrors by remember(target.id) { mutableStateOf<List<String>>(emptyList()) }
    var isLoadingStreams by remember(target.id) { mutableStateOf(false) }
    var isRefreshingSubtitles by remember(target.id) { mutableStateOf(false) }

    var selectedResolution by remember { mutableStateOf("All") }
    var selectedLanguage by remember { mutableStateOf("All") }
    var bypassSourceFilters by remember(target.id) { mutableStateOf(false) }

    var activeStream by remember { mutableStateOf<StreamItem?>(null) }
    var resumeSecondsForPlayer by remember { mutableStateOf<Double?>(null) }
    var showPlayer by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var didAutoLaunchInitial by remember(target.id) { mutableStateOf(false) }
    var isAutoSelectingFirstSource by remember(target.id) {
        mutableStateOf(
            sourceFilterConfig.autoPlayFirstSource &&
                target.initialStreamURL.isNullOrBlank() &&
                addons.any { it.enabled && it.manifest.resources.contains("stream") }
        )
    }
    var autoLaunchedSession by remember(target.id) { mutableStateOf(false) }
    var palette by remember(target.id) { mutableStateOf<PosterGradientPalette?>(null) }
    var drawerSeason by remember(target.id) { mutableIntStateOf(target.season ?: 1) }
    var drawerEpisodes by remember(target.id) { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var isLoadingDrawerEpisodes by remember(target.id) { mutableStateOf(false) }
    var switchingEpisodeLabel by remember(target.id) { mutableStateOf<String?>(null) }
    var drawerLoadJob by remember(target.id) { mutableStateOf<Job?>(null) }

    val directPlayableRaw = remember(streams) {
        streams.filter { it.isDirectInAppPlayable }
    }
    val sourceFilterResult = remember(directPlayableRaw, sourceFilterConfig, bypassSourceFilters) {
        if (bypassSourceFilters) {
            SourceFilterEngine.filterAndSort(
                directPlayableRaw,
                sourceFilterConfig.copy(excludedTags = emptySet())
            )
        } else {
            SourceFilterEngine.filterAndSort(directPlayableRaw, sourceFilterConfig)
        }
    }
    val playableStreams = sourceFilterResult.matched
    val excludedSourceCount = sourceFilterResult.excludedCount
    val availableResolutions = remember(playableStreams) {
        val present = playableStreams.mapNotNull { it.resolution }.toSet()
        listOf("4K", "1080p", "720p", "480p").filter { it in present }
    }
    val availableLanguages = remember(playableStreams) {
        playableStreams.flatMap { it.audioTags }.distinct().sorted()
    }
    val filteredStreams = remember(playableStreams, selectedResolution, selectedLanguage) {
        playableStreams.filter { s ->
            (selectedResolution == "All" || s.resolution == selectedResolution) &&
                (selectedLanguage == "All" || selectedLanguage in s.audioTags)
        }
    }
    val resOptions = remember(availableResolutions) { listOf("All") + availableResolutions }
    val langOptions = remember(availableLanguages) { listOf("All") + availableLanguages }
    val downloadsById = remember(downloads) { downloads.associateBy { it.id } }

    val currentEpisodeName = episodes.firstOrNull { it.episodeNumber == selectedEpisode }?.name
        ?: if (selectedEpisode == target.episode) target.episodeTitle else null

    val playerSubtitleLabel = if (target.mediaType == MediaType.TV) {
        val epPart = "S%02dE%02d".format(selectedSeason, selectedEpisode)
        if (!currentEpisodeName.isNullOrBlank()) "$epPart · $currentEpisodeName" else epPart
    } else {
        target.year.takeIf { it.isNotEmpty() }
    }

    val nextEpisodeItem: EpisodeItem? = remember(target, episodes, selectedEpisode) {
        if (target.mediaType != MediaType.TV || episodes.isEmpty()) null
        else {
            val idx = episodes.indexOfFirst { it.episodeNumber == selectedEpisode }
            if (idx >= 0 && idx + 1 < episodes.size) episodes[idx + 1] else null
        }
    }

    val nextEpisodeCandidate: Triple<Int, Int, String>? = remember(target, loadedSeasons, episodes, nextEpisodeItem, selectedSeason, selectedEpisode) {
        if (target.mediaType != MediaType.TV) null
        else if (nextEpisodeItem != null) {
            Triple(selectedSeason, nextEpisodeItem.episodeNumber, "S%02dE%02d · %s".format(java.util.Locale.US, selectedSeason, nextEpisodeItem.episodeNumber, nextEpisodeItem.name))
        } else if (episodes.isNotEmpty()) {
            val nextSeason = loadedSeasons.map { it.seasonNumber }.filter { it > selectedSeason }.sorted().firstOrNull()
            nextSeason?.let { Triple(it, 1, "S%02dE01".format(java.util.Locale.US, it)) }
        } else {
            Triple(selectedSeason, selectedEpisode + 1, "S%02dE%02d".format(java.util.Locale.US, selectedSeason, selectedEpisode + 1))
        }
    }

    suspend fun fetchAddonStreams(resolvedImdb: String?): List<ParsedStream> {
        if (addons.none { it.enabled }) return emptyList()
        isLoadingStreams = true
        return try {
            var idToUse = resolvedImdb?.takeIf { it.isNotBlank() }
            if (idToUse == null && target.tmdbId > 0) {
                idToUse = tmdb.resolveImdbId(target.tmdbId, target.mediaType)
                if (!idToUse.isNullOrBlank()) {
                    imdbId = idToUse
                }
            }
            if (idToUse.isNullOrBlank()) {
                addonErrors = listOf("Unable to resolve IMDb ID for this title")
                return emptyList()
            }
            val res = AddonService.fetchStreams(
                mediaType = target.mediaType,
                imdbId = idToUse,
                season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                episode = if (target.mediaType == MediaType.TV) selectedEpisode else null,
                addons = addons
            )
            streams = res.streams
            subtitles = res.subtitles
            addonErrors = res.errors
            val direct = res.streams.filter { it.isDirectInAppPlayable }
            SourceFilterEngine.filterAndSort(direct, sourceFilterConfig).matched
        } finally {
            isLoadingStreams = false
        }
    }

    LaunchedEffect(target.id) {
        val art = target.posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" } ?: target.backdropURL
        palette = PosterColorExtractor.extractPalette(context, context.imageLoader, "${target.mediaType.rawValue}:${target.tmdbId}", art)

        if (target.mediaType == MediaType.TV && target.tmdbId > 0) {
            if (loadedSeasons.isEmpty()) {
                runCatching { tmdb.fetchTVDetail(target.tmdbId) }.getOrNull()?.let { bundle ->
                    loadedSeasons = bundle.detail.seasons.orEmpty()
                }
            }
            episodes = runCatching { tmdb.fetchSeasonEpisodes(target.tmdbId, selectedSeason) }.getOrDefault(emptyList())
        }
        var currentImdb = imdbId
        if (currentImdb.isNullOrBlank() && target.tmdbId > 0) {
            currentImdb = tmdb.resolveImdbId(target.tmdbId, target.mediaType)
            imdbId = currentImdb
        }

        if (!didAutoLaunchInitial && !target.initialStreamURL.isNullOrBlank()) {
            didAutoLaunchInitial = true
            autoLaunchedSession = true
            isAutoSelectingFirstSource = false
            resumeSecondsForPlayer = target.resumeTimeSeconds
            activeStream = StreamItem(
                title = target.title,
                providerName = target.initialStreamTitle ?: "Continue Watching",
                url = target.initialStreamURL,
                quality = "Resume",
                isHLS = target.initialStreamURL.lowercase().contains(".m3u8")
            )
            showPlayer = true
        }

        val sortedMatches = fetchAddonStreams(currentImdb)

        if (!didAutoLaunchInitial && sourceFilterConfig.autoPlayFirstSource && target.initialStreamURL.isNullOrBlank()) {
            didAutoLaunchInitial = true
            val firstBest = sortedMatches.firstOrNull()
            if (firstBest?.url != null) {
                val saved = store.savedProgress(
                    tmdbId = target.tmdbId,
                    mediaType = target.mediaType,
                    season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                    episode = if (target.mediaType == MediaType.TV) selectedEpisode else null
                )
                autoLaunchedSession = true
                resumeSecondsForPlayer = saved?.positionSeconds
                activeStream = StreamItem(
                    title = target.title,
                    providerName = firstBest.addonName,
                    url = firstBest.url,
                    quality = firstBest.resolution ?: "Auto",
                    isHLS = firstBest.isHLS
                )
                isAutoSelectingFirstSource = false
                showPlayer = true
            } else {
                isAutoSelectingFirstSource = false
                if (streams.any { it.isDirectInAppPlayable }) {
                    playbackError = "All available sources were excluded by your Source Filtering settings. Tap \"Show All\" below to view them."
                }
            }
        } else {
            isAutoSelectingFirstSource = false
        }
    }

    if (showPlayer && activeStream != null) {
        val stream = activeStream!!
        val seasonNumsForPlayer = remember(loadedSeasons, selectedSeason) {
            loadedSeasons.map { it.seasonNumber }.filter { it > 0 }.distinct().sorted()
                .ifEmpty { (1..maxOf(1, selectedSeason)).toList() }
        }
        ExoPlayerScreen(
            streamUrl = stream.url,
            title = target.title,
            subtitle = playerSubtitleLabel,
            resumeTimeSeconds = resumeSecondsForPlayer,
            nextEpisodeLabel = nextEpisodeCandidate?.third,
            nextEpisodeStillUrl = nextEpisodeItem?.stillURL,
            nextEpisodeOverview = nextEpisodeItem?.overview?.takeIf { it.isNotBlank() },
            externalSubtitles = subtitles,
            isSeries = target.mediaType == MediaType.TV,
            seasonNumbers = seasonNumsForPlayer,
            currentSeason = selectedSeason,
            currentEpisode = selectedEpisode,
            drawerSeason = drawerSeason,
            drawerEpisodes = if (drawerSeason == selectedSeason && drawerEpisodes.isEmpty()) episodes else drawerEpisodes,
            isLoadingDrawerEpisodes = isLoadingDrawerEpisodes,
            switchingEpisodeLabel = switchingEpisodeLabel,
            onSelectDrawerSeason = { s ->
                drawerSeason = s
                drawerLoadJob?.cancel()
                if (s == selectedSeason && episodes.isNotEmpty()) {
                    drawerEpisodes = episodes
                    isLoadingDrawerEpisodes = false
                } else {
                    isLoadingDrawerEpisodes = true
                    drawerLoadJob = scope.launch {
                        val fetched = try {
                            tmdb.fetchSeasonEpisodes(target.tmdbId, s)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                        if (drawerSeason == s) {
                            drawerEpisodes = fetched
                            isLoadingDrawerEpisodes = false
                        }
                    }
                }
            },
            onSelectEpisode = { ep ->
                val epLabel = "S%02dE%02d".format(java.util.Locale.US, ep.seasonNumber, ep.episodeNumber)
                switchingEpisodeLabel = "Loading $epLabel…"
                scope.launch {
                    val seasonChanged = ep.seasonNumber != selectedSeason
                    val cachedDrawerEps = if (drawerSeason == ep.seasonNumber && drawerEpisodes.isNotEmpty()) {
                        drawerEpisodes
                    } else {
                        null
                    }
                    selectedSeason = ep.seasonNumber
                    selectedEpisode = ep.episodeNumber
                    selectedResolution = "All"
                    selectedLanguage = "All"
                    val saved = store.savedProgress(
                        tmdbId = target.tmdbId,
                        mediaType = target.mediaType,
                        season = ep.seasonNumber,
                        episode = ep.episodeNumber
                    )
                    resumeSecondsForPlayer = saved?.positionSeconds
                    if (seasonChanged) {
                        episodes = cachedDrawerEps ?: runCatching {
                            tmdb.fetchSeasonEpisodes(target.tmdbId, ep.seasonNumber)
                        }.getOrDefault(emptyList())
                    }
                    val freshPlayable = fetchAddonStreams(imdbId)
                    val nextParsed = freshPlayable.firstOrNull()
                    switchingEpisodeLabel = null
                    if (nextParsed?.url != null) {
                        activeStream = StreamItem(
                            title = target.title,
                            providerName = nextParsed.addonName,
                            url = nextParsed.url,
                            quality = nextParsed.resolution ?: "Auto",
                            isHLS = nextParsed.isHLS
                        )
                        showPlayer = true
                    } else {
                        playbackError = "No direct stream returned for $epLabel · ${ep.name}. Select a stream below."
                        showPlayer = false
                    }
                }
            },
            onSaveProgress = { pos, dur ->
                val snapshot = target.copy(
                    imdbId = imdbId ?: target.imdbId,
                    season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                    episode = if (target.mediaType == MediaType.TV) selectedEpisode else null,
                    episodeTitle = currentEpisodeName
                )
                store.savePlaybackProgress(
                    target = snapshot,
                    streamURL = stream.url,
                    streamTitle = stream.providerName,
                    positionSeconds = pos,
                    durationSeconds = dur
                )
            },
            onPlayNextEpisode = nextEpisodeCandidate?.let { next ->
                {
                    scope.launch {
                        val seasonChanged = next.first != selectedSeason
                        selectedSeason = next.first
                        selectedEpisode = next.second
                        selectedResolution = "All"
                        selectedLanguage = "All"
                        resumeSecondsForPlayer = null
                        if (seasonChanged && target.tmdbId > 0) {
                            episodes = runCatching { tmdb.fetchSeasonEpisodes(target.tmdbId, next.first) }.getOrDefault(emptyList())
                        }
                        val freshPlayable = fetchAddonStreams(imdbId)
                        val nextParsed = freshPlayable.firstOrNull()
                        if (nextParsed?.url != null) {
                            activeStream = StreamItem(
                                title = target.title,
                                providerName = nextParsed.addonName,
                                url = nextParsed.url,
                                quality = nextParsed.resolution ?: "Auto",
                                isHLS = nextParsed.isHLS
                            )
                            showPlayer = true
                        } else {
                            playbackError = "No direct stream returned for ${next.third}. Select a stream below."
                            showPlayer = false
                        }
                    }
                }
            },
            onCloseWithError = { err ->
                if (!err.isNullOrBlank()) {
                    playbackError = err
                    autoLaunchedSession = false
                    switchingEpisodeLabel = null
                    showPlayer = false
                } else if (autoLaunchedSession) {
                    switchingEpisodeLabel = null
                    showPlayer = false
                    onBack()
                } else {
                    switchingEpisodeLabel = null
                    showPlayer = false
                }
            },
            availableSources = playableStreams,
            isLoadingSources = isLoadingStreams,
            onSelectSource = { selected, currentPosSec ->
                val newUrl = selected.url ?: return@ExoPlayerScreen
                if (newUrl != stream.url) {
                    playbackError = null
                    resumeSecondsForPlayer = currentPosSec.takeIf { it > 0.0 } ?: resumeSecondsForPlayer
                    activeStream = StreamItem(
                        title = target.title,
                        providerName = selected.addonName,
                        url = newUrl,
                        quality = selected.resolution ?: "Auto",
                        isHLS = selected.isHLS
                    )
                    showPlayer = true
                }
            },
            isLoadingExternalSubtitlesList = isLoadingStreams || isRefreshingSubtitles,
            onRefreshExternalSubtitles = {
                if (isRefreshingSubtitles) return@ExoPlayerScreen
                isRefreshingSubtitles = true
                scope.launch {
                    try {
                        var idToUse = imdbId?.takeIf { it.isNotBlank() }
                        if (idToUse == null && target.tmdbId > 0) {
                            idToUse = tmdb.resolveImdbId(target.tmdbId, target.mediaType)
                            if (!idToUse.isNullOrBlank()) imdbId = idToUse
                        }
                        if (!idToUse.isNullOrBlank()) {
                            subtitles = AddonService.fetchSubtitles(
                                mediaType = target.mediaType,
                                imdbId = idToUse,
                                season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                                episode = if (target.mediaType == MediaType.TV) selectedEpisode else null,
                                addons = addons
                            )
                        }
                    } finally {
                        isRefreshingSubtitles = false
                    }
                }
            }
        )
        return
    }

    if (isAutoSelectingFirstSource) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(CineObsidian)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                Text(
                    text = "Finding best source…",
                    color = CineTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = target.title,
                    color = CineTextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                CineTVButton(
                    text = "Show Sources",
                    onClick = {
                        didAutoLaunchInitial = true
                        isAutoSelectingFirstSource = false
                    }
                )
            }
        }
        return
    }

    val bgPrimary = palette?.primaryColor ?: CineObsidian
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 42.dp
    val vPad = if (isMobile) 18.dp else 28.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .background(Brush.verticalGradient(listOf(bgPrimary.copy(alpha = 0.45f), CineObsidian)))
            .padding(horizontal = hPad, vertical = vPad)
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(if (isMobile) 14.dp else 18.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CineTVIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        size = if (isMobile) 40.dp else 46.dp,
                        onClick = onBack
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.title,
                            color = CineTextPrimary,
                            fontSize = if (isMobile) 20.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        playerSubtitleLabel?.let {
                            Text(it, color = CineAccentRed, fontSize = if (isMobile) 13.sp else 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            playbackError?.let { err ->
                item(key = "error") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CineCard)
                            .border(1.dp, Color(0xFFFF9800).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFF9800))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Playback Notice", color = CineTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(err, color = CineTextSecondary, fontSize = 13.sp)
                        }
                        CineTVIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            size = 38.dp,
                            onClick = { playbackError = null }
                        )
                    }
                }
            }

            if (target.mediaType == MediaType.TV) {
                item(key = "episode_selector") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CineCard)
                            .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                            .padding(18.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Season $selectedSeason · Episode $selectedEpisode",
                                color = CineTextPrimary,
                                fontSize = if (isMobile) 16.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (selectedEpisode > 1) {
                                    CineTVButton(
                                        text = "Prev Ep",
                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        onClick = {
                                            selectedEpisode -= 1
                                            selectedResolution = "All"
                                            selectedLanguage = "All"
                                            scope.launch { fetchAddonStreams(imdbId) }
                                        }
                                    )
                                }
                                if (episodes.isEmpty() || selectedEpisode < (episodes.lastOrNull()?.episodeNumber ?: selectedEpisode + 1)) {
                                    CineTVButton(
                                        text = "Next Ep",
                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        onClick = {
                                            selectedEpisode += 1
                                            selectedResolution = "All"
                                            selectedLanguage = "All"
                                            scope.launch { fetchAddonStreams(imdbId) }
                                        }
                                    )
                                }
                            }
                        }

                        val seasonNums = remember(loadedSeasons, selectedSeason) {
                            loadedSeasons.map { it.seasonNumber }.filter { it > 0 }.distinct().sorted()
                                .ifEmpty { (1..maxOf(1, selectedSeason)).toList() }
                        }
                        CineSeasonDropdown(
                            seasonNumbers = seasonNums,
                            selectedSeason = selectedSeason,
                            onSelectSeason = { s ->
                                selectedSeason = s
                                selectedEpisode = 1
                                selectedResolution = "All"
                                selectedLanguage = "All"
                                scope.launch {
                                    episodes = runCatching { tmdb.fetchSeasonEpisodes(target.tmdbId, s) }.getOrDefault(emptyList())
                                    fetchAddonStreams(imdbId)
                                }
                            },
                            isActive = !showPlayer
                        )

                        val epNums = remember(episodes) {
                            if (episodes.isEmpty()) (1..24).toList() else episodes.map { it.episodeNumber }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(epNums, key = { it }, contentType = { "episode_chip" }) { ep ->
                                CineChip(
                                    text = "E$ep",
                                    isSelected = selectedEpisode == ep,
                                    onClick = {
                                        selectedEpisode = ep
                                        selectedResolution = "All"
                                        selectedLanguage = "All"
                                        scope.launch { fetchAddonStreams(imdbId) }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            val enabledAddons = addons.filter { it.enabled && it.manifest.resources.contains("stream") }
            when {
                enabledAddons.isEmpty() -> {
                    item(key = "no_addons") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineCard)
                                .border(1.dp, CineBorder, RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            Text("No Stremio stream addons installed", color = CineTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Install a Stremio addon manifest URL in Settings to stream MKV, MP4, DASH, and HLS directly inside ExoPlayer.",
                                color = CineTextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                isLoadingStreams -> {
                    item(key = "loading_streams") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineCard)
                                .padding(20.dp)
                        ) {
                            CircularProgressIndicator(color = CineAccentRed, modifier = Modifier.size(28.dp))
                            Text("Querying ${enabledAddons.size} addon(s)...", color = CineTextSecondary, fontSize = 15.sp)
                        }
                    }
                }
                playableStreams.isEmpty() -> {
                    item(key = "no_streams") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineCard)
                                .border(1.dp, CineBorder, RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            if (directPlayableRaw.isNotEmpty() && !bypassSourceFilters) {
                                Text(
                                    text = "All ${directPlayableRaw.size} source(s) hidden by your Settings filter",
                                    color = CineTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Excluded: ${sourceFilterConfig.excludedTags.joinToString(", ") { it.label }}",
                                    color = CineTextSecondary,
                                    fontSize = 13.sp
                                )
                                CineTVButton(
                                    text = "Show All Sources",
                                    isPrimary = true,
                                    onClick = { bypassSourceFilters = true }
                                )
                            } else {
                                Text("No direct streams returned for this title", color = CineTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                addonErrors.forEach { err ->
                                    Text(err, color = CineTextSecondary, fontSize = 13.sp)
                                }
                                CineTVButton(
                                    text = "Retry",
                                    isPrimary = true,
                                    onClick = { scope.launch { fetchAddonStreams(imdbId) } }
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (excludedSourceCount > 0 || bypassSourceFilters) {
                        item(key = "filter_status_banner") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineSurface)
                                    .border(1.dp, CineBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (bypassSourceFilters) {
                                        "Showing all ${playableStreams.size} direct sources (Settings exclusions bypassed)"
                                    } else {
                                        "$excludedSourceCount source(s) hidden by Settings filter · ${sourceFilterConfig.sortPriority.label}"
                                    },
                                    color = CineTextSecondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                CineChip(
                                    text = if (bypassSourceFilters) "Apply Filter" else "Show All",
                                    isSelected = bypassSourceFilters,
                                    onClick = { bypassSourceFilters = !bypassSourceFilters }
                                )
                            }
                        }
                    }
                    if (availableResolutions.isNotEmpty()) {
                        item(key = "res_filters", contentType = "filter_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(resOptions, key = { it }, contentType = { "resolution_chip" }) { res ->
                                    CineChip(
                                        text = res,
                                        isSelected = selectedResolution == res,
                                        onClick = { selectedResolution = res }
                                    )
                                }
                            }
                        }
                    }
                    if (availableLanguages.isNotEmpty()) {
                        item(key = "lang_filters", contentType = "filter_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(langOptions, key = { it }, contentType = { "language_chip" }) { lang ->
                                    CineChip(
                                        text = lang,
                                        isSelected = selectedLanguage == lang,
                                        onClick = { selectedLanguage = lang }
                                    )
                                }
                            }
                        }
                    }

                    items(filteredStreams, key = { it.id }, contentType = { "stream_card" }) { stream ->
                        val url = stream.url ?: return@items
                        val dlKey = downloadManager.downloadKey(
                            tmdbId = target.tmdbId,
                            mediaType = target.mediaType,
                            season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                            episode = if (target.mediaType == MediaType.TV) selectedEpisode else null,
                            sourceUrl = url
                        )
                        val existingDl = downloadsById[dlKey]

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            var streamFocused by remember { mutableStateOf(false) }
                            val streamShape = RoundedCornerShape(8.dp)
                            val streamBorderColor by animateColorAsState(
                                targetValue = if (streamFocused) Color.White else CineBorder,
                                animationSpec = tween(durationMillis = 160),
                                label = "streamBorderColor"
                            )
                            val streamBorderWidth by animateDpAsState(
                                targetValue = if (streamFocused) 2.dp else 1.dp,
                                animationSpec = tween(durationMillis = 160),
                                label = "streamBorderWidth"
                            )

                            CineInteractiveSurface(
                                onClick = {
                                    playbackError = null
                                    val saved = store.savedProgress(
                                        tmdbId = target.tmdbId,
                                        mediaType = target.mediaType,
                                        season = if (target.mediaType == MediaType.TV) selectedSeason else null,
                                        episode = if (target.mediaType == MediaType.TV) selectedEpisode else null
                                    )
                                    resumeSecondsForPlayer = saved?.positionSeconds
                                    activeStream = StreamItem(
                                        title = target.title,
                                        providerName = stream.addonName,
                                        url = url,
                                        quality = stream.resolution ?: "Auto",
                                        isHLS = stream.isHLS
                                    )
                                    showPlayer = true
                                },
                                shape = streamShape,
                                containerColor = CineCard,
                                focusedContainerColor = CineSurface,
                                borderWidth = streamBorderWidth,
                                borderColor = streamBorderColor,
                                glowColor = Color.White,
                                focusedScale = 1.025f,
                                focusedElevation = 0.dp,
                                cornerRadius = 8.dp,
                                onFocusStateChange = { streamFocused = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (isMobile) 10.dp else 14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(if (isMobile) 14.dp else 18.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            stream.resolution?.let { res ->
                                                Text(
                                                    text = res,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(CineAccentRed)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            stream.codec?.let { codec ->
                                                Text(
                                                    text = codec,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(CineObsidian)
                                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = stream.title,
                                                color = CineTextPrimary,
                                                fontSize = if (isMobile) 14.sp else 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            stream.sizeLabel?.let { size ->
                                                Text(size, color = CineTextSecondary, fontSize = 12.sp)
                                            }
                                        }

                                        if (stream.subtitle.isNotBlank() && stream.subtitle != stream.title && stream.subtitle != stream.addonName) {
                                            Text(
                                                text = stream.subtitle,
                                                color = CineTextSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (stream.audioTags.isNotEmpty()) {
                                            Text(stream.audioTags.joinToString(" · "), color = CineTextSecondary, fontSize = 12.sp)
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.Default.PlayCircle,
                                        contentDescription = "Play in ExoPlayer",
                                        tint = if (streamFocused) Color.White else CineAccentRed,
                                        modifier = Modifier.size(if (isMobile) 30.dp else 34.dp)
                                    )
                                }
                            }

                            // Offline Download Action via Media3 DownloadManager
                            CineTVIconButton(
                                icon = if (existingDl?.state == OfflineDownloadState.COMPLETED) Icons.Default.CheckCircle else Icons.Default.Download,
                                contentDescription = "Save Offline",
                                isActive = existingDl?.state == OfflineDownloadState.COMPLETED,
                                size = if (isMobile) 44.dp else 54.dp,
                                onClick = {
                                    if (existingDl == null || existingDl.state == OfflineDownloadState.FAILED) {
                                        downloadManager.startDownload(
                                            id = dlKey,
                                            tmdbId = target.tmdbId,
                                            mediaType = target.mediaType,
                                            title = target.title,
                                            subtitle = playerSubtitleLabel,
                                            posterPath = target.posterPath,
                                            sourceUrl = url
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
