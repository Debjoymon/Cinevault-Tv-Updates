package com.cinevault.tv.player

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.model.SubtitleTrackItem
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.factory.AssRenderersFactory
import io.github.peerless2012.ass.media.kt.withAssMkvSupport
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.ceil

data class ExoTrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val displayName: String,
    val languageCode: String?,
    val languageName: String,
    val detailBadge: String?,
    val isSelected: Boolean,
    val isSupported: Boolean = true
)

data class AudioPlaybackError(
    val message: String,
    val detail: String,
    val failedTrackLabel: String? = null,
    val isAudioTrackError: Boolean = false
)

@OptIn(UnstableApi::class)
class CineVaultExoEngine(
    context: Context,
    downloadManager: OfflineDownloadManager,
    streamUrl: String,
    val title: String,
    val subtitle: String?,
    private val resumeTimeSeconds: Double?,
    private val hasNextEpisode: Boolean,
    initialExternalSubtitles: List<SubtitleTrackItem>,
    private val onSaveProgress: ((Double, Double) -> Unit)?,
    private val onPlayNextEpisode: (() -> Unit)?,
    private val onError: ((String) -> Unit)?,
    val audioDecoderMode: AudioDecoderMode = AudioDecoderMode.AUTO,
    val audioPassthroughEnabled: Boolean = true,
    val libassEnabled: Boolean = true,
    val libassRenderMode: LibassRenderMode = LibassRenderMode.defaultForDevice(),
    initialStartPositionMs: Long? = null,
    initialPlayWhenReady: Boolean = true,
    initialPlaybackSpeed: Float = 1.0f,
    initialSelectedExternalSubtitle: SubtitleTrackItem? = null,
    private val preferredSubtitleLanguages: List<String> = emptyList(),
    private val subtitlesOffByDefault: Boolean = false
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs = context.getSharedPreferences("cinevault_player_prefs", Context.MODE_PRIVATE)

    private var currentStreamUrl: String = streamUrl
    private var attachedExternalSubtitle: SubtitleTrackItem? = initialSelectedExternalSubtitle
    private var cachedExternalSubtitleUri: String? = null
    private var cachedExternalSubtitleMime: String? = null
    private val requestedStartPositionMs: Long = when {
        initialStartPositionMs != null -> initialStartPositionMs.coerceAtLeast(0L)
        resumeTimeSeconds != null && resumeTimeSeconds > 1.0 -> (resumeTimeSeconds * 1000.0).toLong()
        else -> 0L
    }
    private val shouldShowResumeBanner: Boolean =
        initialStartPositionMs == null && (resumeTimeSeconds ?: 0.0) > 5.0
    private var preservedPositionMs: Long = requestedStartPositionMs
    private var wasPlayingBeforeAudioError: Boolean = initialPlayWhenReady

    val exoPlayer: ExoPlayer
    val assHandler: AssHandler?
    val usesLibassOverlay: Boolean
    private val mediaSession: MediaSession

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(true)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _currentTimeSeconds = MutableStateFlow(requestedStartPositionMs / 1000.0)
    val currentTimeSeconds: StateFlow<Double> = _currentTimeSeconds.asStateFlow()

    private val _durationSeconds = MutableStateFlow(0.0)
    val durationSeconds: StateFlow<Double> = _durationSeconds.asStateFlow()

    private val _showControls = MutableStateFlow(true)
    val showControls: StateFlow<Boolean> = _showControls.asStateFlow()

    private val _isZoomedFill = MutableStateFlow(false)
    val isZoomedFill: StateFlow<Boolean> = _isZoomedFill.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(initialPlaybackSpeed)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _skipFlashDirection = MutableStateFlow(0)
    val skipFlashDirection: StateFlow<Int> = _skipFlashDirection.asStateFlow()

    private val _skipFlashSeconds = MutableStateFlow(0)
    val skipFlashSeconds: StateFlow<Int> = _skipFlashSeconds.asStateFlow()

    private val _statusBannerText = MutableStateFlow<String?>(null)
    val statusBannerText: StateFlow<String?> = _statusBannerText.asStateFlow()

    private val _shouldShowSkipIntro = MutableStateFlow(false)
    val shouldShowSkipIntro: StateFlow<Boolean> = _shouldShowSkipIntro.asStateFlow()

    private val _nextEpisodeCountdown = MutableStateFlow<Int?>(null)
    val nextEpisodeCountdown: StateFlow<Int?> = _nextEpisodeCountdown.asStateFlow()

    private val _nextEpisodeCountdownTotal = MutableStateFlow(UP_NEXT_CREDITS_WINDOW_SEC)
    val nextEpisodeCountdownTotal: StateFlow<Int> = _nextEpisodeCountdownTotal.asStateFlow()

    private val _nextEpisodeCancelled = MutableStateFlow(false)
    val nextEpisodeCancelled: StateFlow<Boolean> = _nextEpisodeCancelled.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<ExoTrackOption>>(emptyList())
    val audioTracks: StateFlow<List<ExoTrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<ExoTrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<ExoTrackOption>> = _subtitleTracks.asStateFlow()

    private val _hasSelectedSubtitle = MutableStateFlow(initialSelectedExternalSubtitle != null)
    val hasSelectedSubtitle: StateFlow<Boolean> = _hasSelectedSubtitle.asStateFlow()

    private val _externalSubtitles = MutableStateFlow(initialExternalSubtitles)
    val externalSubtitles: StateFlow<List<SubtitleTrackItem>> = _externalSubtitles.asStateFlow()

    private val _selectedExternalSubtitleId = MutableStateFlow<String?>(initialSelectedExternalSubtitle?.id)
    val selectedExternalSubtitleId: StateFlow<String?> = _selectedExternalSubtitleId.asStateFlow()

    private val _isLoadingExternalSubtitle = MutableStateFlow(false)
    val isLoadingExternalSubtitle: StateFlow<Boolean> = _isLoadingExternalSubtitle.asStateFlow()

    private val _isSoftwareAudioDecoder = MutableStateFlow(false)
    val isSoftwareAudioDecoder: StateFlow<Boolean> = _isSoftwareAudioDecoder.asStateFlow()

    private val _isFfmpegAudioDecoder = MutableStateFlow(false)
    val isFfmpegAudioDecoder: StateFlow<Boolean> = _isFfmpegAudioDecoder.asStateFlow()

    private val _audioPlaybackError = MutableStateFlow<AudioPlaybackError?>(null)
    val audioPlaybackError: StateFlow<AudioPlaybackError?> = _audioPlaybackError.asStateFlow()

    private var activeAudioDecoderName: String? = null
    private var didShowResumeBanner = !shouldShowResumeBanner
    private var introDismissed = false
    private var didUserOverrideSubtitleInSession = initialSelectedExternalSubtitle != null
    private var didAutoSelectPreferredExternal = false
    private val attemptedAutoExternalIds = mutableSetOf<String>()
    private var lastSavedProgressTime = -100.0
    private var isReleased = false

    private var autoHideJob: Job? = null
    private var flashJob: Job? = null
    private var bannerJob: Job? = null
    private var countdownJob: Job? = null
    private var tickerJob: Job? = null
    private var externalSubLoadJob: Job? = null

    private var lastAudioGroups: List<Tracks.Group> = emptyList()
    private var lastTextGroups: List<Tracks.Group> = emptyList()

    init {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? {
                if (audioPassthroughEnabled) {
                    return super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
                }
                // Omit Context so AudioCapabilitiesReceiver does not override the PCM-only capability set.
                @Suppress("DEPRECATION")
                return DefaultAudioSink.Builder()
                    .setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
            .setExtensionRendererMode(audioDecoderMode.toExtensionRendererMode())
            .setEnableDecoderFallback(true)

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setPreferredAudioMimeTypes(
                        MimeTypes.AUDIO_E_AC3_JOC,
                        MimeTypes.AUDIO_E_AC3,
                        MimeTypes.AUDIO_AC3,
                        MimeTypes.AUDIO_AAC
                    )
                    .setConstrainAudioChannelCountToDeviceCapabilities(true)
                    .build()
            )
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true
        val maxHeapBytes = Runtime.getRuntime().maxMemory()
        // Media3's default video buffer caps at ~13 MB (only 1.5–6s on 1080p/4K streams).
        // Scale buffer size to device heap so playback builds a smooth cushion without risking OOM.
        val targetBufferBytes = if (isLowRam) {
            24 * 1024 * 1024
        } else {
            (maxHeapBytes / 5L).coerceIn(36L * 1024L * 1024L, 96L * 1024L * 1024L).toInt()
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (isLowRam) 20_000 else 30_000,
                if (isLowRam) 60_000 else 90_000,
                2_000,
                if (isLowRam) 4_000 else 5_000
            )
            .setTargetBufferBytes(targetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(if (isLowRam) 10_000 else 15_000, true)
            .build()

        val dataSourceFactory = downloadManager.buildPlaybackDataSourceFactory()
        val createdAssHandler: AssHandler? = if (libassEnabled) {
            try {
                AssHandler(libassRenderMode.toAssRenderType())
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        assHandler = createdAssHandler
        usesLibassOverlay = createdAssHandler != null && libassRenderMode.usesOverlayView

        val finalRenderersFactory: RenderersFactory = if (createdAssHandler != null) {
            AssRenderersFactory(createdAssHandler, renderersFactory)
        } else {
            renderersFactory
        }

        val mediaSourceFactory = if (createdAssHandler != null) {
            val assSubtitleParserFactory = AssSubtitleParserFactory(createdAssHandler)
            val extractorsFactory = DefaultExtractorsFactory()
                .withAssMkvSupport(assSubtitleParserFactory, createdAssHandler)
            DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                .setSubtitleParserFactory(assSubtitleParserFactory)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
        } else {
            DefaultMediaSourceFactory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        exoPlayer = ExoPlayer.Builder(context, finalRenderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        if (createdAssHandler != null) {
            AssMediaBridge.initHandler(createdAssHandler, exoPlayer)
        }

        applySavedLanguagePreferences()
        if (attachedExternalSubtitle != null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }

        exoPlayer.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                val isFfmpeg = decoderName.startsWith("ffmpeg", ignoreCase = true)
                val isSoftware = isFfmpeg ||
                    decoderName.startsWith("c2.android.", ignoreCase = true) ||
                    decoderName.startsWith("omx.google.", ignoreCase = true) ||
                    decoderName.contains(".sw.", ignoreCase = true)
                activeAudioDecoderName = decoderName
                _isFfmpegAudioDecoder.value = isFfmpeg
                _isSoftwareAudioDecoder.value = isSoftware
            }

            override fun onAudioDecoderReleased(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String
            ) {
                if (activeAudioDecoderName == decoderName) {
                    activeAudioDecoderName = null
                    _isFfmpegAudioDecoder.value = false
                    _isSoftwareAudioDecoder.value = false
                }
            }

            override fun onAudioDisabled(
                eventTime: AnalyticsListener.EventTime,
                decoderCounters: DecoderCounters
            ) {
                activeAudioDecoderName = null
                _isFfmpegAudioDecoder.value = false
                _isSoftwareAudioDecoder.value = false
            }
        })

        mediaSession = MediaSession.Builder(context, exoPlayer)
            .setId("CineVaultTV_${UUID.randomUUID()}")
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> _isBuffering.value = true
                    Player.STATE_READY -> {
                        _isBuffering.value = false
                        _audioPlaybackError.value = null
                        updatePositionAndDuration()
                        showInitialResumeBannerIfNeeded()
                        refreshTracks(exoPlayer.currentTracks)
                    }
                    Player.STATE_ENDED -> {
                        _isBuffering.value = false
                        _isPlaying.value = false
                        persistCurrentProgress(force = true)
                        if (hasNextEpisode && !_nextEpisodeCancelled.value) {
                            val existing = _nextEpisodeCountdown.value
                            when {
                                existing != null && existing <= 1 -> triggerNextEpisodeNow()
                                existing != null && existing in 2..6 -> startEndOfEpisodeCountdown(existing)
                                else -> startEndOfEpisodeCountdown(5)
                            }
                        } else {
                            showControlsTemporarily(keepVisibleIfPaused = true)
                        }
                    }
                    Player.STATE_IDLE -> _isBuffering.value = false
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                _isPlaying.value = playing
                if (!playing) {
                    persistCurrentProgress(force = true)
                }
                syncAutoHideTimer()
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                _isBuffering.value = false
                _isPlaying.value = false

                val isAudioTrackError = error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                    error.errorCode in 5000..5999
                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES

                val exoError = error as? ExoPlaybackException
                val rendererIsAudio = exoError != null &&
                    exoError.type == ExoPlaybackException.TYPE_RENDERER &&
                    (
                        exoError.rendererFormat?.sampleMimeType?.startsWith("audio/") == true ||
                            exoError.rendererName?.contains("Audio", ignoreCase = true) == true
                        )
                val causeName = error.cause?.javaClass?.simpleName.orEmpty()
                val causeIsAudio = causeName.contains("Audio", ignoreCase = true) ||
                    causeName.contains("Ffmpeg", ignoreCase = true)

                if (isAudioTrackError || (isDecoderError && (rendererIsAudio || causeIsAudio))) {
                    capturePlaybackPosition()
                    wasPlayingBeforeAudioError = true
                    val failedTrack = _audioTracks.value.firstOrNull { it.isSelected }?.displayName
                    val codecName = audioCodecLabel(exoError?.rendererFormat?.sampleMimeType)
                    val headline = when {
                        isAudioTrackError && audioPassthroughEnabled ->
                            "Your TV or receiver rejected this ${codecName ?: "audio"} output."
                        isAudioTrackError ->
                            "Audio output could not be initialized for this track."
                        codecName != null ->
                            "Unable to decode $codecName audio with the current decoder."
                        else ->
                            "This audio track could not be played with the current decoder."
                    }
                    val detail = error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: error.localizedMessage
                        ?: error.errorCodeName
                    _audioPlaybackError.value = AudioPlaybackError(
                        message = headline,
                        detail = detail,
                        failedTrackLabel = failedTrack,
                        isAudioTrackError = isAudioTrackError
                    )
                    return
                }

                val msg = error.errorCodeName + ": " + (error.localizedMessage ?: "ExoPlayer could not open this stream.")
                onError?.invoke(msg)
            }
        })

        prepareMediaItem(streamUrl, attachedExternalSubtitle, startPositionMs = requestedStartPositionMs)
        if (abs(initialPlaybackSpeed - 1.0f) >= 0.01f) {
            exoPlayer.setPlaybackSpeed(initialPlaybackSpeed)
        }
        exoPlayer.playWhenReady = initialPlayWhenReady
        exoPlayer.prepare()
        startTicker()
        syncAutoHideTimer()
    }

    private fun prepareMediaItem(
        url: String,
        externalSub: SubtitleTrackItem?,
        startPositionMs: Long
    ) {
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(url))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .build()
            )

        if (externalSub != null) {
            val targetUri = cachedExternalSubtitleUri ?: externalSub.url
            val mimeType = cachedExternalSubtitleMime ?: inferExternalSubtitleMime(externalSub)
            val normLang = SubtitleLanguageHelper.normalizeCode(externalSub.language)
                ?: externalSub.language.lowercase(Locale.US)
            val subLabel = "${SubtitleLanguageHelper.displayName(externalSub.language)} (${externalSub.addonName})"
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(targetUri))
                .setId("$EXT_SUB_TRACK_ID_PREFIX${externalSub.id}")
                .setMimeType(mimeType)
                .setLanguage(normLang)
                .setLabel(subLabel)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }

        if (startPositionMs > 0L) {
            exoPlayer.setMediaItem(builder.build(), startPositionMs)
        } else {
            exoPlayer.setMediaItem(builder.build())
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && !isReleased) {
                updatePositionAndDuration()
                val cur = _currentTimeSeconds.value
                val dur = _durationSeconds.value
                if (dur > 30.0 && cur >= 5.0 && abs(cur - lastSavedProgressTime) >= 5.0) {
                    persistCurrentProgress(force = false)
                }
                checkNearEndNextEpisodeCountdown()
                delay(350L)
            }
        }
    }

    private fun updatePositionAndDuration() {
        val durMs = exoPlayer.duration
        if (durMs != C.TIME_UNSET && durMs > 0L) {
            _durationSeconds.value = durMs / 1000.0
        }
        val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (posMs > 0L) {
            preservedPositionMs = posMs
            _currentTimeSeconds.value = posMs / 1000.0
        } else if (preservedPositionMs > 0L && _audioPlaybackError.value != null) {
            _currentTimeSeconds.value = preservedPositionMs / 1000.0
        } else {
            _currentTimeSeconds.value = posMs / 1000.0
        }
        updateSkipIntroVisibility()
    }

    private fun capturePlaybackPosition() {
        val playerPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val flowPos = (_currentTimeSeconds.value * 1000.0).toLong().coerceAtLeast(0L)
        preservedPositionMs = maxOf(playerPos, if (playerPos == 0L) flowPos else playerPos, preservedPositionMs.takeIf { playerPos == 0L } ?: 0L)
        _currentTimeSeconds.value = preservedPositionMs / 1000.0
    }

    fun currentPositionMs(): Long {
        if (isReleased) return preservedPositionMs
        val live = exoPlayer.currentPosition.coerceAtLeast(0L)
        return if (live > 0L) live else preservedPositionMs.coerceAtLeast((_currentTimeSeconds.value * 1000.0).toLong())
    }

    fun shouldResumePlaying(): Boolean =
        if (_audioPlaybackError.value != null && !canDismissAudioError()) wasPlayingBeforeAudioError else exoPlayer.playWhenReady

    fun currentExternalSubtitle(): SubtitleTrackItem? = attachedExternalSubtitle

    fun canDismissAudioError(): Boolean =
        !isReleased && exoPlayer.playbackState != Player.STATE_IDLE && exoPlayer.playerError == null

    fun dismissAudioError() {
        _audioPlaybackError.value = null
    }

    fun retryAudioPlayback() {
        if (isReleased) return
        val posMs = currentPositionMs()
        _audioPlaybackError.value = null
        prepareMediaItem(currentStreamUrl, attachedExternalSubtitle, startPositionMs = posMs)
        exoPlayer.setPlaybackSpeed(_playbackSpeed.value)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    private fun showInitialResumeBannerIfNeeded() {
        if (didShowResumeBanner) return
        val resume = resumeTimeSeconds ?: return
        didShowResumeBanner = true
        if (resume > 5.0) {
            showStatusBanner("Resumed from ${formatMediaTime(resume)}")
        }
    }

    private fun updateSkipIntroVisibility() {
        val dur = _durationSeconds.value
        val cur = _currentTimeSeconds.value
        _shouldShowSkipIntro.value = !introDismissed && dur > 180.0 && cur in 8.0..90.0
    }

    fun play() {
        if (isReleased) return
        exoPlayer.play()
        showControlsTemporarily()
    }

    fun pause() {
        if (isReleased) return
        exoPlayer.pause()
        persistCurrentProgress(force = true)
        showControlsTemporarily(keepVisibleIfPaused = true)
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) pause() else play()
    }

    fun seekToSeconds(seconds: Double, revealControls: Boolean = true) {
        if (isReleased) return
        val dur = _durationSeconds.value
        val clamped = if (dur > 0.0) seconds.coerceIn(0.0, dur) else seconds.coerceAtLeast(0.0)
        exoPlayer.seekTo((clamped * 1000.0).toLong())
        _currentTimeSeconds.value = clamped
        countdownJob?.cancel()
        updateSkipIntroVisibility()
        checkNearEndNextEpisodeCountdown()
        if (revealControls) {
            showControlsTemporarily()
        } else {
            resetAutoHideTimerIfNeeded()
        }
    }

    fun skipBy(deltaSeconds: Double, showFlash: Boolean = true) {
        val dur = _durationSeconds.value
        val base = _currentTimeSeconds.value
        val target = if (dur > 0.0) (base + deltaSeconds).coerceIn(0.0, dur) else (base + deltaSeconds).coerceAtLeast(0.0)
        seekToSeconds(target, revealControls = false)
        if (showFlash) {
            val deltaInt = deltaSeconds.toInt()
            val dir = if (deltaSeconds >= 0) 1 else -1
            _skipFlashSeconds.value = if (_skipFlashDirection.value == dir) {
                _skipFlashSeconds.value + deltaInt
            } else {
                deltaInt
            }
            _skipFlashDirection.value = dir
            flashJob?.cancel()
            flashJob = scope.launch {
                delay(850L)
                _skipFlashDirection.value = 0
                _skipFlashSeconds.value = 0
            }
        }
    }

    fun skipIntro() {
        val dur = _durationSeconds.value
        if (dur <= 0.0) return
        introDismissed = true
        updateSkipIntroVisibility()
        val target = (dur - 5.0).coerceAtMost(90.0)
        seekToSeconds(target, revealControls = true)
        showStatusBanner("Skipped Intro")
    }

    fun toggleZoomFill() {
        val next = !_isZoomedFill.value
        _isZoomedFill.value = next
        showStatusBanner(if (next) "Zoom: Fill Screen" else "Zoom: Fit Screen")
        resetAutoHideTimerIfNeeded()
    }

    fun setPlaybackSpeed(speed: Float) {
        if (isReleased) return
        val clamped = SUPPORTED_PLAYBACK_SPEEDS.minByOrNull { kotlin.math.abs(it - speed) } ?: 1.0f
        exoPlayer.setPlaybackSpeed(clamped)
        _playbackSpeed.value = clamped
        showStatusBanner("Speed: ${formatPlaybackSpeed(clamped)}")
        resetAutoHideTimerIfNeeded()
    }

    fun cyclePlaybackSpeed() {
        val cur = _playbackSpeed.value
        val curIndex = SUPPORTED_PLAYBACK_SPEEDS.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f }
        val nextIndex = if (curIndex < 0) 1 else (curIndex + 1) % SUPPORTED_PLAYBACK_SPEEDS.size
        setPlaybackSpeed(SUPPORTED_PLAYBACK_SPEEDS[nextIndex])
    }

    fun setControlsVisible(visible: Boolean) {
        _showControls.value = visible
        syncAutoHideTimer()
    }

    fun showControlsTemporarily(keepVisibleIfPaused: Boolean = false) {
        _showControls.value = true
        if (keepVisibleIfPaused && !_isPlaying.value) {
            autoHideJob?.cancel()
        } else {
            syncAutoHideTimer()
        }
    }

    fun resetAutoHideTimerIfNeeded() {
        if (_showControls.value) syncAutoHideTimer()
    }

    private fun syncAutoHideTimer() {
        autoHideJob?.cancel()
        if (!_showControls.value || !_isPlaying.value) return
        autoHideJob = scope.launch {
            delay(4500L)
            if (_showControls.value && _isPlaying.value) {
                _showControls.value = false
            }
        }
    }

    fun showStatusBanner(text: String) {
        _statusBannerText.value = text
        bannerJob?.cancel()
        bannerJob = scope.launch {
            delay(2200L)
            _statusBannerText.value = null
        }
    }

    fun cancelNextEpisodeAutoPlay() {
        _nextEpisodeCancelled.value = true
        _nextEpisodeCountdown.value = null
        countdownJob?.cancel()
        showStatusBanner("Watching credits")
    }

    fun triggerNextEpisodeNow() {
        countdownJob?.cancel()
        _nextEpisodeCancelled.value = true
        _nextEpisodeCountdown.value = null
        exoPlayer.pause()
        persistCurrentProgress(force = true)
        onPlayNextEpisode?.invoke()
    }

    private fun checkNearEndNextEpisodeCountdown() {
        if (!hasNextEpisode || _nextEpisodeCancelled.value || countdownJob?.isActive == true) return
        val dur = _durationSeconds.value
        val cur = _currentTimeSeconds.value
        if (dur <= 60.0 || cur <= 0.0) return
        val windowSec = if (dur >= 300.0) UP_NEXT_CREDITS_WINDOW_SEC else 15
        val remaining = ceil(dur - cur).toInt()
        if (remaining in 1..windowSec) {
            if (_nextEpisodeCountdown.value == null) {
                _nextEpisodeCountdownTotal.value = windowSec
            }
            _nextEpisodeCountdown.value = remaining
        } else if (_nextEpisodeCountdown.value != null && remaining > windowSec) {
            _nextEpisodeCountdown.value = null
        }
    }

    private fun startEndOfEpisodeCountdown(startSeconds: Int = 5) {
        if (countdownJob?.isActive == true) return
        val clampedStart = startSeconds.coerceIn(1, UP_NEXT_CREDITS_WINDOW_SEC)
        if (_nextEpisodeCountdown.value == null) {
            _nextEpisodeCountdownTotal.value = clampedStart
        }
        _nextEpisodeCountdown.value = clampedStart
        countdownJob = scope.launch {
            for (tick in (clampedStart - 1) downTo 0) {
                delay(1000L)
                if (_nextEpisodeCancelled.value) return@launch
                _nextEpisodeCountdown.value = tick
            }
            triggerNextEpisodeNow()
        }
    }

    fun updateExternalSubtitles(subtitles: List<SubtitleTrackItem>) {
        if (isReleased) return
        _externalSubtitles.value = subtitles
        maybeAutoSelectPreferredExternalSubtitle()
    }

    private fun applySavedLanguagePreferences() {
        val prefAudio = prefs.getString(PREF_AUDIO_LANG, null)?.takeIf { it.isNotBlank() }
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (prefAudio != null) {
            builder.setPreferredAudioLanguage(prefAudio)
        }
        when {
            preferredSubtitleLanguages.isNotEmpty() -> {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                val expanded = SubtitleLanguageHelper.expandCodesForMedia3(preferredSubtitleLanguages)
                if (expanded.isNotEmpty()) {
                    builder.setPreferredTextLanguages(*expanded)
                }
            }
            subtitlesOffByDefault -> {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            }
            else -> {
                val prefSub = prefs.getString(PREF_SUB_LANG, null)?.takeIf { it.isNotBlank() }
                when {
                    prefSub == "off" -> builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    prefSub != null -> {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        builder.setPreferredTextLanguage(prefSub)
                    }
                }
            }
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    private fun refreshTracks(tracks: Tracks) {
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        lastAudioGroups = audioGroups
        lastTextGroups = textGroups

        val audioList = mutableListOf<ExoTrackOption>()
        audioGroups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val supported = group.isTrackSupported(tIdx)
                val info = buildTrackInfo(fmt, "Audio Track ${audioList.size + 1}", isAudio = true, isSupported = supported)
                audioList.add(
                    ExoTrackOption(
                        id = "aud-$gIdx-$tIdx",
                        groupIndex = gIdx,
                        trackIndex = tIdx,
                        displayName = info.displayName,
                        languageCode = fmt.language,
                        languageName = info.languageName,
                        detailBadge = info.detailBadge,
                        isSelected = group.isTrackSelected(tIdx),
                        isSupported = supported
                    )
                )
            }
        }
        _audioTracks.value = audioList

        val subList = mutableListOf<ExoTrackOption>()
        var anyTextSelected = false
        var sideloadedGroup: Tracks.Group? = null
        var sideloadedTrackIdx = -1
        var sideloadedSelected = false

        textGroups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                if (selected) anyTextSelected = true
                if (fmt.id?.startsWith(EXT_SUB_TRACK_ID_PREFIX) == true) {
                    sideloadedGroup = group
                    sideloadedTrackIdx = tIdx
                    sideloadedSelected = selected
                    continue
                }
                val info = buildTrackInfo(fmt, "Subtitle ${subList.size + 1}", isAudio = false)
                subList.add(
                    ExoTrackOption(
                        id = "sub-$gIdx-$tIdx",
                        groupIndex = gIdx,
                        trackIndex = tIdx,
                        displayName = info.displayName,
                        languageCode = fmt.language,
                        languageName = info.languageName,
                        detailBadge = info.detailBadge,
                        isSelected = selected
                    )
                )
            }
        }
        _subtitleTracks.value = subList
        _hasSelectedSubtitle.value = anyTextSelected || _selectedExternalSubtitleId.value != null

        // Ensure a sideloaded external subtitle stays selected even if an embedded MKV track had DEFAULT flag.
        val extTarget = attachedExternalSubtitle
        val slGroup = sideloadedGroup
        if (extTarget != null && slGroup != null && sideloadedTrackIdx >= 0 && !sideloadedSelected) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(slGroup.mediaTrackGroup, sideloadedTrackIdx))
                .build()
        } else {
            maybeAutoSelectPreferredExternalSubtitle()
        }
    }

    private fun maybeAutoSelectPreferredExternalSubtitle() {
        if (isReleased ||
            didUserOverrideSubtitleInSession ||
            didAutoSelectPreferredExternal ||
            attachedExternalSubtitle != null ||
            _isLoadingExternalSubtitle.value ||
            preferredSubtitleLanguages.isEmpty() ||
            exoPlayer.playbackState != Player.STATE_READY
        ) {
            return
        }
        val extList = _externalSubtitles.value
        if (extList.isEmpty()) return

        val bestEmbeddedRank = _subtitleTracks.value.minOfOrNull { track ->
            val trackLang = track.languageCode?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                ?: track.languageName
            SubtitleLanguageHelper.preferredRank(trackLang, preferredSubtitleLanguages)
        } ?: preferredSubtitleLanguages.size

        var bestExt: SubtitleTrackItem? = null
        var bestExtRank = preferredSubtitleLanguages.size
        for (sub in extList) {
            if (sub.id in attemptedAutoExternalIds) continue
            val rank = SubtitleLanguageHelper.preferredRank(sub.language, preferredSubtitleLanguages)
            if (rank < bestExtRank) {
                bestExtRank = rank
                bestExt = sub
                if (rank == 0) break
            }
        }

        // Always prefer external sources for the 1st preferred language (rank == 0),
        // or whenever an external source matches as well or better than embedded tracks.
        if (bestExt != null &&
            bestExtRank < preferredSubtitleLanguages.size &&
            (bestExtRank == 0 || bestExtRank <= bestEmbeddedRank)
        ) {
            attemptedAutoExternalIds.add(bestExt.id)
            loadExternalSubtitle(bestExt, fromAutoSelect = true)
        }
    }

    private data class TrackDisplayInfo(
        val displayName: String,
        val languageName: String,
        val detailBadge: String?
    )

    private fun buildTrackInfo(
        fmt: Format,
        fallback: String,
        isAudio: Boolean,
        isSupported: Boolean = true
    ): TrackDisplayInfo {
        val langCode = fmt.language?.takeIf { it.isNotBlank() && it != "und" }
        val resolvedLang = langCode?.let { code ->
            Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH)
                .takeIf { it.isNotBlank() }
                ?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
                ?: code.uppercase(Locale.US)
        }

        val rawLabel = fmt.label?.takeIf { it.isNotBlank() }
        val languageName = resolvedLang ?: rawLabel ?: fallback

        if (isAudio) {
            val baseLang = resolvedLang ?: rawLabel ?: "Unknown"
            val codecLabel = audioCodecLabel(fmt.sampleMimeType)
            val channelLabel = audioChannelLayoutLabel(fmt.channelCount)
            val formatSummary = listOfNotNull(codecLabel, channelLabel).joinToString(" ")
            val displayName = if (formatSummary.isNotEmpty()) "$baseLang · $formatSummary" else baseLang

            val badges = mutableListOf<String>()
            if (rawLabel != null &&
                !rawLabel.equals(baseLang, ignoreCase = true) &&
                !rawLabel.equals(formatSummary, ignoreCase = true)
            ) {
                badges.add(rawLabel)
            }
            if (fmt.bitrate > 0) {
                badges.add("${fmt.bitrate / 1000} kbps")
            }
            if ((fmt.roleFlags and C.ROLE_FLAG_COMMENTARY) != 0) {
                badges.add("Commentary")
            }
            if (!isSupported) {
                badges.add("Unsupported")
            }
            return TrackDisplayInfo(
                displayName = displayName,
                languageName = languageName,
                detailBadge = badges.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            )
        }

        val displayName = when {
            rawLabel != null && resolvedLang != null && !rawLabel.equals(resolvedLang, ignoreCase = true) ->
                "$resolvedLang · $rawLabel"
            rawLabel != null -> rawLabel
            resolvedLang != null -> resolvedLang
            else -> fallback
        }

        val badges = mutableListOf<String>()
        subtitleCodecLabel(fmt.sampleMimeType)?.let { badges.add(it) }
        if ((fmt.selectionFlags and C.SELECTION_FLAG_FORCED) != 0) {
            badges.add("Forced")
        }
        if ((fmt.roleFlags and (C.ROLE_FLAG_CAPTION or C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND)) != 0) {
            badges.add("SDH")
        }
        if ((fmt.roleFlags and C.ROLE_FLAG_COMMENTARY) != 0) {
            badges.add("Commentary")
        }

        return TrackDisplayInfo(
            displayName = displayName,
            languageName = languageName,
            detailBadge = badges.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        )
    }

    private fun audioCodecLabel(mime: String?): String? = when (mime) {
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC-3"
        MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
        MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 Atmos"
        MimeTypes.AUDIO_DTS -> "DTS"
        MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
        MimeTypes.AUDIO_DTS_EXPRESS -> "DTS Express"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_RAW -> "PCM"
        null -> null
        else -> when {
            mime.contains("dts.uhd", ignoreCase = true) -> "DTS:X"
            mime.startsWith("audio/") -> mime.removePrefix("audio/").uppercase(Locale.US)
            else -> mime.uppercase(Locale.US)
        }
    }

    private fun audioChannelLayoutLabel(channelCount: Int): String? = when {
        channelCount <= 0 -> null
        channelCount == 1 -> "Mono"
        channelCount == 2 -> "Stereo"
        channelCount == 3 -> "2.1"
        channelCount == 6 -> "5.1"
        channelCount == 7 -> "6.1"
        channelCount == 8 -> "7.1"
        else -> "${channelCount}ch"
    }

    private fun subtitleCodecLabel(mime: String?): String? = when (mime) {
        MimeTypes.APPLICATION_SUBRIP -> "SRT"
        MimeTypes.TEXT_VTT -> "VTT"
        MimeTypes.TEXT_SSA -> "ASS/SSA"
        MimeTypes.APPLICATION_PGS -> "PGS"
        MimeTypes.APPLICATION_CEA608, MimeTypes.APPLICATION_CEA708 -> "CC"
        else -> null
    }

    fun selectAudioTrack(option: ExoTrackOption) {
        val group = lastAudioGroups.getOrNull(option.groupIndex) ?: return
        if (!option.isSupported || !group.isTrackSupported(option.trackIndex)) {
            capturePlaybackPosition()
            val codec = audioCodecLabel(group.getTrackFormat(option.trackIndex).sampleMimeType) ?: "Audio"
            val detail = when {
                !isFfmpegExtensionAvailable() ->
                    "The FFmpeg software decoder extension is not bundled in this build."
                audioDecoderMode == AudioDecoderMode.DEVICE_ONLY ->
                    "Built-in decoders do not support $codec. Switch to Auto or Software first to decode it with FFmpeg."
                else ->
                    "This track is not supported under ${audioDecoderMode.shortLabel}. Try switching decoder mode or pick another audio track."
            }
            _audioPlaybackError.value = AudioPlaybackError(
                message = "$codec audio is not supported by the current decoder.",
                detail = detail,
                failedTrackLabel = option.displayName,
                isAudioTrackError = false
            )
            return
        }
        val needsRecover = _audioPlaybackError.value != null ||
            exoPlayer.playbackState == Player.STATE_IDLE ||
            exoPlayer.playerError != null
        val savedPosMs = currentPositionMs()
        _audioPlaybackError.value = null
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        option.languageCode?.takeIf { it.isNotBlank() && it != "und" }?.let { code ->
            prefs.edit().putString(PREF_AUDIO_LANG, code).apply()
        }
        if (needsRecover) {
            prepareMediaItem(currentStreamUrl, attachedExternalSubtitle, startPositionMs = savedPosMs)
            exoPlayer.setPlaybackSpeed(_playbackSpeed.value)
            exoPlayer.playWhenReady = true
            exoPlayer.prepare()
        }
        showStatusBanner("Audio: ${option.displayName}")
    }

    fun selectSubtitleTrack(option: ExoTrackOption?) {
        didUserOverrideSubtitleInSession = true
        externalSubLoadJob?.cancel()
        _isLoadingExternalSubtitle.value = false
        attachedExternalSubtitle = null
        cachedExternalSubtitleUri = null
        cachedExternalSubtitleMime = null
        _selectedExternalSubtitleId.value = null

        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            prefs.edit().putString(PREF_SUB_LANG, "off").apply()
            showStatusBanner("Subtitles: Off")
        } else {
            val group = lastTextGroups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            option.languageCode?.takeIf { it.isNotBlank() && it != "und" }?.let { code ->
                prefs.edit().putString(PREF_SUB_LANG, code).apply()
            }
            showStatusBanner("Subtitles: ${option.displayName}")
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    fun loadExternalSubtitle(sub: SubtitleTrackItem, fromAutoSelect: Boolean = false) {
        if (isReleased) return
        if (!fromAutoSelect) {
            didUserOverrideSubtitleInSession = true
        }
        externalSubLoadJob?.cancel()
        _selectedExternalSubtitleId.value = sub.id
        _isLoadingExternalSubtitle.value = true
        val displayLang = SubtitleLanguageHelper.displayName(sub.language)

        externalSubLoadJob = scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching { resolveAndCacheExternalSubtitle(sub) }
            }
            if (isReleased || _selectedExternalSubtitleId.value != sub.id) return@launch
            _isLoadingExternalSubtitle.value = false

            resolved.onSuccess { (localUri, mimeType) ->
                val posMs = currentPositionMs()
                val wasPlaying = exoPlayer.playWhenReady
                attachedExternalSubtitle = sub
                cachedExternalSubtitleUri = localUri
                cachedExternalSubtitleMime = mimeType
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                if (fromAutoSelect) {
                    didAutoSelectPreferredExternal = true
                } else {
                    val normCode = SubtitleLanguageHelper.normalizeCode(sub.language)
                        ?: sub.language.lowercase(Locale.US)
                    prefs.edit().putString(PREF_SUB_LANG, normCode).apply()
                }
                prepareMediaItem(currentStreamUrl, sub, startPositionMs = posMs)
                exoPlayer.setPlaybackSpeed(_playbackSpeed.value)
                exoPlayer.playWhenReady = wasPlaying
                exoPlayer.prepare()
                showStatusBanner("Subtitles: $displayLang (${sub.addonName})")
            }.onFailure { err ->
                _selectedExternalSubtitleId.value = attachedExternalSubtitle?.id
                if (!fromAutoSelect) {
                    showStatusBanner("Subtitle load failed: ${err.localizedMessage ?: "Network error"}")
                } else if (attemptedAutoExternalIds.size < 3) {
                    maybeAutoSelectPreferredExternalSubtitle()
                }
            }
        }
    }

    private fun inferExternalSubtitleMime(sub: SubtitleTrackItem): String {
        val hint = sub.formatHint?.lowercase(Locale.US)
        val lower = "${sub.url.substringBefore('?')} ${sub.label.orEmpty()}".lowercase(Locale.US)
        return when {
            hint == "vtt" || lower.contains(".vtt") -> MimeTypes.TEXT_VTT
            hint == "ass" || hint == "ssa" || lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun resolveAndCacheExternalSubtitle(sub: SubtitleTrackItem): Pair<String, String> {
        val httpClient = CineVaultApplication.instance.baseOkHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url(sub.url)
            .header("User-Agent", "CineVaultTV/1.0")
            .build()

        val (rawBytes, contentType, contentDisp) = httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IOException("HTTP ${res.code}")
            }
            val bytes = res.body?.bytes() ?: throw IOException("Empty subtitle file")
            if (bytes.isEmpty()) throw IOException("Empty subtitle file")
            Triple(
                bytes,
                res.header("Content-Type")?.lowercase(Locale.US).orEmpty(),
                res.header("Content-Disposition")?.lowercase(Locale.US).orEmpty()
            )
        }

        var payloadBytes = rawBytes
        var extractedEntryName = ""
        if (rawBytes.size >= 4 &&
            rawBytes[0] == 0x50.toByte() &&
            rawBytes[1] == 0x4B.toByte() &&
            rawBytes[2] == 0x03.toByte() &&
            rawBytes[3] == 0x04.toByte()
        ) {
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                var bestBytes: ByteArray? = null
                var bestName = ""
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val nameLower = entry.name.lowercase(Locale.US)
                        if (nameLower.endsWith(".ass") ||
                            nameLower.endsWith(".ssa") ||
                            nameLower.endsWith(".vtt") ||
                            nameLower.endsWith(".srt")
                        ) {
                            bestBytes = zis.readBytes()
                            bestName = nameLower
                            break
                        } else if (bestBytes == null) {
                            bestBytes = zis.readBytes()
                            bestName = nameLower
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
                if (bestBytes != null && bestBytes.isNotEmpty()) {
                    payloadBytes = bestBytes
                    extractedEntryName = bestName
                }
            }
        }

        val headSample = payloadBytes.copyOfRange(0, minOf(payloadBytes.size, 1024))
            .toString(Charsets.UTF_8)
            .trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        val hints = "$extractedEntryName $contentType $contentDisp ${sub.formatHint.orEmpty()} ${sub.url}".lowercase(Locale.US)
        val (ext, mimeType) = when {
            headSample.startsWith("WEBVTT", ignoreCase = true) ||
                hints.contains("text/vtt") ||
                hints.contains(".vtt") -> "vtt" to MimeTypes.TEXT_VTT
            headSample.contains("[Script Info]", ignoreCase = true) ||
                headSample.contains("[V4+ Styles]", ignoreCase = true) ||
                hints.contains("text/x-ssa") ||
                hints.contains(".ass") ||
                hints.contains(".ssa") -> "ass" to MimeTypes.TEXT_SSA
            else -> "srt" to MimeTypes.APPLICATION_SUBRIP
        }

        val cacheDir = File(appContext.cacheDir, "cinevault_ext_subs").apply { mkdirs() }
        cacheDir.listFiles()?.let { files ->
            if (files.size > 16) {
                files.sortedBy { it.lastModified() }.dropLast(12).forEach { runCatching { it.delete() } }
            }
        }
        val fileKey = UUID.nameUUIDFromBytes(sub.url.toByteArray()).toString()
        val outFile = File(cacheDir, "$fileKey.$ext")
        outFile.writeBytes(payloadBytes)
        return Uri.fromFile(outFile).toString() to mimeType
    }

    private fun persistCurrentProgress(force: Boolean) {
        val dur = _durationSeconds.value
        val cur = _currentTimeSeconds.value
        if (dur <= 30.0 || cur < 5.0) return
        if (force || abs(cur - lastSavedProgressTime) >= 5.0) {
            lastSavedProgressTime = cur
            onSaveProgress?.invoke(cur, dur)
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        persistCurrentProgress(force = true)
        tickerJob?.cancel()
        autoHideJob?.cancel()
        flashJob?.cancel()
        bannerJob?.cancel()
        countdownJob?.cancel()
        externalSubLoadJob?.cancel()
        scope.cancel()
        mediaSession.release()
        exoPlayer.release()
        assHandler?.let { AssMediaBridge.releaseHandler(it) }
    }

    companion object {
        val SUPPORTED_PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        private const val UP_NEXT_CREDITS_WINDOW_SEC = 30
        private const val EXT_SUB_TRACK_ID_PREFIX = "cinevault_ext:"
        private const val PREF_AUDIO_LANG = "preferred_audio_lang"
        private const val PREF_SUB_LANG = "preferred_sub_lang"
    }
}

fun formatPlaybackSpeed(speed: Float): String = when {
    kotlin.math.abs(speed - 0.75f) < 0.05f -> "0.75x"
    kotlin.math.abs(speed - 1.0f) < 0.05f -> "1x"
    kotlin.math.abs(speed - 1.25f) < 0.05f -> "1.25x"
    kotlin.math.abs(speed - 1.5f) < 0.05f -> "1.5x"
    kotlin.math.abs(speed - 2.0f) < 0.05f -> "2x"
    else -> "${speed}x"
}

fun formatMediaTime(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0.0) return "0:00"
    val total = seconds.toInt()
    val hrs = total / 3600
    val mins = (total % 3600) / 60
    val secs = total % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
