@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.ui.components.TVStartBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.imageLoader
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.CastMember
import com.cinevault.tv.model.EpisodeItem
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.MediaType
import com.cinevault.tv.model.MovieDetail
import com.cinevault.tv.model.PosterGradientPalette
import com.cinevault.tv.model.ShowDetail
import com.cinevault.tv.model.VideoItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.tvFocusHighlight
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.PosterFallbackBox
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PosterColorExtractor
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun DetailScreen(
    item: MediaItem,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onOpenWatch: (WatchTarget) -> Unit,
    onOpenPerson: (Int) -> Unit
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val scope = rememberCoroutineScope()

    val entries by store.entries.collectAsState()
    val continueWatching by store.continueWatching.collectAsState()

    val uniqueMediaKey = "${item.resolvedMediaType.rawValue}:${item.id}"

    var movieDetail by remember(uniqueMediaKey) { mutableStateOf<MovieDetail?>(null) }
    var showDetail by remember(uniqueMediaKey) { mutableStateOf<ShowDetail?>(null) }
    var cast by remember(uniqueMediaKey) { mutableStateOf<List<CastMember>>(emptyList()) }
    var trailer by remember(uniqueMediaKey) { mutableStateOf<VideoItem?>(null) }
    var recs by remember(uniqueMediaKey) { mutableStateOf<List<MediaItem>>(emptyList()) }

    var selectedSeason by remember(uniqueMediaKey) { mutableIntStateOf(1) }
    var episodes by remember(uniqueMediaKey) { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var loadingEpisodes by remember(uniqueMediaKey) { mutableStateOf(false) }

    var isLoading by remember(uniqueMediaKey) { mutableStateOf(true) }
    var loadError by remember(uniqueMediaKey) { mutableStateOf<String?>(null) }
    var palette by remember(uniqueMediaKey) { mutableStateOf<PosterGradientPalette?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var isOverviewExpanded by remember(uniqueMediaKey) { mutableStateOf(false) }
    var showNotesEditor by remember(uniqueMediaKey) { mutableStateOf(false) }
    var noteDraft by remember(uniqueMediaKey) { mutableStateOf("") }
    var ratingDraft by remember(uniqueMediaKey) { mutableIntStateOf(0) }
    var trailerNotice by remember(uniqueMediaKey) { mutableStateOf<String?>(null) }

    val entryKey = store.keyFor(item)
    val currentEntry = entries[entryKey]
    val targetTypeStr = if (item.resolvedMediaType == MediaType.TV) "tv" else "movie"
    val progressById = remember(continueWatching) { continueWatching.associateBy { it.tmdbId } }
    val activeProgress = progressById[item.id]?.takeIf { it.mediaType == targetTypeStr }
    val isPartlyWatched = activeProgress != null && activeProgress.progressFraction in 0.02..0.92

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current

    val sharedPosterModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "poster-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 350, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    val sharedTitleModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "title-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 350, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    val enterExitModifier = if (animatedVisibilityScope != null) {
        with(animatedVisibilityScope) {
            Modifier.animateEnterExit(
                enter = fadeIn(animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)),
                exit = fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
            )
        }
    } else {
        Modifier
    }

    val ambientColor by animateColorAsState(
        targetValue = palette?.primaryColor ?: CineObsidian,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "detailAmbient"
    )

    LaunchedEffect(uniqueMediaKey, reloadNonce) {
        isLoading = true
        loadError = null
        store.recordViewed(item)
        store.entryFor(item)?.let {
            noteDraft = it.note
            ratingDraft = it.personalRating ?: 0
        }
        try {
            if (item.resolvedMediaType == MediaType.MOVIE) {
                val bundle = tmdb.fetchMovieDetail(item.id)
                movieDetail = bundle.detail
                cast = bundle.cast
                trailer = bundle.trailer
                recs = bundle.recommendations
            } else {
                val bundle = tmdb.fetchTVDetail(item.id)
                showDetail = bundle.detail
                cast = bundle.cast
                trailer = bundle.trailer
                recs = bundle.recommendations
                val firstSeason = activeProgress?.season
                    ?: bundle.detail.seasons?.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                    ?: 1
                selectedSeason = firstSeason
                loadingEpisodes = true
                episodes = runCatching { tmdb.fetchSeasonEpisodes(item.id, firstSeason) }.getOrDefault(emptyList())
                loadingEpisodes = false
            }
        } catch (e: Exception) {
            loadError = e.localizedMessage ?: "Failed to load details."
        }
        val art = movieDetail?.backdropURL ?: showDetail?.backdropURL ?: item.backdropURL ?: item.posterURL
        palette = PosterColorExtractor.extractPalette(context, context.imageLoader, uniqueMediaKey, art)
        isLoading = false
    }

    fun launchWatch(season: Int?, episode: Int?, episodeTitle: String?, resumeSeconds: Double?) {
        onOpenWatch(
            WatchTarget(
                tmdbId = item.id,
                mediaType = if (item.resolvedMediaType == MediaType.TV) MediaType.TV else MediaType.MOVIE,
                title = movieDetail?.title ?: showDetail?.name ?: item.displayTitle,
                year = movieDetail?.year ?: showDetail?.year ?: item.year,
                posterPath = movieDetail?.posterPath ?: showDetail?.posterPath ?: item.posterPath,
                backdropURL = movieDetail?.backdropURL ?: showDetail?.backdropURL ?: item.backdropURL,
                imdbId = movieDetail?.resolvedImdbId ?: showDetail?.resolvedImdbId,
                season = season,
                episode = episode,
                episodeTitle = episodeTitle,
                seasons = showDetail?.seasons.orEmpty(),
                resumeTimeSeconds = resumeSeconds
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .background(
                Brush.verticalGradient(
                    listOf(ambientColor.copy(alpha = 0.55f), CineObsidian)
                )
            )
    ) {
        val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
        val hPad = if (isMobile) 16.dp else 42.dp
        val resolvedTitle = movieDetail?.title ?: showDetail?.name ?: item.displayTitle
        val resolvedTagline = (movieDetail?.tagline ?: showDetail?.tagline)?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedOverview = (movieDetail?.overview ?: showDetail?.overview ?: item.overview)?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedArt = movieDetail?.backdropURL ?: showDetail?.backdropURL ?: item.backdropURL ?: item.posterURL
        val resolvedLogo = movieDetail?.logoURL ?: showDetail?.logoURL
        val resolvedYear = movieDetail?.year ?: showDetail?.year ?: item.year
        val resolvedRuntime = movieDetail?.formattedRuntime?.takeIf { it.isNotEmpty() }
            ?: showDetail?.numberOfSeasons?.takeIf { it > 0 }?.let { "$it Season${if (it == 1) "" else "s"}" }
            ?: ""
        val resolvedGenres = (movieDetail?.genres ?: showDetail?.genres).orEmpty().map { it.name }.filter { it.isNotEmpty() }.take(3)
        val resolvedCert = (movieDetail?.certification ?: showDetail?.certification)?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedRating = (movieDetail?.voteAverage ?: showDetail?.voteAverage ?: item.voteAverage)?.takeIf { it > 0.0 }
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

        val headerImageRequest = remember(resolvedArt) {
            resolvedArt?.let { url ->
                ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
        }

        val detailListState = rememberSaveable(key = "detail_list_$uniqueMediaKey", saver = LazyListState.Saver) { LazyListState() }

        LazyColumn(
            state = detailListState,
            contentPadding = PaddingValues(bottom = if (isMobile) 28.dp else 52.dp),
            verticalArrangement = Arrangement.spacedBy(if (isMobile) 20.dp else 24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Hero Backdrop + Title Logo + Actions (opens immediately with known item data)
            item(key = "header", contentType = "detail_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (isMobile) 380.dp else 420.dp)
                ) {
                    if (headerImageRequest != null) {
                        val headerPainter = rememberAsyncImagePainter(model = headerImageRequest)
                        Image(
                            painter = headerPainter,
                            contentDescription = resolvedTitle,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .matchParentSize()
                                .then(sharedPosterModifier)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(CineCard)
                                .then(sharedPosterModifier)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(CineObsidian.copy(alpha = if (isMobile) 0.86f else 0.95f), CineObsidian.copy(alpha = 0.56f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, ambientColor.copy(alpha = 0.35f), CineObsidian)
                                )
                            )
                    )

                    CineTVIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        size = if (isMobile) 40.dp else 46.dp,
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = hPad, top = if (isMobile) 18.dp else 28.dp)
                            .then(enterExitModifier)
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .then(
                                if (isMobile) {
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = hPad, end = hPad, top = 76.dp, bottom = 20.dp)
                                } else {
                                    Modifier
                                        .fillMaxWidth(0.72f)
                                        .padding(start = 42.dp, top = 96.dp, bottom = 24.dp)
                                }
                            )
                    ) {
                        Box(modifier = sharedTitleModifier) {
                            val logoRequest = remember(resolvedLogo) {
                                resolvedLogo?.let { url ->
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
                                if (logoPainter.state is AsyncImagePainter.State.Error || logoPainter.state is AsyncImagePainter.State.Loading) {
                                    DetailFallbackTitle(resolvedTitle, isMobile = isMobile)
                                } else {
                                    Image(
                                        painter = logoPainter,
                                        contentDescription = resolvedTitle,
                                        contentScale = ContentScale.Fit,
                                        alignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .height(if (isMobile) 64.dp else 80.dp)
                                            .fillMaxWidth(if (isMobile) 0.8f else 0.65f)
                                    )
                                }
                            } else {
                                DetailFallbackTitle(resolvedTitle, isMobile = isMobile)
                            }
                        }

                                if (resolvedTagline != null) {
                                    Text(
                                        text = "“$resolvedTagline”",
                                        color = CineTextPrimary.copy(alpha = 0.85f),
                                        fontSize = 13.sp,
                                        fontStyle = FontStyle.Italic
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (resolvedYear.isNotEmpty()) DetailMetaPill(resolvedYear)
                                    if (resolvedRuntime.isNotEmpty()) DetailMetaPill(resolvedRuntime)
                                    resolvedGenres.forEach { DetailMetaPill(it) }
                                    if (resolvedCert != null) DetailMetaPill(resolvedCert.uppercase(), highlight = true)
                                    if (resolvedRating != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(CineObsidian.copy(alpha = 0.72f))
                                                .border(1.dp, CineGold.copy(alpha = 0.45f), RoundedCornerShape(50))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = CineGold, modifier = Modifier.size(12.dp))
                                            Text(String.format(java.util.Locale.US, "%.1f", resolvedRating), color = CineGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // Primary CTA & Round Action Buttons
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    val ctaText = if (isPartlyWatched && activeProgress != null) {
                                        if (item.resolvedMediaType == MediaType.TV && activeProgress.season != null && activeProgress.episode != null) {
                                            "Resume S${activeProgress.season}E${activeProgress.episode} · ${activeProgress.formattedRemaining}"
                                        } else {
                                            "Resume · ${activeProgress.formattedRemaining}"
                                        }
                                    } else {
                                        "Watch Now"
                                    }

                                    CineTVButton(
                                        text = ctaText,
                                        icon = Icons.Default.PlayArrow,
                                        isPrimary = true,
                                        onClick = {
                                            if (item.resolvedMediaType == MediaType.TV) {
                                                val s = activeProgress?.season ?: selectedSeason
                                                val e = activeProgress?.episode ?: episodes.firstOrNull()?.episodeNumber ?: 1
                                                val epTitle = activeProgress?.episodeTitle ?: episodes.firstOrNull { it.episodeNumber == e }?.name
                                                launchWatch(s, e, epTitle, if (isPartlyWatched) activeProgress?.positionSeconds else null)
                                            } else {
                                                launchWatch(null, null, null, if (isPartlyWatched) activeProgress?.positionSeconds else null)
                                            }
                                        }
                                    )

                                    val inWatchlist = currentEntry?.isWatchlist == true
                                    CineTVIconButton(
                                        icon = if (inWatchlist) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Watchlist",
                                        isActive = inWatchlist,
                                        onClick = { store.toggleWatchlist(item) }
                                    )

                                    val inFav = currentEntry?.isFavorite == true
                                    CineTVIconButton(
                                        icon = if (inFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        isActive = inFav,
                                        onClick = { store.toggleFavorite(item) }
                                    )

                                    val isWatched = currentEntry?.isWatched == true
                                    CineTVIconButton(
                                        icon = if (isWatched) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                        contentDescription = "Watched",
                                        isActive = isWatched,
                                        onClick = {
                                            store.toggleWatched(item)
                                            if (store.entryFor(item)?.isWatched == true) {
                                                showNotesEditor = true
                                            }
                                        }
                                    )

                                    CineTVIconButton(
                                        icon = Icons.Default.Edit,
                                        contentDescription = "Rating & Notes",
                                        isActive = showNotesEditor,
                                        onClick = { showNotesEditor = !showNotesEditor }
                                    )

                                    trailer?.youtubeURL?.let { ytUrl ->
                                        CineTVButton(
                                            text = "Trailer",
                                            icon = Icons.Default.Movie,
                                            onClick = {
                                                val launched = runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ytUrl)))
                                                }.isSuccess
                                                trailerNotice = if (launched) null else "No YouTube or browser app installed on this TV to open trailers."
                                            }
                                        )
                                    }
                                }

                                trailerNotice?.let { notice ->
                                    Text(notice, color = Color(0xFFFF9800), fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    if (loadError != null && movieDetail == null && showDetail == null) {
                        item(key = "detail_error", contentType = "detail_error") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CineCard)
                                    .border(1.dp, CineBorder, RoundedCornerShape(14.dp))
                                    .padding(16.dp)
                                    .then(enterExitModifier)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = CineGold, modifier = Modifier.size(22.dp))
                                Text(loadError.orEmpty(), color = CineTextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                CineTVButton(text = "Retry", isPrimary = true, onClick = { reloadNonce++ })
                            }
                        }
                    }

                    // Personal Rating & Notes Editor
                    if (showNotesEditor) {
                        item(key = "notes_editor", contentType = "notes_editor") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CineCard)
                                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                                    .padding(if (isMobile) 16.dp else 20.dp)
                                    .then(enterExitModifier)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Watched Log & Rating", color = CineTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    if (ratingDraft > 0) {
                                        Text("$ratingDraft/10", color = CineGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items((1..10).toList(), key = { it }, contentType = { "score_chip" }) { score ->
                                        CineChip(
                                            text = "$score",
                                            isSelected = ratingDraft == score,
                                            onClick = {
                                                ratingDraft = if (ratingDraft == score) 0 else score
                                                store.setWatchedDetails(item, watched = true, rating = ratingDraft.takeIf { it > 0 }, note = noteDraft)
                                            }
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    var noteFocused by remember { mutableStateOf(false) }
                                    val noteShape = RoundedCornerShape(12.dp)
                                    OutlinedTextField(
                                        value = noteDraft,
                                        onValueChange = { noteDraft = it },
                                        placeholder = { Text("Personal note or review...", color = CineTextSecondary) },
                                        singleLine = true,
                                        shape = noteShape,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = CineSurface,
                                            unfocusedContainerColor = CineSurface,
                                            focusedTextColor = CineTextPrimary,
                                            unfocusedTextColor = CineTextPrimary,
                                            focusedBorderColor = CineGold,
                                            unfocusedBorderColor = CineBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusHighlight(
                                                isFocused = noteFocused,
                                                shape = noteShape,
                                                glowColor = CineGold,
                                                focusedScale = 1.015f,
                                                focusedElevation = 14.dp,
                                                restingElevation = 0.dp,
                                                cornerRadius = 12.dp,
                                                pulseGlow = false
                                            )
                                            .onFocusChanged { noteFocused = it.isFocused }
                                    )
                                    CineTVButton(
                                        text = "Save",
                                        isPrimary = true,
                                        onClick = {
                                            store.setWatchedDetails(item, watched = true, rating = ratingDraft.takeIf { it > 0 }, note = noteDraft)
                                            showNotesEditor = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Overview
                    if (resolvedOverview != null) {
                        item(key = "overview", contentType = "overview") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .padding(horizontal = hPad)
                                    .then(enterExitModifier)
                            ) {
                                Text(
                                    text = resolvedOverview,
                                    color = CineTextSecondary,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    maxLines = if (isOverviewExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (resolvedOverview.length > 180) {
                                    CineTVButton(
                                        text = if (isOverviewExpanded) "Show Less" else "Read More",
                                        onClick = { isOverviewExpanded = !isOverviewExpanded }
                                    )
                                }
                            }
                        }
                    }

                    // TV Seasons & Episodes
                    if (item.resolvedMediaType == MediaType.TV && seasonNumbers.isNotEmpty()) {
                        item(key = "episodes", contentType = "episodes") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = enterExitModifier
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                ) {
                                    Text("Seasons & Episodes", color = CineTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    if (episodes.isNotEmpty()) {
                                        Text("${episodes.size} Episodes", color = CineTextSecondary, fontSize = 13.sp)
                                    }
                                }

                                CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(seasonNumbers, key = { it }, contentType = { "season_chip" }) { sNum ->
                                            CineChip(
                                                text = "Season $sNum",
                                                isSelected = selectedSeason == sNum,
                                                onClick = {
                                                    selectedSeason = sNum
                                                    scope.launch {
                                                        loadingEpisodes = true
                                                        episodes = runCatching { tmdb.fetchSeasonEpisodes(item.id, sNum) }.getOrDefault(emptyList())
                                                        loadingEpisodes = false
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                if (loadingEpisodes) {
                                    Box(modifier = Modifier.padding(horizontal = hPad)) {
                                        CircularProgressIndicator(color = CineGold, modifier = Modifier.size(32.dp))
                                    }
                                } else {
                                    CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = hPad),
                                            horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp)
                                        ) {
                                            items(episodes, key = { it.id }, contentType = { "episode_card" }) { ep ->
                                                val isSavedEp = activeProgress?.season == selectedSeason && activeProgress.episode == ep.episodeNumber
                                                val epProgress = if (isSavedEp) (activeProgress?.progressFraction ?: 0.0) else 0.0
                                                EpisodeCardTV(
                                                    ep = ep,
                                                    progressFraction = epProgress,
                                                    cardWidth = if (isMobile) 216.dp else 260.dp,
                                                    onClick = {
                                                        launchWatch(
                                                            season = selectedSeason,
                                                            episode = ep.episodeNumber,
                                                            episodeTitle = ep.name,
                                                            resumeSeconds = if (isSavedEp && epProgress in 0.02..0.92) activeProgress?.positionSeconds else null
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Top Cast
                    if (cast.isNotEmpty()) {
                        item(key = "cast", contentType = "cast") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = enterExitModifier
                            ) {
                                Text(
                                    text = "Top Cast",
                                    color = CineTextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = hPad)
                                )
                                val topCast = remember(cast) { cast.take(16) }
                                CompositionLocalProvider(LocalBringIntoViewSpec provides TVStartBringIntoViewSpec) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(if (isMobile) 12.dp else 16.dp)
                                    ) {
                                        items(topCast, key = { it.id }, contentType = { "cast_card" }) { person ->
                                            CastAvatarCardTV(
                                                person = person,
                                                isMobile = isMobile,
                                                onClick = { onOpenPerson(person.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // More Like This (fades in smoothly after loading)
                    item(key = "recs", contentType = "recs") {
                        AnimatedVisibility(
                            visible = recs.isNotEmpty(),
                            enter = fadeIn(animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)),
                            exit = fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
                        ) {
                            MediaRowTV(
                                title = "More Like This",
                                items = recs,
                                accentColor = CineGold,
                                entries = entries,
                                progressByTmdbId = progressById,
                                cardKeyPrefix = "detail_rec_${item.id}",
                                onSelect = onOpenDetail
                            )
                        }
                    }
        }
    }
}

@Composable
private fun DetailFallbackTitle(title: String, isMobile: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = title,
        color = CineTextPrimary,
        fontSize = if (isMobile) 26.sp else 32.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun DetailMetaPill(text: String, highlight: Boolean = false) {
    Text(
        text = text,
        color = CineTextPrimary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CineObsidian.copy(alpha = 0.65f))
            .border(0.75.dp, if (highlight) CineGold.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun EpisodeCardTV(
    ep: EpisodeItem,
    progressFraction: Double,
    cardWidth: androidx.compose.ui.unit.Dp = 260.dp,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(12.dp)
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) CineGold else CineBorder,
        animationSpec = tween(durationMillis = 180),
        label = "epBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.5.dp else 1.dp,
        animationSpec = tween(durationMillis = 180),
        label = "epBorderWidth"
    )
    val episodeImageRequest = remember(ep.stillURL) {
        ep.stillURL?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(520, 292)
                .build()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(cardWidth)
            .zIndex(if (isFocused) 10f else 0f)
    ) {
        CineInteractiveSurface(
            onClick = onClick,
            shape = cardShape,
            containerColor = CineCard,
            focusedContainerColor = CineCard,
            borderWidth = borderWidth,
            borderColor = borderColor,
            glowColor = CineGold,
            focusedScale = 1.05f,
            focusedElevation = 22.dp,
            cornerRadius = 12.dp,
            onFocusStateChange = { isFocused = it },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (episodeImageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = episodeImageRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        PosterFallbackBox()
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = ep.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(CineCard)
                        )
                    }
                } else {
                    PosterFallbackBox()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    Text(
                        text = "E${ep.episodeNumber}",
                        color = CineTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CineObsidian.copy(alpha = 0.78f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    if (ep.formattedRuntime.isNotEmpty()) {
                        Text(
                            text = ep.formattedRuntime,
                            color = CineTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(CineObsidian.copy(alpha = 0.78f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (progressFraction in 0.02..0.92) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressFraction.toFloat())
                                .clip(RoundedCornerShape(50))
                                .background(CineGold)
                        )
                    }
                }
            }
        }

        Text(
            text = "${ep.episodeNumber}. ${ep.name}",
            color = if (isFocused) CineGold else CineTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!ep.overview.isNullOrBlank()) {
            Text(
                text = ep.overview,
                color = CineTextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CastAvatarCardTV(
    person: CastMember,
    isMobile: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) CineGold else CineBorder,
        animationSpec = tween(durationMillis = 180),
        label = "castBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.5.dp else 1.dp,
        animationSpec = tween(durationMillis = 180),
        label = "castBorderWidth"
    )
    val avatarImageRequest = remember(person.photoURL) {
        person.photoURL?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(200, 200)
                .build()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(if (isMobile) 82.dp else 96.dp)
            .zIndex(if (isFocused) 10f else 0f)
    ) {
        CineInteractiveSurface(
            onClick = onClick,
            shape = CircleShape,
            containerColor = CineCard,
            focusedContainerColor = CineSurface,
            borderWidth = borderWidth,
            borderColor = borderColor,
            glowColor = CineGold,
            focusedScale = 1.05f,
            focusedElevation = 18.dp,
            isCircle = true,
            onFocusStateChange = { isFocused = it },
            modifier = Modifier.size(if (isMobile) 70.dp else 82.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (avatarImageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = avatarImageRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        Text(person.initials, color = CineGold, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = person.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(person.initials, color = CineGold, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, fontSize = 18.sp)
                }
            }
        }

        Text(
            text = person.name,
            color = if (isFocused) CineGold else CineTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!person.character.isNullOrBlank()) {
            Text(
                text = person.character,
                color = CineTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
