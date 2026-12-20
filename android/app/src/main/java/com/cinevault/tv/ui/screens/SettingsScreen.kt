package com.cinevault.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.network.AddonService
import com.cinevault.tv.network.CompanionSetupServer
import com.cinevault.tv.network.SetupAddonInfo
import com.cinevault.tv.player.AudioDecoderMode
import com.cinevault.tv.player.LibassRenderMode
import com.cinevault.tv.player.SOURCE_LANGUAGE_OPTIONS
import com.cinevault.tv.player.SUBTITLE_BG_COLOR_PRESETS
import com.cinevault.tv.player.SUBTITLE_EDGE_COLOR_PRESETS
import com.cinevault.tv.player.SUBTITLE_LANGUAGE_OPTIONS
import com.cinevault.tv.player.SUBTITLE_TEXT_COLOR_PRESETS
import com.cinevault.tv.player.SourceExcludeTag
import com.cinevault.tv.player.SourceSortPriority
import com.cinevault.tv.player.SubtitleColorPreset
import com.cinevault.tv.player.SubtitleEdgeStyle
import com.cinevault.tv.player.SubtitleFontOption
import com.cinevault.tv.player.SubtitleLanguageHelper
import com.cinevault.tv.player.SubtitleStyleConfig
import com.cinevault.tv.player.isFfmpegExtensionAvailable
import com.cinevault.tv.player.isLibassAvailable
import com.cinevault.tv.ui.components.CineChip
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val layoutStore = app.layoutModeStore
    val audioStore = app.audioSettingsStore
    val sourceFilterStore = app.sourceFilterStore
    val subtitleStore = app.subtitleSettingsStore
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 48.dp
    val cardPad = if (isMobile) 16.dp else 22.dp

    val activeLayoutMode by layoutStore.activeMode.collectAsState()
    val rememberChoice by layoutStore.rememberChoice.collectAsState()
    val autoplayPreviews by layoutStore.autoplayPreviews.collectAsState()
    val audioDecoderMode by audioStore.decoderMode.collectAsState()
    val passthroughEnabled by audioStore.passthroughEnabled.collectAsState()
    val sourceFilterConfig by sourceFilterStore.config.collectAsState()
    val libassEnabled by subtitleStore.libassEnabled.collectAsState()
    val libassRenderMode by subtitleStore.renderMode.collectAsState()
    val preferredSubLanguages by subtitleStore.preferredLanguages.collectAsState()
    val subtitlesOffByDefault by subtitleStore.subtitlesOffByDefault.collectAsState()
    val onlyShowPreferredSubtitles by subtitleStore.onlyShowPreferredLanguages.collectAsState()
    val subtitleStyleConfig by subtitleStore.styleConfig.collectAsState()
    val ffmpegAvailable = remember { isFfmpegExtensionAvailable() }
    val libassAvailable = remember { isLibassAvailable() }
    val savedApiKey by tmdb.userApiKey.collectAsState()
    val addons by store.addons.collectAsState()
    var showLicencesDialog by remember { mutableStateOf(false) }

    var keyInput by remember { mutableStateOf(savedApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }

    var addonUrlInput by remember { mutableStateOf("") }
    var isInstallingAddon by remember { mutableStateOf(false) }
    var addonFeedback by remember { mutableStateOf<String?>(null) }
    var addonFeedbackOk by remember { mutableStateOf(true) }

    var subAddonUrlInput by remember { mutableStateOf("") }
    var isInstallingSubAddon by remember { mutableStateOf(false) }
    var subAddonFeedback by remember { mutableStateOf<String?>(null) }
    var subAddonFeedbackOk by remember { mutableStateOf(true) }

    val companionServer = remember {
        CompanionSetupServer(
            context = app,
            onSetTmdbKey = { key ->
                withContext(Dispatchers.Main.immediate) {
                    tmdb.setApiKey(key)
                }
            },
            onHasTmdbKey = { tmdb.userApiKey.value.isNotBlank() },
            onGetAddons = {
                store.addons.value.map {
                    SetupAddonInfo(
                        installKey = it.installKey,
                        name = it.manifest.name,
                        version = it.manifest.version
                    )
                }
            },
            onValidateAddon = { url ->
                val fetched = AddonService.fetchManifest(url)
                "Valid: ${fetched.manifest.name} (v${fetched.manifest.version})"
            },
            onInstallAddon = { url ->
                val fetched = AddonService.fetchManifest(url)
                withContext(Dispatchers.Main.immediate) {
                    store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                }
                "Installed ${fetched.manifest.name} (v${fetched.manifest.version})"
            },
            onRemoveAddon = { installKey ->
                withContext(Dispatchers.Main.immediate) {
                    val exists = store.addons.value.any { it.installKey == installKey }
                    if (exists) store.removeAddon(installKey)
                    exists
                }
            }
        )
    }
    val companionState by companionServer.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, companionServer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                companionServer.refreshIfActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            companionServer.release()
        }
    }

    LaunchedEffect(savedApiKey) {
        if (savedApiKey.isNotEmpty()) {
            keyInput = savedApiKey
        }
    }

    var selectedCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    var mobileOpenCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    val detailListState = rememberLazyListState()

    val activeCategory: SettingsCategory? = if (isMobile) mobileOpenCategory else selectedCategory
    val categorySubtitle: (SettingsCategory) -> String = { cat ->
        when (cat) {
            SettingsCategory.APPEARANCE ->
                if (activeLayoutMode == AppLayoutMode.MOBILE) "Mobile Touch" else "Android TV"
            SettingsCategory.PLAYBACK -> {
                val subLangPart = when {
                    preferredSubLanguages.isNotEmpty() -> {
                        val langs = preferredSubLanguages.joinToString(", ") { SubtitleLanguageHelper.displayName(it) }
                        if (onlyShowPreferredSubtitles) "$langs (Only)" else langs
                    }
                    subtitlesOffByDefault -> "Subs Off"
                    else -> if (libassEnabled) "libass ${libassRenderMode.shortLabel}" else "Standard subs"
                }
                "${audioDecoderMode.shortLabel} · $subLangPart"
            }
            SettingsCategory.SOURCES -> {
                val ap = if (sourceFilterConfig.autoPlayFirstSource) "Auto-play ON" else "Picker"
                val excl = sourceFilterConfig.excludedTags.size
                if (excl > 0) "$ap · $excl excluded" else ap
            }
            SettingsCategory.ADDONS_API -> {
                val enabledCount = addons.count { it.enabled }
                val keyPart = if (savedApiKey.isNotBlank()) "Key set" else "No key"
                "$keyPart · $enabledCount addon${if (enabledCount == 1) "" else "s"}"
            }
            SettingsCategory.ABOUT -> "Media3 ExoPlayer & licences"
        }
    }

    LaunchedEffect(activeCategory) {
        detailListState.scrollToItem(0)
    }

    BackHandler(enabled = isMobile && mobileOpenCategory != null && !showLicencesDialog) {
        mobileOpenCategory = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
    ) {
        if (isMobile && mobileOpenCategory == null) {
            // Mobile Category Index Page
            LazyColumn(
                contentPadding = PaddingValues(horizontal = hPad, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "settings_mobile_header") {
                    Text(
                        text = "Settings",
                        color = CineTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(SettingsCategory.entries, key = { it.name }) { category ->
                    SettingsCategoryRow(
                        category = category,
                        subtitle = categorySubtitle(category),
                        isSelected = false,
                        showChevron = true,
                        onClick = { mobileOpenCategory = category }
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // TV / Wide Left Category Sidebar
                if (!isMobile) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .width(276.dp)
                            .fillMaxHeight()
                            .padding(start = hPad, end = 20.dp, top = 12.dp, bottom = 27.dp)
                    ) {
                        Text(
                            text = "Settings",
                            color = CineTextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        SettingsCategory.entries.forEach { category ->
                            SettingsCategoryRow(
                                category = category,
                                subtitle = categorySubtitle(category),
                                isSelected = selectedCategory == category,
                                showChevron = false,
                                onClick = { selectedCategory = category }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 20.dp)
                            .background(CineBorder)
                    )
                }

                // Active Category Content Pane
                LazyColumn(
                    state = detailListState,
                    contentPadding = PaddingValues(
                        start = if (isMobile) hPad else 28.dp,
                        end = hPad,
                        top = if (isMobile) 18.dp else 12.dp,
                        bottom = if (isMobile) 24.dp else 27.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isMobile) 16.dp else 20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    item(key = "settings_pane_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isMobile) {
                                CineTVIconButton(
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Settings",
                                    size = 40.dp,
                                    onClick = { mobileOpenCategory = null }
                                )
                            }
                            Column {
                                Text(
                                    text = activeCategory?.title ?: "Settings",
                                    color = CineTextPrimary,
                                    fontSize = if (isMobile) 21.sp else 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                activeCategory?.description?.let { desc ->
                                    Text(
                                        text = desc,
                                        color = CineTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

        if (activeCategory == SettingsCategory.APPEARANCE) {
        // Layout & Input Mode Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (isMobile) Icons.Default.Smartphone else Icons.Default.Tv,
                        contentDescription = null,
                        tint = CineAccentRed
                    )
                    Text("Layout & Input Mode", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Switch between Mobile Touch (bottom bar, portrait/landscape, swipe & tap gestures) and Android TV (D-pad rail, 10-foot cards).",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineChip(
                        text = "Mobile Touch",
                        isSelected = activeLayoutMode == AppLayoutMode.MOBILE,
                        onClick = { layoutStore.switchActiveMode(AppLayoutMode.MOBILE) }
                    )
                    CineChip(
                        text = "Android TV",
                        isSelected = activeLayoutMode == AppLayoutMode.TV,
                        onClick = { layoutStore.switchActiveMode(AppLayoutMode.TV) }
                    )
                    CineTVButton(
                        text = "Open Layout Chooser",
                        onClick = { layoutStore.reopenStartupChooser() }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CineSurface)
                        .clickable { layoutStore.setAskOnStartup(rememberChoice) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Ask for layout at startup",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (!rememberChoice) "Prompts to choose Mobile or TV every launch" else "Starts directly in ${if (activeLayoutMode == AppLayoutMode.MOBILE) "Mobile Touch" else "Android TV"} mode",
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = !rememberChoice,
                        onCheckedChange = { ask -> layoutStore.setAskOnStartup(ask) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }

                var autoplaySwitchFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(
                            isFocused = autoplaySwitchFocused,
                            shape = RoundedCornerShape(12.dp),
                            glowColor = Color.White,
                            focusedScale = 1.02f,
                            focusedElevation = 12.dp,
                            restingElevation = 0.dp,
                            cornerRadius = 12.dp
                        )
                        .background(CineSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = if (autoplaySwitchFocused) 2.5.dp else 0.dp,
                            color = if (autoplaySwitchFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { autoplaySwitchFocused = it.hasFocus }
                        .clickable { layoutStore.setAutoplayPreviews(!autoplayPreviews) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Autoplay previews",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (autoplayPreviews) "Plays muted trailers automatically when dwelling on Home cards" else "Shows still backdrop only when cards expand",
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = autoplayPreviews,
                        onCheckedChange = { enabled -> layoutStore.setAutoplayPreviews(enabled) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }
            }
        }

        }

        if (activeCategory == SettingsCategory.PLAYBACK) {
        // Audio Playback Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Audiotrack, contentDescription = null, tint = CineAccentRed)
                    Text("Audio Playback", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Audio decoder",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AudioDecoderMode.entries.forEach { mode ->
                        CineChip(
                            text = mode.label,
                            isSelected = audioDecoderMode == mode,
                            onClick = { audioStore.setDecoderMode(mode) }
                        )
                    }
                }

                Text(
                    text = audioDecoderMode.description,
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                Text(
                    text = if (ffmpegAvailable) {
                        "FFmpeg decoder extension is included in this build."
                    } else {
                        "FFmpeg decoder extension is not bundled in this build."
                    },
                    color = if (ffmpegAvailable) Color(0xFF81C784) else CineTextSecondary,
                    fontSize = 12.sp
                )

                var passthroughSwitchFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(
                            isFocused = passthroughSwitchFocused,
                            shape = RoundedCornerShape(12.dp),
                            glowColor = Color.White,
                            focusedScale = 1.02f,
                            focusedElevation = 12.dp,
                            restingElevation = 0.dp,
                            cornerRadius = 12.dp
                        )
                        .background(CineSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = if (passthroughSwitchFocused) 2.5.dp else 0.dp,
                            color = if (passthroughSwitchFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { passthroughSwitchFocused = it.hasFocus }
                        .clickable { audioStore.setPassthroughEnabled(!passthroughEnabled) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Passthrough",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (passthroughEnabled) {
                                "Sends compressed audio (such as AC-3 and E-AC-3) directly over HDMI when supported by your TV or receiver"
                            } else {
                                "Off — decodes audio to PCM on the device for TV speakers or compatibility"
                            },
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = passthroughEnabled,
                        onCheckedChange = { enabled -> audioStore.setPassthroughEnabled(enabled) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }
            }
        }

        // Subtitles (libass) Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Subtitles, contentDescription = null, tint = CineAccentRed)
                    Text("Subtitles (libass)", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Uses native libass for full ASS/SSA subtitle styling, positioning, karaoke effects, animations, and embedded MKV fonts.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                var libassSwitchFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(
                            isFocused = libassSwitchFocused,
                            shape = RoundedCornerShape(12.dp),
                            glowColor = Color.White,
                            focusedScale = 1.02f,
                            focusedElevation = 12.dp,
                            restingElevation = 0.dp,
                            cornerRadius = 12.dp
                        )
                        .background(CineSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = if (libassSwitchFocused) 2.5.dp else 0.dp,
                            color = if (libassSwitchFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { libassSwitchFocused = it.hasFocus }
                        .clickable { subtitleStore.setLibassEnabled(!libassEnabled) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Enable libass renderer",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (libassEnabled) {
                                "On — renders ASS/SSA tracks with libass and embedded fonts"
                            } else {
                                "Off — uses Media3's built-in SubtitleView for all tracks"
                            },
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = libassEnabled,
                        onCheckedChange = { enabled -> subtitleStore.setLibassEnabled(enabled) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }

                if (libassEnabled) {
                    Text(
                        text = "Render mode",
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LibassRenderMode.entries.forEach { mode ->
                            CineChip(
                                text = mode.label,
                                isSelected = libassRenderMode == mode,
                                onClick = { subtitleStore.setRenderMode(mode) }
                            )
                        }
                    }

                    Text(
                        text = libassRenderMode.description,
                        color = CineTextSecondary,
                        fontSize = 13.sp
                    )
                }

                Text(
                    text = if (libassAvailable) {
                        "libass native subtitle renderer is bundled in this build."
                    } else {
                        "libass native subtitle renderer is not bundled in this build."
                    },
                    color = if (libassAvailable) Color(0xFF81C784) else CineTextSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Preferred subtitle language (tap in priority order)",
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (preferredSubLanguages.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            color = CineAccentRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { subtitleStore.clearPreferredLanguages() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineChip(
                        text = "Remember Last",
                        isSelected = preferredSubLanguages.isEmpty() && !subtitlesOffByDefault,
                        onClick = { subtitleStore.setPreferredLanguagesMode(rememberLast = true) }
                    )
                    CineChip(
                        text = "Off (Manual)",
                        isSelected = preferredSubLanguages.isEmpty() && subtitlesOffByDefault,
                        onClick = { subtitleStore.setPreferredLanguagesMode(rememberLast = false) }
                    )
                    SUBTITLE_LANGUAGE_OPTIONS.forEach { langOpt ->
                        val rankIdx = preferredSubLanguages.indexOfFirst { it.equals(langOpt.code, ignoreCase = true) }
                        val isSelected = rankIdx >= 0
                        CineChip(
                            text = if (isSelected) "${rankIdx + 1}. ${langOpt.label}" else langOpt.label,
                            isSelected = isSelected,
                            onClick = { subtitleStore.togglePreferredLanguage(langOpt.code) }
                        )
                    }
                }

                var onlyPreferredSubFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(
                            isFocused = onlyPreferredSubFocused,
                            shape = RoundedCornerShape(12.dp),
                            glowColor = Color.White,
                            focusedScale = 1.02f,
                            focusedElevation = 0.dp,
                            restingElevation = 0.dp,
                            cornerRadius = 12.dp
                        )
                        .background(CineSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = if (onlyPreferredSubFocused) 2.dp else 0.dp,
                            color = if (onlyPreferredSubFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { onlyPreferredSubFocused = it.hasFocus }
                        .clickable { subtitleStore.setOnlyShowPreferredLanguages(!onlyShowPreferredSubtitles) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Only show preferred language subtitles",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                onlyShowPreferredSubtitles && preferredSubLanguages.isNotEmpty() ->
                                    "On — hides subtitles in other languages from the player's Subtitles list"
                                onlyShowPreferredSubtitles ->
                                    "On — select at least one preferred language above to filter the player's Subtitles list"
                                else ->
                                    "Off — shows all available embedded and external subtitle languages in the player"
                            },
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = onlyShowPreferredSubtitles,
                        onCheckedChange = { enabled -> subtitleStore.setOnlyShowPreferredLanguages(enabled) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }

                val subSummaryText = when {
                    preferredSubLanguages.isNotEmpty() -> {
                        val chain = preferredSubLanguages.joinToString(" → ") { SubtitleLanguageHelper.displayName(it) }
                        val firstLang = SubtitleLanguageHelper.displayName(preferredSubLanguages.first())
                        val filterNote = if (onlyShowPreferredSubtitles) {
                            " · Showing only preferred languages in player."
                        } else {
                            ""
                        }
                        "Priority: $chain · Auto-selects external $firstLang source when available (falls back in priority order)$filterNote"
                    }
                    subtitlesOffByDefault -> "Subtitles stay off by default until you turn them on in the player."
                    else -> "Remembers whichever subtitle track you selected last in the player."
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CineSurface)
                        .border(1.dp, CineBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = subSummaryText,
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        // Pro Subtitle Appearance & Position Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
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
                        Icon(Icons.Default.Subtitles, contentDescription = null, tint = CineAccentRed)
                        Text(
                            text = "Subtitle Appearance & Position",
                            color = CineTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!subtitleStyleConfig.isDefault) {
                        CineTVButton(
                            text = "Reset",
                            onClick = { subtitleStore.resetStyleConfig() }
                        )
                    }
                }

                Text(
                    text = "Customize subtitle size, text color & opacity, background box, edge style, font, and upper/lower screen position.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                // Live Cinema Subtitle Preview Box
                val previewHeight = if (isMobile) 170.dp else 200.dp
                val posRatio = (subtitleStyleConfig.verticalPositionPercent.coerceIn(0, 80) / 100f)
                val previewBottomPad = (previewHeight * posRatio).coerceIn(6.dp, previewHeight - 54.dp)
                val previewFontSp = (14f * (subtitleStyleConfig.fontSizePercent / 100f)).coerceIn(9f, 26f).sp
                val previewTextColor = subtitleStyleConfig.textPreset.toComposeColor(subtitleStyleConfig.textOpacityPercent)
                val previewBgColor = if (subtitleStyleConfig.backgroundOpacityPercent <= 0) {
                    Color.Transparent
                } else {
                    subtitleStyleConfig.backgroundPreset.toComposeColor(subtitleStyleConfig.backgroundOpacityPercent)
                }
                val previewEdgeColor = subtitleStyleConfig.edgePreset.toComposeColor(
                    subtitleStyleConfig.textOpacityPercent.coerceAtLeast(65)
                )
                val previewShadow = when (subtitleStyleConfig.edgeStyle) {
                    SubtitleEdgeStyle.NONE -> null
                    SubtitleEdgeStyle.OUTLINE -> Shadow(color = previewEdgeColor, offset = Offset(0f, 0f), blurRadius = 4f)
                    SubtitleEdgeStyle.DROP_SHADOW -> Shadow(color = previewEdgeColor, offset = Offset(2.5f, 2.5f), blurRadius = 5f)
                    SubtitleEdgeStyle.RAISED -> Shadow(color = previewEdgeColor, offset = Offset(-1.5f, -1.5f), blurRadius = 3f)
                    SubtitleEdgeStyle.DEPRESSED -> Shadow(color = previewEdgeColor, offset = Offset(1.5f, 1.5f), blurRadius = 3f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E131D), Color(0xFF1A2233), Color(0xFF0A0D14))
                            )
                        )
                        .border(1.dp, CineBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Live Preview · Size ${subtitleStyleConfig.fontSizePercent}% · Pos ${subtitleStyleConfig.verticalPositionPercent}%",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 10.dp)
                    )
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = previewBottomPad, top = 28.dp)
                    ) {
                        Text(
                            text = "The night is darkest just before the dawn.\nAnd I promise you, the dawn is coming.",
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                color = previewTextColor,
                                fontSize = previewFontSp,
                                fontFamily = subtitleStyleConfig.fontOption.toComposeFontFamily(),
                                fontWeight = if (subtitleStyleConfig.fontOption == SubtitleFontOption.BOLD) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Medium
                                },
                                shadow = previewShadow,
                                lineHeight = previewFontSp * 1.28f
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(previewBgColor)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Size Controls
                Text(
                    text = "Text size (${subtitleStyleConfig.fontSizePercent}%)",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineChip(
                        text = "−10%",
                        isSelected = false,
                        onClick = { subtitleStore.setFontSizePercent(subtitleStyleConfig.fontSizePercent - 10) }
                    )
                    CineChip(
                        text = "+10%",
                        isSelected = false,
                        onClick = { subtitleStore.setFontSizePercent(subtitleStyleConfig.fontSizePercent + 10) }
                    )
                    listOf(
                        75 to "75% Small",
                        100 to "100% Normal",
                        125 to "125% Large",
                        150 to "150% XL",
                        180 to "180% XXL"
                    ).forEach { (sizeVal, label) ->
                        CineChip(
                            text = label,
                            isSelected = subtitleStyleConfig.fontSizePercent == sizeVal,
                            onClick = { subtitleStore.setFontSizePercent(sizeVal) }
                        )
                    }
                }

                // Vertical Position Controls (Upper <-> Lower)
                Text(
                    text = "Vertical position (${subtitleStyleConfig.verticalPositionPercent}% from bottom)",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineChip(
                        text = "Lower ↓",
                        isSelected = false,
                        onClick = { subtitleStore.setVerticalPositionPercent(subtitleStyleConfig.verticalPositionPercent - 5) }
                    )
                    CineChip(
                        text = "Upper ↑",
                        isSelected = false,
                        onClick = { subtitleStore.setVerticalPositionPercent(subtitleStyleConfig.verticalPositionPercent + 5) }
                    )
                    listOf(
                        2 to "Very Low (2%)",
                        6 to "Bottom (6%)",
                        16 to "Raised (16%)",
                        42 to "Middle (42%)",
                        74 to "Upper (74%)"
                    ).forEach { (posVal, label) ->
                        CineChip(
                            text = label,
                            isSelected = subtitleStyleConfig.verticalPositionPercent == posVal,
                            onClick = { subtitleStore.setVerticalPositionPercent(posVal) }
                        )
                    }
                }

                // Text Color & Opacity
                Text(
                    text = "Text color & opacity (${subtitleStyleConfig.textOpacityPercent}%)",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SUBTITLE_TEXT_COLOR_PRESETS.forEach { preset ->
                        SubtitleColorSwatchChip(
                            preset = preset,
                            isSelected = subtitleStyleConfig.textColorId == preset.id,
                            onClick = { subtitleStore.setTextColor(preset.id) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(50, 75, 90, 100).forEach { op ->
                        CineChip(
                            text = "Text $op%",
                            isSelected = subtitleStyleConfig.textOpacityPercent == op,
                            onClick = { subtitleStore.setTextOpacityPercent(op) }
                        )
                    }
                }

                // Background Color & Opacity
                Text(
                    text = "Background & opacity (${if (subtitleStyleConfig.backgroundOpacityPercent == 0) "Off" else "${subtitleStyleConfig.backgroundOpacityPercent}%"})",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SUBTITLE_BG_COLOR_PRESETS.forEach { preset ->
                        SubtitleColorSwatchChip(
                            preset = preset,
                            isSelected = subtitleStyleConfig.backgroundColorId == preset.id &&
                                subtitleStyleConfig.backgroundOpacityPercent > 0,
                            onClick = { subtitleStore.setBackgroundColor(preset.id) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(0, 25, 55, 75, 90, 100).forEach { op ->
                        CineChip(
                            text = if (op == 0) "Bg Off (0%)" else "Bg $op%",
                            isSelected = subtitleStyleConfig.backgroundOpacityPercent == op,
                            onClick = { subtitleStore.setBackgroundOpacityPercent(op) }
                        )
                    }
                }

                // Edge / Outline & Font
                Text(
                    text = "Edge style & outline color",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubtitleEdgeStyle.entries.forEach { edge ->
                        CineChip(
                            text = edge.label,
                            isSelected = subtitleStyleConfig.edgeStyle == edge,
                            onClick = { subtitleStore.setEdgeStyle(edge) }
                        )
                    }
                }
                if (subtitleStyleConfig.edgeStyle != SubtitleEdgeStyle.NONE) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SUBTITLE_EDGE_COLOR_PRESETS.forEach { edgeCol ->
                            SubtitleColorSwatchChip(
                                preset = edgeCol,
                                isSelected = subtitleStyleConfig.edgeColorId == edgeCol.id,
                                onClick = { subtitleStore.setEdgeColor(edgeCol.id) }
                            )
                        }
                    }
                }

                Text(
                    text = "Font style",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubtitleFontOption.entries.forEach { fontOpt ->
                        CineChip(
                            text = fontOpt.label,
                            isSelected = subtitleStyleConfig.fontOption == fontOpt,
                            onClick = { subtitleStore.setFontOption(fontOpt) }
                        )
                    }
                }
            }
        }

        }

        if (activeCategory == SettingsCategory.SOURCES) {
        // Source Filtering & Auto-Play Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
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
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = CineAccentRed)
                        Text("Source Filtering", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    if (sourceFilterConfig.excludedTags.isNotEmpty() ||
                        sourceFilterConfig.preferredLanguages.isNotEmpty() ||
                        sourceFilterConfig.sortPriority != SourceSortPriority.BIGGEST_SIZE ||
                        sourceFilterConfig.autoPlayFirstSource
                    ) {
                        CineTVButton(
                            text = "Reset",
                            onClick = { sourceFilterStore.resetAll() }
                        )
                    }
                }

                Text(
                    text = "Control which video sources appear first, exclude formats like DV/HDR/4K, prioritize audio languages, and optionally auto-play the top match.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                var autoPlaySwitchFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(
                            isFocused = autoPlaySwitchFocused,
                            shape = RoundedCornerShape(12.dp),
                            glowColor = Color.White,
                            focusedScale = 1.02f,
                            focusedElevation = 0.dp,
                            restingElevation = 0.dp,
                            cornerRadius = 12.dp
                        )
                        .background(CineSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = if (autoPlaySwitchFocused) 2.dp else 0.dp,
                            color = if (autoPlaySwitchFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { autoPlaySwitchFocused = it.hasFocus }
                        .clickable { sourceFilterStore.setAutoPlayFirstSource(!sourceFilterConfig.autoPlayFirstSource) }
                        .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                    ) {
                        Text(
                            text = "Auto-play first matching source",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (sourceFilterConfig.autoPlayFirstSource) {
                                "On — jumps straight into playback using the #1 filtered source (switch anytime from Sources inside the player)"
                            } else {
                                "Off — opens the source selection list before playback"
                            },
                            color = CineTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                    Switch(
                        checked = sourceFilterConfig.autoPlayFirstSource,
                        onCheckedChange = { enabled -> sourceFilterStore.setAutoPlayFirstSource(enabled) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CineAccentRed
                        )
                    )
                }

                // Sort priority
                Text(
                    text = "Sort order",
                    color = CineTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SourceSortPriority.entries.forEach { priority ->
                        CineChip(
                            text = priority.label,
                            isSelected = sourceFilterConfig.sortPriority == priority,
                            onClick = { sourceFilterStore.setSortPriority(priority) }
                        )
                    }
                }
                Text(
                    text = sourceFilterConfig.sortPriority.description,
                    color = CineTextSecondary,
                    fontSize = 12.sp
                )

                // Exclude formats & resolutions (multi-select)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Exclude formats & quality (multi-select)",
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (sourceFilterConfig.excludedTags.isNotEmpty()) {
                        Text(
                            text = "Clear (${sourceFilterConfig.excludedTags.size})",
                            color = CineAccentRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { sourceFilterStore.clearExcludedTags() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                val tagGroups = remember {
                    listOf("HDR", "Resolution", "Codec").map { group ->
                        group to SourceExcludeTag.entries.filter { it.group == group }
                    }
                }
                tagGroups.forEach { (groupName, tags) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = groupName.uppercase(),
                            color = CineTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            tags.forEach { tag ->
                                val isExcluded = tag in sourceFilterConfig.excludedTags
                                CineChip(
                                    text = if (isExcluded) "✕ ${tag.label}" else tag.label,
                                    isSelected = isExcluded,
                                    onClick = { sourceFilterStore.toggleExcludedTag(tag) }
                                )
                            }
                        }
                    }
                }

                // Preferred audio language priority (ordered multi-select)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Preferred audio language (tap in priority order)",
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (sourceFilterConfig.preferredLanguages.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            color = CineAccentRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { sourceFilterStore.clearPreferredLanguages() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineChip(
                        text = "Any",
                        isSelected = sourceFilterConfig.preferredLanguages.isEmpty(),
                        onClick = { sourceFilterStore.clearPreferredLanguages() }
                    )
                    SOURCE_LANGUAGE_OPTIONS.forEach { lang ->
                        val rankIdx = sourceFilterConfig.preferredLanguages.indexOf(lang)
                        val isSelected = rankIdx >= 0
                        CineChip(
                            text = if (isSelected) "${rankIdx + 1}. $lang" else lang,
                            isSelected = isSelected,
                            onClick = { sourceFilterStore.togglePreferredLanguage(lang) }
                        )
                    }
                }

                // Live summary
                val summaryLang = if (sourceFilterConfig.preferredLanguages.isEmpty()) {
                    "Any language"
                } else {
                    sourceFilterConfig.preferredLanguages.joinToString(" → ") + " → Others"
                }
                val summaryExcl = if (sourceFilterConfig.excludedTags.isEmpty()) {
                    "No exclusions"
                } else {
                    "Excluding ${sourceFilterConfig.excludedTags.joinToString(", ") { it.label }}"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CineSurface)
                        .border(1.dp, CineBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "$summaryLang · ${sourceFilterConfig.sortPriority.label} · $summaryExcl · Auto-play ${if (sourceFilterConfig.autoPlayFirstSource) "ON" else "OFF"}",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        }

        if (activeCategory == SettingsCategory.ADDONS_API) {
        // TMDB API Key Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = CineAccentRed)
                    Text("TMDB API Key (Native OkHttp)", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Saved directly in your device's local storage to query TMDB natively via OkHttp. Get a free key at themoviedb.org/settings/api.",
                    color = CineTextSecondary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var keyFieldFocused by remember { mutableStateOf(false) }
                    val fieldShape = RoundedCornerShape(12.dp)
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        placeholder = { Text("Paste TMDB API Key / Bearer Token", color = CineTextSecondary) },
                        singleLine = true,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CineSurface,
                            unfocusedContainerColor = CineSurface,
                            focusedTextColor = CineTextPrimary,
                            unfocusedTextColor = CineTextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = CineBorder,
                            cursorColor = CineAccentRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(
                                isFocused = keyFieldFocused,
                                shape = fieldShape,
                                glowColor = Color.White,
                                focusedScale = 1.015f,
                                focusedElevation = 14.dp,
                                restingElevation = 0.dp,
                                cornerRadius = 12.dp,
                                pulseGlow = false
                            )
                            .onFocusChanged { keyFieldFocused = it.isFocused }
                    )

                    CineTVIconButton(
                        icon = Icons.Default.ContentPaste,
                        contentDescription = "Paste TMDB key from clipboard",
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                keyInput = pasted
                                isSuccess = true
                                statusMessage = "Pasted key from clipboard."
                            } else {
                                isSuccess = false
                                statusMessage = "Clipboard is empty."
                            }
                        }
                    )

                    CineTVIconButton(
                        icon = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showKey) "Hide key" else "Show key",
                        onClick = { showKey = !showKey }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CineTVButton(
                        text = "Save Key",
                        isPrimary = true,
                        onClick = {
                            tmdb.setApiKey(keyInput)
                            isSuccess = true
                            statusMessage = "Key saved to device local storage."
                        }
                    )

                    CineTVButton(
                        text = if (isTesting) "Testing..." else "Test",
                        enabled = !isTesting,
                        onClick = {
                            val candidate = keyInput.trim()
                            if (candidate.isEmpty()) {
                                isSuccess = false
                                statusMessage = "Please enter a key first."
                            } else {
                                isTesting = true
                                statusMessage = null
                                scope.launch {
                                    val (ok, msg) = tmdb.testKey(candidate)
                                    isTesting = false
                                    isSuccess = ok
                                    statusMessage = msg
                                    if (ok) tmdb.setApiKey(candidate)
                                }
                            }
                        }
                    )

                    if (savedApiKey.isNotEmpty()) {
                        CineTVButton(
                            text = "Clear",
                            onClick = {
                                tmdb.setApiKey("")
                                keyInput = ""
                                isSuccess = false
                                statusMessage = "Cleared API key."
                            }
                        )
                    }

                    if (isTesting) {
                        CircularProgressIndicator(color = CineAccentRed, modifier = Modifier.size(22.dp))
                    }
                }

                statusMessage?.let { msg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 36.dp)
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isSuccess) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            color = if (isSuccess) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight()
                        )
                    }
                }
            }
        }

        // Stremio Addons Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Extension, contentDescription = null, tint = CineAccentRed)
                    Text("Stremio Stream Addons", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Install Stremio addon manifest URLs natively in Kotlin to stream MKV, MP4, DASH, and HLS directly inside Media3 ExoPlayer.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var addonFieldFocused by remember { mutableStateOf(false) }
                    val addonFieldShape = RoundedCornerShape(12.dp)
                    OutlinedTextField(
                        value = addonUrlInput,
                        onValueChange = { addonUrlInput = it },
                        placeholder = { Text("https://addon.example.com/manifest.json", color = CineTextSecondary) },
                        singleLine = true,
                        shape = addonFieldShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CineSurface,
                            unfocusedContainerColor = CineSurface,
                            focusedTextColor = CineTextPrimary,
                            unfocusedTextColor = CineTextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = CineBorder,
                            cursorColor = CineAccentRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(
                                isFocused = addonFieldFocused,
                                shape = addonFieldShape,
                                glowColor = Color.White,
                                focusedScale = 1.015f,
                                focusedElevation = 14.dp,
                                restingElevation = 0.dp,
                                cornerRadius = 12.dp,
                                pulseGlow = false
                            )
                            .onFocusChanged { addonFieldFocused = it.isFocused }
                    )

                    CineTVIconButton(
                        icon = Icons.Default.ContentPaste,
                        contentDescription = "Paste addon URL from clipboard",
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                addonUrlInput = pasted
                                addonFeedbackOk = true
                                addonFeedback = "Pasted manifest URL from clipboard."
                            } else {
                                addonFeedbackOk = false
                                addonFeedback = "Clipboard is empty."
                            }
                        }
                    )

                    if (!isMobile) {
                        CineTVButton(
                            text = if (isInstallingAddon) "Installing..." else "Install",
                            isPrimary = true,
                            enabled = !isInstallingAddon && addonUrlInput.trim().isNotEmpty(),
                            onClick = {
                                isInstallingAddon = true
                                addonFeedback = null
                                scope.launch {
                                    try {
                                        val fetched = AddonService.fetchManifest(addonUrlInput)
                                        store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                                        addonFeedbackOk = true
                                        addonFeedback = "Installed ${fetched.manifest.name} (v${fetched.manifest.version})."
                                        addonUrlInput = ""
                                    } catch (e: Exception) {
                                        addonFeedbackOk = false
                                        addonFeedback = e.localizedMessage ?: "Failed to install addon."
                                    }
                                    isInstallingAddon = false
                                }
                            }
                        )
                    }
                }

                if (isMobile) {
                    CineTVButton(
                        text = if (isInstallingAddon) "Installing..." else "Install Addon",
                        isPrimary = true,
                        enabled = !isInstallingAddon && addonUrlInput.trim().isNotEmpty(),
                        onClick = {
                            isInstallingAddon = true
                            addonFeedback = null
                            scope.launch {
                                try {
                                    val fetched = AddonService.fetchManifest(addonUrlInput)
                                    store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                                    addonFeedbackOk = true
                                    addonFeedback = "Installed ${fetched.manifest.name} (v${fetched.manifest.version})."
                                    addonUrlInput = ""
                                } catch (e: Exception) {
                                    addonFeedbackOk = false
                                    addonFeedback = e.localizedMessage ?: "Failed to install addon."
                                }
                                isInstallingAddon = false
                            }
                        }
                    )
                }

                addonFeedback?.let { msg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 36.dp)
                    ) {
                        Icon(
                            imageVector = if (addonFeedbackOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (addonFeedbackOk) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            color = if (addonFeedbackOk) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight()
                        )
                    }
                }

                val streamAddonsList = remember(addons) {
                    addons.filter { it.supportsStreams || !it.supportsSubtitles }
                }

                streamAddonsList.forEach { addon ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CineSurface)
                            .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight()
                        ) {
                            Text(
                                text = addon.manifest.name,
                                color = CineTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "v${addon.manifest.version} · ${addon.manifest.resources.joinToString(", ")}",
                                color = CineTextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        var switchFocused by remember { mutableStateOf(false) }
                        Switch(
                            checked = addon.enabled,
                            onCheckedChange = { store.toggleAddon(addon.installKey) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CineAccentRed
                            ),
                            modifier = Modifier
                                .tvFocusHighlight(
                                    isFocused = switchFocused,
                                    shape = RoundedCornerShape(50),
                                    glowColor = Color.White,
                                    focusedScale = 1.05f,
                                    focusedElevation = 12.dp,
                                    restingElevation = 0.dp,
                                    isPill = true,
                                    pulseGlow = false
                                )
                                .onFocusChanged { switchFocused = it.isFocused }
                        )

                        CineTVIconButton(
                            icon = Icons.Default.Delete,
                            contentDescription = "Remove addon",
                            onClick = { store.removeAddon(addon.installKey) }
                        )
                    }
                }
            }
        }

        // External Subtitle Stremio Addons Card (SubSource, OpenSubtitles, SubDL, etc.)
        item {
            val subtitleAddonsList = remember(addons) {
                addons.filter { it.supportsSubtitles }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Subtitles, contentDescription = null, tint = CineAccentRed)
                    Text("External Subtitle Addons (Stremio)", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Add subtitle Stremio addon manifest URLs (such as SubSource, OpenSubtitles, or SubDL). Matching subtitles appear in the player's Audio & Subtitles menu and follow your preferred subtitle language.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var subAddonFieldFocused by remember { mutableStateOf(false) }
                    val subAddonFieldShape = RoundedCornerShape(12.dp)
                    OutlinedTextField(
                        value = subAddonUrlInput,
                        onValueChange = { subAddonUrlInput = it },
                        placeholder = { Text("https://subsource.strem.top/.../manifest.json", color = CineTextSecondary) },
                        singleLine = true,
                        shape = subAddonFieldShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CineSurface,
                            unfocusedContainerColor = CineSurface,
                            focusedTextColor = CineTextPrimary,
                            unfocusedTextColor = CineTextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = CineBorder,
                            cursorColor = CineAccentRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(
                                isFocused = subAddonFieldFocused,
                                shape = subAddonFieldShape,
                                glowColor = Color.White,
                                focusedScale = 1.015f,
                                focusedElevation = 14.dp,
                                restingElevation = 0.dp,
                                cornerRadius = 12.dp,
                                pulseGlow = false
                            )
                            .onFocusChanged { subAddonFieldFocused = it.isFocused }
                    )

                    CineTVIconButton(
                        icon = Icons.Default.ContentPaste,
                        contentDescription = "Paste subtitle addon URL from clipboard",
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                subAddonUrlInput = pasted
                                subAddonFeedbackOk = true
                                subAddonFeedback = "Pasted subtitle addon manifest URL from clipboard."
                            } else {
                                subAddonFeedbackOk = false
                                subAddonFeedback = "Clipboard is empty."
                            }
                        }
                    )

                    if (!isMobile) {
                        CineTVButton(
                            text = if (isInstallingSubAddon) "Installing..." else "Install",
                            isPrimary = true,
                            enabled = !isInstallingSubAddon && subAddonUrlInput.trim().isNotEmpty(),
                            onClick = {
                                isInstallingSubAddon = true
                                subAddonFeedback = null
                                scope.launch {
                                    try {
                                        val fetched = AddonService.fetchManifest(subAddonUrlInput)
                                        store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                                        val hasSubs = fetched.manifest.resources.any { it.equals("subtitles", ignoreCase = true) }
                                        subAddonFeedbackOk = hasSubs
                                        subAddonFeedback = if (hasSubs) {
                                            "Installed ${fetched.manifest.name} (v${fetched.manifest.version}) · Subtitles ready."
                                        } else {
                                            "Installed ${fetched.manifest.name}, but its manifest does not list a 'subtitles' resource."
                                        }
                                        subAddonUrlInput = ""
                                    } catch (e: Exception) {
                                        subAddonFeedbackOk = false
                                        subAddonFeedback = e.localizedMessage ?: "Failed to install subtitle addon."
                                    }
                                    isInstallingSubAddon = false
                                }
                            }
                        )
                    }
                }

                if (isMobile) {
                    CineTVButton(
                        text = if (isInstallingSubAddon) "Installing..." else "Install Subtitle Addon",
                        isPrimary = true,
                        enabled = !isInstallingSubAddon && subAddonUrlInput.trim().isNotEmpty(),
                        onClick = {
                            isInstallingSubAddon = true
                            subAddonFeedback = null
                            scope.launch {
                                try {
                                    val fetched = AddonService.fetchManifest(subAddonUrlInput)
                                    store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                                    val hasSubs = fetched.manifest.resources.any { it.equals("subtitles", ignoreCase = true) }
                                    subAddonFeedbackOk = hasSubs
                                    subAddonFeedback = if (hasSubs) {
                                        "Installed ${fetched.manifest.name} (v${fetched.manifest.version}) · Subtitles ready."
                                    } else {
                                        "Installed ${fetched.manifest.name}, but its manifest does not list a 'subtitles' resource."
                                    }
                                    subAddonUrlInput = ""
                                } catch (e: Exception) {
                                    subAddonFeedbackOk = false
                                    subAddonFeedback = e.localizedMessage ?: "Failed to install subtitle addon."
                                }
                                isInstallingSubAddon = false
                            }
                        }
                    )
                }

                subAddonFeedback?.let { msg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 36.dp)
                    ) {
                        Icon(
                            imageVector = if (subAddonFeedbackOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (subAddonFeedbackOk) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            color = if (subAddonFeedbackOk) Color(0xFF4CAF50) else Color(0xFFCF6679),
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight()
                        )
                    }
                }

                if (subtitleAddonsList.isEmpty()) {
                    Text(
                        text = "No subtitle addons installed yet. Paste a manifest.json URL above or use Companion QR Setup below.",
                        color = CineTextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    subtitleAddonsList.forEach { addon ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CineSurface)
                                .defaultMinSize(minHeight = if (isMobile) 64.dp else 72.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .wrapContentHeight()
                            ) {
                                Text(
                                    text = addon.manifest.name,
                                    color = CineTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val typesText = addon.manifest.types.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "movie, series"
                                Text(
                                    text = "v${addon.manifest.version} · Subtitles · $typesText",
                                    color = CineTextSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            var subSwitchFocused by remember { mutableStateOf(false) }
                            Switch(
                                checked = addon.enabled,
                                onCheckedChange = { store.toggleAddon(addon.installKey) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CineAccentRed
                                ),
                                modifier = Modifier
                                    .tvFocusHighlight(
                                        isFocused = subSwitchFocused,
                                        shape = RoundedCornerShape(50),
                                        glowColor = Color.White,
                                        focusedScale = 1.05f,
                                        focusedElevation = 12.dp,
                                        restingElevation = 0.dp,
                                        isPill = true,
                                        pulseGlow = false
                                    )
                                    .onFocusChanged { subSwitchFocused = it.isFocused }
                            )

                            CineTVIconButton(
                                icon = Icons.Default.Delete,
                                contentDescription = "Remove subtitle addon",
                                onClick = { store.removeAddon(addon.installKey) }
                            )
                        }
                    }
                }
            }
        }

        // Phone / Browser Companion Setup (QR Code)
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = CineAccentRed)
                    Text("Phone / Browser Companion Setup", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Avoid typing long TMDB tokens or Stremio URLs with a TV remote. Start a local Wi-Fi link, scan the QR code or open the URL in a browser, and paste them directly.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CineTVButton(
                        text = if (companionState.isRunning || companionState.isStarting) "Stop Setup Link" else "Start Setup Link",
                        icon = Icons.Default.QrCode2,
                        isPrimary = !companionState.isRunning && !companionState.isStarting,
                        onClick = {
                            if (companionState.isRunning || companionState.isStarting) {
                                companionServer.stop()
                            } else {
                                companionServer.start()
                            }
                        }
                    )
                    if (companionState.isRunning || companionState.errorMessage != null) {
                        CineTVButton(
                            text = "Restart Server",
                            icon = Icons.Default.Refresh,
                            enabled = !companionState.isStarting,
                            onClick = { companionServer.restart() }
                        )
                    }
                }

                // Status & Connection Hint Banner
                val statusDotColor = when {
                    companionState.isRunning -> Color(0xFF4CAF50)
                    companionState.isStarting -> CineAccentRed
                    companionState.errorMessage != null -> Color(0xFFCF6679)
                    else -> Color(0xFF757575)
                }
                val statusBgColor = when {
                    companionState.isRunning -> Color(0xFF1B3822)
                    companionState.errorMessage != null -> Color(0xFF33181E)
                    else -> CineSurface
                }
                val statusText = when {
                    companionState.isStarting -> "Starting server..."
                    companionState.isRunning -> "Server running"
                    companionState.errorMessage != null -> companionState.errorMessage!!
                    else -> "Server stopped"
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusBgColor)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = statusText,
                            color = if (companionState.errorMessage != null) Color(0xFFF28B9C) else if (companionState.isRunning) Color(0xFF81C784) else CineTextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Test connection: Phone and TV must be on the same Wi-Fi. You can also enter keys and addon URLs directly above with your remote or clipboard paste.",
                        color = CineTextSecondary,
                        fontSize = 12.sp
                    )
                }

                companionState.url?.let { setupUrl ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CineSurface)
                            .padding(16.dp)
                    ) {
                        if (isMobile) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                QrCodeView(content = setupUrl, modifier = Modifier.size(140.dp))
                                CompanionConnectionDetails(
                                    setupUrl = setupUrl,
                                    fallbackUrls = companionState.fallbackUrls,
                                    pin = companionState.pin,
                                    isMobile = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                QrCodeView(content = setupUrl, modifier = Modifier.size(160.dp))
                                CompanionConnectionDetails(
                                    setupUrl = setupUrl,
                                    fallbackUrls = companionState.fallbackUrls,
                                    pin = companionState.pin,
                                    isMobile = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                companionState.lastEventMessage?.let { evt ->
                    Text(evt, color = Color(0xFF4CAF50), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        }

        if (activeCategory == SettingsCategory.ABOUT) {
        // Native Video Engine Specs Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Tv, contentDescription = null, tint = CineAccentRed)
                    Text("Native Video Engine (Media3 ExoPlayer)", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                EngineSpecRow("Player Engine", "AndroidX Media3 ExoPlayer (HLS / DASH / MKV / MP4 / WebM)", isMobile)
                EngineSpecRow("Controls", "Touch Tap/Drag & D-Pad ±10s Seek · 0.75x–2x Speed", isMobile)
                EngineSpecRow("Home Integration", "Android TV Watch Next Row (Continue Watching)", isMobile)
                EngineSpecRow("Tracks & Subtitles", "Embedded Audio/Subs + Stremio Addon SRT/VTT/ASS", isMobile)
                EngineSpecRow("Media Session", "AndroidX Media3 MediaSession + Keep-Screen-On", isMobile)
                EngineSpecRow("Offline Cache", "Media3 DownloadManager + SimpleCache", isMobile)
            }
        }

        // Open source licences Card
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(16.dp))
                    .padding(cardPad)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = CineAccentRed)
                    Text("Open source licences", color = CineTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Attribution and licence notices for FFmpeg (LGPLv2.1), AndroidX Media3 (Apache 2.0), and other open-source components used by this app.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )
                CineTVButton(
                    text = "Open source licences",
                    icon = Icons.Default.Info,
                    onClick = { showLicencesDialog = true }
                )
            }
        }
        }
                }
            }
        }

        if (showLicencesDialog) {
            OpenSourceLicencesDialog(onDismiss = { showLicencesDialog = false })
        }
    }
}

private enum class SettingsCategory(
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    APPEARANCE(
        title = "Appearance & Layout",
        description = "Choose Mobile Touch or Android TV mode, startup prompt, and trailer previews.",
        icon = Icons.Default.Tv
    ),
    PLAYBACK(
        title = "Playback, Audio & Subtitles",
        description = "Configure audio decoder priority, HDMI passthrough, libass renderer, and preferred subtitle language.",
        icon = Icons.Default.Audiotrack
    ),
    SOURCES(
        title = "Sources & Filtering",
        description = "Exclude DV/HDR/resolutions, prioritize languages, sort by size, and toggle auto-play.",
        icon = Icons.Default.FilterList
    ),
    ADDONS_API(
        title = "Addons & API",
        description = "Manage your TMDB key, Stremio stream & subtitle addons, and phone QR setup.",
        icon = Icons.Default.Extension
    ),
    ABOUT(
        title = "About & Engine",
        description = "View Media3 ExoPlayer capabilities and open-source licences.",
        icon = Icons.Default.Info
    )
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    subtitle: String,
    isSelected: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bgColor: Color by animateColorAsState(
        targetValue = when {
            isSelected -> CineSurface
            isFocused -> CineCard
            else -> Color.Transparent
        },
        animationSpec = tween<Color>(durationMillis = 150),
        label = "settingsCatBg"
    )
    val borderColor: Color by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            isSelected -> Color.White.copy(alpha = 0.22f)
            else -> if (showChevron) CineBorder else Color.Transparent
        },
        animationSpec = tween<Color>(durationMillis = 150),
        label = "settingsCatBorder"
    )
    val borderWidth: Dp by animateDpAsState(
        targetValue = if (isFocused) 2.dp else 1.dp,
        animationSpec = tween<Dp>(durationMillis = 150),
        label = "settingsCatBorderWidth"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (showChevron && !isFocused && !isSelected) CineCard else bgColor)
            .border(borderWidth, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = if (showChevron) 64.dp else 56.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (!showChevron) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isSelected) CineAccentRed else Color.Transparent)
            )
        }
        Icon(
            imageVector = category.icon,
            contentDescription = null,
            tint = if (isSelected || isFocused) Color.White else CineTextSecondary,
            modifier = Modifier.size(21.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.title,
                color = if (isSelected || isFocused) Color.White else CineTextPrimary,
                fontSize = 15.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = CineTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = CineTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompanionConnectionDetails(
    setupUrl: String,
    fallbackUrls: List<String>,
    pin: String,
    isMobile: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        Text(text = "Open in your phone browser:", color = CineTextSecondary, fontSize = 13.sp)
        Text(
            text = setupUrl,
            color = Color.White,
            fontSize = if (isMobile) 17.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (fallbackUrls.isNotEmpty()) {
            Text(
                text = "Fallback: ${fallbackUrls.joinToString(" · ")}",
                color = CineTextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = "SECURITY PIN FOR PHONE", color = CineTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            text = pin,
            color = CineAccentRed,
            fontSize = if (isMobile) 24.sp else 30.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 6.sp
        )
        Text(
            text = "Stops automatically when you tap Finish Setup or leave Settings.",
            color = CineTextSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun QrCodeView(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) {
        runCatching { QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 48, 48) }.getOrNull()
    }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(10.dp)
    ) {
        val m = matrix ?: return@Canvas
        val cellW = size.width / m.width
        val cellH = size.height / m.height
        for (y in 0 until m.height) {
            for (x in 0 until m.width) {
                if (m.get(x, y)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineSpecRow(title: String, value: String, isMobile: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CineSurface.copy(alpha = 0.5f))
            .defaultMinSize(minHeight = if (isMobile) 48.dp else 52.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = title,
            color = CineTextSecondary,
            fontSize = if (isMobile) 14.sp else 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .weight(if (isMobile) 0.38f else 0.32f)
                .wrapContentHeight()
        )
        Text(
            text = value,
            color = CineTextPrimary,
            fontSize = if (isMobile) 14.sp else 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .weight(if (isMobile) 0.62f else 0.68f)
                .wrapContentHeight()
        )
    }
}

private data class OpenSourceLicenceEntry(
    val name: String,
    val licence: String,
    val notice: String
)

private val OPEN_SOURCE_LICENCES = listOf(
    OpenSourceLicenceEntry(
        name = "FFmpeg",
        licence = "GNU Lesser General Public License v2.1 (LGPLv2.1)",
        notice = "This software uses code of FFmpeg (https://ffmpeg.org) licensed under the LGPLv2.1 and its source can be downloaded at https://ffmpeg.org/download.html (branch release/6.0). " +
            "FFmpeg is compiled without GPL or nonfree components (--disable-gpl --disable-nonfree), enabling only the configured audio decoders (ac3 and eac3 by default, and optionally dca and truehd). " +
            "Under LGPLv2.1, FFmpeg is linked into the Media3 decoder_ffmpeg native library (libffmpegJNI.so) using the Apache-2.0 JNI wrapper; you may rebuild and relink against a modified compatible version of FFmpeg using the project's scripts/build-ffmpeg-decoder.sh and the AndroidX Media3 decoder_ffmpeg source."
    ),
    OpenSourceLicenceEntry(
        name = "AndroidX Media3 (ExoPlayer & decoder_ffmpeg)",
        licence = "Apache License 2.0",
        notice = "Copyright The Android Open Source Project. Licensed under the Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0)."
    ),
    OpenSourceLicenceEntry(
        name = "libass / libass-android (ass-media)",
        licence = "ISC License / Apache License 2.0",
        notice = "ASS/SSA subtitle rendering powered by libass (ISC License) via io.github.peerless2012:ass-media (Apache License 2.0)."
    ),
    OpenSourceLicenceEntry(
        name = "AndroidX Jetpack, Compose & Compose for TV",
        licence = "Apache License 2.0",
        notice = "Copyright The Android Open Source Project. Licensed under the Apache License, Version 2.0."
    ),
    OpenSourceLicenceEntry(
        name = "Kotlin, Kotlinx Coroutines & Kotlinx Serialization",
        licence = "Apache License 2.0",
        notice = "Copyright JetBrains s.r.o. and Kotlin Programming Language contributors. Licensed under the Apache License, Version 2.0."
    ),
    OpenSourceLicenceEntry(
        name = "OkHttp",
        licence = "Apache License 2.0",
        notice = "Copyright Square, Inc. Licensed under the Apache License, Version 2.0."
    ),
    OpenSourceLicenceEntry(
        name = "Coil",
        licence = "Apache License 2.0",
        notice = "Copyright Coil Contributors. Licensed under the Apache License, Version 2.0."
    ),
    OpenSourceLicenceEntry(
        name = "ZXing",
        licence = "Apache License 2.0",
        notice = "Copyright ZXing authors. Licensed under the Apache License, Version 2.0."
    ),
    OpenSourceLicenceEntry(
        name = "android-youtube-player",
        licence = "MIT License",
        notice = "Copyright Pierfrancesco Soffritti. Licensed under the MIT License."
    )
)

@Composable
private fun OpenSourceLicencesDialog(onDismiss: () -> Unit) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }
    BackHandler { onDismiss() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.80f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(24.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 760.dp)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(18.dp))
                .background(CineObsidian)
                .border(1.dp, CineBorder, RoundedCornerShape(18.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Open source licences",
                    color = CineTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                CineTVButton(
                    text = "Close",
                    isPrimary = true,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(closeFocus)
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(OPEN_SOURCE_LICENCES, key = { it.name }, contentType = { "licence_item" }) { entry ->
                    var focused by remember { mutableStateOf(false) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CineCard)
                            .border(
                                width = if (focused) 1.5.dp else 1.dp,
                                color = if (focused) Color.White else CineBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .padding(14.dp)
                    ) {
                        Text(
                            text = entry.name,
                            color = CineTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = entry.licence,
                            color = CineAccentRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = entry.notice,
                            color = CineTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleColorSwatchChip(
    preset: SubtitleColorPreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val chipShape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .tvFocusHighlight(
                isFocused = focused,
                shape = chipShape,
                glowColor = Color.White,
                focusedScale = 1.05f,
                focusedElevation = 10.dp,
                restingElevation = 0.dp,
                isPill = true,
                pulseGlow = false
            )
            .clip(chipShape)
            .background(
                when {
                    isSelected -> CineAccentRed.copy(alpha = 0.22f)
                    focused -> CineSurface
                    else -> CineObsidian
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    isSelected -> CineAccentRed
                    else -> CineBorder
                },
                shape = chipShape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(preset.toComposeColor(100))
                .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
        )
        Text(
            text = preset.label,
            color = if (isSelected || focused) Color.White else CineTextSecondary,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

