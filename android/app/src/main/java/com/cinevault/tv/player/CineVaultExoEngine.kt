package com.cinevault.tv.player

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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import com.cinevault.tv.model.SubtitleTrackItem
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
import java.util.Locale
import java.util.UUID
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
    private val onError: ((String) -> Unit)?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs = context.getSharedPreferences("cinevault_player_prefs", Context.MODE_PRIVATE)

    private var currentStreamUrl: String = streamUrl
    private var attachedExternalSubtitle: SubtitleTrackItem? = null

    val exoPlayer: ExoPlayer
    private val mediaSession: MediaSession

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(true)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _currentTimeSeconds = MutableStateFlow(resumeTimeSeconds?.takeIf { it > 1.0 } ?: 0.0)
    val currentTimeSeconds: StateFlow<Double> = _currentTimeSeconds.asStateFlow()

    private val _durationSeconds = MutableStateFlow(0.0)
    val durationSeconds: StateFlow<Double> = _durationSeconds.asStateFlow()

    private val _showControls = MutableStateFlow(true)
    val showControls: StateFlow<Boolean> = _showControls.asStateFlow()

    private val _isZoomedFill = MutableStateFlow(false)
    val isZoomedFill: StateFlow<Boolean> = _isZoomedFill.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _skipFlashDirection = MutableStateFlow(0)
    val skipFlashDirection: StateFlow<Int> = _skipFlashDirection.asStateFlow()

    private val _statusBannerText = MutableStateFlow<String?>(null)
    val statusBannerText: StateFlow<String?> = _statusBannerText.asStateFlow()

    private val _shouldShowSkipIntro = MutableStateFlow(false)
    val shouldShowSkipIntro: StateFlow<Boolean> = _shouldShowSkipIntro.asStateFlow()

    private val _nextEpisodeCountdown = MutableStateFlow<Int?>(null)
    val nextEpisodeCountdown: StateFlow<Int?> = _nextEpisodeCountdown.asStateFlow()

    private val _nextEpisodeCancelled = MutableStateFlow(false)
    val nextEpisodeCancelled: StateFlow<Boolean> = _nextEpisodeCancelled.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<ExoTrackOption>>(emptyList())
    val audioTracks: StateFlow<List<ExoTrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<ExoTrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<ExoTrackOption>> = _subtitleTracks.asStateFlow()

    private val _hasSelectedSubtitle = MutableStateFlow(false)
    val hasSelectedSubtitle: StateFlow<Boolean> = _hasSelectedSubtitle.asStateFlow()

    private val _externalSubtitles = MutableStateFlow(initialExternalSubtitles)
    val externalSubtitles: StateFlow<List<SubtitleTrackItem>> = _externalSubtitles.asStateFlow()

    private val _selectedExternalSubtitleId = MutableStateFlow<String?>(null)
    val selectedExternalSubtitleId: StateFlow<String?> = _selectedExternalSubtitleId.asStateFlow()

    private var didSeekInitialResume = false
    private var introDismissed = false
    private var lastSavedProgressTime = -100.0
    private var isReleased = false

    private var autoHideJob: Job? = null
    private var flashJob: Job? = null
    private var bannerJob: Job? = null
    private var countdownJob: Job? = null
    private var tickerJob: Job? = null

    private var lastAudioGroups: List<Tracks.Group> = emptyList()
    private var lastTextGroups: List<Tracks.Group> = emptyList()

    init {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 2_500, 5_000)
            .build()

        val dataSourceFactory = downloadManager.buildPlaybackDataSourceFactory()
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        applySavedLanguagePreferences()

        mediaSession = MediaSession.Builder(context, exoPlayer)
            .setId("CineVaultTV_${UUID.randomUUID()}")
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> _isBuffering.value = true
                    Player.STATE_READY -> {
                        _isBuffering.value = false
                        updatePositionAndDuration()
                        attemptInitialResumeIfNeeded()
                        refreshTracks(exoPlayer.currentTracks)
                    }
                    Player.STATE_ENDED -> {
                        _isBuffering.value = false
                        _isPlaying.value = false
                        persistCurrentProgress(force = true)
                        if (hasNextEpisode && !_nextEpisodeCancelled.value) {
                            val existing = _nextEpisodeCountdown.value
                            if (existing != null && existing <= 1) {
                                triggerNextEpisodeNow()
                            } else {
                                startEndOfEpisodeCountdown()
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

                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED

                if (isDecoderError) {
                    val pos = exoPlayer.currentPosition
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .build()
                    showStatusBanner("Selected audio format unsupported by device decoder. Reverted to default.")
                    exoPlayer.prepare()
                    if (pos > 0) exoPlayer.seekTo(pos)
                    exoPlayer.play()
                    return
                }

                val msg = error.errorCodeName + ": " + (error.localizedMessage ?: "ExoPlayer could not open this stream.")
                onError?.invoke(msg)
            }
        })

        prepareMediaItem(streamUrl, attachedExternalSubtitle, startPositionMs = 0L)
        exoPlayer.playWhenReady = true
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
            val lower = externalSub.url.lowercase()
            val mimeType = when {
                lower.contains(".vtt") -> MimeTypes.TEXT_VTT
                lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(externalSub.url))
                .setMimeType(mimeType)
                .setLanguage(externalSub.language.lowercase(Locale.US))
                .setLabel("${externalSub.language} (${externalSub.addonName})")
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
        _currentTimeSeconds.value = posMs / 1000.0
        updateSkipIntroVisibility()
    }

    private fun attemptInitialResumeIfNeeded() {
        if (didSeekInitialResume) return
        val resume = resumeTimeSeconds ?: return
        val dur = _durationSeconds.value
        if (resume <= 1.0 || dur <= 10.0) return
        didSeekInitialResume = true
        if (resume >= dur - 8.0) return
        seekToSeconds(resume, revealControls = false)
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
        updateSkipIntroVisibility()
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
            _skipFlashDirection.value = if (deltaSeconds >= 0) 1 else -1
            flashJob?.cancel()
            flashJob = scope.launch {
                delay(700L)
                _skipFlashDirection.value = 0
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
        if (!hasNextEpisode || _nextEpisodeCancelled.value) return
        val dur = _durationSeconds.value
        val cur = _currentTimeSeconds.value
        if (dur <= 60.0 || cur <= 0.0) return
        val remaining = ceil(dur - cur).toInt()
        if (remaining in 1..15) {
            _nextEpisodeCountdown.value = remaining
        } else if (_nextEpisodeCountdown.value != null && remaining > 15) {
            _nextEpisodeCountdown.value = null
        }
    }

    private fun startEndOfEpisodeCountdown() {
        if (countdownJob?.isActive == true) return
        _nextEpisodeCountdown.value = 5
        countdownJob = scope.launch {
            for (tick in 4 downTo 0) {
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
    }

    private fun applySavedLanguagePreferences() {
        val prefAudio = prefs.getString(PREF_AUDIO_LANG, null)?.takeIf { it.isNotBlank() }
        val prefSub = prefs.getString(PREF_SUB_LANG, null)?.takeIf { it.isNotBlank() }
        if (prefAudio == null && prefSub == null) return

        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (prefAudio != null) {
            builder.setPreferredAudioLanguage(prefAudio)
        }
        when {
            prefSub == "off" -> builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            prefSub != null -> {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                builder.setPreferredTextLanguage(prefSub)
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
        textGroups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                if (selected) anyTextSelected = true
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
        val displayName = when {
            rawLabel != null && resolvedLang != null && !rawLabel.equals(resolvedLang, ignoreCase = true) ->
                "$resolvedLang · $rawLabel"
            rawLabel != null -> rawLabel
            resolvedLang != null -> resolvedLang
            else -> fallback
        }

        val badges = mutableListOf<String>()
        if (isAudio) {
            if (fmt.channelCount > 0) {
                badges.add(
                    when (fmt.channelCount) {
                        1 -> "Mono"
                        2 -> "Stereo"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> "${fmt.channelCount}ch"
                    }
                )
            }
            audioCodecLabel(fmt.sampleMimeType)?.let { badges.add(it) }
            if (fmt.bitrate > 0) {
                badges.add("${fmt.bitrate / 1000} kbps")
            }
            if (!isSupported) {
                badges.add("Unsupported")
            }
        } else {
            subtitleCodecLabel(fmt.sampleMimeType)?.let { badges.add(it) }
            if ((fmt.selectionFlags and C.SELECTION_FLAG_FORCED) != 0) {
                badges.add("Forced")
            }
            if ((fmt.roleFlags and (C.ROLE_FLAG_CAPTION or C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND)) != 0) {
                badges.add("SDH")
            }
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
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        else -> null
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
            val codec = audioCodecLabel(group.getTrackFormat(option.trackIndex).sampleMimeType) ?: "Audio"
            showStatusBanner("$codec format is not supported on this device.")
            return
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        option.languageCode?.takeIf { it.isNotBlank() && it != "und" }?.let { code ->
            prefs.edit().putString(PREF_AUDIO_LANG, code).apply()
        }
        showStatusBanner("Audio: ${option.displayName}")
    }

    fun selectSubtitleTrack(option: ExoTrackOption?) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        _selectedExternalSubtitleId.value = null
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

    fun loadExternalSubtitle(sub: SubtitleTrackItem) {
        val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = exoPlayer.playWhenReady
        attachedExternalSubtitle = sub
        _selectedExternalSubtitleId.value = sub.id
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        prefs.edit().putString(PREF_SUB_LANG, sub.language.lowercase(Locale.US)).apply()
        prepareMediaItem(currentStreamUrl, sub, startPositionMs = posMs)
        exoPlayer.setPlaybackSpeed(_playbackSpeed.value)
        exoPlayer.playWhenReady = wasPlaying
        exoPlayer.prepare()
        showStatusBanner("Loaded ${sub.language} Subtitles (${sub.addonName})")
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
        scope.cancel()
        mediaSession.release()
        exoPlayer.release()
    }

    companion object {
        val SUPPORTED_PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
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
