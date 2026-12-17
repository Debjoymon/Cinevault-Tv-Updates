package com.cinevault.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioDecoderMode(
    val prefValue: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    AUTO(
        prefValue = "auto",
        label = "Auto (device first, FFmpeg fallback)",
        shortLabel = "Auto",
        description = "Uses the TV's built-in decoder first and falls back to FFmpeg when unsupported."
    ),
    DEVICE_ONLY(
        prefValue = "device_only",
        label = "Device only",
        shortLabel = "Device only",
        description = "Uses only built-in device decoders and disables the FFmpeg extension."
    ),
    SOFTWARE_FIRST(
        prefValue = "software_first",
        label = "Software first (PREFER)",
        shortLabel = "Software first",
        description = "Prefers the bundled FFmpeg software decoder ahead of built-in decoders."
    );

    @OptIn(UnstableApi::class)
    fun toExtensionRendererMode(): Int = when (this) {
        AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        DEVICE_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
        SOFTWARE_FIRST -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
    }

    companion object {
        fun fromPref(value: String?): AudioDecoderMode =
            entries.firstOrNull { it.prefValue == value } ?: AUTO
    }
}

class AudioSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _decoderMode = MutableStateFlow(
        AudioDecoderMode.fromPref(prefs.getString(KEY_DECODER_MODE, null))
    )
    val decoderMode: StateFlow<AudioDecoderMode> = _decoderMode.asStateFlow()

    private val _passthroughEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_PASSTHROUGH_ENABLED, true)
    )
    val passthroughEnabled: StateFlow<Boolean> = _passthroughEnabled.asStateFlow()

    fun setDecoderMode(mode: AudioDecoderMode) {
        if (_decoderMode.value == mode) return
        _decoderMode.value = mode
        prefs.edit().putString(KEY_DECODER_MODE, mode.prefValue).apply()
    }

    fun setPassthroughEnabled(enabled: Boolean) {
        if (_passthroughEnabled.value == enabled) return
        _passthroughEnabled.value = enabled
        prefs.edit().putBoolean(KEY_PASSTHROUGH_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "cinevault_player_prefs"
        private const val KEY_DECODER_MODE = "audio_decoder_mode"
        private const val KEY_PASSTHROUGH_ENABLED = "audio_passthrough_enabled"
    }
}

fun isFfmpegExtensionAvailable(): Boolean = try {
    val clazz = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
    (clazz.getMethod("isAvailable").invoke(null) as? Boolean) == true
} catch (_: Throwable) {
    false
}
