package com.cinevault.tv.ui.components

import android.content.Context
import android.view.ViewGroup
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
import com.cinevault.tv.data.TrailerMetadata
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.data.TrailerSource
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.viewmodel.HomeRow
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Critically damped spring shared across horizontal card gliding and vertical row transitions.
 * Preserves live velocity across rapid D-pad presses with zero bounce or overshoot.
 */
val SHOWCASE_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 260f,
    visibilityThreshold = 0.0005f
)

val SHOWCASE_ROW_TITLE_HEIGHT = 32.dp
val SHOWCASE_META_HEIGHT = 98.dp
val SHOWCASE_ROW_SPACING = 18.dp
val SHOWCASE_CARD_SPACING = 12.dp

private const val POSTER_DECODE_W = 342
private const val POSTER_DECODE_H = 513
private const val BACKDROP_DECODE_W = 780
private const val BACKDROP_DECODE_H = 439
private const val LOGO_DECODE_W = 440
private const val LOGO_DECODE_H = 140

private val ShowcaseBottomScrim = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.46f to Color.Transparent,
        0.80f to Color.Black.copy(alpha = 0.62f),
        1.0f to Color.Black.copy(alpha = 0.88f)
    )
)

private val ShowcaseLeftScrim = Brush.horizontalGradient(
    colorStops = arrayOf(
        0.0f to Color.Black.copy(alpha = 0.42f),
        0.52f to Color.Transparent,
        1.0f to Color.Transparent
    )
)

private val ProgressTrackColor = Color.White.copy(alpha = 0.24f)

fun showcaseCardKeyFor(rowId: String, item: MediaItem): String =
    "${rowId}_${item.resolvedMediaType.rawValue}_${item.id}"

/**
 * Exact continuous left-offset (relative to the row's start padding) for a card at signed
 * index distance [d] = (cardIndex - scrollPos). Guarantees mathematically exact [spacing]
 * between every adjacent pair of cards at all fractional scroll positions and row expansion values.
 */
fun showcaseCardOffsetPx(
    d: Float,
    posterW: Float,
    expandedW: Float,
    spacing: Float,
    rowExpand: Float,
    rankLeadPx: Float = 0f
): Float {
    val slot = posterW + rankLeadPx + spacing
    val extra = (expandedW - posterW) * rowExpand.coerceIn(0f, 1f)
    return when {
        d <= 0f -> d * slot
        d < 1f -> d * (slot + extra)
        else -> d * slot + extra
    }
}

/**
 * Exact continuous top-offset (relative to the stage's top padding) for a row at signed
 * index distance [dv] = (rowIndex - verticalPos). Guarantees zero gap/jump while the
 * outgoing row's metadata collapses and the incoming row's metadata expands.
 */
fun showcaseRowOffsetPx(
    dv: Float,
    collapsedH: Float,
    metaH: Float,
    spacing: Float
): Float {
    val slot = collapsedH + spacing
    return when {
        dv <= 0f -> dv * slot
        dv < 1f -> dv * (slot + metaH)
        else -> dv * slot + metaH
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun resolvedCardBackdropUrl(item: MediaItem, fallbackUrl: String? = null): String? =
    item.cardBackdropURL ?: fallbackUrl?.replace("/t/p/w1280/", "/t/p/w780/")

private fun buildPosterRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(POSTER_DECODE_W, POSTER_DECODE_H)
        .scale(Scale.FILL)
        .crossfade(false)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()

private fun buildBackdropRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(BACKDROP_DECODE_W, BACKDROP_DECODE_H)
        .scale(Scale.FILL)
        .crossfade(false)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()

private fun buildLogoRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(LOGO_DECODE_W, LOGO_DECODE_H)
        .scale(Scale.FIT)
        .crossfade(false)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()

private data class ClipWidthRoundedShape(
    val widthPx: Float,
    val radiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = widthPx.coerceIn(0f, size.width)
        return Outline.Rounded(RoundRect(0f, 0f, w, size.height, radiusPx, radiusPx))
    }
}

@Composable
fun ShowcaseRowTV(
    row: HomeRow,
    isRowActive: Boolean,
    isAdjacentRow: Boolean,
    rowExpandProvider: () -> Float,
    isContentFocusedProvider: () -> Boolean,
    isContentFocused: Boolean,
    isRouteActive: Boolean,
    selectedColIndex: Int,
    snapToken: Int,
    horizontalPadding: Dp,
    expandedWidth: Dp,
    posterWidth: Dp,
    cardHeight: Dp,
    progressByKey: Map<String, PlaybackProgressItem>,
    autoplayAllowed: Boolean,
    trailerRepository: TrailerRepository,
    trailerPlayerHolder: TrailerPreviewPlayerHolder,
    onTapCard: (Int) -> Unit,
    onLongPressCard: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val items = row.items
    if (items.isEmpty()) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val hPadPx = with(density) { horizontalPadding.toPx() }
    val posterWPx = with(density) { posterWidth.toPx() }
    val expandedWPx = with(density) { expandedWidth.toPx() }
    val cardHPx = with(density) { cardHeight.toPx() }
    val spacingPx = with(density) { SHOWCASE_CARD_SPACING.toPx() }
    val rankSlotWidth = if (row.isRanked) (cardHeight * 0.40f).coerceIn(72.dp, 98.dp) else 0.dp
    val rankOverlap = if (row.isRanked) 14.dp else 0.dp
    val rankLeadPx = with(density) { rankSlotWidth.toPx() }
    val nodeWInt = (rankLeadPx + expandedWPx).roundToInt().coerceAtLeast(1)
    val cardHInt = cardHPx.roundToInt().coerceAtLeast(1)
    val cornerRadiusPx = with(density) { 8.dp.toPx() }
    val focusStrokePx = with(density) { 2.5.dp.toPx() }
    val restingStrokePx = with(density) { 1.dp.toPx() }
    val progressHeightPx = with(density) { 3.5.dp.toPx() }

    val safeSelectedCol = selectedColIndex.coerceIn(0, items.lastIndex)
    val activeItem = items[safeSelectedCol]
    val activeItemKey = "${activeItem.resolvedMediaType.rawValue}:${activeItem.id}"

    // Single continuous cursor driving BOTH horizontal glide and card width expansion in lockstep.
    val hPosAnim = remember(row.id) { Animatable(safeSelectedCol.toFloat()) }
    var lastSnapToken by remember(row.id) { mutableIntStateOf(snapToken) }
    LaunchedEffect(safeSelectedCol, snapToken, row.id) {
        val target = safeSelectedCol.toFloat()
        if (lastSnapToken != snapToken) {
            lastSnapToken = snapToken
            hPosAnim.snapTo(target)
        } else if (abs(hPosAnim.value - target) > 0.0005f) {
            hPosAnim.animateTo(targetValue = target, animationSpec = SHOWCASE_SPRING)
        }
    }

    val prefetchedLogos = remember(row.id) { mutableStateMapOf<String, String>() }
    val prefetchedBackdrops = remember(row.id) { mutableStateMapOf<String, String>() }

    // Resolve enriched metadata (logo, backdrop, runtime/episodes, cert, overview) for the active card
    // and silently pre-warm immediate neighbors so logos and metadata appear on frame 0.
    var activeMetadata by remember(activeItemKey) {
        mutableStateOf(trailerRepository.quickFallbackMetadata(activeItem))
    }
    LaunchedEffect(activeItemKey, isRowActive, isRouteActive) {
        val quick = trailerRepository.quickFallbackMetadata(activeItem)
        activeMetadata = quick
        quick.logoUrl?.let { prefetchedLogos[activeItemKey] = it }
        quick.backdropUrl?.let { prefetchedBackdrops[activeItemKey] = it }
        if (!isRowActive || !isRouteActive) return@LaunchedEffect
        delay(140L)
        val resolved = trailerRepository.resolvePreviewMetadata(activeItem, allowNetwork = true)
        activeMetadata = resolved
        resolved.logoUrl?.let { url ->
            prefetchedLogos[activeItemKey] = url
            context.imageLoader.enqueue(buildLogoRequest(context, url))
        }
        resolved.backdropUrl?.let { prefetchedBackdrops[activeItemKey] = it }

        // Quietly warm immediate left/right neighbors after the active card settles.
        delay(140L)
        for (delta in intArrayOf(1, -1)) {
            val neighbor = items.getOrNull(safeSelectedCol + delta) ?: continue
            val nKey = "${neighbor.resolvedMediaType.rawValue}:${neighbor.id}"
            val nQuick = trailerRepository.quickFallbackMetadata(neighbor)
            val nMeta = if (nQuick.logoUrl != null && nQuick.runtimeOrSeasons != null) {
                nQuick
            } else {
                trailerRepository.resolvePreviewMetadata(neighbor, allowNetwork = true)
            }
            nMeta.logoUrl?.let { url ->
                prefetchedLogos[nKey] = url
                context.imageLoader.enqueue(buildLogoRequest(context, url))
            }
            nMeta.backdropUrl?.let { prefetchedBackdrops[nKey] = it }
        }
    }

    // Immediate non-blocking Coil prefetch for upcoming w342 posters and w780 backdrops.
    LaunchedEffect(safeSelectedCol, isRowActive, isAdjacentRow, isRouteActive, items.size) {
        if (!isRouteActive || (!isRowActive && !isAdjacentRow)) return@LaunchedEffect
        val loader = context.imageLoader
        val backdropRange = if (isRowActive) (safeSelectedCol - 2)..(safeSelectedCol + 3) else safeSelectedCol..safeSelectedCol
        for (idx in backdropRange) {
            val it = items.getOrNull(idx) ?: continue
            val k = "${it.resolvedMediaType.rawValue}:${it.id}"
            if (!prefetchedLogos.containsKey(k)) {
                trailerRepository.quickFallbackMetadata(it).logoUrl?.let { logo -> prefetchedLogos[k] = logo }
            }
            it.cardBackdropURL?.let { url -> loader.enqueue(buildBackdropRequest(context, url)) }
        }
        val posterRange = if (isRowActive) (safeSelectedCol - 1)..(safeSelectedCol + 7) else safeSelectedCol..(safeSelectedCol + 5)
        for (idx in posterRange) {
            val it = items.getOrNull(idx) ?: continue
            it.cardPosterURL?.let { url -> loader.enqueue(buildPosterRequest(context, url)) }
        }
    }

    // Start gentle Ken Burns motion and silent preview trailer only after the viewer settles on a card.
    var settledOnCard by remember(activeItemKey) { mutableStateOf(false) }
    var dwellForTrailer by remember(activeItemKey) { mutableStateOf(false) }
    LaunchedEffect(activeItemKey, isRowActive, isContentFocused, isRouteActive, autoplayAllowed) {
        settledOnCard = false
        dwellForTrailer = false
        if (!isRowActive || !isContentFocused || !isRouteActive) return@LaunchedEffect
        delay(280L)
        settledOnCard = true
        if (!autoplayAllowed) return@LaunchedEffect
        delay(920L)
        dwellForTrailer = true
    }
    val shouldPlayActiveVideo = dwellForTrailer &&
        isRowActive &&
        isContentFocused &&
        isRouteActive &&
        autoplayAllowed &&
        activeMetadata.source != null

    // Tiny integer-keyed sliding window so intermediate spring frames trigger zero recomposition.
    val visibleRange by remember(items.size, isRowActive) {
        derivedStateOf {
            val pos = hPosAnim.value
            val lead = if (isRowActive) 2 else 1
            val trail = if (isRowActive) 6 else 5
            val start = (floor(pos).toInt() - lead).coerceIn(0, items.lastIndex)
            val end = (ceil(pos).toInt() + trail).coerceIn(start, items.lastIndex)
            start..end
        }
    }
    val showMetadataPanel by remember(isRowActive, rowExpandProvider) {
        derivedStateOf { isRowActive || rowExpandProvider() > 0.01f }
    }
    val latestOnTapCard by rememberUpdatedState(onTapCard)
    val latestOnLongPressCard by rememberUpdatedState(onLongPressCard)

    fun hitTestCard(tapX: Float): Int? {
        val localX = tapX - hPadPx
        val pos = hPosAnim.value
        val rowExpand = rowExpandProvider().coerceIn(0f, 1f)
        val extra = (expandedWPx - posterWPx) * rowExpand
        for (idx in visibleRange) {
            val d = idx - pos
            val expand = (1f - abs(d)).coerceIn(0f, 1f) * rowExpand
            val x = showcaseCardOffsetPx(d, posterWPx, expandedWPx, spacingPx, rowExpand, rankLeadPx)
            val w = rankLeadPx + posterWPx + (if (extra > 0f) (expandedWPx - posterWPx) * expand else 0f)
            if (localX >= x && localX <= x + w) return idx
        }
        return null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.TopStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(SHOWCASE_ROW_TITLE_HEIGHT)
                .padding(horizontal = horizontalPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = 0.72f + 0.28f * rowExpandProvider().coerceIn(0f, 1f)
                }
            ) {
                if (row.isRanked) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CineAccentRed)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TOP 10",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = row.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val visibleCols = remember(visibleRange.first, visibleRange.last) {
            (visibleRange.first..visibleRange.last).toList()
        }
        val fixedCardConstraints = remember(nodeWInt, cardHInt) {
            Constraints.fixed(nodeWInt, cardHInt)
        }

        Layout(
            content = {
                for (colIndex in visibleCols) {
                    val item = items[colIndex]
                    val cardKey = showcaseCardKeyFor(row.id, item)
                    val itemKey = "${item.resolvedMediaType.rawValue}:${item.id}"
                    val isSelected = colIndex == safeSelectedCol
                    val keepBackdropMounted = if (isRowActive) {
                        abs(colIndex - safeSelectedCol) <= 2
                    } else {
                        isAdjacentRow && isSelected
                    }
                    val logoUrl = if (isSelected && isRowActive) {
                        activeMetadata.logoUrl ?: prefetchedLogos[itemKey]
                    } else {
                        prefetchedLogos[itemKey]
                            ?: if (keepBackdropMounted) trailerRepository.quickFallbackMetadata(item).logoUrl else null
                    }
                    val fallbackBackdrop = if (isSelected && isRowActive) {
                        activeMetadata.backdropUrl ?: prefetchedBackdrops[itemKey]
                    } else {
                        prefetchedBackdrops[itemKey]
                    }
                    val progressFraction = progressByKey[itemKey]
                        ?.progressFraction
                        ?.toFloat()
                        ?.coerceIn(0f, 1f)
                        ?: 0f

                    key(cardKey) {
                        ShowcaseCardNode(
                            item = item,
                            cardKey = cardKey,
                            posterWidth = posterWidth,
                            expandedWidth = expandedWidth,
                            cardHeight = cardHeight,
                            posterWPx = posterWPx,
                            expandedWPx = expandedWPx,
                            cornerRadiusPx = cornerRadiusPx,
                            focusStrokePx = focusStrokePx,
                            restingStrokePx = restingStrokePx,
                            progressHeightPx = progressHeightPx,
                            expandProvider = {
                                val d = colIndex - hPosAnim.value
                                (1f - abs(d)).coerceIn(0f, 1f) * rowExpandProvider().coerceIn(0f, 1f)
                            },
                            rowExpandProvider = rowExpandProvider,
                            isContentFocusedProvider = isContentFocusedProvider,
                            isSettledActive = isRowActive && isSelected && settledOnCard,
                            keepBackdropMounted = keepBackdropMounted,
                            fallbackBackdropUrl = fallbackBackdrop,
                            prefetchedLogoUrl = logoUrl,
                            progressFraction = progressFraction,
                            trailerSource = if (isRowActive && isSelected && shouldPlayActiveVideo) activeMetadata.source else null,
                            playerHolder = trailerPlayerHolder,
                            rank = if (row.isRanked) colIndex + 1 else null,
                            rankSlotWidth = rankSlotWidth,
                            rankOverlap = rankOverlap
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .pointerInput(row.id, items.size, onLongPressCard != null) {
                    detectTapGestures(
                        onTap = { offset ->
                            val idx = hitTestCard(offset.x)
                            if (idx != null) latestOnTapCard(idx)
                        },
                        onLongPress = if (onLongPressCard != null) {
                            { offset ->
                                val idx = hitTestCard(offset.x)
                                if (idx != null) latestOnLongPressCard?.invoke(idx)
                            }
                        } else {
                            null
                        }
                    )
                }
        ) { measurables, constraints ->
            val placeables = ArrayList<Placeable>(measurables.size)
            for (i in measurables.indices) {
                placeables.add(measurables[i].measure(fixedCardConstraints))
            }
            layout(constraints.maxWidth, cardHInt) {
                for (i in placeables.indices) {
                    val colIndex = visibleCols[i]
                    placeables[i].placeRelativeWithLayer(x = 0, y = 0) {
                        val pos = hPosAnim.value
                        val rowExpand = rowExpandProvider().coerceIn(0f, 1f)
                        translationX = hPadPx + showcaseCardOffsetPx(
                            d = colIndex - pos,
                            posterW = posterWPx,
                            expandedW = expandedWPx,
                            spacing = spacingPx,
                            rowExpand = rowExpand,
                            rankLeadPx = rankLeadPx
                        )
                    }
                }
            }
        }

        if (showMetadataPanel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SHOWCASE_META_HEIGHT)
                    .graphicsLayer {
                        val re = rowExpandProvider().coerceIn(0f, 1f)
                        alpha = smoothStep(0.28f, 0.92f, re)
                        translationY = (1f - re) * -10f
                    }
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
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ShowcaseCardNode(
    item: MediaItem,
    cardKey: String,
    posterWidth: Dp,
    expandedWidth: Dp,
    cardHeight: Dp,
    posterWPx: Float,
    expandedWPx: Float,
    cornerRadiusPx: Float,
    focusStrokePx: Float,
    restingStrokePx: Float,
    progressHeightPx: Float,
    expandProvider: () -> Float,
    rowExpandProvider: () -> Float,
    isContentFocusedProvider: () -> Boolean,
    isSettledActive: Boolean,
    keepBackdropMounted: Boolean,
    fallbackBackdropUrl: String?,
    prefetchedLogoUrl: String?,
    progressFraction: Float,
    trailerSource: TrailerSource?,
    playerHolder: TrailerPreviewPlayerHolder,
    rank: Int? = null,
    rankSlotWidth: Dp = 0.dp,
    rankOverlap: Dp = 0.dp
) {
    val context = LocalContext.current
    val extraWPx = expandedWPx - posterWPx
    val cornerRadius = remember(cornerRadiusPx) { CornerRadius(cornerRadiusPx, cornerRadiusPx) }

    val posterUrl = item.cardPosterURL
    val backdropUrl = resolvedCardBackdropUrl(item, fallbackBackdropUrl)

    // Keep last resolved logo alive while a card collapses so it never flashes fallback text mid-fade.
    var stableLogoUrl by remember(cardKey) { mutableStateOf(prefetchedLogoUrl) }
    if (!prefetchedLogoUrl.isNullOrBlank() && stableLogoUrl != prefetchedLogoUrl) {
        stableLogoUrl = prefetchedLogoUrl
    }

    val posterRequest = remember(posterUrl) { posterUrl?.let { buildPosterRequest(context, it) } }
    val backdropRequest = remember(backdropUrl, keepBackdropMounted) {
        if (keepBackdropMounted && !backdropUrl.isNullOrBlank()) buildBackdropRequest(context, backdropUrl) else null
    }
    val logoRequest = remember(stableLogoUrl, keepBackdropMounted) {
        if (keepBackdropMounted && !stableLogoUrl.isNullOrBlank()) buildLogoRequest(context, stableLogoUrl!!) else null
    }

    val stillZoom = remember(cardKey) { Animatable(1.0f) }
    var isVideoShowing by remember(cardKey) { mutableStateOf(false) }
    LaunchedEffect(cardKey, isSettledActive, isVideoShowing) {
        if (isSettledActive && !isVideoShowing) {
            stillZoom.animateTo(
                targetValue = 1.05f,
                animationSpec = tween(durationMillis = 8000, easing = FastOutSlowInEasing)
            )
        } else if (!isSettledActive) {
            if (stillZoom.value != 1.0f) stillZoom.snapTo(1.0f)
        } else {
            stillZoom.stop()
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

    // Outer box is measured ONCE at fixed expandedWidth (plus rankSlotWidth for Top 10 rows) x cardHeight.
    // All width reveal, dim overlay, and focus border rendering happens in the GPU draw/layer phase.
    Box(
        modifier = if (rank != null) {
            Modifier.size(rankSlotWidth + expandedWidth, cardHeight)
        } else {
            Modifier.size(expandedWidth, cardHeight)
        }
    ) {
        if (rank != null) {
            Top10RankNumber(
                rank = rank,
                isCompact = false,
                outlineAlphaProvider = {
                    val rowE = rowExpandProvider().coerceIn(0f, 1f)
                    val cardE = expandProvider().coerceIn(0f, 1f)
                    val focusedBoost = if (isContentFocusedProvider()) cardE * 0.28f else 0f
                    (0.38f + 0.34f * rowE + focusedBoost).coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .width(rankSlotWidth + rankOverlap)
                    .align(Alignment.BottomStart)
            )
        }
        Box(
            modifier = Modifier
                .size(expandedWidth, cardHeight)
                .align(if (rank != null) Alignment.TopEnd else Alignment.TopStart)
                .then(sharedArtModifier)
            .drawWithContent {
                drawContent()
                val expand = expandProvider().coerceIn(0f, 1f)
                val rowExpand = rowExpandProvider().coerceIn(0f, 1f)
                val curW = (posterWPx + extraWPx * expand).roundToInt().toFloat().coerceIn(0f, size.width)
                if (curW <= 1f) return@drawWithContent

                // Soft dim overlay on inactive rows.
                val dimAlpha = (1f - rowExpand) * 0.30f
                if (dimAlpha > 0.01f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = dimAlpha),
                        topLeft = Offset.Zero,
                        size = Size(curW, size.height),
                        cornerRadius = cornerRadius
                    )
                }

                // Crisp inner focus border (or subtle resting border while focus is on the top bar).
                val borderAlpha = smoothStep(0.42f, 0.92f, expand)
                if (borderAlpha > 0.01f) {
                    val focused = isContentFocusedProvider()
                    val strokeW = if (focused) focusStrokePx else restingStrokePx
                    val half = strokeW * 0.5f
                    val color = if (focused) {
                        Color.White.copy(alpha = borderAlpha)
                    } else {
                        Color.White.copy(alpha = 0.28f * borderAlpha)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(half, half),
                        size = Size((curW - strokeW).coerceAtLeast(0f), (size.height - strokeW).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(
                            (cornerRadiusPx - half).coerceAtLeast(0f),
                            (cornerRadiusPx - half).coerceAtLeast(0f)
                        ),
                        style = Stroke(width = strokeW)
                    )
                }
            }
            .graphicsLayer {
                val expand = expandProvider().coerceIn(0f, 1f)
                val curW = (posterWPx + extraWPx * expand).roundToInt().toFloat()
                clip = true
                shape = ClipWidthRoundedShape(curW, cornerRadiusPx)
            }
            .background(CineCard)
            .drawWithContent {
                drawContent()
                if (progressFraction > 0.01f) {
                    val expand = expandProvider().coerceIn(0f, 1f)
                    val curW = (posterWPx + extraWPx * expand).coerceIn(0f, size.width)
                    val topY = size.height - progressHeightPx
                    drawRect(
                        color = ProgressTrackColor,
                        topLeft = Offset(0f, topY),
                        size = Size(curW, progressHeightPx)
                    )
                    drawRect(
                        color = CineAccentRed,
                        topLeft = Offset(0f, topY),
                        size = Size(curW * progressFraction.coerceAtLeast(0.03f), progressHeightPx)
                    )
                }
            }
    ) {
        val backdropPainter = if (backdropRequest != null) {
            rememberAsyncImagePainter(model = backdropRequest)
        } else {
            null
        }
        val backdropLoaded = backdropPainter?.state is AsyncImagePainter.State.Success
        val backdropReadyAlpha = remember(backdropUrl, keepBackdropMounted) {
            Animatable(if (backdropLoaded) 1f else 0f)
        }
        LaunchedEffect(backdropLoaded, backdropUrl, keepBackdropMounted) {
            if (backdropLoaded) {
                if (expandProvider() <= 0.35f) {
                    backdropReadyAlpha.snapTo(1f)
                } else if (backdropReadyAlpha.value < 1f) {
                    backdropReadyAlpha.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
                }
            }
        }

        // Layer 1: Crisp 2:3 portrait poster (fixed posterWidth x cardHeight, never re-measured).
        Box(
            modifier = Modifier
                .size(posterWidth, cardHeight)
                .align(Alignment.TopStart)
                .graphicsLayer {
                    val expand = expandProvider().coerceIn(0f, 1f)
                    val bdAlpha = if (backdropPainter != null) {
                        smoothStep(0.04f, 0.56f, expand) * backdropReadyAlpha.value
                    } else {
                        0f
                    }
                    if (bdAlpha >= 0.99f) {
                        alpha = 0f
                    } else {
                        val curW = posterWPx + extraWPx * expand
                        val coverScale = (curW / posterWPx).coerceAtLeast(1f)
                        alpha = 1f
                        translationX = (curW - posterWPx) * 0.5f
                        transformOrigin = TransformOrigin(0.5f, 0.25f)
                        scaleX = coverScale
                        scaleY = coverScale
                    }
                }
        ) {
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
        }

        // Layer 2: Crisp 16:9 w780 backdrop (fixed expandedWidth x cardHeight, centered reveal).
        if (backdropPainter != null) {
            Image(
                painter = backdropPainter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val expand = expandProvider().coerceIn(0f, 1f)
                        val curW = posterWPx + extraWPx * expand
                        alpha = smoothStep(0.04f, 0.56f, expand) * backdropReadyAlpha.value
                        translationX = (curW - expandedWPx) * 0.5f
                        val z = stillZoom.value
                        scaleX = z
                        scaleY = z
                    }
            )
        }

        // Layer 3: Isolated silent inline trailer (only subscribed & mounted while dwelling on active card).
        if (trailerSource != null) {
            ShowcaseVideoOverlay(
                cardKey = cardKey,
                trailerSource = trailerSource,
                playerHolder = playerHolder,
                onVideoShowingChanged = { isVideoShowing = it }
            )
        } else if (isVideoShowing) {
            SideEffect { isVideoShowing = false }
        }

        // Layer 4: Static gradient scrim + clear title logo (fades in smoothly as card widens).
        if (keepBackdropMounted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = smoothStep(0.32f, 0.88f, expandProvider().coerceIn(0f, 1f))
                    }
                    .background(ShowcaseBottomScrim)
                    .background(ShowcaseLeftScrim)
            ) {
                Box(
                    contentAlignment = Alignment.BottomStart,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, end = 48.dp, bottom = 14.dp)
                        .widthIn(max = 224.dp)
                        .heightIn(max = 68.dp)
                        .graphicsLayer {
                            val t = smoothStep(0.36f, 0.92f, expandProvider().coerceIn(0f, 1f))
                            translationY = (1f - t) * 8f
                        }
                ) {
                    val logoPainter = if (logoRequest != null) {
                        rememberAsyncImagePainter(model = logoRequest)
                    } else {
                        null
                    }
                    if (logoPainter != null && logoPainter.state is AsyncImagePainter.State.Success) {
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
                    }
                }
            }
        }
    }
    }
}

@Composable
fun Top10RankNumber(
    rank: Int,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
    outlineAlphaProvider: () -> Float = { 0.80f }
) {
    val density = LocalDensity.current
    val isDoubleDigit = rank >= 10
    val fontSizeSp = when {
        isCompact && isDoubleDigit -> 84.sp
        isCompact -> 114.sp
        isDoubleDigit -> 118.sp
        else -> 162.sp
    }
    val letterSpacingSp = when {
        isCompact && isDoubleDigit -> (-10).sp
        isCompact -> (-3).sp
        isDoubleDigit -> (-14).sp
        else -> (-4).sp
    }
    val strokeWidthPx = with(density) { (if (isCompact) 2.5.dp else 3.5.dp).toPx() }
    val baselineOffsetPx = with(density) { (if (isCompact) 14.dp else 20.dp).toPx() }
    val label = rank.toString()

    val baseStyle = TextStyle(
        fontSize = fontSizeSp,
        lineHeight = fontSizeSp,
        fontWeight = FontWeight.Black,
        letterSpacing = letterSpacingSp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val strokeStyle = remember(fontSizeSp, letterSpacingSp, strokeWidthPx) {
        baseStyle.copy(
            drawStyle = Stroke(
                miter = 6f,
                width = strokeWidthPx,
                join = StrokeJoin.Round
            )
        )
    }

    Box(
        contentAlignment = Alignment.BottomEnd,
        modifier = modifier.graphicsLayer {
            translationY = baselineOffsetPx
        }
    ) {
        Text(
            text = label,
            color = CineObsidian,
            style = baseStyle,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = label,
            color = Color.White,
            style = strokeStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer {
                alpha = outlineAlphaProvider().coerceIn(0f, 1f)
            }
        )
    }
}

@Composable
private fun ShowcaseVideoOverlay(
    cardKey: String,
    trailerSource: TrailerSource,
    playerHolder: TrailerPreviewPlayerHolder,
    onVideoShowingChanged: (Boolean) -> Unit
) {
    val activeVideoKey by playerHolder.activeCardKey.collectAsState()
    val isVideoReady by playerHolder.isVideoReady.collectAsState()
    val hasPlayerError by playerHolder.hasError.collectAsState()
    val showVideoLayer = activeVideoKey == cardKey && isVideoReady && !hasPlayerError

    val videoAlpha by animateFloatAsState(
        targetValue = if (showVideoLayer) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "showcaseVideoAlpha"
    )

    LaunchedEffect(showVideoLayer) {
        onVideoShowingChanged(showVideoLayer)
    }

    LaunchedEffect(cardKey, trailerSource) {
        playerHolder.play(cardKey = cardKey, source = trailerSource, muted = true)
    }

    DisposableEffect(cardKey, playerHolder) {
        onDispose {
            onVideoShowingChanged(false)
            playerHolder.stopAndDetach(cardKey)
        }
    }

    if (!hasPlayerError) {
        Box(modifier = Modifier.fillMaxSize()) {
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
            (fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { 10 }) togetherWith
                fadeOut(tween(durationMillis = 90))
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isContinueWatching && currentProgress != null) {
                    val resumeLabel = if (currentProgress.season != null && currentProgress.episode != null) {
                        "S${currentProgress.season} E${currentProgress.episode}"
                    } else {
                        "Resume"
                    }
                    Text(
                        text = resumeLabel,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = currentProgress.formattedRemaining,
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                } else {
                    if (rating != null) {
                        Text(
                            text = "★ ${currentItem.formattedRating}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (currentItem.year.isNotEmpty()) {
                    ShowcaseMetaTag(text = currentItem.year)
                }
                if (certification != null) {
                    ShowcaseMetaTag(text = certification, highlighted = true)
                }
                ShowcaseMetaTag(text = "HD")
                if (runtimeOrSeasons != null) {
                    Text(
                        text = runtimeOrSeasons,
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                if (primaryGenre != null) {
                    Text(
                        text = primaryGenre,
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = synopsis,
                color = CineTextPrimary.copy(alpha = 0.88f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(60.dp)
            )
        }
    }
}

@Composable
private fun ShowcaseMetaTag(
    text: String,
    highlighted: Boolean = false
) {
    Text(
        text = text,
        color = if (highlighted) Color.White else CineTextSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .border(
                width = 1.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.22f),
                shape = RoundedCornerShape(3.dp)
            )
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}
