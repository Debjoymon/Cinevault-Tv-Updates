package com.cinevault.tv.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.provider.Settings
import android.view.KeyEvent as AndroidKeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.EpisodeItem
import com.cinevault.tv.model.ParsedStream
import com.cinevault.tv.model.SubtitleTrackItem
import com.cinevault.tv.player.AssMediaBridge
import com.cinevault.tv.player.AudioDecoderMode
import com.cinevault.tv.player.AudioPlaybackError
import com.cinevault.tv.player.CineVaultExoEngine
import com.cinevault.tv.player.SUBTITLE_BG_COLOR_PRESETS
import com.cinevault.tv.player.SUBTITLE_EDGE_COLOR_PRESETS
import com.cinevault.tv.player.SUBTITLE_TEXT_COLOR_PRESETS
import com.cinevault.tv.player.SubtitleEdgeStyle
import com.cinevault.tv.player.SubtitleFontOption
import com.cinevault.tv.player.SubtitleLanguageHelper
import com.cinevault.tv.player.SubtitleSettingsStore
import com.cinevault.tv.player.SubtitleStyleConfig
import com.cinevault.tv.player.formatMediaTime
import com.cinevault.tv.player.formatPlaybackSpeed
import com.cinevault.tv.player.isFfmpegExtensionAvailable
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.components.CineSeasonDropdown
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.tvFocusHighlight
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun ExoPlayerScreen(
    streamUrl: String,
    title: String,
    subtitle: String?,
    resumeTimeSeconds: Double?,
    nextEpisodeLabel: String?,
    externalSubtitles: List<SubtitleTrackItem>,
    onSaveProgress: (Double, Double) -> Unit,
    onPlayNextEpisode: (() -> Unit)?,
    onCloseWithError: (String?) -> Unit,
    isSeries: Boolean = false,
    seasonNumbers: List<Int> = emptyList(),
    currentSeason: Int = 1,
    currentEpisode: Int = 1,
    drawerSeason: Int = currentSeason,
    drawerEpisodes: List<EpisodeItem> = emptyList(),
    isLoadingDrawerEpisodes: Boolean = false,
    switchingEpisodeLabel: String? = null,
    onSelectDrawerSeason: ((Int) -> Unit)? = null,
    onSelectEpisode: ((EpisodeItem) -> Unit)? = null,
    availableSources: List<ParsedStream> = emptyList(),
    isLoadingSources: Boolean = false,
    onSelectSource: ((ParsedStream, Double) -> Unit)? = null,
    nextEpisodeStillUrl: String? = null,
    nextEpisodeOverview: String? = null,
    isLoadingExternalSubtitlesList: Boolean = false,
    onRefreshExternalSubtitles: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val downloadManager = remember { CineVaultApplication.instance.downloadManager }
    val audioSettings = remember { CineVaultApplication.instance.audioSettingsStore }
    val subtitleSettings = remember { CineVaultApplication.instance.subtitleSettingsStore }
    val audioDecoderMode by audioSettings.decoderMode.collectAsState()
    val audioPassthroughEnabled by audioSettings.passthroughEnabled.collectAsState()
    val libassEnabled by subtitleSettings.libassEnabled.collectAsState()
    val libassRenderMode by subtitleSettings.renderMode.collectAsState()
    val preferredSubLanguages by subtitleSettings.preferredLanguages.collectAsState()
    val subtitlesOffByDefault by subtitleSettings.subtitlesOffByDefault.collectAsState()
    val onlyShowPreferredSubtitles by subtitleSettings.onlyShowPreferredLanguages.collectAsState()
    val subtitleStyleConfig by subtitleSettings.styleConfig.collectAsState()

    var reloadSeed by remember(streamUrl, subtitle) { mutableIntStateOf(0) }
    var pendingStartPosMs by remember(streamUrl, subtitle) { mutableStateOf<Long?>(null) }
    var pendingPlayWhenReady by remember(streamUrl, subtitle) { mutableStateOf(true) }
    var pendingPlaybackSpeed by remember(streamUrl, subtitle) { mutableFloatStateOf(1.0f) }
    var pendingExternalSub by remember(streamUrl, subtitle) { mutableStateOf<SubtitleTrackItem?>(null) }

    val engine = remember(streamUrl, subtitle, reloadSeed) {
        CineVaultExoEngine(
            context = context,
            downloadManager = downloadManager,
            streamUrl = streamUrl,
            title = title,
            subtitle = subtitle,
            resumeTimeSeconds = resumeTimeSeconds,
            hasNextEpisode = onPlayNextEpisode != null && nextEpisodeLabel != null,
            initialExternalSubtitles = externalSubtitles,
            onSaveProgress = onSaveProgress,
            onPlayNextEpisode = onPlayNextEpisode,
            onError = { errMsg -> onCloseWithError(errMsg) },
            audioDecoderMode = audioSettings.decoderMode.value,
            audioPassthroughEnabled = audioSettings.passthroughEnabled.value,
            libassEnabled = libassEnabled,
            libassRenderMode = libassRenderMode,
            initialStartPositionMs = pendingStartPosMs,
            initialPlayWhenReady = pendingPlayWhenReady,
            initialPlaybackSpeed = pendingPlaybackSpeed,
            initialSelectedExternalSubtitle = pendingExternalSub,
            preferredSubtitleLanguages = subtitleSettings.preferredLanguages.value,
            subtitlesOffByDefault = subtitleSettings.subtitlesOffByDefault.value
        )
    }

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    var showTrackPicker by remember { mutableStateOf(false) }
    var trackPickerInitialTab by remember { mutableIntStateOf(0) }
    var showEpisodePicker by remember { mutableStateOf(false) }
    var showSourcePicker by remember { mutableStateOf(false) }
    val canOpenEpisodePicker = isSeries && onSelectEpisode != null && (seasonNumbers.isNotEmpty() || drawerEpisodes.isNotEmpty())
    val canOpenSourcePicker = onSelectSource != null && (availableSources.isNotEmpty() || isLoadingSources)

    var brightness by remember { mutableFloatStateOf(readInitialWindowBrightness(context)) }
    var didAdjustBrightness by remember { mutableStateOf(false) }

    fun reloadWithAudioSettings(newMode: AudioDecoderMode, newPassthrough: Boolean) {
        if (newMode == engine.audioDecoderMode && newPassthrough == engine.audioPassthroughEnabled) {
            engine.retryAudioPlayback()
            showTrackPicker = false
            return
        }
        pendingStartPosMs = engine.currentPositionMs()
        pendingPlayWhenReady = engine.shouldResumePlaying()
        pendingPlaybackSpeed = engine.playbackSpeed.value
        pendingExternalSub = engine.currentExternalSubtitle()
        audioSettings.setDecoderMode(newMode)
        audioSettings.setPassthroughEnabled(newPassthrough)
        showTrackPicker = false
        reloadSeed += 1
    }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var isRootFocused by remember { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val upNextPlayFocusRequester = remember { FocusRequester() }
    val audioSubsFocusRequester = remember { FocusRequester() }
    val episodesFocusRequester = remember { FocusRequester() }
    val sourcesFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isMobile, isLandscapeLocked) {
        if (isMobile) {
            (context as? Activity)?.requestedOrientation = if (isLandscapeLocked) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    LaunchedEffect(brightness, didAdjustBrightness) {
        if (!didAdjustBrightness) return@LaunchedEffect
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val attrs = window.attributes
        attrs.screenBrightness = brightness.coerceIn(0.05f, 1f)
        window.attributes = attrs
    }

    // Keep screen awake & hide system bars during playback
    DisposableEffect(isMobile) {
        val activity = context as? Activity
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { w ->
                val attrs = w.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = attrs
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (isMobile) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    DisposableEffect(engine) {
        onDispose {
            engine.release()
        }
    }

    LaunchedEffect(externalSubtitles) {
        engine.updateExternalSubtitles(externalSubtitles)
    }

    val isPlaying by engine.isPlaying.collectAsState()
    val isBuffering by engine.isBuffering.collectAsState()
    val currentTime by engine.currentTimeSeconds.collectAsState()
    val duration by engine.durationSeconds.collectAsState()
    val showControls by engine.showControls.collectAsState()
    val isZoomedFill by engine.isZoomedFill.collectAsState()
    val playbackSpeed by engine.playbackSpeed.collectAsState()
    val hasSelectedSubtitle by engine.hasSelectedSubtitle.collectAsState()
    val skipFlash by engine.skipFlashDirection.collectAsState()
    val skipFlashSeconds by engine.skipFlashSeconds.collectAsState()
    val statusBanner by engine.statusBannerText.collectAsState()
    val shouldShowSkipIntro by engine.shouldShowSkipIntro.collectAsState()
    val nextEpCountdown by engine.nextEpisodeCountdown.collectAsState()
    val nextEpCountdownTotal by engine.nextEpisodeCountdownTotal.collectAsState()
    val nextEpCancelled by engine.nextEpisodeCancelled.collectAsState()
    val audioPlaybackError by engine.audioPlaybackError.collectAsState()
    val showUpNextCard = nextEpCountdown != null &&
        nextEpisodeLabel != null &&
        !nextEpCancelled &&
        !showEpisodePicker &&
        !showTrackPicker &&
        !showSourcePicker &&
        audioPlaybackError == null

    LaunchedEffect(engine) {
        if (reloadSeed > 0) {
            val ptLabel = if (engine.audioPassthroughEnabled) "Passthrough On" else "PCM"
            engine.showStatusBanner("Audio: ${engine.audioDecoderMode.shortLabel} · $ptLabel")
        }
    }

    LaunchedEffect(showControls, showTrackPicker, showEpisodePicker, showSourcePicker, audioPlaybackError != null) {
        if (audioPlaybackError != null || showTrackPicker || showEpisodePicker || showSourcePicker) return@LaunchedEffect
        if (showControls) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showUpNextCard, showControls) {
        if (showUpNextCard && !showControls) {
            withFrameNanos { }
            runCatching { upNextPlayFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            showSourcePicker -> {
                showSourcePicker = false
                engine.showControlsTemporarily()
                runCatching { sourcesFocusRequester.requestFocus() }
            }
            showEpisodePicker -> {
                showEpisodePicker = false
                engine.showControlsTemporarily()
                runCatching { episodesFocusRequester.requestFocus() }
            }
            showTrackPicker -> showTrackPicker = false
            audioPlaybackError != null -> {
                if (engine.canDismissAudioError()) {
                    engine.dismissAudioError()
                } else {
                    onCloseWithError(null)
                }
            }
            showControls -> engine.setControlsVisible(false)
            else -> onCloseWithError(null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val keyCode = event.nativeKeyEvent.keyCode

                if (showSourcePicker) {
                    if (keyCode == AndroidKeyEvent.KEYCODE_BACK) {
                        showSourcePicker = false
                        engine.showControlsTemporarily()
                        runCatching { sourcesFocusRequester.requestFocus() }
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                if (showEpisodePicker) {
                    if (keyCode == AndroidKeyEvent.KEYCODE_BACK) {
                        showEpisodePicker = false
                        engine.showControlsTemporarily()
                        runCatching { episodesFocusRequester.requestFocus() }
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                if (showTrackPicker) {
                    if (keyCode == AndroidKeyEvent.KEYCODE_BACK) {
                        showTrackPicker = false
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                if (audioPlaybackError != null) {
                    return@onPreviewKeyEvent false
                }

                when (keyCode) {
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    AndroidKeyEvent.KEYCODE_SPACE -> {
                        engine.togglePlayPause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        engine.play()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        engine.pause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        engine.skipBy(10.0, showFlash = true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        engine.skipBy(-10.0, showFlash = true)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_CAPTIONS -> {
                        engine.showControlsTemporarily(keepVisibleIfPaused = true)
                        trackPickerInitialTab = 0
                        showTrackPicker = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> {
                        engine.showControlsTemporarily(keepVisibleIfPaused = true)
                        trackPickerInitialTab = 1
                        showTrackPicker = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls && isRootFocused) {
                            engine.skipBy(-10.0, showFlash = true)
                            true
                        } else {
                            engine.resetAutoHideTimerIfNeeded()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls && isRootFocused) {
                            engine.skipBy(10.0, showFlash = true)
                            true
                        } else {
                            engine.resetAutoHideTimerIfNeeded()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP,
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!showControls && isRootFocused) {
                            engine.showControlsTemporarily()
                            true
                        } else {
                            engine.resetAutoHideTimerIfNeeded()
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (!showControls && isRootFocused) {
                            engine.togglePlayPause()
                            true
                        } else {
                            engine.resetAutoHideTimerIfNeeded()
                            false
                        }
                    }
                    else -> false
                }
            }
            .onFocusChanged { isRootFocused = it.isFocused }
            .focusRequester(rootFocusRequester)
            .focusable()
    ) {
        var mountedAssHandler by remember { mutableStateOf<Any?>(null) }
        // Native Media3 ExoPlayer Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    isClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setKeepContentOnPlayerReset(true)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    subtitleView?.let { subView ->
                        subView.setStyle(subtitleStyleConfig.toCaptionStyleCompat())
                        subView.setFractionalTextSize(
                            SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * (subtitleStyleConfig.fontSizePercent / 100f)
                        )
                        subView.setBottomPaddingFraction(0.02f)
                    }
                    player = engine.exoPlayer
                }
            },
            update = { view ->
                if (view.player !== engine.exoPlayer) {
                    view.player = engine.exoPlayer
                }
                val currentOverlayTag = "cinevault_libass_overlay"
                if (mountedAssHandler !== engine.assHandler) {
                    view.overlayFrameLayout?.let { overlay ->
                        for (i in overlay.childCount - 1 downTo 0) {
                            if (overlay.getChildAt(i).tag == currentOverlayTag) {
                                overlay.removeViewAt(i)
                            }
                        }
                        if (engine.usesLibassOverlay) {
                            engine.assHandler?.let { handler ->
                                val assView = AssMediaBridge.createSubtitleView(view.context, handler)
                                if (assView != null) {
                                    assView.tag = currentOverlayTag
                                    assView.isClickable = false
                                    assView.isFocusable = false
                                    overlay.addView(
                                        assView,
                                        ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                }
                            }
                        }
                    }
                    mountedAssHandler = engine.assHandler
                }
                view.resizeMode = if (isZoomedFill) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                val isTV = !isMobile
                val density = view.resources.displayMetrics.density
                val viewportHeightPx = view.height.takeIf { it > 0 }
                    ?: view.resources.displayMetrics.heightPixels

                // Apply custom subtitle appearance, size, and vertical position (lower <-> upper)
                view.subtitleView?.let { subView ->
                    subView.setStyle(subtitleStyleConfig.toCaptionStyleCompat())
                    subView.setFractionalTextSize(
                        SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * (subtitleStyleConfig.fontSizePercent / 100f)
                    )
                    subView.setBottomPaddingFraction(0.02f)
                    val sidePadPx = (16 * density).toInt()
                    val userBottomPx = ((subtitleStyleConfig.verticalPositionPercent
                        .coerceIn(
                            SubtitleStyleConfig.MIN_VERTICAL_POSITION_PERCENT,
                            SubtitleStyleConfig.MAX_VERTICAL_POSITION_PERCENT
                        ) / 100f) * viewportHeightPx).toInt()
                    val controlsMinBottomPx = if (showControls) {
                        ((if (isTV) 155 else 135) * density).toInt()
                    } else {
                        0
                    }
                    val effectiveBottomPx = maxOf(userBottomPx, controlsMinBottomPx)
                    subView.setPadding(sidePadPx, 0, sidePadPx, effectiveBottomPx)
                }

                // Scale & offset libass overlay when customized
                engine.assHandler?.let { handler ->
                    AssMediaBridge.applyFontScale(handler, subtitleStyleConfig.fontSizePercent / 100f)
                }
                view.overlayFrameLayout?.findViewWithTag<View>(currentOverlayTag)?.let { assView ->
                    val posDelta = subtitleStyleConfig.verticalPositionPercent -
                        SubtitleStyleConfig.DEFAULT_VERTICAL_POSITION_PERCENT
                    assView.translationY = if (posDelta == 0) {
                        0f
                    } else {
                        -(posDelta / 100f) * viewportHeightPx * 0.85f
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Interactive gesture & mouse surface:
        // - Mouse hover/move: reveals HUD and resets auto-hide timer
        // - Mouse scroll wheel: scroll up = seek forward (+10s), scroll down = seek backward (-10s)
        // - Tap/Click: single click toggles controls visibility
        // - Double-tap/Double-click: left third rewinds 10s, right third fast-forwards 10s, center toggles play/pause
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Move -> {
                                    engine.showControlsTemporarily()
                                }
                                PointerEventType.Scroll -> {
                                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (delta < -0.1f) {
                                        engine.skipBy(10.0, showFlash = true)
                                    } else if (delta > 0.1f) {
                                        engine.skipBy(-10.0, showFlash = true)
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(engine) {
                    detectTapGestures(
                        onTap = {
                            if (showControls) {
                                engine.setControlsVisible(false)
                            } else {
                                engine.showControlsTemporarily()
                            }
                        },
                        onDoubleTap = { offset ->
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val relX = offset.x / width
                            when {
                                relX < 0.35f -> engine.skipBy(-10.0, showFlash = true)
                                relX > 0.65f -> engine.skipBy(10.0, showFlash = true)
                                else -> engine.togglePlayPause()
                            }
                        }
                    )
                }
        )

        // Buffering Indicator when HUD is hidden
        if (isBuffering && !showControls) {
            CircularProgressIndicator(
                color = CineAccentRed,
                strokeWidth = 4.dp,
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center)
            )
        }

        // Skip Flash HUD (cumulative -10s / +10s)
        AnimatedVisibility(
            visible = skipFlash != 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (skipFlash < 0) {
                    val rewindLabel = if (skipFlashSeconds < 0) "${skipFlashSeconds}s" else "-10s"
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 72.dp)
                            .clip(CircleShape)
                            .background(CineObsidian.copy(alpha = 0.8f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            .padding(24.dp)
                    ) {
                        Icon(Icons.Default.FastRewind, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(36.dp))
                        Text(rewindLabel, color = CineTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else if (skipFlash > 0) {
                    val forwardLabel = if (skipFlashSeconds > 0) "+${skipFlashSeconds}s" else "+10s"
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 72.dp)
                            .clip(CircleShape)
                            .background(CineObsidian.copy(alpha = 0.8f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            .padding(24.dp)
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(36.dp))
                        Text(forwardLabel, color = CineTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        // Status Toast Banner (e.g. Zoom mode, Track switched, Resumed)
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 32.dp)
        ) {
            statusBanner?.let { banner ->
                Text(
                    text = banner,
                    color = CineTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CineObsidian.copy(alpha = 0.86f))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Netflix-style Player Controls Overlay (Responsive for TV, Mobile Touch, and Mouse)
        AnimatedVisibility(
            visible = showControls && !showTrackPicker && !showEpisodePicker && !showSourcePicker && audioPlaybackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(engine) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                when (event.type) {
                                    PointerEventType.Move -> {
                                        engine.resetAutoHideTimerIfNeeded()
                                    }
                                    PointerEventType.Scroll -> {
                                        val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                        if (delta < -0.1f) {
                                            engine.skipBy(10.0, showFlash = true)
                                        } else if (delta > 0.1f) {
                                            engine.skipBy(-10.0, showFlash = true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(engine) {
                        detectTapGestures(
                            onTap = {
                                engine.setControlsVisible(false)
                            },
                            onDoubleTap = { offset ->
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val relX = offset.x / width
                                when {
                                    relX < 0.35f -> engine.skipBy(-10.0, showFlash = true)
                                    relX > 0.65f -> engine.skipBy(10.0, showFlash = true)
                                    else -> engine.togglePlayPause()
                                }
                            }
                        )
                    }
            ) {
                val isTV = !isMobile
                val isCompact = maxWidth < 640.dp
                val hPad = if (isTV) 48.dp else 20.dp
                val vPad = if (isTV) 26.dp else 14.dp
                val netflixHeader = remember(title, subtitle, isSeries, currentSeason, currentEpisode) {
                    formatNetflixHeaderTitle(title, subtitle, isSeries, currentSeason, currentEpisode)
                }

                // Subtle full-frame dim + top/bottom scrim gradients like Netflix
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.72f),
                                    0.22f to Color.Black.copy(alpha = 0.28f),
                                    0.55f to Color.Black.copy(alpha = 0.30f),
                                    1.0f to Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                // Top Header Bar: utility icon(s) left, centered title, Close X right
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .then(if (isMobile) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier)
                        .padding(horizontal = hPad, vertical = vPad)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        NetflixTransportIconButton(
                            icon = Icons.Default.AspectRatio,
                            contentDescription = if (isZoomedFill) "Zoom: Fill" else "Zoom: Fit",
                            size = if (isCompact) 38.dp else 44.dp,
                            iconSize = if (isCompact) 22.dp else 24.dp,
                            tint = if (isZoomedFill) CineAccentRed else Color.White,
                            onClick = { engine.toggleZoomFill() }
                        )
                        if (isMobile) {
                            NetflixTransportIconButton(
                                icon = Icons.Default.ScreenRotation,
                                contentDescription = "Rotate Screen",
                                size = if (isCompact) 38.dp else 44.dp,
                                iconSize = if (isCompact) 20.dp else 22.dp,
                                tint = if (isLandscapeLocked) CineAccentRed else Color.White,
                                onClick = {
                                    isLandscapeLocked = !isLandscapeLocked
                                    engine.showStatusBanner(if (isLandscapeLocked) "Landscape Locked" else "Auto Rotation")
                                }
                            )
                        }
                    }

                    Text(
                        text = netflixHeader,
                        color = Color.White,
                        fontSize = if (isCompact) 14.sp else 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = if (isMobile) 92.dp else 112.dp)
                            .widthIn(max = 520.dp)
                    )

                    NetflixTransportIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close Player",
                        size = if (isCompact) 40.dp else 46.dp,
                        iconSize = if (isCompact) 26.dp else 28.dp,
                        onClick = { onCloseWithError(null) },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }

                // Vertical Brightness Slider on left edge (mobile/touch only, matching Netflix)
                if (isMobile) {
                    NetflixBrightnessSlider(
                        brightness = brightness,
                        sliderHeight = if (isCompact) 118.dp else 148.dp,
                        onBrightnessChange = { next ->
                            didAdjustBrightness = true
                            brightness = next
                            engine.resetAutoHideTimerIfNeeded()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .displayCutoutPadding()
                            .padding(start = hPad)
                    )
                }

                // Center Transport Buttons: -10s | Play/Pause | +10s (open white Netflix glyphs)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 40.dp else 88.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    NetflixTransportIconButton(
                        icon = Icons.Default.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        size = if (isCompact) 54.dp else 64.dp,
                        iconSize = if (isCompact) 40.dp else 46.dp,
                        onClick = { engine.skipBy(-10.0, showFlash = true) }
                    )

                    PlayPauseHeroButton(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        buttonSize = if (isCompact) 72.dp else 88.dp,
                        focusRequester = playPauseFocusRequester,
                        onClick = { engine.togglePlayPause() }
                    )

                    NetflixTransportIconButton(
                        icon = Icons.Default.Forward10,
                        contentDescription = "Forward 10 seconds",
                        size = if (isCompact) 54.dp else 64.dp,
                        iconSize = if (isCompact) 40.dp else 46.dp,
                        onClick = { engine.skipBy(10.0, showFlash = true) }
                    )
                }

                // Bottom Red Scrubber + Remaining Time + Centered Netflix Action Strip (no Lock)
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .then(if (isMobile) Modifier.navigationBarsPadding().displayCutoutPadding() else Modifier)
                        .padding(horizontal = hPad, vertical = vPad)
                ) {
                    TVSeekBarSection(
                        currentTime = currentTime,
                        duration = duration,
                        isPlaying = isPlaying,
                        playbackSpeed = playbackSpeed,
                        isCompact = isCompact,
                        onSeekDelta = { delta -> engine.skipBy(delta, showFlash = false) },
                        onSeekToSeconds = { sec -> engine.seekToSeconds(sec, revealControls = true) },
                        onUserInteraction = { engine.resetAutoHideTimerIfNeeded() },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 28.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "action_speed") {
                            NetflixActionButton(
                                text = "Speed (${formatPlaybackSpeed(playbackSpeed)})",
                                icon = Icons.Default.Speed,
                                isHighlighted = kotlin.math.abs(playbackSpeed - 1.0f) >= 0.05f,
                                isCompact = isCompact,
                                onClick = { engine.cyclePlaybackSpeed() }
                            )
                        }

                        if (canOpenSourcePicker) {
                            item(key = "action_sources") {
                                NetflixActionButton(
                                    text = "Sources",
                                    icon = Icons.Default.Layers,
                                    isCompact = isCompact,
                                    onClick = { showSourcePicker = true },
                                    modifier = Modifier.focusRequester(sourcesFocusRequester)
                                )
                            }
                        }

                        if (canOpenEpisodePicker) {
                            item(key = "action_episodes") {
                                NetflixActionButton(
                                    text = "Episodes",
                                    icon = Icons.Default.VideoLibrary,
                                    isCompact = isCompact,
                                    onClick = {
                                        onSelectDrawerSeason?.invoke(currentSeason)
                                        showEpisodePicker = true
                                    },
                                    modifier = Modifier.focusRequester(episodesFocusRequester)
                                )
                            }
                        }

                        item(key = "action_audio_subs") {
                            NetflixActionButton(
                                text = "Audio & Subtitles",
                                icon = Icons.Default.ClosedCaption,
                                isHighlighted = hasSelectedSubtitle,
                                isCompact = isCompact,
                                onClick = {
                                    trackPickerInitialTab = 0
                                    showTrackPicker = true
                                },
                                modifier = Modifier.focusRequester(audioSubsFocusRequester)
                            )
                        }

                        if (onPlayNextEpisode != null && nextEpisodeLabel != null) {
                            item(key = "action_next_ep") {
                                NetflixActionButton(
                                    text = "Next Episode",
                                    icon = Icons.Default.SkipNext,
                                    isCompact = isCompact,
                                    onClick = { engine.triggerNextEpisodeNow() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Skip Intro & Up Next Credits Floating Action Prompts
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (isMobile) Modifier.navigationBarsPadding().displayCutoutPadding() else Modifier)
                .padding(
                    end = if (isMobile) 16.dp else 42.dp,
                    bottom = if (showControls) (if (isMobile) 144.dp else 124.dp) else 28.dp
                )
        ) {
            AnimatedVisibility(
                visible = shouldShowSkipIntro,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180))
            ) {
                CineTVButton(
                    text = "Skip Intro",
                    icon = Icons.Default.SkipNext,
                    isPrimary = true,
                    onClick = { engine.skipIntro() }
                )
            }

            AnimatedVisibility(
                visible = showUpNextCard,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(180))
            ) {
                UpNextTVCard(
                    label = nextEpisodeLabel ?: "",
                    stillUrl = nextEpisodeStillUrl,
                    overview = nextEpisodeOverview,
                    countdown = nextEpCountdown ?: 0,
                    totalCountdown = nextEpCountdownTotal,
                    isCompact = isMobile,
                    playNowFocusRequester = upNextPlayFocusRequester,
                    onPlayNow = { engine.triggerNextEpisodeNow() },
                    onCancel = {
                        engine.cancelNextEpisodeAutoPlay()
                        if (!showControls) {
                            runCatching { rootFocusRequester.requestFocus() }
                        }
                    }
                )
            }
        }

        // Loading indicator while switching episodes from the in-player drawer
        if (!switchingEpisodeLabel.isNullOrBlank()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineObsidian.copy(alpha = 0.94f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    CircularProgressIndicator(
                        color = CineAccentRed,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = switchingEpisodeLabel,
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Audio Playback Error Recovery Overlay
        audioPlaybackError?.let { audioErr ->
            if (!showTrackPicker && !showEpisodePicker && !showSourcePicker) {
                AudioPlaybackErrorOverlay(
                    error = audioErr,
                    currentTimeSeconds = currentTime,
                    currentDecoderMode = audioDecoderMode,
                    passthroughEnabled = audioPassthroughEnabled,
                    canDismiss = engine.canDismissAudioError(),
                    onSwitchDecoderMode = { mode ->
                        reloadWithAudioSettings(mode, audioPassthroughEnabled)
                    },
                    onDisablePassthrough = {
                        reloadWithAudioSettings(audioDecoderMode, false)
                    },
                    onPickAnotherTrack = {
                        trackPickerInitialTab = 1
                        showTrackPicker = true
                    },
                    onRetry = { engine.retryAudioPlayback() },
                    onDismissOrClose = {
                        if (engine.canDismissAudioError()) {
                            engine.dismissAudioError()
                        } else {
                            onCloseWithError(null)
                        }
                    }
                )
            }
        }

        // Audio Track & Subtitle Language Switcher Dialog (Side Sheet / Modal)
        if (showTrackPicker) {
            AudioSubtitleSwitcherDialog(
                engine = engine,
                initialTab = trackPickerInitialTab,
                currentDecoderMode = audioDecoderMode,
                subtitleSettings = subtitleSettings,
                subtitleStyleConfig = subtitleStyleConfig,
                preferredSubLanguages = preferredSubLanguages,
                subtitlesOffByDefault = subtitlesOffByDefault,
                onlyShowPreferredSubtitles = onlyShowPreferredSubtitles,
                isLoadingExternalSubtitlesList = isLoadingExternalSubtitlesList,
                onRefreshExternalSubtitles = onRefreshExternalSubtitles,
                onSelectDecoderMode = { mode ->
                    reloadWithAudioSettings(mode, audioPassthroughEnabled)
                },
                onDismiss = {
                    showTrackPicker = false
                    if (engine.audioPlaybackError.value == null) {
                        engine.showControlsTemporarily()
                        runCatching { audioSubsFocusRequester.requestFocus() }
                    }
                }
            )
        }

        // In-player Episodes & Seasons Drawer
        if (showEpisodePicker && canOpenEpisodePicker) {
            EpisodesDrawerDialog(
                seriesTitle = title,
                seasonNumbers = seasonNumbers.ifEmpty { listOf(maxOf(1, currentSeason)) },
                currentSeason = currentSeason,
                currentEpisode = currentEpisode,
                browsingSeason = drawerSeason,
                episodes = drawerEpisodes,
                isLoading = isLoadingDrawerEpisodes,
                onSelectSeason = { season -> onSelectDrawerSeason?.invoke(season) },
                onSelectEpisode = { episode ->
                    showEpisodePicker = false
                    if (episode.seasonNumber != currentSeason || episode.episodeNumber != currentEpisode) {
                        onSelectEpisode?.invoke(episode)
                    } else {
                        engine.showControlsTemporarily()
                        runCatching { episodesFocusRequester.requestFocus() }
                    }
                },
                onDismiss = {
                    showEpisodePicker = false
                    engine.showControlsTemporarily()
                    runCatching { episodesFocusRequester.requestFocus() }
                }
            )
        }

        // In-player Video Sources Drawer
        if (showSourcePicker && canOpenSourcePicker) {
            SourcesDrawerDialog(
                title = title,
                sources = availableSources,
                activeSourceUrl = streamUrl,
                isLoading = isLoadingSources,
                onSelectSource = { selected ->
                    showSourcePicker = false
                    val posSeconds = engine.currentPositionMs() / 1000.0
                    if (selected.url != null && selected.url != streamUrl) {
                        onSelectSource?.invoke(selected, posSeconds)
                    } else {
                        engine.showControlsTemporarily()
                        runCatching { sourcesFocusRequester.requestFocus() }
                    }
                },
                onDismiss = {
                    showSourcePicker = false
                    engine.showControlsTemporarily()
                    runCatching { sourcesFocusRequester.requestFocus() }
                }
            )
        }
    }
}

private fun readInitialWindowBrightness(context: Context): Float {
    val windowAttr = (context as? Activity)?.window?.attributes?.screenBrightness ?: -1f
    if (windowAttr in 0f..1f) return windowAttr.coerceIn(0.05f, 1f)
    return runCatching {
        val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        (sys / 255f).coerceIn(0.05f, 1f)
    }.getOrDefault(0.7f)
}

private fun formatNetflixHeaderTitle(
    title: String,
    subtitle: String?,
    isSeries: Boolean,
    currentSeason: Int,
    currentEpisode: Int
): String {
    if (isSeries && !subtitle.isNullOrBlank()) {
        val epName = subtitle.substringAfter(" · ", missingDelimiterValue = "").trim()
        return if (epName.isNotEmpty()) {
            "S$currentSeason:E$currentEpisode \u201C$epName\u201D"
        } else {
            "$title \u00B7 $subtitle"
        }
    }
    return if (!subtitle.isNullOrBlank()) "$title ($subtitle)" else title
}

@Composable
private fun NetflixTransportIconButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    tint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    CineInteractiveSurface(
        onClick = onClick,
        shape = CircleShape,
        containerColor = Color.Transparent,
        focusedContainerColor = Color.White.copy(alpha = 0.16f),
        borderWidth = if (isFocused) 2.dp else 0.dp,
        borderColor = if (isFocused) Color.White else Color.Transparent,
        glowColor = Color.White,
        focusedScale = 1.08f,
        focusedElevation = 0.dp,
        restingElevation = 0.dp,
        isCircle = true,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun NetflixActionButton(
    text: String,
    icon: ImageVector,
    isHighlighted: Boolean = false,
    isCompact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    CineInteractiveSurface(
        onClick = onClick,
        shape = shape,
        containerColor = Color.Transparent,
        focusedContainerColor = Color.White.copy(alpha = 0.16f),
        borderWidth = if (isFocused) 1.5.dp else 0.dp,
        borderColor = if (isFocused) Color.White else Color.Transparent,
        glowColor = Color.White,
        focusedScale = 1.05f,
        focusedElevation = 0.dp,
        restingElevation = 0.dp,
        cornerRadius = 8.dp,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = if (isHighlighted && !isFocused) CineAccentRed else Color.White,
                modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
            )
            Text(
                text = text,
                color = Color.White,
                fontSize = if (isCompact) 12.sp else 14.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NetflixBrightnessSlider(
    brightness: Float,
    sliderHeight: Dp,
    onBrightnessChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val trackHeightPx = remember(sliderHeight, density) {
        with(density) { sliderHeight.toPx().coerceAtLeast(1f) }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.WbSunny,
            contentDescription = "Brightness",
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .width(34.dp)
                .height(sliderHeight)
                .pointerInput(trackHeightPx) {
                    detectTapGestures { offset ->
                        val next = (1f - (offset.y / trackHeightPx)).coerceIn(0.05f, 1f)
                        onBrightnessChange(next)
                    }
                }
                .pointerInput(trackHeightPx) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val next = (1f - (change.position.y / trackHeightPx)).coerceIn(0.05f, 1f)
                        onBrightnessChange(next)
                    }
                }
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(brightness.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
private fun PlayPauseHeroButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    buttonSize: Dp = 88.dp,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    CineInteractiveSurface(
        onClick = onClick,
        shape = CircleShape,
        containerColor = Color.Transparent,
        focusedContainerColor = Color.White.copy(alpha = 0.16f),
        borderWidth = if (isFocused) 2.5.dp else 0.dp,
        borderColor = if (isFocused) Color.White else Color.Transparent,
        glowColor = Color.White,
        focusedScale = 1.08f,
        focusedElevation = 0.dp,
        restingElevation = 0.dp,
        isCircle = true,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = Modifier
            .size(buttonSize)
            .focusRequester(focusRequester)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isBuffering) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.5.dp, modifier = Modifier.size(buttonSize * 0.48f))
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(buttonSize * 0.68f)
                )
            }
        }
    }
}

@Composable
private fun TVSeekBarSection(
    currentTime: Double,
    duration: Double,
    isPlaying: Boolean,
    playbackSpeed: Float,
    isCompact: Boolean,
    onSeekDelta: (Double) -> Unit,
    onSeekToSeconds: (Double) -> Unit,
    onUserInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var barFocused by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableIntStateOf(1) }

    val playbackFraction = if (duration > 0.0) (currentTime / duration).toFloat().coerceIn(0f, 1f) else 0f
    val activeFraction = if (isDragging) dragFraction else playbackFraction
    val shownTime = if (isDragging && duration > 0.0) dragFraction * duration else currentTime
    val remainingTime = if (duration > 0.0) (duration - shownTime).coerceAtLeast(0.0) else 0.0
    val endsAtBucket = ((remainingTime / playbackSpeed.coerceAtLeast(0.5f)) / 15.0).toInt()
    val endsAtLabel = remember(duration > 0.0, endsAtBucket, isDragging) {
        if (duration <= 0.0) null
        else {
            val remainingMs = ((remainingTime / playbackSpeed.coerceAtLeast(0.5f)) * 1000.0).toLong()
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            fmt.format(Date(System.currentTimeMillis() + remainingMs))
        }
    }

    val barHeight by animateDpAsState(
        targetValue = if (barFocused || isDragging || isHovered) 5.dp else 3.dp,
        animationSpec = tween(durationMillis = 160),
        label = "seekBarHeight"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (barFocused || isDragging || isHovered) 20.dp else 16.dp,
        animationSpec = tween(durationMillis = 140),
        label = "seekThumbSize"
    )
    val thumbRadiusPx = with(LocalDensity.current) { (thumbSize / 2).toPx() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (duration > 0.0) {
            Text(
                text = formatMediaTime(shownTime),
                color = Color.White.copy(alpha = 0.85f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = if (isCompact) 11.sp else 13.sp
            )
        }

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Enter, PointerEventType.Move -> {
                                    isHovered = true
                                    onUserInteraction()
                                }
                                PointerEventType.Exit -> {
                                    isHovered = false
                                }
                                PointerEventType.Scroll -> {
                                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (delta < -0.1f) {
                                        onSeekDelta(5.0)
                                    } else if (delta > 0.1f) {
                                        onSeekDelta(-5.0)
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(duration) {
                    if (duration <= 0.0) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (down.position.x / width).coerceIn(0f, 1f)
                        isDragging = true
                        dragFraction = frac
                        onSeekToSeconds(frac * duration)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUp()) {
                                change.consume()
                                val upFrac = (change.position.x / width).coerceIn(0f, 1f)
                                dragFraction = upFrac
                                onSeekToSeconds(upFrac * duration)
                                isDragging = false
                                break
                            }
                            if (change.isConsumed) break
                            change.consume()
                            val moveFrac = (change.position.x / width).coerceIn(0f, 1f)
                            dragFraction = moveFrac
                            onSeekToSeconds(moveFrac * duration)
                        }
                        isDragging = false
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || duration <= 0.0) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            onSeekDelta(-15.0)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onSeekDelta(15.0)
                            true
                        }
                        else -> false
                    }
                }
                .onFocusChanged { barFocused = it.isFocused }
                .focusable()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .tvFocusHighlight(
                        isFocused = barFocused,
                        shape = RoundedCornerShape(50),
                        glowColor = CineAccentRed,
                        focusedScale = 1.01f,
                        focusedElevation = 0.dp,
                        restingElevation = 0.dp,
                        isPill = true,
                        pulseGlow = false
                    )
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(activeFraction)
                        .clip(RoundedCornerShape(50))
                        .background(CineAccentRed)
                )
            }

            if (duration > 0.0) {
                val xPx = (barWidthPx * activeFraction - thumbRadiusPx)
                    .coerceIn(0f, (barWidthPx - thumbRadiusPx * 2f).coerceAtLeast(0f))
                Box(
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), 0) }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(CineAccentRed)
                        .border(
                            width = if (barFocused) 2.dp else 0.dp,
                            color = if (barFocused) Color.White else Color.Transparent,
                            shape = CircleShape
                        )
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (duration > 0.0) "-${formatMediaTime(remainingTime)}" else if (isPlaying) "LIVE" else "--:--",
                color = if (duration <= 0.0 && isPlaying) CineAccentRed else Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = if (isCompact) 11.sp else 13.sp
            )
            if (endsAtLabel != null && !isCompact) {
                Text(
                    text = "Ends $endsAtLabel",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun UpNextTVCard(
    label: String,
    stillUrl: String?,
    overview: String?,
    countdown: Int,
    totalCountdown: Int,
    isCompact: Boolean,
    playNowFocusRequester: FocusRequester,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val safeTotal = totalCountdown.coerceAtLeast(1).toFloat()
    val rawProgress = ((safeTotal - countdown.coerceAtLeast(0)) / safeTotal).coerceIn(0.04f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 850, easing = LinearEasing),
        label = "upNextProgress"
    )
    var isPlayFocused by remember { mutableStateOf(false) }
    var isCancelFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = if (isCompact) 316.dp else 432.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xF2141416))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Netflix Red Countdown Sweep Bar along top edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress)
                    .background(CineAccentRed)
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(if (isCompact) 12.dp else 16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(if (isCompact) 96.dp else 138.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CineSurface)
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                ) {
                    if (!stillUrl.isNullOrBlank()) {
                        val painter = rememberAsyncImagePainter(
                            model = ImageRequest.Builder(context)
                                .data(stillUrl)
                                .crossfade(true)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .scale(Scale.FILL)
                                .build()
                        )
                        Image(
                            painter = painter,
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
                                )
                            )
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (isCompact) 26.dp else 32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "NEXT EPISODE",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "in ${countdown}s",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CineAccentRed)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = if (isCompact) 13.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!isCompact && !overview.isNullOrBlank()) {
                        Text(
                            text = overview,
                            color = CineTextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CineInteractiveSurface(
                    onClick = onPlayNow,
                    shape = RoundedCornerShape(8.dp),
                    containerColor = Color.White,
                    focusedContainerColor = Color.White,
                    borderWidth = if (isPlayFocused) 2.5.dp else 0.dp,
                    borderColor = if (isPlayFocused) CineAccentRed else Color.Transparent,
                    glowColor = CineAccentRed,
                    focusedScale = 1.04f,
                    focusedElevation = 12.dp,
                    restingElevation = 2.dp,
                    cornerRadius = 8.dp,
                    pulseGlow = false,
                    onFocusStateChange = { isPlayFocused = it },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(playNowFocusRequester)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = if (isCompact) 9.dp else 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = CineObsidian,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Next Episode",
                            color = CineObsidian,
                            fontSize = if (isCompact) 13.sp else 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                CineInteractiveSurface(
                    onClick = onCancel,
                    shape = RoundedCornerShape(8.dp),
                    containerColor = Color(0xFF28282C),
                    focusedContainerColor = Color(0xFF3A3A40),
                    borderWidth = if (isCancelFocused) 2.dp else 1.dp,
                    borderColor = if (isCancelFocused) Color.White else Color.White.copy(alpha = 0.24f),
                    glowColor = Color.White,
                    focusedScale = 1.04f,
                    focusedElevation = 8.dp,
                    restingElevation = 0.dp,
                    cornerRadius = 8.dp,
                    pulseGlow = false,
                    onFocusStateChange = { isCancelFocused = it },
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = if (isCompact) 9.dp else 11.dp)
                    ) {
                        Text(
                            text = "Watch Credits",
                            color = Color.White,
                            fontSize = if (isCompact) 13.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioSubtitleSwitcherDialog(
    engine: CineVaultExoEngine,
    initialTab: Int = 0,
    currentDecoderMode: AudioDecoderMode,
    subtitleSettings: SubtitleSettingsStore,
    subtitleStyleConfig: SubtitleStyleConfig,
    preferredSubLanguages: List<String> = emptyList(),
    subtitlesOffByDefault: Boolean = false,
    onlyShowPreferredSubtitles: Boolean = false,
    isLoadingExternalSubtitlesList: Boolean = false,
    onRefreshExternalSubtitles: (() -> Unit)? = null,
    onSelectDecoderMode: (AudioDecoderMode) -> Unit,
    onDismiss: () -> Unit
) {
    val audioTracks by engine.audioTracks.collectAsState()
    val subtitleTracks by engine.subtitleTracks.collectAsState()
    val externalSubtitles by engine.externalSubtitles.collectAsState()
    val hasSelectedSubtitle by engine.hasSelectedSubtitle.collectAsState()
    val selectedExternalId by engine.selectedExternalSubtitleId.collectAsState()
    val isLoadingExternalSubtitle by engine.isLoadingExternalSubtitle.collectAsState()
    val isSoftwareAudioDecoder by engine.isSoftwareAudioDecoder.collectAsState()
    val isFfmpegAudioDecoder by engine.isFfmpegAudioDecoder.collectAsState()
    val ffmpegAvailable = remember { isFfmpegExtensionAvailable() }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) } // 0 = Subtitles, 1 = Audio
    var showAllLanguagesOverride by remember { mutableStateOf(false) }

    val isPreferredFilterEnabled = onlyShowPreferredSubtitles && preferredSubLanguages.isNotEmpty()
    val applyPreferredFilter = isPreferredFilterEnabled && !showAllLanguagesOverride

    val visibleEmbeddedSubtitles = remember(subtitleTracks, preferredSubLanguages, applyPreferredFilter) {
        val sorted = if (preferredSubLanguages.isEmpty()) {
            subtitleTracks
        } else {
            subtitleTracks.sortedBy { track ->
                val lang = track.languageCode?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                    ?: track.languageName
                SubtitleLanguageHelper.preferredRank(lang, preferredSubLanguages)
            }
        }
        if (applyPreferredFilter) {
            sorted.filter { track ->
                val lang = track.languageCode?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                    ?: track.languageName
                SubtitleLanguageHelper.matchesPreferred(lang, preferredSubLanguages)
            }
        } else {
            sorted
        }
    }

    val sortedExternalSubtitles = remember(externalSubtitles, preferredSubLanguages, applyPreferredFilter) {
        val sorted = if (preferredSubLanguages.isEmpty()) {
            externalSubtitles
        } else {
            externalSubtitles.sortedBy { sub ->
                SubtitleLanguageHelper.preferredRank(sub.language, preferredSubLanguages)
            }
        }
        if (applyPreferredFilter) {
            sorted.filter { sub ->
                SubtitleLanguageHelper.matchesPreferred(sub.language, preferredSubLanguages)
            }
        } else {
            sorted
        }
    }

    val hiddenEmbeddedCount = (subtitleTracks.size - visibleEmbeddedSubtitles.size).coerceAtLeast(0)
    val hiddenExternalCount = (externalSubtitles.size - sortedExternalSubtitles.size).coerceAtLeast(0)
    val totalHiddenCount = hiddenEmbeddedCount + hiddenExternalCount

    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    BackHandler {
        onDismiss()
    }

    BoxWithConstraints(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        val isNarrow = maxWidth < 600.dp
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .fillMaxHeight()
                .background(Color(0xE8181818))
                .border(1.dp, Color.White.copy(alpha = 0.12f))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(if (isNarrow) 16.dp else 24.dp)
        ) {
            // Panel Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = CineAccentRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Tracks & Subtitles",
                        color = CineTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                CineTVButton(
                    text = "Done",
                    isPrimary = true,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(firstFocus)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtitle vs Audio vs Style Tabs
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val totalSubCount = visibleEmbeddedSubtitles.size + sortedExternalSubtitles.size
                CineChip(
                    text = if (totalSubCount > 0) "Subtitles ($totalSubCount)" else "Subtitles",
                    isSelected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                CineChip(
                    text = "Audio (${audioTracks.size})",
                    isSelected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
                CineChip(
                    text = "Style",
                    isSelected = selectedTab == 2,
                    onClick = { selectedTab = 2 }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollable List of Tracks
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (selectedTab == 0) {
                    item(key = "sub_pref_banner", contentType = "sub_pref_banner") {
                        val prefText = when {
                            preferredSubLanguages.isNotEmpty() && applyPreferredFilter && totalHiddenCount > 0 ->
                                "Preferred only: ${preferredSubLanguages.joinToString(" → ") { SubtitleLanguageHelper.displayName(it) }} ($totalHiddenCount hidden)"
                            preferredSubLanguages.isNotEmpty() && isPreferredFilterEnabled && showAllLanguagesOverride ->
                                "Showing all languages (Preferred: ${preferredSubLanguages.joinToString(" → ") { SubtitleLanguageHelper.displayName(it) }})"
                            preferredSubLanguages.isNotEmpty() ->
                                "Preferred: ${preferredSubLanguages.joinToString(" → ") { SubtitleLanguageHelper.displayName(it) }}"
                            subtitlesOffByDefault -> "Default: Subtitles Off (change in Settings)"
                            else -> "Default: Remember last selected"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CineCard)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = prefText,
                                color = CineTextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPreferredFilterEnabled && (totalHiddenCount > 0 || showAllLanguagesOverride)) {
                                CineChip(
                                    text = if (showAllLanguagesOverride) "Preferred Only" else "Show All",
                                    isSelected = showAllLanguagesOverride,
                                    onClick = { showAllLanguagesOverride = !showAllLanguagesOverride }
                                )
                            }
                        }
                    }

                    // Option 1: Off (first option for subtitles)
                    item(key = "sub_off", contentType = "subtitle_track") {
                        TrackRowItem(
                            title = "Off",
                            subtitle = "Disable subtitles",
                            isSelected = !hasSelectedSubtitle,
                            onClick = { engine.selectSubtitleTrack(null) }
                        )
                    }

                    if (visibleEmbeddedSubtitles.isNotEmpty()) {
                        item(key = "embedded_sub_header", contentType = "track_section_header") {
                            Text(
                                text = "EMBEDDED SUBTITLES",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(visibleEmbeddedSubtitles, key = { it.id }, contentType = { "subtitle_track" }) { track ->
                            TrackRowItem(
                                title = track.displayName,
                                subtitle = track.detailBadge,
                                isSelected = track.isSelected,
                                onClick = { engine.selectSubtitleTrack(track) }
                            )
                        }
                    }

                    item(key = "addon_sub_header", contentType = "track_section_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = "EXTERNAL SUBTITLES (ADDONS)",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (onRefreshExternalSubtitles != null) {
                                CineTVIconButton(
                                    icon = Icons.Default.Refresh,
                                    contentDescription = "Refresh external subtitles",
                                    size = 32.dp,
                                    iconSize = 16.dp,
                                    onClick = onRefreshExternalSubtitles
                                )
                            }
                        }
                    }

                    if (isLoadingExternalSubtitlesList && sortedExternalSubtitles.isEmpty()) {
                        item(key = "addon_sub_loading", contentType = "track_empty") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CineCard)
                                    .padding(14.dp)
                            ) {
                                CircularProgressIndicator(color = CineAccentRed, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Text("Searching Stremio subtitle addons…", color = CineTextSecondary, fontSize = 13.sp)
                            }
                        }
                    } else if (sortedExternalSubtitles.isEmpty()) {
                        item(key = "addon_sub_empty", contentType = "track_empty") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CineCard)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = if (applyPreferredFilter && hiddenExternalCount > 0) {
                                        "No external subtitles match your preferred language(s)."
                                    } else {
                                        "No external subtitles found for this title."
                                    },
                                    color = CineTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (applyPreferredFilter && hiddenExternalCount > 0) {
                                        "$hiddenExternalCount subtitle(s) in other languages hidden by Settings. Tap Show All above to view them."
                                    } else {
                                        "Install subtitle Stremio addons (such as SubSource) in Settings → Addons & API."
                                    },
                                    color = CineTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = sortedExternalSubtitles,
                            key = { idx, sub -> "ext-$idx-${sub.id}" },
                            contentType = { _, _ -> "external_subtitle_track" }
                        ) { _, sub ->
                            val isSelectedExt = selectedExternalId == sub.id
                            val isPreferred = preferredSubLanguages.isNotEmpty() &&
                                SubtitleLanguageHelper.preferredRank(sub.language, preferredSubLanguages) < preferredSubLanguages.size
                            val detailParts = buildList {
                                if (isPreferred) add("Preferred")
                                sub.label?.takeIf { it.isNotBlank() }?.let { add(it) }
                                add(sub.addonName)
                            }
                            TrackRowItem(
                                title = SubtitleLanguageHelper.displayName(sub.language),
                                subtitle = detailParts.joinToString(" · "),
                                isSelected = isSelectedExt,
                                isExternal = true,
                                isLoading = isSelectedExt && isLoadingExternalSubtitle,
                                onClick = { engine.loadExternalSubtitle(sub) }
                            )
                        }
                    }
                } else if (selectedTab == 1) {
                    if (isSoftwareAudioDecoder) {
                        item(key = "sw_decoder_notice", contentType = "decoder_notice") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CineAccentRed.copy(alpha = 0.14f))
                                    .border(1.dp, CineAccentRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = CineAccentRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isFfmpegAudioDecoder) {
                                        "Playing with FFmpeg software decoder"
                                    } else {
                                        "Playing with software audio decoder"
                                    },
                                    color = CineTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else if (!ffmpegAvailable && currentDecoderMode == AudioDecoderMode.SOFTWARE_FIRST) {
                        item(key = "ffmpeg_missing_notice", contentType = "decoder_notice") {
                            Text(
                                text = "FFmpeg decoder extension is not bundled in this build; using device decoder.",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CineCard)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    if (audioTracks.isEmpty()) {
                        item(key = "default_audio_empty", contentType = "track_empty") {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineCard)
                                    .padding(16.dp)
                            ) {
                                Text("Default stream audio", color = CineTextSecondary, fontSize = 14.sp)
                            }
                        }
                    } else {
                        items(audioTracks, key = { it.id }, contentType = { "audio_track" }) { track ->
                            TrackRowItem(
                                title = track.displayName,
                                subtitle = track.detailBadge,
                                isSelected = track.isSelected,
                                isSupported = track.isSupported,
                                onClick = {
                                    engine.selectAudioTrack(track)
                                    if (!track.isSupported) {
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }

                    item(key = "audio_decoder_mode_section", contentType = "decoder_mode_section") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            Text(
                                text = "AUDIO DECODER",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioDecoderMode.entries.forEach { mode ->
                                    CineChip(
                                        text = mode.shortLabel,
                                        isSelected = currentDecoderMode == mode,
                                        onClick = { onSelectDecoderMode(mode) }
                                    )
                                }
                            }
                            Text(
                                text = "Switching reloads audio at the current position.",
                                color = CineTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    item(key = "style_size_pos", contentType = "subtitle_style") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "TEXT SIZE (${subtitleStyleConfig.fontSizePercent}%)",
                                    color = CineTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!subtitleStyleConfig.isDefault) {
                                    CineChip(
                                        text = "Reset",
                                        isSelected = false,
                                        onClick = { subtitleSettings.resetStyleConfig() }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CineChip(
                                    text = "Smaller −",
                                    isSelected = false,
                                    onClick = { subtitleSettings.setFontSizePercent(subtitleStyleConfig.fontSizePercent - 10) }
                                )
                                CineChip(
                                    text = "100%",
                                    isSelected = subtitleStyleConfig.fontSizePercent == 100,
                                    onClick = { subtitleSettings.setFontSizePercent(100) }
                                )
                                CineChip(
                                    text = "Larger +",
                                    isSelected = false,
                                    onClick = { subtitleSettings.setFontSizePercent(subtitleStyleConfig.fontSizePercent + 10) }
                                )
                            }

                            Text(
                                text = "POSITION (${subtitleStyleConfig.verticalPositionPercent}% from bottom)",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CineChip(
                                    text = "Lower ↓",
                                    isSelected = false,
                                    onClick = { subtitleSettings.setVerticalPositionPercent(subtitleStyleConfig.verticalPositionPercent - 5) }
                                )
                                CineChip(
                                    text = "Upper ↑",
                                    isSelected = false,
                                    onClick = { subtitleSettings.setVerticalPositionPercent(subtitleStyleConfig.verticalPositionPercent + 5) }
                                )
                                listOf(2 to "Low", 6 to "Default", 42 to "Mid", 74 to "Top").forEach { (pos, label) ->
                                    CineChip(
                                        text = label,
                                        isSelected = subtitleStyleConfig.verticalPositionPercent == pos,
                                        onClick = { subtitleSettings.setVerticalPositionPercent(pos) }
                                    )
                                }
                            }

                            Text(
                                text = "TEXT COLOR & OPACITY (${subtitleStyleConfig.textOpacityPercent}%)",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SUBTITLE_TEXT_COLOR_PRESETS.forEach { preset ->
                                    CineChip(
                                        text = preset.label,
                                        isSelected = subtitleStyleConfig.textColorId == preset.id,
                                        onClick = { subtitleSettings.setTextColor(preset.id) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(50, 75, 90, 100).forEach { op ->
                                    CineChip(
                                        text = "$op%",
                                        isSelected = subtitleStyleConfig.textOpacityPercent == op,
                                        onClick = { subtitleSettings.setTextOpacityPercent(op) }
                                    )
                                }
                            }

                            Text(
                                text = "BACKGROUND & OPACITY (${subtitleStyleConfig.backgroundOpacityPercent}%)",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SUBTITLE_BG_COLOR_PRESETS.forEach { preset ->
                                    CineChip(
                                        text = preset.label,
                                        isSelected = subtitleStyleConfig.backgroundColorId == preset.id &&
                                            subtitleStyleConfig.backgroundOpacityPercent > 0,
                                        onClick = { subtitleSettings.setBackgroundColor(preset.id) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0, 25, 55, 75, 90, 100).forEach { op ->
                                    CineChip(
                                        text = if (op == 0) "Off" else "$op%",
                                        isSelected = subtitleStyleConfig.backgroundOpacityPercent == op,
                                        onClick = { subtitleSettings.setBackgroundOpacityPercent(op) }
                                    )
                                }
                            }

                            Text(
                                text = "EDGE & FONT",
                                color = CineTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SubtitleEdgeStyle.entries.forEach { edge ->
                                    CineChip(
                                        text = edge.label,
                                        isSelected = subtitleStyleConfig.edgeStyle == edge,
                                        onClick = { subtitleSettings.setEdgeStyle(edge) }
                                    )
                                }
                                SUBTITLE_EDGE_COLOR_PRESETS.forEach { edgeCol ->
                                    CineChip(
                                        text = "${edgeCol.label} Edge",
                                        isSelected = subtitleStyleConfig.edgeColorId == edgeCol.id,
                                        onClick = { subtitleSettings.setEdgeColor(edgeCol.id) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SubtitleFontOption.entries.forEach { fontOpt ->
                                    CineChip(
                                        text = fontOpt.label,
                                        isSelected = subtitleStyleConfig.fontOption == fontOpt,
                                        onClick = { subtitleSettings.setFontOption(fontOpt) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    isExternal: Boolean = false,
    isLoading: Boolean = false,
    isSupported: Boolean = true,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(8.dp)
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            isSelected -> Color.White.copy(alpha = 0.72f)
            else -> CineBorder
        },
        animationSpec = tween(durationMillis = 160),
        label = "trackRowBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.dp else if (isSelected) 1.5.dp else 1.dp,
        animationSpec = tween(durationMillis = 160),
        label = "trackRowBorderWidth"
    )

    CineInteractiveSurface(
        onClick = onClick,
        shape = rowShape,
        containerColor = if (isSelected) CineAccentRed.copy(alpha = 0.16f) else CineCard,
        focusedContainerColor = if (isSelected) CineAccentRed.copy(alpha = 0.26f) else CineSurface,
        borderWidth = borderWidth,
        borderColor = borderColor,
        glowColor = Color.White,
        focusedScale = 1.02f,
        focusedElevation = 0.dp,
        cornerRadius = 8.dp,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = when {
                        isSelected -> Color.White
                        !isSupported -> CineTextSecondary
                        else -> CineTextPrimary
                    },
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = if (!isSupported) Color(0xFFCF6679) else CineTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isLoading) {
                CircularProgressIndicator(
                    color = CineAccentRed,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = CineAccentRed,
                    modifier = Modifier.size(20.dp)
                )
            } else if (!isSupported) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Unsupported on this device",
                    tint = Color(0xFFCF6679),
                    modifier = Modifier.size(18.dp)
                )
            } else if (isExternal) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "External Subtitle",
                    tint = CineTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioPlaybackErrorOverlay(
    error: AudioPlaybackError,
    currentTimeSeconds: Double,
    currentDecoderMode: AudioDecoderMode,
    passthroughEnabled: Boolean,
    canDismiss: Boolean,
    onSwitchDecoderMode: (AudioDecoderMode) -> Unit,
    onDisablePassthrough: () -> Unit,
    onPickAnotherTrack: () -> Unit,
    onRetry: () -> Unit,
    onDismissOrClose: () -> Unit
) {
    val primaryFocus = remember { FocusRequester() }
    val alternateModes = remember(currentDecoderMode) {
        when (currentDecoderMode) {
            AudioDecoderMode.AUTO -> listOf(AudioDecoderMode.SOFTWARE_FIRST, AudioDecoderMode.DEVICE_ONLY)
            AudioDecoderMode.DEVICE_ONLY -> listOf(AudioDecoderMode.AUTO, AudioDecoderMode.SOFTWARE_FIRST)
            AudioDecoderMode.SOFTWARE_FIRST -> listOf(AudioDecoderMode.AUTO, AudioDecoderMode.DEVICE_ONLY)
        }
    }

    LaunchedEffect(error) {
        runCatching { primaryFocus.requestFocus() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.80f))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(24.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 560.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CineObsidian)
                .border(1.dp, Color(0xFFCF6679).copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFCF6679),
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "Audio track failed to play",
                    color = CineTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = error.message,
                color = CineTextPrimary,
                fontSize = 15.sp,
                lineHeight = 21.sp
            )

            error.failedTrackLabel?.let { trackLabel ->
                Text(
                    text = "Track: $trackLabel",
                    color = CineAccentRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = error.detail,
                color = CineTextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Text(
                text = "Position kept at ${formatMediaTime(currentTimeSeconds)} · Decoder: ${currentDecoderMode.shortLabel} · Passthrough: ${if (passthroughEnabled) "On" else "Off"}",
                color = CineTextSecondary,
                fontSize = 12.sp
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                var assignedFocus = false

                if (error.isAudioTrackError && passthroughEnabled) {
                    assignedFocus = true
                    CineTVButton(
                        text = "Turn Off Passthrough (PCM)",
                        isPrimary = true,
                        onClick = onDisablePassthrough,
                        modifier = Modifier.focusRequester(primaryFocus)
                    )
                }

                alternateModes.forEach { mode ->
                    val isFirst = !assignedFocus
                    if (isFirst) assignedFocus = true
                    CineTVButton(
                        text = "Try ${mode.shortLabel}",
                        isPrimary = isFirst,
                        onClick = { onSwitchDecoderMode(mode) },
                        modifier = if (isFirst) Modifier.focusRequester(primaryFocus) else Modifier
                    )
                }

                CineTVButton(
                    text = "Pick Another Audio Track",
                    icon = Icons.Default.Audiotrack,
                    onClick = onPickAnotherTrack
                )

                if (!canDismiss) {
                    CineTVButton(
                        text = "Retry",
                        icon = Icons.Default.Refresh,
                        onClick = onRetry
                    )
                }

                CineTVButton(
                    text = if (canDismiss) "Keep Watching" else "Close Player",
                    onClick = onDismissOrClose
                )
            }
        }
    }
}

@Composable
private fun EpisodesDrawerDialog(
    seriesTitle: String,
    seasonNumbers: List<Int>,
    currentSeason: Int,
    currentEpisode: Int,
    browsingSeason: Int,
    episodes: List<EpisodeItem>,
    isLoading: Boolean,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (EpisodeItem) -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState()
    val doneFocus = remember { FocusRequester() }
    val playingFocus = remember { FocusRequester() }
    val playingIndex = remember(episodes, currentSeason, currentEpisode) {
        episodes.indexOfFirst { it.seasonNumber == currentSeason && it.episodeNumber == currentEpisode }
    }

    LaunchedEffect(browsingSeason, episodes.size, isLoading) {
        if (isLoading) return@LaunchedEffect
        if (playingIndex >= 0) {
            listState.scrollToItem(playingIndex)
            withFrameNanos { }
            val focused = runCatching {
                playingFocus.requestFocus()
                true
            }.getOrDefault(false)
            if (!focused) {
                runCatching { doneFocus.requestFocus() }
            }
        } else {
            runCatching { doneFocus.requestFocus() }
        }
    }

    BackHandler {
        onDismiss()
    }

    BoxWithConstraints(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        val isNarrow = maxWidth < 600.dp
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .fillMaxHeight()
                .background(Color(0xE8181818))
                .border(1.dp, Color.White.copy(alpha = 0.12f))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(if (isNarrow) 16.dp else 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = CineAccentRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Episodes",
                            color = CineTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = seriesTitle,
                            color = CineTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                CineTVButton(
                    text = "Done",
                    isPrimary = true,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(doneFocus)
                )
            }

            if (seasonNumbers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                CineSeasonDropdown(
                    seasonNumbers = seasonNumbers,
                    selectedSeason = browsingSeason,
                    onSelectSeason = onSelectSeason,
                    isActive = true,
                    accentColor = CineAccentRed
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        CircularProgressIndicator(
                            color = CineAccentRed,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                episodes.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Text(
                            text = "No episodes available for Season $browsingSeason.",
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        itemsIndexed(
                            items = episodes,
                            key = { _, ep -> "drawer_ep_${ep.seasonNumber}_${ep.episodeNumber}" },
                            contentType = { _, _ -> "drawer_episode" }
                        ) { idx, ep ->
                            val isPlayingNow = ep.seasonNumber == currentSeason && ep.episodeNumber == currentEpisode
                            EpisodeDrawerRowItem(
                                episode = ep,
                                isPlayingNow = isPlayingNow,
                                onClick = { onSelectEpisode(ep) },
                                modifier = if (idx == playingIndex) Modifier.focusRequester(playingFocus) else Modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeDrawerRowItem(
    episode: EpisodeItem,
    isPlayingNow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(8.dp)
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            isPlayingNow -> CineAccentRed.copy(alpha = 0.85f)
            else -> CineBorder
        },
        animationSpec = tween(durationMillis = 160),
        label = "episodeRowBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.dp else if (isPlayingNow) 1.5.dp else 1.dp,
        animationSpec = tween(durationMillis = 160),
        label = "episodeRowBorderWidth"
    )
    val thumbUrl = remember(episode.stillPath) {
        episode.stillPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w300$it" }
    }
    val thumbRequest = remember(thumbUrl) {
        thumbUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(320, 180)
                .scale(Scale.FILL)
                .crossfade(false)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
        }
    }

    CineInteractiveSurface(
        onClick = onClick,
        shape = rowShape,
        containerColor = if (isPlayingNow) CineAccentRed.copy(alpha = 0.14f) else CineCard,
        focusedContainerColor = if (isPlayingNow) CineAccentRed.copy(alpha = 0.22f) else CineSurface,
        borderWidth = borderWidth,
        borderColor = borderColor,
        glowColor = Color.White,
        focusedScale = 1.02f,
        focusedElevation = 0.dp,
        cornerRadius = 8.dp,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(106.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CineObsidian)
            ) {
                if (thumbRequest != null) {
                    val painter = rememberAsyncImagePainter(model = thumbRequest)
                    if (painter.state is AsyncImagePainter.State.Error) {
                        Text(
                            text = "E${episode.episodeNumber}",
                            color = CineTextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = episode.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        text = "E${episode.episodeNumber}",
                        color = CineTextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isPlayingNow) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(CineAccentRed)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "PLAYING",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.name}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (isPlayingNow) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.formattedRuntime.isNotEmpty()) {
                    Text(
                        text = episode.formattedRuntime,
                        color = CineTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                if (!episode.overview.isNullOrBlank()) {
                    Text(
                        text = episode.overview,
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcesDrawerDialog(
    title: String,
    sources: List<ParsedStream>,
    activeSourceUrl: String,
    isLoading: Boolean,
    onSelectSource: (ParsedStream) -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState()
    val doneFocus = remember { FocusRequester() }
    val activeFocus = remember { FocusRequester() }
    var selectedRes by remember { mutableStateOf("All") }

    val availableResolutions = remember(sources) {
        val present = sources.mapNotNull { it.resolution }.toSet()
        listOf("4K", "1080p", "720p", "480p").filter { it in present }
    }
    val resOptions = remember(availableResolutions) { listOf("All") + availableResolutions }
    val filteredSources = remember(sources, selectedRes) {
        if (selectedRes == "All") sources else sources.filter { it.resolution == selectedRes }
    }
    val activeIndex = remember(filteredSources, activeSourceUrl) {
        filteredSources.indexOfFirst { it.url == activeSourceUrl }
    }

    LaunchedEffect(selectedRes, filteredSources.size, isLoading) {
        if (isLoading) return@LaunchedEffect
        if (activeIndex >= 0) {
            listState.scrollToItem(activeIndex)
            withFrameNanos { }
            val focused = runCatching {
                activeFocus.requestFocus()
                true
            }.getOrDefault(false)
            if (!focused) {
                runCatching { doneFocus.requestFocus() }
            }
        } else {
            runCatching { doneFocus.requestFocus() }
        }
    }

    BackHandler {
        onDismiss()
    }

    BoxWithConstraints(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        val isNarrow = maxWidth < 600.dp
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .fillMaxHeight()
                .background(Color(0xE8181818))
                .border(1.dp, Color.White.copy(alpha = 0.12f))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(if (isNarrow) 16.dp else 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Sources",
                            color = CineTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isLoading && sources.isEmpty()) "Finding streams…" else "$title · ${sources.size} stream${if (sources.size == 1) "" else "s"}",
                            color = CineTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                CineTVButton(
                    text = "Done",
                    isPrimary = true,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(doneFocus)
                )
            }

            if (availableResolutions.size > 1) {
                Spacer(modifier = Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(resOptions, key = { it }, contentType = { "source_res_chip" }) { res ->
                        CineChip(
                            text = res,
                            isSelected = selectedRes == res,
                            onClick = { selectedRes = res }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading && sources.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                filteredSources.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Text(
                            text = "No direct video sources available.",
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        itemsIndexed(
                            items = filteredSources,
                            key = { idx, stream -> "drawer_src_${idx}_${stream.id}" },
                            contentType = { _, _ -> "drawer_source" }
                        ) { idx, stream ->
                            val isActive = stream.url == activeSourceUrl
                            SourceDrawerRowItem(
                                stream = stream,
                                isPlayingNow = isActive,
                                onClick = { onSelectSource(stream) },
                                modifier = if (idx == activeIndex) Modifier.focusRequester(activeFocus) else Modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceDrawerRowItem(
    stream: ParsedStream,
    isPlayingNow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(8.dp)
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            isPlayingNow -> CineAccentRed.copy(alpha = 0.85f)
            else -> CineBorder
        },
        animationSpec = tween(durationMillis = 160),
        label = "sourceRowBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.dp else if (isPlayingNow) 1.5.dp else 1.dp,
        animationSpec = tween(durationMillis = 160),
        label = "sourceRowBorderWidth"
    )

    CineInteractiveSurface(
        onClick = onClick,
        shape = rowShape,
        containerColor = if (isPlayingNow) CineAccentRed.copy(alpha = 0.14f) else CineCard,
        focusedContainerColor = if (isPlayingNow) CineAccentRed.copy(alpha = 0.22f) else CineSurface,
        borderWidth = borderWidth,
        borderColor = borderColor,
        glowColor = Color.White,
        focusedScale = 1.02f,
        focusedElevation = 0.dp,
        cornerRadius = 8.dp,
        pulseGlow = false,
        onFocusStateChange = { isFocused = it },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isPlayingNow) {
                    Text(
                        text = "PLAYING",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CineAccentRed)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                stream.resolution?.let { res ->
                    Text(
                        text = res,
                        color = CineObsidian,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                stream.codec?.let { codec ->
                    Text(
                        text = codec,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CineObsidian)
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                stream.sizeLabel?.let { size ->
                    Text(
                        text = size,
                        color = CineTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Text(
                text = stream.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (isPlayingNow) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val metaParts = buildList {
                if (stream.addonName.isNotBlank()) add(stream.addonName)
                if (stream.subtitle.isNotBlank() && stream.subtitle != stream.title && stream.subtitle != stream.addonName) {
                    add(stream.subtitle)
                }
                if (stream.audioTags.isNotEmpty()) add(stream.audioTags.joinToString(" · "))
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    color = CineTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


