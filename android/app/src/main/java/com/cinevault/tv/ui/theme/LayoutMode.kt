package com.cinevault.tv.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLayoutMode(val label: String) {
    MOBILE("Mobile Touch"),
    TV("Android TV")
}

val LocalAppLayoutMode = staticCompositionLocalOf { AppLayoutMode.TV }

class LayoutModeStore(context: Context) {
    private val prefs = context.getSharedPreferences("cinevault_layout_prefs", Context.MODE_PRIVATE)

    val recommendedMode: AppLayoutMode = if (isTelevisionDevice(context)) {
        AppLayoutMode.TV
    } else {
        AppLayoutMode.MOBILE
    }

    private val _rememberChoice = MutableStateFlow(prefs.getBoolean(KEY_REMEMBER_CHOICE, false))
    val rememberChoice: StateFlow<Boolean> = _rememberChoice.asStateFlow()

    private val _savedMode = MutableStateFlow(loadSavedMode())
    val savedMode: StateFlow<AppLayoutMode?> = _savedMode.asStateFlow()

    private val _activeMode = MutableStateFlow(
        if (_rememberChoice.value) _savedMode.value else null
    )
    val activeMode: StateFlow<AppLayoutMode?> = _activeMode.asStateFlow()

    private val _autoplayPreviews = MutableStateFlow(prefs.getBoolean(KEY_AUTOPLAY_PREVIEWS, true))
    val autoplayPreviews: StateFlow<Boolean> = _autoplayPreviews.asStateFlow()

    private val _trailerMuted = MutableStateFlow(prefs.getBoolean(KEY_TRAILER_MUTED, true))
    val trailerMuted: StateFlow<Boolean> = _trailerMuted.asStateFlow()

    private fun loadSavedMode(): AppLayoutMode? {
        val raw = prefs.getString(KEY_SAVED_MODE, null) ?: return null
        return AppLayoutMode.entries.firstOrNull { it.name == raw }
    }

    fun chooseAtStartup(mode: AppLayoutMode, rememberForFuture: Boolean) {
        _rememberChoice.value = rememberForFuture
        _savedMode.value = mode
        prefs.edit()
            .putBoolean(KEY_REMEMBER_CHOICE, rememberForFuture)
            .putString(KEY_SAVED_MODE, mode.name)
            .apply()
        _activeMode.value = mode
    }

    fun switchActiveMode(mode: AppLayoutMode) {
        _savedMode.value = mode
        prefs.edit().putString(KEY_SAVED_MODE, mode.name).apply()
        _activeMode.value = mode
    }

    fun setAskOnStartup(askEveryTime: Boolean) {
        val remember = !askEveryTime
        _rememberChoice.value = remember
        prefs.edit().putBoolean(KEY_REMEMBER_CHOICE, remember).apply()
    }

    fun setAutoplayPreviews(enabled: Boolean) {
        _autoplayPreviews.value = enabled
        prefs.edit().putBoolean(KEY_AUTOPLAY_PREVIEWS, enabled).apply()
    }

    fun setTrailerMuted(muted: Boolean) {
        _trailerMuted.value = muted
        prefs.edit().putBoolean(KEY_TRAILER_MUTED, muted).apply()
    }

    fun reopenStartupChooser() {
        _activeMode.value = null
    }

    companion object {
        private const val KEY_REMEMBER_CHOICE = "remember_layout_choice"
        private const val KEY_SAVED_MODE = "saved_layout_mode"
        private const val KEY_AUTOPLAY_PREVIEWS = "autoplay_previews"
        private const val KEY_TRAILER_MUTED = "trailer_muted"

        fun isTelevisionDevice(context: Context): Boolean {
            val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
            return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        }
    }
}
