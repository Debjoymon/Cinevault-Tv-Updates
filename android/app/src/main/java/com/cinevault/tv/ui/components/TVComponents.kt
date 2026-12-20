package com.cinevault.tv.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.LocalAnimatedVisibilityScope
import com.cinevault.tv.LocalSharedTransitionScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cinevault.tv.model.LibraryEntry
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode

@Composable
fun shimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    return Brush.linearGradient(
        colors = listOf(
            CineCard,
            Color.White.copy(alpha = 0.08f),
            CineCard
        ),
        start = Offset(progress, 0f),
        end = Offset(progress + 400f, 300f)
    )
}

/**
 * Custom Android TV D-pad focus animation modifier adding spring scaling,
 * luminous outer border glow, and colored elevation shadows.
 */
@Composable
fun Modifier.tvFocusHighlight(
    isFocused: Boolean,
    shape: Shape,
    glowColor: Color = CineGold,
    focusedScale: Float = 1.05f,
    focusedElevation: Dp = 16.dp,
    restingElevation: Dp = 2.dp,
    cornerRadius: Dp = 14.dp,
    isCircle: Boolean = false,
    isPill: Boolean = false,
    pulseGlow: Boolean = false
): Modifier {
    val scaleState = animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tvFocusScale"
    )
    val elevationState = animateDpAsState(
        targetValue = if (isFocused) focusedElevation else restingElevation,
        animationSpec = tween(durationMillis = 180),
        label = "tvFocusElevation"
    )
    val glowStrengthState = animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "tvFocusGlowStrength"
    )
    val targetShape = shape
    val resolvedAmbient = if (isFocused) glowColor.copy(alpha = 0.40f) else Color.Black
    val resolvedSpot = if (isFocused) glowColor.copy(alpha = 0.50f) else Color.Black

    return this
        .zIndex(if (isFocused) 10f else 0f)
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            shadowElevation = elevationState.value.toPx()
            this.shape = targetShape
            clip = false
            ambientShadowColor = resolvedAmbient
            spotShadowColor = resolvedSpot
        }
        .drawBehind {
            val effectiveAlpha = glowStrengthState.value
            if (glowColor.alpha > 0f && effectiveAlpha > 0.01f) {
                if (isCircle) {
                    val baseRadius = size.minDimension / 2f
                    drawCircle(
                        color = glowColor.copy(alpha = 0.18f * effectiveAlpha),
                        radius = baseRadius + 6.dp.toPx(),
                        style = Stroke(width = 8.dp.toPx())
                    )
                    drawCircle(
                        color = glowColor.copy(alpha = 0.35f * effectiveAlpha),
                        radius = baseRadius + 2.dp.toPx(),
                        style = Stroke(width = 4.dp.toPx())
                    )
                } else {
                    val radiusPx = if (isPill) size.minDimension / 2f else cornerRadius.toPx()
                    val outerExpand = 5.dp.toPx()
                    drawRoundRect(
                        color = glowColor.copy(alpha = 0.16f * effectiveAlpha),
                        topLeft = Offset(-outerExpand, -outerExpand),
                        size = Size(size.width + outerExpand * 2f, size.height + outerExpand * 2f),
                        cornerRadius = CornerRadius(radiusPx + outerExpand, radiusPx + outerExpand),
                        style = Stroke(width = 8.dp.toPx())
                    )
                    val innerExpand = 2.dp.toPx()
                    drawRoundRect(
                        color = glowColor.copy(alpha = 0.35f * effectiveAlpha),
                        topLeft = Offset(-innerExpand, -innerExpand),
                        size = Size(size.width + innerExpand * 2f, size.height + innerExpand * 2f),
                        cornerRadius = CornerRadius(radiusPx + innerExpand, radiusPx + innerExpand),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }
            }
        }
}

/**
 * Universal interactive surface supporting mouse clicks, touch taps, long-press,
 * and Android TV D-pad focus + Enter/DPAD_CENTER events.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CineInteractiveSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = CineCard,
    focusedContainerColor: Color = containerColor,
    borderWidth: Dp = 1.dp,
    borderColor: Color = CineBorder,
    glowColor: Color = CineGold,
    focusedScale: Float = 1.05f,
    focusedElevation: Dp = 16.dp,
    restingElevation: Dp = 2.dp,
    cornerRadius: Dp = 14.dp,
    isCircle: Boolean = false,
    isPill: Boolean = false,
    pulseGlow: Boolean = false,
    onFocusStateChange: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled && !isFocused) 0.97f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "interactivePressScale"
    )
    val activeBgColorState = animateColorAsState(
        targetValue = if (isFocused && enabled) focusedContainerColor else containerColor,
        animationSpec = tween(durationMillis = 160),
        label = "interactiveBgColor"
    )
    val activeBorderWidthState = animateDpAsState(
        targetValue = if (isFocused && enabled) 3.dp else borderWidth,
        animationSpec = tween(durationMillis = 160),
        label = "interactiveBorderWidth"
    )
    val activeBorderColorState = animateColorAsState(
        targetValue = if (isFocused && enabled) Color.White else borderColor,
        animationSpec = tween(durationMillis = 160),
        label = "interactiveBorderColor"
    )

    Box(
        modifier = modifier
            .tvFocusHighlight(
                isFocused = isFocused && enabled,
                shape = shape,
                glowColor = glowColor,
                focusedScale = focusedScale,
                focusedElevation = focusedElevation,
                restingElevation = restingElevation,
                cornerRadius = cornerRadius,
                isCircle = isCircle,
                isPill = isPill,
                pulseGlow = pulseGlow
            )
            .graphicsLayer {
                val ps = pressScaleState.value
                scaleX = ps
                scaleY = ps
            }
            .clip(shape)
            .drawBehind {
                val bg = activeBgColorState.value
                if (bg.alpha > 0f) {
                    drawRect(bg)
                }
            }
            .drawWithContent {
                drawContent()
                val bw = activeBorderWidthState.value.toPx()
                val bc = activeBorderColorState.value
                if (bw > 0f && bc.alpha > 0f && size.minDimension > bw) {
                    val half = bw / 2f
                    inset(half) {
                        drawOutline(
                            outline = shape.createOutline(size, layoutDirection, this),
                            color = bc,
                            style = Stroke(width = bw)
                        )
                    }
                }
            }
            .onFocusChanged { state ->
                val focused = state.hasFocus
                isFocused = focused
                onFocusStateChange?.invoke(focused)
            }
            .combinedClickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = glowColor.copy(alpha = 0.28f)),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        content = content
    )
}

@Composable
fun CineTVButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    accentColor: Color = CineGold,
    enabled: Boolean = true
) {
    val container = if (isPrimary) accentColor else CineSurface
    val content = if (isPrimary) CineObsidian else CineTextPrimary
    val pillShape = RoundedCornerShape(50)

    CineInteractiveSurface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = pillShape,
        containerColor = if (enabled) container else container.copy(alpha = 0.55f),
        focusedContainerColor = if (isPrimary) accentColor else CineSurface.copy(alpha = 0.98f),
        borderWidth = 1.dp,
        borderColor = if (isPrimary) Color.Transparent else CineBorder,
        glowColor = accentColor,
        focusedScale = 1.05f,
        focusedElevation = 16.dp,
        isPill = true,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                color = content,
                fontSize = 14.sp,
                fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CineTVIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    isActive: Boolean = false,
    accentColor: Color = CineGold
) {
    val bg = if (isActive) accentColor else CineSurface.copy(alpha = 0.85f)
    val fg = if (isActive) CineObsidian else CineTextPrimary

    CineInteractiveSurface(
        onClick = onClick,
        shape = CircleShape,
        containerColor = bg,
        focusedContainerColor = bg,
        borderWidth = 1.dp,
        borderColor = CineBorder,
        glowColor = accentColor,
        focusedScale = 1.05f,
        focusedElevation = 16.dp,
        isCircle = true,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(size * 0.48f))
        }
    }
}

@Composable
fun CineChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = CineGold
) {
    val pillShape = RoundedCornerShape(50)

    CineInteractiveSurface(
        onClick = onClick,
        shape = pillShape,
        containerColor = if (isSelected) accentColor else CineCard,
        focusedContainerColor = if (isSelected) accentColor else CineSurface,
        borderWidth = 1.dp,
        borderColor = if (isSelected) accentColor else CineBorder,
        glowColor = accentColor,
        focusedScale = 1.05f,
        focusedElevation = 14.dp,
        isPill = true,
        pulseGlow = false,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = if (isSelected) CineObsidian else CineTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun CineSeasonDropdown(
    seasonNumbers: List<Int>,
    selectedSeason: Int,
    onSelectSeason: (Int) -> Unit,
    modifier: Modifier = Modifier,
    triggerModifier: Modifier = Modifier,
    triggerFocusRequester: FocusRequester? = null,
    isActive: Boolean = true,
    accentColor: Color = CineGold
) {
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var isTriggerFocused by remember { mutableStateOf(false) }
    val fallbackTriggerRequester = remember { FocusRequester() }
    val resolvedTriggerRequester = triggerFocusRequester ?: fallbackTriggerRequester
    val selectedItemFocusRequester = remember { FocusRequester() }
    val triggerShape = RoundedCornerShape(8.dp)

    fun closeMenu() {
        expanded = false
        scope.launch {
            withFrameNanos { }
            runCatching { resolvedTriggerRequester.requestFocus() }
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive && expanded) {
            expanded = false
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            repeat(2) {
                withFrameNanos { }
                val focused = runCatching {
                    selectedItemFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (focused) return@LaunchedEffect
            }
        }
    }

    Box(modifier = modifier) {
        CineInteractiveSurface(
            onClick = {
                if (seasonNumbers.isNotEmpty()) {
                    expanded = !expanded
                }
            },
            shape = triggerShape,
            containerColor = CineCard,
            focusedContainerColor = CineSurface,
            borderWidth = 1.dp,
            borderColor = if (expanded) accentColor else CineBorder,
            glowColor = accentColor,
            focusedScale = 1.04f,
            focusedElevation = 12.dp,
            restingElevation = 0.dp,
            cornerRadius = 8.dp,
            onFocusStateChange = { isTriggerFocused = it },
            modifier = triggerModifier.focusRequester(resolvedTriggerRequester)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "Season $selectedSeason",
                    color = if (isTriggerFocused || expanded) Color.White else CineTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Close seasons menu" else "Select season",
                    tint = if (isTriggerFocused || expanded) Color.White else CineTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { closeMenu() },
            offset = DpOffset(0.dp, 6.dp),
            shape = RoundedCornerShape(10.dp),
            containerColor = CineSurface,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, CineBorder),
            modifier = Modifier
                .widthIn(min = 168.dp)
                .heightIn(max = 320.dp)
        ) {
            val activeFocusSeason = if (selectedSeason in seasonNumbers) selectedSeason else seasonNumbers.firstOrNull()
            seasonNumbers.forEach { seasonNum ->
                key(seasonNum) {
                    val isSelected = seasonNum == selectedSeason
                    var isItemFocused by remember { mutableStateOf(false) }
                    val itemShape = RoundedCornerShape(6.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .then(
                                if (seasonNum == activeFocusSeason) {
                                    Modifier.focusRequester(selectedItemFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .clip(itemShape)
                            .background(
                                when {
                                    isItemFocused -> Color.White.copy(alpha = 0.16f)
                                    isSelected -> accentColor.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                if (isItemFocused) Modifier.border(2.dp, Color.White, itemShape)
                                else Modifier
                            )
                            .onFocusChanged { isItemFocused = it.hasFocus }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = accentColor.copy(alpha = 0.25f)),
                                role = Role.Button,
                                onClick = {
                                    closeMenu()
                                    if (!isSelected) onSelectSeason(seasonNum)
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Season $seasonNum",
                            color = when {
                                isItemFocused -> Color.White
                                isSelected -> accentColor
                                else -> CineTextPrimary
                            },
                            fontSize = 14.sp,
                            fontWeight = if (isSelected || isItemFocused) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = if (isItemFocused) Color.White else accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeaderTV(
    title: String,
    icon: ImageVector? = null,
    onSeeAll: (() -> Unit)? = null,
    accentColor: Color = CineGold
) {
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isMobile) 16.dp else 42.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                color = CineTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        if (onSeeAll != null) {
            var seeAllFocused by remember { mutableStateOf(false) }
            val pillShape = RoundedCornerShape(50)
            CineInteractiveSurface(
                onClick = onSeeAll,
                shape = pillShape,
                containerColor = Color.Transparent,
                focusedContainerColor = CineSurface,
                borderWidth = if (seeAllFocused) 2.dp else 0.dp,
                borderColor = if (seeAllFocused) accentColor else Color.Transparent,
                glowColor = accentColor,
                focusedScale = 1.05f,
                focusedElevation = 12.dp,
                restingElevation = 0.dp,
                isPill = true,
                pulseGlow = false,
                onFocusStateChange = { seeAllFocused = it }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("See all", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun PosterFallbackBox(
    title: String? = null,
    icon: ImageVector = Icons.Default.Movie,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF181820), Color(0xFF0C0C11))
                )
            )
            .padding(10.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CineGold.copy(alpha = 0.12f))
            ) {
                Icon(icon, contentDescription = null, tint = CineGold.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
            }
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    color = CineTextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
val TVStartBringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        val targetPadding = 42f
        return offset - targetPadding
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MoviePosterCardTV(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardKey: String = "${item.id}",
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    cardWidth: Dp = 148.dp,
    accentColor: Color = CineGold,
    libraryEntry: LibraryEntry? = null,
    progressItem: PlaybackProgressItem? = null,
    personalRating: Int? = null,
    showRatingBadge: Boolean = true
) {
    val context = LocalContext.current
    val progressFraction = progressItem?.progressFraction ?: 0.0
    val isCompleted = libraryEntry?.isWatched == true || progressFraction >= 0.92
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(14.dp)
    val captionColor = if (isFocused) Color.White else CineTextPrimary

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val resolvedCardWidth = if (isMobile && cardWidth == 148.dp) 122.dp else cardWidth
    val posterUrl = item.cardPosterURL
    val backdropUrl = item.cardBackdropURL

    // Display-sized w342 poster request with memory/disk cache enabled
    val posterImageRequest = remember(posterUrl) {
        posterUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(342, 513)
                .scale(Scale.FILL)
                .build()
        }
    }

    // Debounced w780 backdrop preload matching DetailScreen's cache key
    LaunchedEffect(isFocused, backdropUrl) {
        if (isFocused && !backdropUrl.isNullOrBlank()) {
            delay(160L)
            val preloadRequest = ImageRequest.Builder(context)
                .data(backdropUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(780, 439)
                .scale(Scale.FILL)
                .build()
            context.imageLoader.enqueue(preloadRequest)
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
            .zIndex(if (isFocused) 10f else 0f)
    ) {
        CineInteractiveSurface(
            onClick = {
                activeSharedCardKey?.value = cardKey
                onClick()
            },
            shape = cardShape,
            containerColor = CineCard,
            focusedContainerColor = CineCard,
            borderWidth = 1.dp,
            borderColor = CineBorder,
            glowColor = accentColor,
            focusedScale = 1.05f,
            focusedElevation = 18.dp,
            cornerRadius = 14.dp,
            onFocusStateChange = { focused ->
                isFocused = focused
                if (focused) onFocused?.invoke()
            },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(sharedPosterModifier)
        ) {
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

                // Top-Right Rating Pill
                if (personalRating != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CineGold)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = CineObsidian, modifier = Modifier.size(10.dp))
                        Text("$personalRating/10", color = CineObsidian, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (showRatingBadge && (item.voteAverage ?: 0.0) > 0.0) {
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

                // Watched check or resume progress bar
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
                    color = if (isFocused) accentColor else CineTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCardTV(
    item: PlaybackProgressItem,
    accentColor: Color,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(14.dp)

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val resolvedWidth = if (isMobile) 260.dp else 340.dp
    val artUrl = item.cardBackdropURL ?: item.cardPosterURL
    val backdropUrl = item.cardBackdropURL

    // Display-sized 16:9 thumbnail ImageRequest
    val cwImageRequest = remember(artUrl) {
        artUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(640, 360)
                .scale(Scale.FILL)
                .build()
        }
    }

    // Debounced w780 backdrop preload matching DetailScreen's cache key
    LaunchedEffect(isFocused, backdropUrl) {
        if (isFocused && !backdropUrl.isNullOrBlank()) {
            delay(160L)
            val preloadRequest = ImageRequest.Builder(context)
                .data(backdropUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(780, 439)
                .scale(Scale.FILL)
                .build()
            context.imageLoader.enqueue(preloadRequest)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(resolvedWidth)
            .zIndex(if (isFocused) 10f else 0f)
    ) {
        CineInteractiveSurface(
            onClick = onResume,
            onLongClick = onRemove,
            shape = cardShape,
            containerColor = CineCard,
            focusedContainerColor = CineCard,
            borderWidth = 1.dp,
            borderColor = CineBorder,
            glowColor = accentColor,
            focusedScale = 1.05f,
            focusedElevation = 20.dp,
            cornerRadius = 14.dp,
            onFocusStateChange = { focused ->
                isFocused = focused
                if (focused) onFocused?.invoke()
            },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (cwImageRequest != null) {
                    val painter = rememberAsyncImagePainter(model = cwImageRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        PosterFallbackBox(title = item.title)
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(CineCard)
                        )
                    }
                } else {
                    PosterFallbackBox(title = item.title)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )

                if (isMobile) {
                    CineInteractiveSurface(
                        onClick = onRemove,
                        shape = CircleShape,
                        containerColor = CineObsidian.copy(alpha = 0.78f),
                        focusedContainerColor = CineSurface,
                        borderWidth = 1.dp,
                        borderColor = Color.White.copy(alpha = 0.22f),
                        glowColor = accentColor,
                        focusedScale = 1.05f,
                        focusedElevation = 8.dp,
                        restingElevation = 0.dp,
                        isCircle = true,
                        pulseGlow = false,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove from Continue Watching",
                                tint = CineTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (isFocused) Color.White else accentColor)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = CineObsidian,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = item.formattedRemaining,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CineObsidian.copy(alpha = 0.82f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(item.progressFraction.toFloat().coerceIn(0.02f, 1f))
                            .background(if (isFocused) Color.White else accentColor)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.title,
                color = if (isFocused) Color.White else CineTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val epLabel = if (item.season != null && item.episode != null) {
                    item.episodeTitle?.takeIf { it.isNotBlank() }
                        ?.let { "S${item.season} E${item.episode} · $it" }
                        ?: "S${item.season} E${item.episode}"
                } else {
                    "Resume"
                }
                Text(
                    text = epLabel,
                    color = CineTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = item.formattedRemaining,
                    color = if (isFocused) Color.White else accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}
