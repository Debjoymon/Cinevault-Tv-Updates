package com.cinevault.tv.player

import android.content.Context
import android.os.Build
import android.view.View
import androidx.media3.common.Player
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.type.AssRenderType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LibassRenderMode(
    val prefValue: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val usesOverlayView: Boolean
) {
    OVERLAY_OPEN_GL(
        prefValue = "overlay_gl",
        label = "Overlay OpenGL",
        shortLabel = "Overlay GL",
        description = "Hardware-accelerated OpenGL overlay on a dedicated thread. Recommended for HDR and complex typesetting.",
        usesOverlayView = true
    ),
    OVERLAY_CANVAS(
        prefValue = "overlay_canvas",
        label = "Overlay Canvas",
        shortLabel = "Canvas",
        description = "Android Canvas overlay with full ASS styling. Best compatibility for older TV devices and Android 9 or lower.",
        usesOverlayView = true
    ),
    EFFECTS_OPEN_GL(
        prefValue = "effects_gl",
        label = "Effects OpenGL",
        shortLabel = "Effects GL",
        description = "Composites ASS subtitles directly in the Media3 video effects pipeline so they scale tightly with the video frame.",
        usesOverlayView = false
    ),
    CUES(
        prefValue = "cues",
        label = "Standard Cues",
        shortLabel = "Cues",
        description = "Converts ASS subtitles into standard Media3 cues on the default SubtitleView. Lowest overhead, without animations.",
        usesOverlayView = false
    );

    fun toAssRenderType(): AssRenderType = when (this) {
        OVERLAY_OPEN_GL -> AssRenderType.OVERLAY_OPEN_GL
        OVERLAY_CANVAS -> AssRenderType.OVERLAY_CANVAS
        EFFECTS_OPEN_GL -> AssRenderType.EFFECTS_OPEN_GL
        CUES -> AssRenderType.CUES
    }

    companion object {
        fun defaultForDevice(): LibassRenderMode =
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) OVERLAY_CANVAS else OVERLAY_OPEN_GL

        fun fromPref(value: String?): LibassRenderMode =
            entries.firstOrNull { it.prefValue == value } ?: defaultForDevice()
    }
}

class SubtitleSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _libassEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_LIBASS_ENABLED, true)
    )
    val libassEnabled: StateFlow<Boolean> = _libassEnabled.asStateFlow()

    private val _renderMode = MutableStateFlow(
        LibassRenderMode.fromPref(prefs.getString(KEY_LIBASS_RENDER_MODE, null))
    )
    val renderMode: StateFlow<LibassRenderMode> = _renderMode.asStateFlow()

    fun setLibassEnabled(enabled: Boolean) {
        if (_libassEnabled.value == enabled) return
        _libassEnabled.value = enabled
        prefs.edit().putBoolean(KEY_LIBASS_ENABLED, enabled).apply()
    }

    fun setRenderMode(mode: LibassRenderMode) {
        if (_renderMode.value == mode) return
        _renderMode.value = mode
        prefs.edit().putString(KEY_LIBASS_RENDER_MODE, mode.prefValue).apply()
    }

    companion object {
        private const val PREFS_NAME = "cinevault_player_prefs"
        private const val KEY_LIBASS_ENABLED = "libass_enabled"
        private const val KEY_LIBASS_RENDER_MODE = "libass_render_mode"
    }
}

fun isLibassAvailable(): Boolean = try {
    Class.forName("io.github.peerless2012.ass.media.AssHandler")
    true
} catch (_: Throwable) {
    false
}

object AssMediaBridge {
    private const val SUBTITLE_VIEW_CLASS = "io.github.peerless2012.ass.media.widget.AssSubtitleView"

    fun initHandler(assHandler: AssHandler, player: Player) {
        try {
            val clazz = assHandler.javaClass
            val method = clazz.methods.firstOrNull { m ->
                m.name == "init" &&
                    m.parameterTypes.size == 1 &&
                    m.parameterTypes[0].isAssignableFrom(player.javaClass)
            } ?: clazz.methods.firstOrNull { m ->
                m.name == "init" &&
                    m.parameterTypes.size == 1 &&
                    m.parameterTypes[0] == Player::class.java
            }
            method?.invoke(assHandler, player)
        } catch (_: Throwable) {
        }
    }

    fun releaseHandler(assHandler: AssHandler) {
        try {
            val clazz = assHandler.javaClass
            val method = clazz.methods.firstOrNull { m ->
                (m.name == "release" || m.name == "close") && m.parameterTypes.isEmpty()
            }
            method?.invoke(assHandler)
        } catch (_: Throwable) {
        }
    }

    fun createSubtitleView(context: Context, assHandler: AssHandler): View? {
        return try {
            val viewClass = Class.forName(SUBTITLE_VIEW_CLASS)
            val twoArgCtor = viewClass.constructors.firstOrNull { ctor ->
                val params = ctor.parameterTypes
                params.size == 2 &&
                    params[0].isAssignableFrom(context.javaClass) &&
                    params[1].isAssignableFrom(assHandler.javaClass)
            } ?: viewClass.constructors.firstOrNull { ctor ->
                val params = ctor.parameterTypes
                params.size == 2 &&
                    params[0] == Context::class.java &&
                    params[1] == AssHandler::class.java
            }
            if (twoArgCtor != null) {
                return twoArgCtor.newInstance(context, assHandler) as? View
            }

            val oneArgCtor = viewClass.constructors.firstOrNull { ctor ->
                val params = ctor.parameterTypes
                params.size == 1 && params[0].isAssignableFrom(context.javaClass)
            } ?: viewClass.getConstructor(Context::class.java)
            val view = oneArgCtor.newInstance(context) as? View ?: return null

            val setter = viewClass.methods.firstOrNull { m ->
                (m.name == "setAssHandler" || m.name == "init" || m.name == "bind") &&
                    m.parameterTypes.size == 1 &&
                    m.parameterTypes[0].isAssignableFrom(assHandler.javaClass)
            }
            setter?.invoke(view, assHandler)
            view
        } catch (_: Throwable) {
            null
        }
    }
}
