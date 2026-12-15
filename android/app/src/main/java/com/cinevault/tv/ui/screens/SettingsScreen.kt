package com.cinevault.tv.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Smartphone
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.network.AddonService
import com.cinevault.tv.network.CompanionSetupServer
import com.cinevault.tv.ui.components.CineChip
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.CineTVIconButton
import com.cinevault.tv.ui.components.tvFocusHighlight
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen() {
    val app = CineVaultApplication.instance
    val tmdb = app.tmdbService
    val store = app.libraryStore
    val layoutStore = app.layoutModeStore
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current

    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    val hPad = if (isMobile) 16.dp else 42.dp
    val cardPad = if (isMobile) 16.dp else 22.dp

    val activeLayoutMode by layoutStore.activeMode.collectAsState()
    val rememberChoice by layoutStore.rememberChoice.collectAsState()
    val autoplayPreviews by layoutStore.autoplayPreviews.collectAsState()
    val savedApiKey by tmdb.userApiKey.collectAsState()
    val addons by store.addons.collectAsState()

    var keyInput by remember { mutableStateOf(savedApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }

    var addonUrlInput by remember { mutableStateOf("") }
    var isInstallingAddon by remember { mutableStateOf(false) }
    var addonFeedback by remember { mutableStateOf<String?>(null) }
    var addonFeedbackOk by remember { mutableStateOf(true) }

    val companionServer = remember {
        CompanionSetupServer(
            onSetTmdbKey = { key -> tmdb.setApiKey(key) },
            onInstallAddon = { url ->
                val fetched = AddonService.fetchManifest(url)
                store.installAddon(fetched.manifestUrl, fetched.baseUrl, fetched.manifest)
                "Installed ${fetched.manifest.name} (v${fetched.manifest.version})"
            }
        )
    }
    val companionState by companionServer.state.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            companionServer.release()
        }
    }

    LaunchedEffect(savedApiKey) {
        if (savedApiKey.isNotEmpty()) {
            keyInput = savedApiKey
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = hPad, vertical = if (isMobile) 18.dp else 28.dp),
        verticalArrangement = Arrangement.spacedBy(if (isMobile) 16.dp else 22.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
    ) {
        item {
            Text(
                text = "Settings",
                color = CineTextPrimary,
                fontSize = if (isMobile) 22.sp else 28.sp,
                fontWeight = FontWeight.Bold
            )
        }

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
                        tint = CineGold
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
                            checkedThumbColor = CineObsidian,
                            checkedTrackColor = CineGold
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
                            glowColor = CineGold,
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
                            checkedThumbColor = CineObsidian,
                            checkedTrackColor = CineGold
                        )
                    )
                }
            }
        }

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
                    Icon(Icons.Default.Key, contentDescription = null, tint = CineGold)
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
                            focusedBorderColor = CineGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(
                                isFocused = keyFieldFocused,
                                shape = fieldShape,
                                glowColor = CineGold,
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
                        CircularProgressIndicator(color = CineGold, modifier = Modifier.size(22.dp))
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
                    Icon(Icons.Default.Extension, contentDescription = null, tint = CineGold)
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
                            focusedBorderColor = CineGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(
                                isFocused = addonFieldFocused,
                                shape = addonFieldShape,
                                glowColor = CineGold,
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

                addons.forEach { addon ->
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
                                checkedThumbColor = CineObsidian,
                                checkedTrackColor = CineGold
                            ),
                            modifier = Modifier
                                .tvFocusHighlight(
                                    isFocused = switchFocused,
                                    shape = RoundedCornerShape(50),
                                    glowColor = CineGold,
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
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = CineGold)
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
                        text = if (companionState.isRunning) "Stop Setup Link" else "Start Setup Link",
                        icon = Icons.Default.QrCode2,
                        isPrimary = !companionState.isRunning,
                        onClick = {
                            if (companionState.isRunning) companionServer.stop() else companionServer.start()
                        }
                    )
                }

                companionState.url?.let { setupUrl ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CineSurface)
                            .defaultMinSize(minHeight = if (isMobile) 56.dp else 64.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight()
                        ) {
                            Text(
                                text = "Open on another device (same Wi-Fi):",
                                color = CineTextSecondary,
                                fontSize = 13.sp
                            )
                            Text(
                                text = setupUrl,
                                color = CineGold,
                                fontSize = if (isMobile) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                companionState.url?.let { setupUrl ->
                    if (isMobile) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            QrCodeView(content = setupUrl, modifier = Modifier.size(140.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Scan with another device camera", color = CineTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "The link stays strictly on your local network and closes automatically when you leave Settings.",
                                    color = CineTextSecondary,
                                    fontSize = 13.sp
                                )
                                companionState.lastEventMessage?.let { evt ->
                                    Text(evt, color = Color(0xFF4CAF50), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            QrCodeView(content = setupUrl, modifier = Modifier.size(150.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).wrapContentHeight()) {
                                Text("Scan with your phone camera", color = CineTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "The link stays strictly on your local network and closes automatically when you leave Settings.",
                                    color = CineTextSecondary,
                                    fontSize = 13.sp
                                )
                                companionState.lastEventMessage?.let { evt ->
                                    Text(evt, color = Color(0xFF4CAF50), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                companionState.errorMessage?.let { err ->
                    Text(err, color = Color(0xFFCF6679), fontSize = 13.sp)
                }
            }
        }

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
                    Icon(Icons.Default.Tv, contentDescription = null, tint = CineGold)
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
