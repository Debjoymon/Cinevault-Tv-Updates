package com.cinevault.tv.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.data.TrailerMetadata
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.model.LibraryEntry
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ExpandTrigger {
    HOVER,
    DPAD,
    LONG_PRESS
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ExpandableMovieCard(
    item: MediaItem,
    cardKey: String,
    accentColor: Color,
    libraryEntry: LibraryEntry?,
    progressItem: PlaybackProgressItem?,
    isScrolling: Boolean,
    isHeroTrailerPlaying: Boolean,
    autoplayAllowed: Boolean,
    activeExpandedCardKey: String?,
    onExpandedCardKeyChanged: (String?) -> Unit,
    trailerRepository: TrailerRepository,
    playerHolder: TrailerPreviewPlayerHolder,
    onOpenDetail: (MediaItem, String) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onToggleWatchlist: (MediaItem) -> Unit,
    onToggleLike: (MediaItem) -> Unit,
    onDismissItem: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    allowExpand: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    cardWidth: Dp = 148.dp,
    showRatingBadge: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val resolvedCardWidth = if (isMobile && cardWidth == 148.dp) 122.dp else cardWidth

    val baseFocusRequester = focusRequester ?: remember(cardKey) { FocusRequester() }
    val hoverInteractionSource = remember { MutableInteractionSource() }
    val isCardHovered by hoverInteractionSource.collectIsHoveredAsState()
    var isBaseFocused by remember { mutableStateOf(false) }

    var anchorBounds by remember { mutableStateOf<Rect?>(null) }
    var expandTrigger by remember { mutableStateOf<ExpandTrigger?>(null) }
    var isClosing by remember { mutableStateOf(false) }
    var trailerMetadata by remember(cardKey) { mutableStateOf<TrailerMetadata?>(null) }
    val fallbackMetadata = remember(cardKey, item) { trailerRepository.quickFallbackMetadata(item) }
    var isExpandSettled by remember { mutableStateOf(false) }
    var isMuted by remember(cardKey) { mutableStateOf(true) }
    var collapseJob by remember { mutableStateOf<Job?>(null) }

    val isExpanded = activeExpandedCardKey == cardKey

    // Immediate collapse if fast scrolling starts or host route becomes inactive
    LaunchedEffect(isScrolling, allowExpand, isExpanded) {
        if ((isScrolling || !allowExpand) && isExpanded) {
            collapseJob?.cancel()
            playerHolder.stopAndDetach(cardKey)
            isExpandSettled = false
            isClosing = false
            expandTrigger = null
            onExpandedCardKeyChanged(null)
        }
    }

    // Reset transient states if another card took active expansion ownership
    LaunchedEffect(activeExpandedCardKey) {
        if (activeExpandedCardKey != cardKey) {
            collapseJob?.cancel()
            isExpandSettled = false
            isClosing = false
            expandTrigger = null
        }
    }

    // 700 ms trigger timer: cancel cleanly if focus or hover leaves before completion
    val hoverOrFocusActive = isCardHovered || (!isMobile && isBaseFocused)
    LaunchedEffect(cardKey, hoverOrFocusActive, isScrolling, allowExpand) {
        if (!allowExpand || isScrolling || !hoverOrFocusActive) {
            return@LaunchedEffect
        }
        if (activeExpandedCardKey == cardKey) {
            return@LaunchedEffect
        }
        val trigger = if (isCardHovered) ExpandTrigger.HOVER else ExpandTrigger.DPAD
        delay(700L)
        if (allowExpand && !isScrolling && (isCardHovered || (!isMobile && isBaseFocused))) {
            collapseJob?.cancel()
            expandTrigger = trigger
            isClosing = false
            isExpandSettled = false
            isMuted = true
            onExpandedCardKeyChanged(cardKey)
        }
    }

    // Load metadata + trailer ONLY once card is expanded (never during rapid focus switches under 700ms)
    LaunchedEffect(cardKey, isExpanded) {
        if (!isExpanded) return@LaunchedEffect
        if (trailerMetadata == null) {
            trailerMetadata = fallbackMetadata
        }
        val resolved = trailerRepository.resolvePreviewMetadata(
            item = item,
            allowNetwork = autoplayAllowed
        )
        trailerMetadata = resolved
    }

    // Preload high-res backdrop slightly only after card actually receives focus
    LaunchedEffect(isBaseFocused, item.backdropURL) {
        if (isBaseFocused && !item.backdropURL.isNullOrBlank()) {
            val preloadRequest = ImageRequest.Builder(context)
                .data(item.backdropURL)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            context.imageLoader.enqueue(preloadRequest)
        }
    }

    DisposableEffect(cardKey) {
        onDispose {
            collapseJob?.cancel()
            playerHolder.stopAndDetach(cardKey)
            if (activeExpandedCardKey == cardKey) {
                onExpandedCardKeyChanged(null)
            }
        }
    }

    fun collapseCard(restoreBaseFocus: Boolean) {
        if (!isExpanded && !isClosing) return
        collapseJob?.cancel()
        playerHolder.stopAndDetach(cardKey)
        isExpandSettled = false
        isClosing = true
        collapseJob = scope.launch {
            delay(200L)
            isClosing = false
            expandTrigger = null
            if (activeExpandedCardKey == cardKey) {
                onExpandedCardKeyChanged(null)
            }
            if (restoreBaseFocus && !isMobile) {
                withFrameNanos { }
                runCatching { baseFocusRequester.requestFocus() }
            }
        }
    }

    val progressFraction = progressItem?.progressFraction ?: 0.0
    val isCompleted = libraryEntry?.isWatched == true || progressFraction >= 0.92
    val cardShape = RoundedCornerShape(14.dp)

    val borderColor by animateColorAsState(
        targetValue = if (isBaseFocused || isCardHovered) Color.White else CineBorder,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "expandCardBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isBaseFocused) 3.dp else 1.dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "expandCardBorderWidth"
    )
    val captionColor by animateColorAsState(
        targetValue = if (isBaseFocused || isExpanded) Color.White else CineTextPrimary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "expandCardCaptionColor"
    )

    val posterImageRequest = remember(item.posterURL) {
        item.posterURL?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(300, 450)
                .build()
        }
    }

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val activeSharedCardKey = LocalActiveSharedCardKey.current
    val isSharedActive = activeSharedCardKey?.value == cardKey

    val sharedPosterModifier = if (isSharedActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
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

    val sharedTitleModifier = if (isSharedActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "title-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
            )
        }
    } else {
        Modifier
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .width(resolvedCardWidth)
            .zIndex(if (isBaseFocused || isExpanded) 10f else 0f)
    ) {
        val posterBoxContent: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxSize()) {
                if (posterImageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = posterImageRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        PosterFallbackBox(title = item.displayTitle)
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(CineCard)
                        )
                    }
                } else {
                    PosterFallbackBox(title = item.displayTitle)
                }

                if (showRatingBadge && (item.voteAverage ?: 0.0) > 0.0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CineObsidian.copy(alpha = 0.84f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = CineGold, modifier = Modifier.size(10.dp))
                        Text(item.formattedRating, color = CineGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Watched",
                        tint = accentColor,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(CineObsidian.copy(alpha = 0.85f))
                    )
                } else if (progressFraction > 0.04) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.72f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressFraction.toFloat())
                                .clip(RoundedCornerShape(50))
                                .background(accentColor)
                        )
                    }
                }
            }
        }

        val anchorTrackModifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .onGloballyPositioned { coords ->
                anchorBounds = coords.boundsInWindow()
            }
            .hoverable(hoverInteractionSource)
            .focusRequester(baseFocusRequester)
            .onFocusChanged { state ->
                isBaseFocused = state.hasFocus
                if (state.hasFocus) onFocused?.invoke()
            }
            .then(sharedPosterModifier)

        if (!isMobile) {
            Surface(
                onClick = {
                    activeSharedCardKey?.value = cardKey
                    onOpenDetail(item, cardKey)
                },
                shape = ClickableSurfaceDefaults.shape(shape = cardShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = CineCard,
                    focusedContainerColor = CineCard
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(borderWidth, borderColor)),
                    focusedBorder = Border(BorderStroke(3.dp, Color.White))
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                glow = ClickableSurfaceDefaults.glow(
                    focusedGlow = Glow(
                        elevation = 16.dp,
                        elevationColor = accentColor.copy(alpha = 0.40f)
                    )
                ),
                modifier = anchorTrackModifier
            ) {
                posterBoxContent()
            }
        } else {
            val touchInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = anchorTrackModifier
                    .clip(cardShape)
                    .background(CineCard, cardShape)
                    .border(borderWidth, borderColor, cardShape)
                    .combinedClickable(
                        interactionSource = touchInteraction,
                        indication = ripple(color = accentColor.copy(alpha = 0.28f)),
                        role = Role.Button,
                        onClick = {
                            activeSharedCardKey?.value = cardKey
                            onOpenDetail(item, cardKey)
                        },
                        onLongClick = {
                            if (allowExpand && !isScrolling) {
                                collapseJob?.cancel()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                expandTrigger = ExpandTrigger.LONG_PRESS
                                isClosing = false
                                isExpandSettled = false
                                isMuted = true
                                onExpandedCardKeyChanged(cardKey)
                            }
                        }
                    )
            ) {
                posterBoxContent()
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.displayTitle,
                color = captionColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = sharedTitleModifier
            )
            if (item.year.isNotEmpty()) {
                Text(
                    text = item.year,
                    color = if (isBaseFocused || isExpanded) accentColor else CineTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }

    // Expanded preview card drawn in a clamped Popup overlay so neighbours never move or resize
    val capturedBounds = anchorBounds
    if (isExpanded && capturedBounds != null) {
        val expandedWidthDp = if (isMobile) {
            (resolvedCardWidth * 1.45f).coerceAtLeast(214.dp)
        } else {
            resolvedCardWidth * 1.45f
        }
        val safeMarginH = with(density) { (if (isMobile) 12.dp else 48.dp).roundToPx() }
        val safeMarginV = with(density) { (if (isMobile) 12.dp else 27.dp).roundToPx() }

        val positionProvider = remember(capturedBounds, safeMarginH, safeMarginV) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize
                ): IntOffset {
                    val idealX = ((capturedBounds.left + capturedBounds.width / 2f) - popupContentSize.width / 2f).roundToInt()
                    val idealY = ((capturedBounds.top + capturedBounds.height / 2f) - popupContentSize.height / 2f).roundToInt()
                    val maxX = (windowSize.width - popupContentSize.width - safeMarginH).coerceAtLeast(safeMarginH)
                    val maxY = (windowSize.height - popupContentSize.height - safeMarginV).coerceAtLeast(safeMarginV)
                    return IntOffset(
                        x = idealX.coerceIn(safeMarginH, maxX),
                        y = idealY.coerceIn(safeMarginV, maxY)
                    )
                }
            }
        }

        val trigger = expandTrigger ?: ExpandTrigger.DPAD
        val isHoverMode = trigger == ExpandTrigger.HOVER
        val popupHoverSource = remember { MutableInteractionSource() }
        val isPopupHovered by popupHoverSource.collectIsHoveredAsState()

        // In mouse hover mode, collapse automatically shortly after cursor leaves both poster & popup
        LaunchedEffect(isHoverMode, isCardHovered, isPopupHovered, isExpanded) {
            if (!isExpanded || !isHoverMode) return@LaunchedEffect
            if (!isCardHovered && !isPopupHovered) {
                delay(120L)
                if (!isCardHovered && !isPopupHovered) {
                    collapseCard(restoreBaseFocus = false)
                }
            }
        }

        val expandAnim = remember(cardKey) { Animatable(0f) }
        LaunchedEffect(isExpanded, isClosing) {
            if (!isClosing) {
                expandAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                isExpandSettled = true
            } else {
                expandAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                )
            }
        }

        val scaleFactor = 0.72f + (0.28f * expandAnim.value)
        val playFocusRequester = remember(cardKey) { FocusRequester() }
        val muteFocusRequester = remember(cardKey) { FocusRequester() }

        LaunchedEffect(isHoverMode, isExpanded) {
            if (isExpanded && !isHoverMode && !isMobile) {
                withFrameNanos { }
                runCatching { playFocusRequester.requestFocus() }
            }
        }

        val metadata = trailerMetadata ?: fallbackMetadata
        val shouldPlayTrailerVideo = isExpanded && !isClosing && isExpandSettled &&
            autoplayAllowed && !isScrolling && !isHeroTrailerPlaying

        Popup(
            popupPositionProvider = positionProvider,
            onDismissRequest = { collapseCard(restoreBaseFocus = !isHoverMode) },
            properties = PopupProperties(
                focusable = !isHoverMode,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                clippingEnabled = true
            )
        ) {
            val popupShape = RoundedCornerShape(8.dp)
            Column(
                modifier = Modifier
                    .width(expandedWidthDp)
                    .hoverable(popupHoverSource)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.Back || keyEvent.key == Key.Escape)
                        ) {
                            collapseCard(restoreBaseFocus = !isHoverMode)
                            true
                        } else {
                            false
                        }
                    }
                    .graphicsLayer {
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                        alpha = expandAnim.value.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin.Center
                    }
                    .shadow(
                        elevation = 24.dp,
                        shape = popupShape,
                        ambientColor = Color.Black.copy(alpha = 0.75f),
                        spotColor = accentColor.copy(alpha = 0.35f)
                    )
                    .clip(popupShape)
                    .background(CineCard)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), popupShape)
                    .clickable(enabled = isMobile) {
                        collapseCard(restoreBaseFocus = false)
                        activeSharedCardKey?.value = cardKey
                        onOpenDetail(item, cardKey)
                    }
            ) {
                // Top 16:9 trailer / still-zoom preview area
                TrailerPreview(
                    cardKey = cardKey,
                    title = item.displayTitle,
                    backdropUrl = metadata.backdropUrl ?: item.backdropURL,
                    posterUrl = item.posterURL,
                    logoUrl = metadata.logoUrl,
                    source = metadata.source,
                    shouldPlayVideo = shouldPlayTrailerVideo,
                    isMuted = isMuted,
                    showMuteButton = shouldPlayTrailerVideo || metadata.source != null,
                    accentColor = accentColor,
                    playerHolder = playerHolder,
                    onToggleMute = { isMuted = !isMuted },
                    muteFocusRequester = muteFocusRequester,
                    onMuteKeyEvent = { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionUp) {
                            collapseCard(restoreBaseFocus = true)
                            true
                        } else {
                            false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clickable {
                            collapseCard(restoreBaseFocus = false)
                            activeSharedCardKey?.value = cardKey
                            onOpenDetail(item, cardKey)
                        }
                )

                // Dark Netflix-style Info Panel below preview
                val hasMuteButton = shouldPlayTrailerVideo || metadata.source != null
                ExpandedCardInfoPanel(
                    item = item,
                    metadata = metadata,
                    accentColor = accentColor,
                    hasMuteButtonAbove = hasMuteButton,
                    isInWatchlist = libraryEntry?.isWatchlist == true,
                    isLiked = libraryEntry?.isFavorite == true,
                    playFocusRequester = playFocusRequester,
                    onPlay = {
                        collapseCard(restoreBaseFocus = false)
                        onPlay(item)
                    },
                    onToggleWatchlist = { onToggleWatchlist(item) },
                    onDismiss = {
                        collapseCard(restoreBaseFocus = !isHoverMode)
                        onDismissItem(item)
                    },
                    onToggleLike = { onToggleLike(item) },
                    onExpandDetails = {
                        collapseCard(restoreBaseFocus = false)
                        activeSharedCardKey?.value = cardKey
                        onOpenDetail(item, cardKey)
                    },
                    onEscapeEdge = { collapseCard(restoreBaseFocus = true) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedCardInfoPanel(
    item: MediaItem,
    metadata: TrailerMetadata,
    accentColor: Color,
    hasMuteButtonAbove: Boolean,
    isInWatchlist: Boolean,
    isLiked: Boolean,
    playFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit,
    onExpandDetails: () -> Unit,
    onEscapeEdge: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    (keyEvent.key == Key.DirectionDown || (keyEvent.key == Key.DirectionUp && !hasMuteButtonAbove))
                ) {
                    onEscapeEdge()
                    true
                } else {
                    false
                }
            }
    ) {
        // Round action buttons row: Play, Add to list, Dismiss, Like + Expand Details
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExpandedCircleActionButton(
                    icon = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    isPrimary = true,
                    isActive = false,
                    accentColor = accentColor,
                    focusRequester = playFocusRequester,
                    onClick = onPlay
                )
                ExpandedCircleActionButton(
                    icon = if (isInWatchlist) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = if (isInWatchlist) "In list" else "Add to list",
                    isPrimary = false,
                    isActive = isInWatchlist,
                    accentColor = accentColor,
                    onClick = onToggleWatchlist
                )
                ExpandedCircleActionButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Not for me",
                    isPrimary = false,
                    isActive = false,
                    accentColor = accentColor,
                    onClick = onDismiss
                )
                ExpandedCircleActionButton(
                    icon = if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                    contentDescription = if (isLiked) "Liked" else "Like",
                    isPrimary = false,
                    isActive = isLiked,
                    accentColor = accentColor,
                    onClick = onToggleLike
                )
            }

            ExpandedCircleActionButton(
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "Expand details",
                isPrimary = false,
                isActive = false,
                accentColor = accentColor,
                onClick = onExpandDetails
            )
        }

        // Metadata strip: Rating tag • Age rating • Seasons/Runtime • Quality badge
        val rating = item.voteAverage ?: 0.0
        val hasRating = rating > 0.0
        val cert = metadata.certification?.takeIf { it.isNotBlank() }
        val durationOrSeasons = metadata.runtimeOrSeasons?.takeIf { it.isNotBlank() }
            ?: item.year.takeIf { it.isNotBlank() }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (hasRating) {
                Text(
                    text = "★ ${item.formattedRating}",
                    color = CineGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                MetaSeparatorDot()
            }
            if (cert != null) {
                CompactMetaTag(text = cert)
                MetaSeparatorDot()
            }
            if (durationOrSeasons != null) {
                Text(
                    text = durationOrSeasons,
                    color = CineTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                MetaSeparatorDot()
            }
            CompactMetaTag(text = metadata.qualityBadge)
        }

        // Up to 3 genres separated by dots
        val genresText = metadata.genres.take(3).joinToString(" • ")
        if (genresText.isNotBlank()) {
            Text(
                text = genresText,
                color = CineTextPrimary.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetaSeparatorDot() {
    Text(
        text = "•",
        color = CineTextSecondary.copy(alpha = 0.65f),
        fontSize = 10.sp
    )
}

@Composable
private fun CompactMetaTag(text: String) {
    Text(
        text = text,
        color = CineTextPrimary.copy(alpha = 0.90f),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
private fun ExpandedCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    isPrimary: Boolean,
    isActive: Boolean,
    accentColor: Color,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        isPrimary -> Color.White
        isActive -> accentColor.copy(alpha = 0.22f)
        else -> CineSurface
    }
    val fg = when {
        isPrimary -> CineObsidian
        isActive -> accentColor
        else -> CineTextPrimary
    }

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = bg,
            focusedContainerColor = if (isPrimary) Color.White else CineSurface
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = 1.dp,
                    color = when {
                        isPrimary -> Color.Transparent
                        isActive -> accentColor
                        else -> Color.White.copy(alpha = 0.35f)
                    }
                )
            ),
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White))
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevation = 10.dp,
                elevationColor = accentColor.copy(alpha = 0.45f)
            )
        ),
        modifier = Modifier
            .size(30.dp)
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused && !isPrimary) Color.White else fg,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
