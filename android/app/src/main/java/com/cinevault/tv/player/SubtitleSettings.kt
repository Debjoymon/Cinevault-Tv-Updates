package com.cinevault.tv.player

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.os.Build
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.type.AssRenderType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.roundToInt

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

@Immutable
data class SubtitleLanguageOption(
    val code: String,
    val label: String,
    val isoAliases: List<String>
)

val SUBTITLE_LANGUAGE_OPTIONS: List<SubtitleLanguageOption> = listOf(
    SubtitleLanguageOption("bn", "Bengali", listOf("bn", "ben", "bengali", "bangla", "bng")),
    SubtitleLanguageOption("en", "English", listOf("en", "eng", "english")),
    SubtitleLanguageOption("hi", "Hindi", listOf("hi", "hin", "hindi")),
    SubtitleLanguageOption("ar", "Arabic", listOf("ar", "ara", "arabic")),
    SubtitleLanguageOption("es", "Spanish", listOf("es", "spa", "esp", "spanish", "latino", "castellano")),
    SubtitleLanguageOption("fr", "French", listOf("fr", "fra", "fre", "french")),
    SubtitleLanguageOption("pt", "Portuguese", listOf("pt", "por", "pob", "pb", "pt-br", "portuguese", "brazilian")),
    SubtitleLanguageOption("de", "German", listOf("de", "ger", "deu", "german")),
    SubtitleLanguageOption("it", "Italian", listOf("it", "ita", "italian")),
    SubtitleLanguageOption("ja", "Japanese", listOf("ja", "jpn", "jap", "japanese")),
    SubtitleLanguageOption("ko", "Korean", listOf("ko", "kor", "korean")),
    SubtitleLanguageOption("ta", "Tamil", listOf("ta", "tam", "tamil")),
    SubtitleLanguageOption("te", "Telugu", listOf("te", "tel", "telugu")),
    SubtitleLanguageOption("ur", "Urdu", listOf("ur", "urd", "urdu")),
    SubtitleLanguageOption("tr", "Turkish", listOf("tr", "tur", "turkish")),
    SubtitleLanguageOption("id", "Indonesian", listOf("id", "ind", "indonesian")),
    SubtitleLanguageOption("ms", "Malay", listOf("ms", "msa", "may", "malay")),
    SubtitleLanguageOption("ru", "Russian", listOf("ru", "rus", "russian")),
    SubtitleLanguageOption("zh", "Chinese", listOf("zh", "zho", "chi", "chinese", "chs", "cht")),
    SubtitleLanguageOption("vi", "Vietnamese", listOf("vi", "vie", "vietnamese")),
    SubtitleLanguageOption("th", "Thai", listOf("th", "tha", "thai"))
)

object SubtitleLanguageHelper {
    private val aliasToOption: Map<String, SubtitleLanguageOption> by lazy {
        buildMap {
            SUBTITLE_LANGUAGE_OPTIONS.forEach { option ->
                put(option.code.lowercase(Locale.US), option)
                put(option.label.lowercase(Locale.US), option)
                option.isoAliases.forEach { alias ->
                    put(alias.lowercase(Locale.US), option)
                }
            }
        }
    }

    fun normalizeCode(raw: String?): String? {
        val trimmed = raw?.trim()?.lowercase(Locale.US).orEmpty()
        if (trimmed.isEmpty() || trimmed == "und" || trimmed == "sub" || trimmed == "off") return null
        aliasToOption[trimmed]?.let { return it.code }
        val baseCleaned = trimmed
            .substringBefore('(')
            .substringBefore('[')
            .substringBefore('/')
            .trim()
        aliasToOption[baseCleaned]?.let { return it.code }
        val primaryToken = baseCleaned.substringBefore('-').substringBefore('_').trim()
        aliasToOption[primaryToken]?.let { return it.code }
        val tagLang = runCatching { Locale.forLanguageTag(baseCleaned).language }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "und" }
        if (tagLang != null) {
            aliasToOption[tagLang.lowercase(Locale.US)]?.let { return it.code }
            return tagLang.lowercase(Locale.US)
        }
        return primaryToken.takeIf { it.isNotEmpty() }
    }

    fun optionFor(raw: String?): SubtitleLanguageOption? {
        val code = normalizeCode(raw) ?: return null
        return SUBTITLE_LANGUAGE_OPTIONS.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }

    fun displayName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return "Unknown"
        val lower = trimmed.lowercase(Locale.US)
        if (lower == "pob" || lower == "pb" || lower == "pt-br") return "Portuguese (Brazil)"
        aliasToOption[lower]?.let { return it.label }
        optionFor(trimmed)?.let { return it.label }
        val resolved = runCatching {
            Locale.forLanguageTag(lower).getDisplayLanguage(Locale.ENGLISH)
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
        return (resolved ?: trimmed).replaceFirstChar { it.titlecase(Locale.ENGLISH) }
    }

    fun expandCodesForMedia3(codes: List<String>): Array<String> {
        val expanded = LinkedHashSet<String>()
        codes.forEach { code ->
            val norm = normalizeCode(code) ?: return@forEach
            expanded.add(norm)
            optionFor(norm)?.isoAliases?.take(3)?.forEach { alias ->
                if (alias.length in 2..3) expanded.add(alias)
            }
        }
        return expanded.toTypedArray()
    }

    fun preferredRank(rawLanguage: String?, preferredCodes: List<String>): Int {
        if (preferredCodes.isEmpty()) return 0
        val normTrack = normalizeCode(rawLanguage)
        val rawLower = rawLanguage?.trim()?.lowercase(Locale.US).orEmpty()
        preferredCodes.forEachIndexed { idx, pref ->
            val prefNorm = normalizeCode(pref) ?: pref.lowercase(Locale.US)
            if (normTrack != null && normTrack == prefNorm) return idx
            val opt = optionFor(prefNorm)
            if (opt != null && rawLower.isNotEmpty()) {
                if (opt.isoAliases.any { alias ->
                        rawLower == alias ||
                            rawLower.startsWith("$alias-") ||
                            rawLower.startsWith("$alias ") ||
                            rawLower.startsWith("$alias(")
                    }
                ) {
                    return idx
                }
            }
        }
        return preferredCodes.size
    }

    fun matchesPreferred(rawLanguage: String?, preferredCodes: List<String>): Boolean =
        preferredCodes.isEmpty() || preferredRank(rawLanguage, preferredCodes) < preferredCodes.size
}

@Immutable
data class SubtitleColorPreset(
    val id: String,
    val label: String,
    val rgbHex: Int
) {
    fun toAndroidColor(opacityPercent: Int): Int {
        val alpha = ((opacityPercent.coerceIn(0, 100) / 100f) * 255f).roundToInt().coerceIn(0, 255)
        return AndroidColor.argb(
            alpha,
            AndroidColor.red(rgbHex),
            AndroidColor.green(rgbHex),
            AndroidColor.blue(rgbHex)
        )
    }

    fun toComposeColor(opacityPercent: Int = 100): Color =
        Color(toAndroidColor(opacityPercent))
}

val SUBTITLE_TEXT_COLOR_PRESETS: List<SubtitleColorPreset> = listOf(
    SubtitleColorPreset("white", "White", 0xFFFFFF),
    SubtitleColorPreset("warm_white", "Warm", 0xFFF2DC),
    SubtitleColorPreset("yellow", "Yellow", 0xFFD54F),
    SubtitleColorPreset("cyan", "Cyan", 0x4DD0E1),
    SubtitleColorPreset("green", "Green", 0x81C784),
    SubtitleColorPreset("pink", "Pink", 0xF48FB1)
)

val SUBTITLE_BG_COLOR_PRESETS: List<SubtitleColorPreset> = listOf(
    SubtitleColorPreset("black", "Black", 0x000000),
    SubtitleColorPreset("charcoal", "Charcoal", 0x1E1E22),
    SubtitleColorPreset("navy", "Navy", 0x0D1B2A),
    SubtitleColorPreset("crimson", "Cinema Red", 0x2D0A0E),
    SubtitleColorPreset("white", "Light", 0xF5F5F5)
)

val SUBTITLE_EDGE_COLOR_PRESETS: List<SubtitleColorPreset> = listOf(
    SubtitleColorPreset("black", "Black", 0x000000),
    SubtitleColorPreset("dark_gray", "Gray", 0x3A3A3C),
    SubtitleColorPreset("white", "White", 0xFFFFFF)
)

@OptIn(UnstableApi::class)
enum class SubtitleEdgeStyle(
    val prefValue: String,
    val label: String,
    val captionEdgeType: Int
) {
    OUTLINE("outline", "Outline", CaptionStyleCompat.EDGE_TYPE_OUTLINE),
    DROP_SHADOW("shadow", "Shadow", CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW),
    NONE("none", "None", CaptionStyleCompat.EDGE_TYPE_NONE),
    RAISED("raised", "Raised", CaptionStyleCompat.EDGE_TYPE_RAISED),
    DEPRESSED("depressed", "Depressed", CaptionStyleCompat.EDGE_TYPE_DEPRESSED);

    companion object {
        fun fromPref(value: String?): SubtitleEdgeStyle =
            entries.firstOrNull { it.prefValue == value } ?: OUTLINE
    }
}

enum class SubtitleFontOption(
    val prefValue: String,
    val label: String
) {
    SANS_SERIF("sans", "Sans Serif"),
    BOLD("bold", "Bold"),
    SERIF("serif", "Serif"),
    MONOSPACE("mono", "Mono");

    fun toAndroidTypeface(): Typeface = when (this) {
        SANS_SERIF -> Typeface.SANS_SERIF
        BOLD -> Typeface.DEFAULT_BOLD
        SERIF -> Typeface.SERIF
        MONOSPACE -> Typeface.MONOSPACE
    }

    fun toComposeFontFamily(): FontFamily = when (this) {
        SANS_SERIF, BOLD -> FontFamily.SansSerif
        SERIF -> FontFamily.Serif
        MONOSPACE -> FontFamily.Monospace
    }

    companion object {
        fun fromPref(value: String?): SubtitleFontOption =
            entries.firstOrNull { it.prefValue == value } ?: SANS_SERIF
    }
}

@Immutable
data class SubtitleStyleConfig(
    val fontSizePercent: Int = DEFAULT_FONT_SIZE_PERCENT,
    val textColorId: String = "white",
    val textOpacityPercent: Int = DEFAULT_TEXT_OPACITY_PERCENT,
    val backgroundColorId: String = "black",
    val backgroundOpacityPercent: Int = DEFAULT_BG_OPACITY_PERCENT,
    val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
    val edgeColorId: String = "black",
    val fontOption: SubtitleFontOption = SubtitleFontOption.SANS_SERIF,
    val verticalPositionPercent: Int = DEFAULT_VERTICAL_POSITION_PERCENT
) {
    val textPreset: SubtitleColorPreset
        get() = SUBTITLE_TEXT_COLOR_PRESETS.firstOrNull { it.id == textColorId }
            ?: SUBTITLE_TEXT_COLOR_PRESETS.first()

    val backgroundPreset: SubtitleColorPreset
        get() = SUBTITLE_BG_COLOR_PRESETS.firstOrNull { it.id == backgroundColorId }
            ?: SUBTITLE_BG_COLOR_PRESETS.first()

    val edgePreset: SubtitleColorPreset
        get() = SUBTITLE_EDGE_COLOR_PRESETS.firstOrNull { it.id == edgeColorId }
            ?: SUBTITLE_EDGE_COLOR_PRESETS.first()

    val isDefault: Boolean
        get() = this == SubtitleStyleConfig()

    @OptIn(UnstableApi::class)
    fun toCaptionStyleCompat(): CaptionStyleCompat {
        val fgColor = textPreset.toAndroidColor(textOpacityPercent)
        val bgColor = if (backgroundOpacityPercent <= 0) {
            AndroidColor.TRANSPARENT
        } else {
            backgroundPreset.toAndroidColor(backgroundOpacityPercent)
        }
        val edgeColor = edgePreset.toAndroidColor(textOpacityPercent.coerceAtLeast(60))
        return CaptionStyleCompat(
            fgColor,
            bgColor,
            AndroidColor.TRANSPARENT,
            edgeStyle.captionEdgeType,
            edgeColor,
            fontOption.toAndroidTypeface()
        )
    }

    companion object {
        const val MIN_FONT_SIZE_PERCENT = 60
        const val MAX_FONT_SIZE_PERCENT = 200
        const val DEFAULT_FONT_SIZE_PERCENT = 100
        const val DEFAULT_TEXT_OPACITY_PERCENT = 100
        const val DEFAULT_BG_OPACITY_PERCENT = 55
        const val MIN_VERTICAL_POSITION_PERCENT = 0
        const val MAX_VERTICAL_POSITION_PERCENT = 80
        const val DEFAULT_VERTICAL_POSITION_PERCENT = 6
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

    private val _preferredLanguages = MutableStateFlow(loadPreferredLanguages())
    val preferredLanguages: StateFlow<List<String>> = _preferredLanguages.asStateFlow()

    private val _subtitlesOffByDefault = MutableStateFlow(
        prefs.getBoolean(KEY_SUBTITLES_OFF_DEFAULT, false)
    )
    val subtitlesOffByDefault: StateFlow<Boolean> = _subtitlesOffByDefault.asStateFlow()

    private val _onlyShowPreferredLanguages = MutableStateFlow(
        prefs.getBoolean(KEY_ONLY_SHOW_PREFERRED_LANGS, false)
    )
    val onlyShowPreferredLanguages: StateFlow<Boolean> = _onlyShowPreferredLanguages.asStateFlow()

    private val _styleConfig = MutableStateFlow(loadStyleConfig())
    val styleConfig: StateFlow<SubtitleStyleConfig> = _styleConfig.asStateFlow()

    private fun loadPreferredLanguages(): List<String> {
        val raw = prefs.getString(KEY_PREFERRED_SUB_LANGS, "").orEmpty()
        return raw.split(",")
            .mapNotNull { SubtitleLanguageHelper.normalizeCode(it) }
            .distinct()
    }

    private fun loadStyleConfig(): SubtitleStyleConfig {
        return SubtitleStyleConfig(
            fontSizePercent = prefs.getInt(KEY_STYLE_FONT_SIZE, SubtitleStyleConfig.DEFAULT_FONT_SIZE_PERCENT)
                .coerceIn(SubtitleStyleConfig.MIN_FONT_SIZE_PERCENT, SubtitleStyleConfig.MAX_FONT_SIZE_PERCENT),
            textColorId = prefs.getString(KEY_STYLE_TEXT_COLOR, "white") ?: "white",
            textOpacityPercent = prefs.getInt(KEY_STYLE_TEXT_OPACITY, SubtitleStyleConfig.DEFAULT_TEXT_OPACITY_PERCENT)
                .coerceIn(25, 100),
            backgroundColorId = prefs.getString(KEY_STYLE_BG_COLOR, "black") ?: "black",
            backgroundOpacityPercent = prefs.getInt(KEY_STYLE_BG_OPACITY, SubtitleStyleConfig.DEFAULT_BG_OPACITY_PERCENT)
                .coerceIn(0, 100),
            edgeStyle = SubtitleEdgeStyle.fromPref(prefs.getString(KEY_STYLE_EDGE_TYPE, null)),
            edgeColorId = prefs.getString(KEY_STYLE_EDGE_COLOR, "black") ?: "black",
            fontOption = SubtitleFontOption.fromPref(prefs.getString(KEY_STYLE_FONT_OPTION, null)),
            verticalPositionPercent = prefs.getInt(KEY_STYLE_VERTICAL_POS, SubtitleStyleConfig.DEFAULT_VERTICAL_POSITION_PERCENT)
                .coerceIn(SubtitleStyleConfig.MIN_VERTICAL_POSITION_PERCENT, SubtitleStyleConfig.MAX_VERTICAL_POSITION_PERCENT)
        )
    }

    private fun persistStyleConfig(updated: SubtitleStyleConfig) {
        if (_styleConfig.value == updated) return
        _styleConfig.value = updated
        prefs.edit()
            .putInt(KEY_STYLE_FONT_SIZE, updated.fontSizePercent)
            .putString(KEY_STYLE_TEXT_COLOR, updated.textColorId)
            .putInt(KEY_STYLE_TEXT_OPACITY, updated.textOpacityPercent)
            .putString(KEY_STYLE_BG_COLOR, updated.backgroundColorId)
            .putInt(KEY_STYLE_BG_OPACITY, updated.backgroundOpacityPercent)
            .putString(KEY_STYLE_EDGE_TYPE, updated.edgeStyle.prefValue)
            .putString(KEY_STYLE_EDGE_COLOR, updated.edgeColorId)
            .putString(KEY_STYLE_FONT_OPTION, updated.fontOption.prefValue)
            .putInt(KEY_STYLE_VERTICAL_POS, updated.verticalPositionPercent)
            .apply()
    }

    fun setFontSizePercent(percent: Int) {
        persistStyleConfig(
            _styleConfig.value.copy(
                fontSizePercent = percent.coerceIn(
                    SubtitleStyleConfig.MIN_FONT_SIZE_PERCENT,
                    SubtitleStyleConfig.MAX_FONT_SIZE_PERCENT
                )
            )
        )
    }

    fun setTextColor(id: String) {
        persistStyleConfig(_styleConfig.value.copy(textColorId = id))
    }

    fun setTextOpacityPercent(percent: Int) {
        persistStyleConfig(_styleConfig.value.copy(textOpacityPercent = percent.coerceIn(25, 100)))
    }

    fun setBackgroundColor(id: String) {
        val current = _styleConfig.value
        val nextOpacity = if (current.backgroundOpacityPercent == 0) 55 else current.backgroundOpacityPercent
        persistStyleConfig(current.copy(backgroundColorId = id, backgroundOpacityPercent = nextOpacity))
    }

    fun setBackgroundOpacityPercent(percent: Int) {
        persistStyleConfig(_styleConfig.value.copy(backgroundOpacityPercent = percent.coerceIn(0, 100)))
    }

    fun setEdgeStyle(style: SubtitleEdgeStyle) {
        persistStyleConfig(_styleConfig.value.copy(edgeStyle = style))
    }

    fun setEdgeColor(id: String) {
        persistStyleConfig(_styleConfig.value.copy(edgeColorId = id))
    }

    fun setFontOption(font: SubtitleFontOption) {
        persistStyleConfig(_styleConfig.value.copy(fontOption = font))
    }

    fun setVerticalPositionPercent(percent: Int) {
        persistStyleConfig(
            _styleConfig.value.copy(
                verticalPositionPercent = percent.coerceIn(
                    SubtitleStyleConfig.MIN_VERTICAL_POSITION_PERCENT,
                    SubtitleStyleConfig.MAX_VERTICAL_POSITION_PERCENT
                )
            )
        )
    }

    fun resetStyleConfig() {
        persistStyleConfig(SubtitleStyleConfig())
    }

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

    fun togglePreferredLanguage(code: String) {
        val norm = SubtitleLanguageHelper.normalizeCode(code) ?: return
        val updated = _preferredLanguages.value.toMutableList()
        if (updated.contains(norm)) {
            updated.remove(norm)
        } else {
            updated.add(norm)
        }
        _preferredLanguages.value = updated
        if (updated.isNotEmpty() && _subtitlesOffByDefault.value) {
            _subtitlesOffByDefault.value = false
            prefs.edit()
                .putString(KEY_PREFERRED_SUB_LANGS, updated.joinToString(","))
                .putBoolean(KEY_SUBTITLES_OFF_DEFAULT, false)
                .apply()
        } else {
            prefs.edit().putString(KEY_PREFERRED_SUB_LANGS, updated.joinToString(",")).apply()
        }
    }

    fun setPreferredLanguagesMode(rememberLast: Boolean) {
        _preferredLanguages.value = emptyList()
        _subtitlesOffByDefault.value = !rememberLast
        prefs.edit()
            .putString(KEY_PREFERRED_SUB_LANGS, "")
            .putBoolean(KEY_SUBTITLES_OFF_DEFAULT, !rememberLast)
            .apply()
    }

    fun clearPreferredLanguages() {
        _preferredLanguages.value = emptyList()
        prefs.edit().putString(KEY_PREFERRED_SUB_LANGS, "").apply()
    }

    fun setOnlyShowPreferredLanguages(enabled: Boolean) {
        if (_onlyShowPreferredLanguages.value == enabled) return
        _onlyShowPreferredLanguages.value = enabled
        prefs.edit().putBoolean(KEY_ONLY_SHOW_PREFERRED_LANGS, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "cinevault_player_prefs"
        private const val KEY_LIBASS_ENABLED = "libass_enabled"
        private const val KEY_LIBASS_RENDER_MODE = "libass_render_mode"
        private const val KEY_PREFERRED_SUB_LANGS = "preferred_subtitle_languages"
        private const val KEY_SUBTITLES_OFF_DEFAULT = "subtitles_off_by_default"
        private const val KEY_ONLY_SHOW_PREFERRED_LANGS = "only_show_preferred_subtitle_languages"
        private const val KEY_STYLE_FONT_SIZE = "subtitle_style_font_size"
        private const val KEY_STYLE_TEXT_COLOR = "subtitle_style_text_color"
        private const val KEY_STYLE_TEXT_OPACITY = "subtitle_style_text_opacity"
        private const val KEY_STYLE_BG_COLOR = "subtitle_style_bg_color"
        private const val KEY_STYLE_BG_OPACITY = "subtitle_style_bg_opacity"
        private const val KEY_STYLE_EDGE_TYPE = "subtitle_style_edge_type"
        private const val KEY_STYLE_EDGE_COLOR = "subtitle_style_edge_color"
        private const val KEY_STYLE_FONT_OPTION = "subtitle_style_font_option"
        private const val KEY_STYLE_VERTICAL_POS = "subtitle_style_vertical_pos"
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

    fun applyFontScale(assHandler: AssHandler, scale: Float) {
        try {
            val clazz = assHandler.javaClass
            val method = clazz.methods.firstOrNull { m ->
                m.name == "setFontScale" &&
                    m.parameterTypes.size == 1 &&
                    (m.parameterTypes[0] == Float::class.javaPrimitiveType || m.parameterTypes[0] == Float::class.java)
            }
            method?.invoke(assHandler, scale.coerceIn(0.5f, 2.5f))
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
