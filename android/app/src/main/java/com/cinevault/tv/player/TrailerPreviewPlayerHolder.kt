package com.cinevault.tv.player

import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.data.TrailerSource
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Holds ONE shared Media3 ExoPlayer instance and ONE shared YouTubePlayerView instance
 * that move between expanded Home row cards on demand. Never preloads offscreen cards.
 */
@OptIn(UnstableApi::class)
class TrailerPreviewPlayerHolder(
    context: Context,
    private val baseClientProvider: () -> OkHttpClient = { CineVaultApplication.instance.baseOkHttpClient }
) {
    private val appContext = context.applicationContext
    private val audioManager by lazy { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    private val httpClient: OkHttpClient by lazy {
        baseClientProvider().newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private var exoPlayer: ExoPlayer? = null
    private var exoPlayerView: PlayerView? = null

    private var youTubePlayerView: YouTubePlayerView? = null
    private var activeYouTubePlayer: YouTubePlayer? = null
    private var youTubeInitializing = false
    private var pendingYouTubeKey: String? = null
    private var currentYouTubeKey: String? = null
    private var currentMuted = true
    private var currentActiveCardKey: String? = null
    private var currentSource: TrailerSource? = null
    private var isPaused = false
    private var isReleased = false

    private val _isVideoReady = MutableStateFlow(false)
    val isVideoReady: StateFlow<Boolean> = _isVideoReady.asStateFlow()

    private val _hasError = MutableStateFlow(false)
    val hasError: StateFlow<Boolean> = _hasError.asStateFlow()

    private val _activeCardKey = MutableStateFlow<String?>(null)
    val activeCardKey: StateFlow<String?> = _activeCardKey.asStateFlow()

    @Suppress("DEPRECATION")
    private val legacyAudioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            setMuted(true)
        }
    }

    private var audioFocusRequest: Any? = null

    fun play(cardKey: String, source: TrailerSource, muted: Boolean) {
        if (isReleased) return
        if (currentActiveCardKey == cardKey && currentSource == source && !_hasError.value) {
            if (isPaused) {
                resume(cardKey, muted)
            } else {
                setMuted(muted)
            }
            return
        }
        currentActiveCardKey = cardKey
        currentSource = source
        isPaused = false
        _activeCardKey.value = cardKey
        currentMuted = muted
        _hasError.value = false
        _isVideoReady.value = false

        when (source) {
            is TrailerSource.DirectStream -> {
                stopYouTubeOnly()
                playDirectStream(source.url, muted)
            }
            is TrailerSource.YouTube -> {
                stopExoOnly()
                playYouTube(source.videoKey, muted)
            }
        }
    }

    fun getOrCreateExoPlayerView(context: Context): PlayerView {
        val player = ensureExoPlayer()
        val view = exoPlayerView ?: PlayerView(context.applicationContext).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            setShutterBackgroundColor(AndroidColor.TRANSPARENT)
            setKeepContentOnPlayerReset(false)
            this.player = player
        }.also { exoPlayerView = it }
        (view.parent as? ViewGroup)?.removeView(view)
        view.player = player
        return view
    }

    fun getOrCreateYouTubePlayerView(context: Context): YouTubePlayerView {
        val existing = youTubePlayerView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }
        val created = YouTubePlayerView(context).apply {
            enableAutomaticInitialization = false
            setBackgroundColor(AndroidColor.TRANSPARENT)
        }
        youTubePlayerView = created
        initializeYouTubeView(created, context)
        return created
    }

    private fun initializeYouTubeView(view: YouTubePlayerView, context: Context) {
        if (youTubeInitializing || activeYouTubePlayer != null) return
        youTubeInitializing = true
        val options = IFramePlayerOptions.Builder(context.applicationContext)
            .controls(0)
            .autoplay(1)
            .rel(0)
            .ivLoadPolicy(3)
            .build()

        runCatching {
            view.initialize(
                object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        youTubeInitializing = false
                        if (isReleased) return
                        activeYouTubePlayer = youTubePlayer
                        applyYouTubeMuteState(youTubePlayer, currentMuted)
                        val queued = pendingYouTubeKey
                        if (queued != null && currentActiveCardKey != null && !isPaused) {
                            currentYouTubeKey = queued
                            pendingYouTubeKey = null
                            youTubePlayer.loadVideo(queued, 0f)
                        }
                    }

                    override fun onStateChange(
                        youTubePlayer: YouTubePlayer,
                        state: PlayerConstants.PlayerState
                    ) {
                        if (isReleased) return
                        when (state) {
                            PlayerConstants.PlayerState.PLAYING -> {
                                applyYouTubeMuteState(youTubePlayer, currentMuted)
                                if (currentActiveCardKey != null) {
                                    _isVideoReady.value = true
                                }
                            }
                            PlayerConstants.PlayerState.ENDED -> {
                                if (currentActiveCardKey != null) {
                                    youTubePlayer.seekTo(0f)
                                    youTubePlayer.play()
                                }
                            }
                            else -> Unit
                        }
                    }

                    override fun onError(
                        youTubePlayer: YouTubePlayer,
                        error: PlayerConstants.PlayerError
                    ) {
                        youTubeInitializing = false
                        _isVideoReady.value = false
                        _hasError.value = true
                    }
                },
                options
            )
        }.onFailure {
            youTubeInitializing = false
            _hasError.value = true
        }
    }

    private fun ensureExoPlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        // Small buffer for instant card preview with minimal memory footprint
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_500, 6_000, 500, 1_000)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        // Cap resolution and bitrate for low-bandwidth inline previews
        val trackSelector = DefaultTrackSelector(appContext).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(640, 360)
                .setMaxVideoBitrate(900_000)
                .setForceLowestBitrate(true)
                .build()
        }

        val dataSourceFactory = OkHttpDataSource.Factory(httpClient)
            .setUserAgent("CineVaultTV/1.0 (TrailerPreview)")

        val created = ExoPlayer.Builder(appContext)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                false
            )
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY && currentActiveCardKey != null) {
                            _isVideoReady.value = true
                        }
                    }

                    override fun onRenderedFirstFrame() {
                        if (currentActiveCardKey != null) {
                            _isVideoReady.value = true
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        _isVideoReady.value = false
                        _hasError.value = true
                    }
                })
            }
        exoPlayer = created
        return created
    }

    private fun playDirectStream(url: String, muted: Boolean) {
        val player = ensureExoPlayer()
        syncAudioFocus(muted)
        player.volume = if (muted) 0f else 1f
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        player.playWhenReady = true
        player.prepare()
    }

    private fun playYouTube(videoKey: String, muted: Boolean) {
        syncAudioFocus(muted)
        val player = activeYouTubePlayer
        if (player == null) {
            pendingYouTubeKey = videoKey
            return
        }
        applyYouTubeMuteState(player, muted)
        if (currentYouTubeKey != videoKey) {
            currentYouTubeKey = videoKey
            player.loadVideo(videoKey, 0f)
        } else {
            player.seekTo(0f)
            player.play()
        }
    }

    fun setMuted(muted: Boolean) {
        currentMuted = muted
        if (currentActiveCardKey != null) {
            syncAudioFocus(muted)
        }
        exoPlayer?.volume = if (muted) 0f else 1f
        activeYouTubePlayer?.let { applyYouTubeMuteState(it, muted) }
    }

    private fun applyYouTubeMuteState(player: YouTubePlayer, muted: Boolean) {
        if (muted) player.mute() else player.unMute()
    }

    fun pause(cardKey: String) {
        if (isReleased || currentActiveCardKey != cardKey || isPaused) return
        isPaused = true
        exoPlayer?.pause()
        activeYouTubePlayer?.pause()
        abandonAudioFocus()
    }

    fun resume(cardKey: String, muted: Boolean = currentMuted) {
        if (isReleased || currentActiveCardKey != cardKey) return
        isPaused = false
        currentMuted = muted
        syncAudioFocus(muted)
        when (val source = currentSource) {
            is TrailerSource.DirectStream -> {
                exoPlayer?.apply {
                    volume = if (muted) 0f else 1f
                    playWhenReady = true
                    play()
                }
            }
            is TrailerSource.YouTube -> {
                val yt = activeYouTubePlayer
                if (yt != null) {
                    applyYouTubeMuteState(yt, muted)
                    val queued = pendingYouTubeKey
                    if (queued != null) {
                        currentYouTubeKey = queued
                        pendingYouTubeKey = null
                        yt.loadVideo(queued, 0f)
                    } else if (currentYouTubeKey == source.videoKey) {
                        yt.play()
                    } else {
                        currentYouTubeKey = source.videoKey
                        yt.loadVideo(source.videoKey, 0f)
                    }
                } else {
                    pendingYouTubeKey = source.videoKey
                }
            }
            null -> Unit
        }
    }

    fun pauseForLifecycle(cardKey: String? = null) {
        if (cardKey != null && currentActiveCardKey != cardKey) return
        isPaused = true
        exoPlayer?.pause()
        activeYouTubePlayer?.pause()
        abandonAudioFocus()
    }

    fun stopAndDetachIf(predicate: (String) -> Boolean) {
        val active = currentActiveCardKey ?: return
        if (predicate(active)) {
            stopAndDetach(active)
        }
    }

    fun stopAndDetach(cardKey: String? = null) {
        if (cardKey != null && currentActiveCardKey != cardKey) return
        currentActiveCardKey = null
        currentSource = null
        isPaused = false
        _activeCardKey.value = null
        pendingYouTubeKey = null
        _isVideoReady.value = false
        _hasError.value = false
        stopExoOnly()
        stopYouTubeOnly()
        abandonAudioFocus()
    }

    private fun stopExoOnly() {
        exoPlayer?.apply {
            playWhenReady = false
            stop()
            clearMediaItems()
            volume = 0f
        }
        (exoPlayerView?.parent as? ViewGroup)?.removeView(exoPlayerView)
    }

    private fun stopYouTubeOnly() {
        pendingYouTubeKey = null
        currentYouTubeKey = null
        activeYouTubePlayer?.apply {
            mute()
            pause()
        }
        (youTubePlayerView?.parent as? ViewGroup)?.removeView(youTubePlayerView)
    }

    private fun syncAudioFocus(muted: Boolean) {
        if (muted) {
            abandonAudioFocus()
        } else {
            requestTransientAudioFocus()
        }
    }

    private fun requestTransientAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AndroidAudioAttributes.Builder()
                .setUsage(AndroidAudioAttributes.USAGE_MEDIA)
                .setContentType(AndroidAudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(legacyAudioFocusListener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                legacyAudioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (audioFocusRequest as? AudioFocusRequest)?.let { am.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(legacyAudioFocusListener)
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        stopAndDetach()
        exoPlayerView?.player = null
        exoPlayerView = null
        exoPlayer?.release()
        exoPlayer = null
        activeYouTubePlayer = null
        runCatching { youTubePlayerView?.release() }
        youTubePlayerView = null
        abandonAudioFocus()
    }
}
