package com.cinevault.tv.ui.components

import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.data.TrailerSource
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary

@Composable
fun TrailerPreview(
    cardKey: String,
    title: String,
    backdropUrl: String?,
    posterUrl: String?,
    logoUrl: String?,
    source: TrailerSource?,
    shouldPlayVideo: Boolean,
    isMuted: Boolean,
    showMuteButton: Boolean,
    accentColor: Color,
    playerHolder: TrailerPreviewPlayerHolder,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    muteFocusRequester: FocusRequester? = null,
    onMuteKeyEvent: ((KeyEvent) -> Boolean)? = null
) {
    val context = LocalContext.current
    val activeKey by playerHolder.activeCardKey.collectAsState()
    val isVideoReady by playerHolder.isVideoReady.collectAsState()
    val hasPlayerError by playerHolder.hasError.collectAsState()

    val isThisCardPlaying = shouldPlayVideo && source != null && activeKey == cardKey && !hasPlayerError
    val showVideoLayer = isThisCardPlaying && isVideoReady

    val videoAlpha by animateFloatAsState(
        targetValue = if (showVideoLayer) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "trailerCrossfadeAlpha"
    )

    // Slow Ken-Burns style zoom when showing still backdrop (fallback or pre-video)
    val stillZoom = remember(cardKey) { Animatable(1.0f) }
    LaunchedEffect(cardKey, showVideoLayer) {
        if (!showVideoLayer) {
            stillZoom.animateTo(
                targetValue = 1.07f,
                animationSpec = tween(durationMillis = 7000, easing = FastOutSlowInEasing)
            )
        } else {
            stillZoom.stop()
        }
    }

    LaunchedEffect(cardKey, shouldPlayVideo, source) {
        if (shouldPlayVideo && source != null) {
            playerHolder.play(cardKey = cardKey, source = source, muted = isMuted)
        } else {
            playerHolder.stopAndDetach(cardKey)
        }
    }

    LaunchedEffect(isThisCardPlaying, isMuted) {
        if (isThisCardPlaying) {
            playerHolder.setMuted(isMuted)
        }
    }

    DisposableEffect(cardKey) {
        onDispose {
            playerHolder.stopAndDetach(cardKey)
        }
    }

    val artUrl = backdropUrl ?: posterUrl
    val stillRequest = remember(artUrl) {
        artUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(640, 360)
                .build()
        }
    }

    val logoRequest = remember(logoUrl) {
        logoUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(320, 120)
                .build()
        }
    }

    Box(
        modifier = modifier
            .background(CineCard)
            .clipToBounds()
    ) {
        // Still backdrop fallback with slow zoom
        if (stillRequest != null) {
            val painter = rememberAsyncImagePainter(model = stillRequest)
            if (painter.state is AsyncImagePainter.State.Error) {
                PosterFallbackBox(title = title)
            } else {
                Image(
                    painter = painter,
                    contentDescription = title,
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
            PosterFallbackBox(title = title)
        }

        // Video preview layer (ONE shared ExoPlayer or ONE shared YouTubePlayerView)
        if (shouldPlayVideo && source != null && !hasPlayerError) {
            when (source) {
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

        // Bottom vignette for logo/title & mute button legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.85f to CineCard.copy(alpha = 0.78f),
                            1.0f to CineCard
                        )
                    )
                )
        )

        // Bottom-left Logo or Title overlay
        Box(
            contentAlignment = Alignment.BottomStart,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, end = 48.dp, bottom = 8.dp)
                .widthIn(max = 156.dp)
                .heightIn(max = 36.dp)
        ) {
            if (logoRequest != null) {
                val logoPainter = rememberAsyncImagePainter(model = logoRequest)
                if (logoPainter.state is AsyncImagePainter.State.Error) {
                    PreviewTitleOverlay(title)
                } else {
                    Image(
                        painter = logoPainter,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomStart,
                        modifier = Modifier
                            .widthIn(max = 148.dp)
                            .heightIn(max = 34.dp)
                    )
                }
            } else {
                PreviewTitleOverlay(title)
            }
        }

        // Corner Mute/Unmute button
        if (showMuteButton && source != null && !hasPlayerError) {
            var muteFocused by remember { mutableStateOf(false) }
            Surface(
                onClick = onToggleMute,
                shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = CineObsidian.copy(alpha = 0.75f),
                    focusedContainerColor = CineObsidian.copy(alpha = 0.92f)
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))),
                    focusedBorder = Border(BorderStroke(2.5.dp, Color.White))
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                glow = ClickableSurfaceDefaults.glow(
                    focusedGlow = androidx.tv.material3.Glow(
                        elevationColor = accentColor.copy(alpha = 0.45f),
                        elevation = 8.dp
                    )
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .onFocusChanged { muteFocused = it.isFocused }
                    .then(if (muteFocusRequester != null) Modifier.focusRequester(muteFocusRequester) else Modifier)
                    .then(if (onMuteKeyEvent != null) Modifier.onPreviewKeyEvent(onMuteKeyEvent) else Modifier)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute trailer" else "Mute trailer",
                        tint = if (muteFocused) Color.White else CineTextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewTitleOverlay(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 13.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
