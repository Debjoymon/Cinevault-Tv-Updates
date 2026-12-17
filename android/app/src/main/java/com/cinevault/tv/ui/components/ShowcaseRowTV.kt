@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.components

import android.view.ViewGroup
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.data.TrailerMetadata
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.data.TrailerSource
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.viewmodel.HomeRow
import kotlinx.coroutines.delay

/**
 * Suppresses default Compose focus bring-into-view nudges so explicit
 * [LazyListState.animateScrollToItem] keeps the active card/row locked cleanly to the start edge.
 */
val NoOpBringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float = 0f
}

fun showcaseCardKeyFor(rowId: String, item: MediaItem): String =
    "${rowId}_${item.resolvedMediaType.rawValue}_${item.id}"

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ShowcaseRowTV(
    row: HomeRow,
    rowIndex: Int,
    totalRows: Int,
    isRowActive: Boolean,
    isContentFocused: Boolean,
    isRouteActive: Boolean,
    selectedColIndex: Int,
    horizontalPadding: Dp,
    viewportWidth: Dp,
    expandedWidth: Dp,
    posterWidth: Dp,
    cardHeight: Dp,
    progressByKey: Map<String, PlaybackProgressItem>,
    autoplayAllowed: Boolean,
    trailerRepository: TrailerRepository,
    trailerPlayerHolder: TrailerPreviewPlayerHolder,
    focusRequesterForKey: (String) -> FocusRequester,
    isCardComposed: (String) -> Boolean,
    onCardComposed: (String, Boolean) -> Unit,
    onSelectedColChanged: (Int) -> Unit,
    onRowCardFocused: (Int) -> Unit,
    onMoveUpFromRow: () -> Boolean,
    onMoveDownFromRow: () -> Boolean,
    onSelectItem: (MediaItem, String) -> Unit,
    onLongClickItem: ((MediaItem) -> Unit)? = null
) {
    val items = row.items
    if (items.isEmpty()) return

    val safeSelectedCol = selectedColIndex.coerceIn(0, items.lastIndex)
    val activeItem = items[safeSelectedCol]
    val activeItemKey = "${activeItem.resolvedMediaType.rawValue}:${activeItem.id}"
    val activeCardKey = showcaseCardKeyFor(row.id, activeItem)

    val rowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var colFocusToken by remember { mutableIntStateOf(0) }
    val latestSelectedCol by rememberUpdatedState(safeSelectedCol)

    // Keep the selected card smoothly locked to the left content edge whenever it changes or the row activates.
    LaunchedEffect(safeSelectedCol, isRowActive, colFocusToken) {
        if (isRowActive && (rowState.firstVisibleItemIndex != safeSelectedCol || rowState.firstVisibleItemScrollOffset != 0)) {
            rowState.animateScrollToItem(index = safeSelectedCol, scrollOffset = 0)
        }
    }

    // Move D-pad focus when stepping horizontally across the row (including items scrolling in from the left).
    LaunchedEffect(colFocusToken) {
        if (colFocusToken == 0) return@LaunchedEffect
        val targetIndex = latestSelectedCol.coerceIn(0, items.lastIndex)
        val targetKey = showcaseCardKeyFor(row.id, items[targetIndex])
        for (attempt in 0 until 24) {
            withFrameNanos { }
            if (isCardComposed(targetKey)) {
                val moved = runCatching {
                    focusRequesterForKey(targetKey).requestFocus()
                    true
                }.getOrDefault(false)
                if (moved) break
            }
        }
    }

    // Resolve enriched TMDB metadata (logo, crisp backdrop, runtime/episodes, cert, overview) for the active card.
    var activeMetadata by remember(activeItemKey) {
        mutableStateOf(trailerRepository.quickFallbackMetadata(activeItem))
    }
    LaunchedEffect(activeItemKey, isRowActive, isRouteActive) {
        if (!isRowActive || !isRouteActive) return@LaunchedEffect
        delay(160L)
        activeMetadata = trailerRepository.resolvePreviewMetadata(activeItem, allowNetwork = true)
    }

    // Start silent in-card trailer playback only after the viewer pauses on a focused card.
    var dwellReady by remember(activeItemKey) { mutableStateOf(false) }
    LaunchedEffect(activeItemKey, isRowActive, isContentFocused, isRouteActive, autoplayAllowed) {
        dwellReady = false
        if (!isRowActive || !isContentFocused || !isRouteActive || !autoplayAllowed) return@LaunchedEffect
        delay(950L)
        dwellReady = true
    }
    val shouldPlayActiveVideo = dwellReady &&
        isRowActive &&
        isContentFocused &&
        isRouteActive &&
        autoplayAllowed &&
        activeMetadata.source != null

    val titleColor by animateColorAsState(
        targetValue = if (isRowActive) Color.White else Color.White.copy(alpha = 0.78f),
        animationSpec = tween(durationMillis = 220),
        label = "showcaseRowTitleColor"
    )

    val trailingPadding = (viewportWidth - expandedWidth - horizontalPadding).coerceAtLeast(horizontalPadding)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (latestSelectedCol > 0) {
                            onSelectedColChanged(latestSelectedCol - 1)
                            colFocusToken++
                        }
                        true
                    }
                    Key.DirectionRight -> {
                        if (latestSelectedCol < items.lastIndex) {
                            onSelectedColChanged(latestSelectedCol + 1)
                            colFocusToken++
                        }
                        true
                    }
                    Key.DirectionUp -> {
                        onMoveUpFromRow()
                    }
                    Key.DirectionDown -> {
                        if (rowIndex < totalRows - 1) {
                            onMoveDownFromRow()
                        } else {
                            true
                        }
                    }
                    else -> false
                }
            }
    ) {
        Text(
            text = row.title,
            color = titleColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = horizontalPadding, end = horizontalPadding, bottom = 10.dp)
        )

        CompositionLocalProvider(LocalBringIntoViewSpec provides NoOpBringIntoViewSpec) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = trailingPadding,
                    top = 2.dp,
                    bottom = 2.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRestorer()
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> showcaseCardKeyFor(row.id, item) },
                    contentType = { _, _ -> "showcase_card" }
                ) { colIndex, item ->
                    val cardKey = showcaseCardKeyFor(row.id, item)
                    val isSelected = colIndex == safeSelectedCol
                    val isExpanded = isRowActive && isSelected
                    val showFocusBorder = isExpanded && isContentFocused
                    val itemKey = "${item.resolvedMediaType.rawValue}:${item.id}"
                    val progress = progressByKey[itemKey]

                    ShowcaseCardTV(
                        item = item,
                        cardKey = cardKey,
                        isExpanded = isExpanded,
                        showFocusBorder = showFocusBorder,
                        isRowActive = isRowActive,
                        expandedWidth = expandedWidth,
                        posterWidth = posterWidth,
                        cardHeight = cardHeight,
                        metadata = if (isExpanded && cardKey == activeCardKey) activeMetadata else null,
                        progressItem = progress,
                        shouldPlayVideo = isExpanded && shouldPlayActiveVideo,
                        playerHolder = trailerPlayerHolder,
                        focusRequester = focusRequesterForKey(cardKey),
                        onCardComposed = onCardComposed,
                        onFocused = { onRowCardFocused(colIndex) },
                        onClick = { onSelectItem(item, cardKey) },
                        onLongClick = onLongClickItem?.let { handler -> { handler(item) } },
                        modifier = Modifier.focusProperties {
                            if (colIndex == 0) left = FocusRequester.Cancel
                            if (colIndex == items.lastIndex) right = FocusRequester.Cancel
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isRowActive,
            enter = fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                expandVertically(
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Top
                ),
            exit = fadeOut(tween(durationMillis = 140)) +
                shrinkVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top
                )
        ) {
            ShowcaseMetadataPanel(
                item = activeItem,
                metadata = activeMetadata,
                progressItem = if (row.isContinueWatching) progressByKey[activeItemKey] else null,
                isContinueWatching = row.isContinueWatching,
                horizontalPadding = horizontalPadding,
                maxWidth = (expandedWidth + 72.dp).coerceAtMost(560.dp)
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ShowcaseCardTV(
    item: MediaItem,
    cardKey: String,
    isExpanded: Boolean,
    showFocusBorder: Boolean,
    isRowActive: Boolean,
    expandedWidth: Dp,
    posterWidth: Dp,
    cardHeight: Dp,
    metadata: TrailerMetadata?,
    progressItem: PlaybackProgressItem?,
    shouldPlayVideo: Boolean,
    playerHolder: TrailerPreviewPlayerHolder,
    focusRequester: FocusRequester,
    onCardComposed: (String, Boolean) -> Unit,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(8.dp)

    DisposableEffect(cardKey) {
        onCardComposed(cardKey, true)
        onDispose {
            onCardComposed(cardKey, false)
            playerHolder.stopAndDetach(cardKey)
        }
    }

    val animatedWidth by animateDpAsState(
        targetValue = if (isExpanded) expandedWidth else posterWidth,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "showcaseCardWidth"
    )
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "showcaseBackdropAlpha"
    )
    val inactiveDimAlpha by animateFloatAsState(
        targetValue = if (isRowActive) 0f else 0.30f,
        animationSpec = tween(durationMillis = 220),
        label = "showcaseInactiveDim"
    )
    val borderWidth by animateDpAsState(
        targetValue = when {
            showFocusBorder -> 3.dp
            isExpanded -> 1.dp
            else -> 0.dp
        },
        animationSpec = tween(durationMillis = 160),
        label = "showcaseBorderWidth"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            showFocusBorder -> Color.White
            isExpanded -> Color.White.copy(alpha = 0.28f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 160),
        label = "showcaseBorderColor"
    )

    val trailerSource: TrailerSource? = metadata?.source
    val activeVideoKey by playerHolder.activeCardKey.collectAsState()
    val isVideoReady by playerHolder.isVideoReady.collectAsState()
    val hasPlayerError by playerHolder.hasError.collectAsState()
    val isThisPlaying = isExpanded && shouldPlayVideo && trailerSource != null && activeVideoKey == cardKey && !hasPlayerError
    val showVideoLayer = isThisPlaying && isVideoReady

    val videoAlpha by animateFloatAsState(
        targetValue = if (showVideoLayer) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "showcaseVideoAlpha"
    )

    LaunchedEffect(cardKey, isExpanded, shouldPlayVideo, trailerSource) {
        if (isExpanded && shouldPlayVideo && trailerSource != null) {
            playerHolder.play(cardKey = cardKey, source = trailerSource, muted = true)
        } else {
            playerHolder.stopAndDetach(cardKey)
        }
    }

    val stillZoom = remember(cardKey) { Animatable(1.0f) }
    LaunchedEffect(cardKey, isExpanded, showFocusBorder, showVideoLayer) {
        if (isExpanded && showFocusBorder && !showVideoLayer) {
            stillZoom.animateTo(
                targetValue = 1.05f,
                animationSpec = tween(durationMillis = 7500, easing = FastOutSlowInEasing)
            )
        } else if (!isExpanded) {
            stillZoom.snapTo(1.0f)
        } else {
            stillZoom.stop()
        }
    }

    val posterUrl = item.posterURL
    val backdropUrl = metadata?.backdropUrl ?: item.backdropURL
    val logoUrl = metadata?.logoUrl

    val posterRequest = remember(posterUrl) {
        posterUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(342, 513)
                .build()
        }
    }
    val showBackdrop = isExpanded || backdropAlpha > 0.01f
    val backdropRequest = remember(backdropUrl, showBackdrop) {
        if (!showBackdrop) null
        else backdropUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(960, 540)
                .build()
        }
    }
    val logoRequest = remember(logoUrl, showBackdrop) {
        if (!showBackdrop) null
        else logoUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(480, 160)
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

    Box(
        modifier = modifier
            .width(animatedWidth)
            .height(cardHeight)
            .then(sharedArtModifier)
            .clip(cardShape)
            .background(CineCard, cardShape)
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (state.hasFocus) onFocused()
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Base portrait poster layer (clean artwork with zero text or chrome when collapsed).
        if (posterRequest != null) {
            val posterPainter = rememberAsyncImagePainter(model = posterRequest)
            if (posterPainter.state is AsyncImagePainter.State.Error) {
                PosterFallbackBox(title = item.displayTitle)
            } else {
                Image(
                    painter = posterPainter,
                    contentDescription = item.displayTitle,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            PosterFallbackBox(title = item.displayTitle)
        }

        // Widescreen 16:9 backdrop layer crossfading in when expanded.
        if (backdropAlpha > 0.01f && backdropRequest != null) {
            val backdropPainter = rememberAsyncImagePainter(model = backdropRequest)
            if (backdropPainter.state !is AsyncImagePainter.State.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { alpha = backdropAlpha }
                ) {
                    Image(
                        painter = backdropPainter,
                        contentDescription = null,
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
            }
        }

        // Silent in-card trailer layer reusing the single shared player.
        if (isExpanded && shouldPlayVideo && trailerSource != null && !hasPlayerError) {
            when (trailerSource) {
                is TrailerSource.DirectStream -> {
                    AndroidView(
                        factory = { ctx -> playerHolder.getOrCreateExoPlayerView(ctx) },
                        onRelease = { view -> (view.parent as? ViewGroup)?.removeView(view) },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = videoAlpha }
                    )
                }
                is TrailerSource.YouTube -> {
                    AndroidView(
                        factory = { ctx -> playerHolder.getOrCreateYouTubePlayerView(ctx) },
                        onRelease = { view -> (view.parent as? ViewGroup)?.removeView(view) },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = videoAlpha }
                    )
                }
            }
        }

        // Subtle dark scrim behind bottom-left title logo when expanded.
        if (backdropAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backdropAlpha }
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.45f to Color.Transparent,
                                0.80f to Color.Black.copy(alpha = 0.62f),
                                1.0f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.42f),
                                0.52f to Color.Transparent,
                                1.0f to Color.Transparent
                            )
                        )
                    )
            )

            // Bottom-left clear title logo (or crisp bold display title fallback).
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, end = 48.dp, bottom = 14.dp)
                    .widthIn(max = 224.dp)
                    .heightIn(max = 68.dp)
                    .graphicsLayer { alpha = backdropAlpha }
            ) {
                if (logoRequest != null) {
                    val logoPainter = rememberAsyncImagePainter(model = logoRequest)
                    if (logoPainter.state is AsyncImagePainter.State.Success) {
                        Image(
                            painter = logoPainter,
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomStart,
                            modifier = Modifier
                                .widthIn(max = 220.dp)
                                .heightIn(max = 66.dp)
                        )
                    } else {
                        ShowcaseTitleFallback(item.displayTitle)
                        Image(
                            painter = logoPainter,
                            contentDescription = null,
                            modifier = Modifier.size(1.dp).graphicsLayer { alpha = 0f }
                        )
                    }
                } else {
                    ShowcaseTitleFallback(item.displayTitle)
                }
            }
        }

        // Subtle muted preview glyph when inline video is actively playing.
        if (showVideoLayer) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 12.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = "Preview muted",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Minimal bottom-edge playback progress bar (only when in-progress).
        val fraction = progressItem?.progressFraction?.toFloat()?.coerceIn(0f, 1f) ?: 0f
        if (fraction > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(Color.White.copy(alpha = 0.24f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                        .background(if (showFocusBorder) CineGold else CineGold.copy(alpha = 0.85f))
                )
            }
        }

        // Soft dim overlay on inactive rows so the active row commands focus.
        if (inactiveDimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = inactiveDimAlpha))
            )
        }

        // Inner focus border drawn on top so artwork/video never clips the white frame.
        if (borderWidth > 0.dp && borderColor.alpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(borderWidth, borderColor, cardShape)
            )
        }
    }
}

@Composable
private fun ShowcaseTitleFallback(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun ShowcaseMetadataPanel(
    item: MediaItem,
    metadata: TrailerMetadata?,
    progressItem: PlaybackProgressItem?,
    isContinueWatching: Boolean,
    horizontalPadding: Dp,
    maxWidth: Dp
) {
    val contentKey = "${item.resolvedMediaType.rawValue}:${item.id}"
    val snapshots = remember { HashMap<String, Triple<MediaItem, TrailerMetadata?, PlaybackProgressItem?>>() }
    SideEffect {
        snapshots[contentKey] = Triple(item, metadata, progressItem)
        if (snapshots.size > 8) {
            snapshots.keys.firstOrNull { it != contentKey }?.let(snapshots::remove)
        }
    }
    AnimatedContent(
        targetState = contentKey,
        transitionSpec = {
            fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(durationMillis = 110))
        },
        label = "showcaseMetadataCrossfade",
        modifier = Modifier
            .padding(start = horizontalPadding, end = horizontalPadding, top = 12.dp)
            .widthIn(max = maxWidth)
    ) { renderedKey ->
        val snapshot = if (renderedKey == contentKey) null else snapshots[renderedKey]
        val currentItem = snapshot?.first ?: item
        val currentMeta = if (renderedKey == contentKey) metadata else snapshot?.second
        val currentProgress = if (renderedKey == contentKey) progressItem else snapshot?.third

        val primaryGenre = currentMeta?.genres?.firstOrNull()?.takeIf { it.isNotBlank() }
        val runtimeOrSeasons = currentMeta?.runtimeOrSeasons?.takeIf { it.isNotBlank() }
        val certification = currentMeta?.certification?.takeIf { it.isNotBlank() }
        val rating = currentItem.voteAverage?.takeIf { it > 0.0 }

        val metaLine = buildAnnotatedString {
            var hasAny = false
            fun appendDot() {
                if (hasAny) {
                    withStyle(SpanStyle(color = CineTextSecondary.copy(alpha = 0.55f))) {
                        append("  •  ")
                    }
                }
                hasAny = true
            }

            if (isContinueWatching && currentProgress != null) {
                val resumeLabel = if (currentProgress.season != null && currentProgress.episode != null) {
                    "S${currentProgress.season} E${currentProgress.episode}"
                } else {
                    "Resume"
                }
                appendDot()
                withStyle(SpanStyle(color = CineGold, fontWeight = FontWeight.SemiBold)) {
                    append(resumeLabel)
                }
                appendDot()
                withStyle(SpanStyle(color = CineTextPrimary.copy(alpha = 0.88f))) {
                    append(currentProgress.formattedRemaining)
                }
                if (currentItem.year.isNotEmpty()) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(currentItem.year) }
                }
                if (primaryGenre != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(primaryGenre) }
                }
                if (certification != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(certification) }
                }
            } else {
                if (primaryGenre != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(primaryGenre) }
                }
                if (currentItem.year.isNotEmpty()) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(currentItem.year) }
                }
                if (runtimeOrSeasons != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(runtimeOrSeasons) }
                }
                if (certification != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineTextSecondary)) { append(certification) }
                }
                if (rating != null) {
                    appendDot()
                    withStyle(SpanStyle(color = CineGold, fontWeight = FontWeight.SemiBold)) {
                        append("★ ${currentItem.formattedRating}")
                    }
                }
            }
        }

        val synopsis = currentMeta?.overview?.takeIf { it.isNotBlank() }
            ?: currentItem.overview?.takeIf { it.isNotBlank() }
            ?: if (isContinueWatching && currentProgress?.episodeTitle?.isNotBlank() == true) {
                currentProgress.episodeTitle
            } else {
                ""
            }

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = metaLine,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = synopsis,
                color = CineTextPrimary.copy(alpha = 0.90f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(60.dp)
            )
        }
    }
}
