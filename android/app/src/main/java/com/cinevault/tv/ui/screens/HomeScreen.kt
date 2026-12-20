@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.screens

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.PosterFallbackBox
import com.cinevault.tv.ui.components.SHOWCASE_META_HEIGHT
import com.cinevault.tv.ui.components.SHOWCASE_ROW_SPACING
import com.cinevault.tv.ui.components.SHOWCASE_ROW_TITLE_HEIGHT
import com.cinevault.tv.ui.components.SHOWCASE_SPRING
import com.cinevault.tv.ui.components.ShowcaseMetadataPanel
import com.cinevault.tv.ui.components.ShowcaseRowTV
import com.cinevault.tv.ui.components.Top10RankNumber
import com.cinevault.tv.ui.components.showcaseCardKeyFor
import com.cinevault.tv.ui.components.showcaseRowOffsetPx
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PerfLogger
import com.cinevault.tv.util.PosterColorExtractor
import com.cinevault.tv.viewmodel.HomeCategory
import com.cinevault.tv.viewmodel.HomeRow
import com.cinevault.tv.viewmodel.HomeViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    category: HomeCategory = HomeCategory.HOME,
    onSelectCategory: (HomeCategory) -> Unit = {},
    onOpenDetail: (MediaItem) -> Unit,
    onOpenWatch: (WatchTarget) -> Unit,
    onOpenSettings: () -> Unit,
    onMoveToTopNav: () -> Boolean = { false },
    onHasRowsChanged: (Boolean) -> Unit = {},
    focusContentTrigger: Int = 0,
    sharedTrailerPlayerHolder: TrailerPreviewPlayerHolder? = null,
    isRouteActive: Boolean = true,
    homeViewModel: HomeViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val store = app.libraryStore
    val lifecycleOwner = LocalLifecycleOwner.current
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE

    LaunchedEffect(category) {
        homeViewModel.selectCategory(category)
    }

    val uiState by homeViewModel.uiState.collectAsState()
    val hasRows = uiState.feed != null && uiState.rows.isNotEmpty()
    LaunchedEffect(hasRows) {
        onHasRowsChanged(hasRows)
    }
    LaunchedEffect(hasRows, uiState.isFromCache) {
        if (hasRows) {
            withFrameNanos { }
            if (PerfLogger.markHomeRowsVisible(uiState.rows.size, uiState.isFromCache)) {
                (context as? Activity)?.reportFullyDrawn()
            }
        }
    }
    val pendingFocusRestoreKey by homeViewModel.pendingFocusRestoreKey.collectAsState()
    val autoplayPreviews by app.layoutModeStore.autoplayPreviews.collectAsState()
    val networkConnected by app.networkMonitor.isConnected.collectAsState()

    var pendingRemoveContinue by remember { mutableStateOf<PlaybackProgressItem?>(null) }

    val trailerRepository = app.trailerRepository
    val localTrailerPlayerHolder = if (sharedTrailerPlayerHolder == null) {
        remember(context.applicationContext) {
            TrailerPreviewPlayerHolder(context.applicationContext) { app.baseOkHttpClient }
        }
    } else {
        null
    }
    val trailerPlayerHolder = sharedTrailerPlayerHolder ?: localTrailerPlayerHolder!!
    val isSharedHolder = sharedTrailerPlayerHolder != null
    val activeSharedCardKey = LocalActiveSharedCardKey.current

    fun stopHomePreviews() {
        trailerPlayerHolder.stopAndDetachIf { !it.startsWith("detail_") }
    }

    fun openDetailFromHome(item: MediaItem, cardKey: String) {
        stopHomePreviews()
        activeSharedCardKey?.value = cardKey
        homeViewModel.recordCardSelection(cardKey)
        onOpenDetail(item)
    }

    fun resumeContinueWatching(item: MediaItem, cardKey: String) {
        val key = "${item.resolvedMediaType.rawValue}:${item.id}"
        val progress = uiState.progressByKey[key]
        if (progress != null) {
            stopHomePreviews()
            homeViewModel.recordCardSelection(cardKey)
            onOpenWatch(progress.toWatchTarget())
        } else {
            openDetailFromHome(item, cardKey)
        }
    }

    LaunchedEffect(isRouteActive) {
        if (!isRouteActive) {
            stopHomePreviews()
        }
    }

    DisposableEffect(lifecycleOwner, trailerPlayerHolder, isSharedHolder, isRouteActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (isRouteActive && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                trailerPlayerHolder.pauseForLifecycle()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isSharedHolder) {
                stopHomePreviews()
            }
        }
    }

    DisposableEffect(localTrailerPlayerHolder) {
        onDispose {
            localTrailerPlayerHolder?.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
    ) {
        when {
            uiState.isLoading && uiState.feed == null -> HomeSkeletonTV(isMobile = isMobile)
            uiState.errorMessage != null && uiState.feed == null -> HomeErrorTV(
                message = uiState.errorMessage ?: "Unable to load feed",
                isKeyMissing = uiState.isKeyMissing,
                onOpenSettings = onOpenSettings,
                onRetry = { homeViewModel.loadFeed(forceRefresh = true) }
            )
            uiState.feed != null -> {
                if (isMobile) {
                    MobileHomeContent(
                        category = uiState.category,
                        rows = uiState.rows,
                        progressByKey = uiState.progressByKey,
                        trailerRepository = trailerRepository,
                        onSelectCategory = onSelectCategory,
                        onOpenDetail = ::openDetailFromHome,
                        onResumeContinueWatching = ::resumeContinueWatching,
                        onRequestMoreRows = { homeViewModel.requestRemainingRows() },
                        onRequestRemoveContinue = { item ->
                            val key = "${item.resolvedMediaType.rawValue}:${item.id}"
                            pendingRemoveContinue = uiState.progressByKey[key]
                        }
                    )
                } else {
                    TVShowcaseHomeContent(
                        category = uiState.category,
                        isCategorySynced = uiState.category == category,
                        rows = uiState.rows,
                        progressByKey = uiState.progressByKey,
                        pendingFocusRestoreKey = pendingFocusRestoreKey,
                        autoplayPreviews = autoplayPreviews,
                        networkConnected = networkConnected,
                        isRouteActive = isRouteActive,
                        focusContentTrigger = focusContentTrigger,
                        trailerRepository = trailerRepository,
                        trailerPlayerHolder = trailerPlayerHolder,
                        onClearPendingFocusRestore = { homeViewModel.clearPendingFocusRestore() },
                        onStopHomePreviews = ::stopHomePreviews,
                        onMoveToTopNav = onMoveToTopNav,
                        onOpenDetail = ::openDetailFromHome,
                        onResumeContinueWatching = ::resumeContinueWatching,
                        onRequestMoreRows = { homeViewModel.requestRemainingRows() },
                        onRequestRemoveContinue = { item ->
                            val key = "${item.resolvedMediaType.rawValue}:${item.id}"
                            pendingRemoveContinue = uiState.progressByKey[key]
                        }
                    )
                }
            }
        }
    }

    pendingRemoveContinue?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingRemoveContinue = null },
            containerColor = CineCard,
            titleContentColor = CineTextPrimary,
            textContentColor = CineTextSecondary,
            title = { Text("Remove from Continue Watching?") },
            text = { Text("Remove ${item.title} from your Continue Watching row?") },
            confirmButton = {
                TextButton(onClick = {
                    store.removeContinueWatching(item.id)
                    pendingRemoveContinue = null
                }) {
                    Text("Remove", color = Color(0xFFCF6679))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveContinue = null }) {
                    Text("Cancel", color = CineGold)
                }
            }
        )
    }
}

private fun findCardPosition(rows: List<HomeRow>, cardKey: String?): Pair<Int, Int>? {
    if (cardKey == null) return null
    for (rIdx in rows.indices) {
        val row = rows[rIdx]
        val cIdx = row.items.indexOfFirst { showcaseCardKeyFor(row.id, it) == cardKey }
        if (cIdx >= 0) return rIdx to cIdx
    }
    return null
}

@Composable
private fun TVShowcaseHomeContent(
    category: HomeCategory,
    isCategorySynced: Boolean,
    rows: List<HomeRow>,
    progressByKey: Map<String, PlaybackProgressItem>,
    pendingFocusRestoreKey: String?,
    autoplayPreviews: Boolean,
    networkConnected: Boolean,
    isRouteActive: Boolean,
    focusContentTrigger: Int,
    trailerRepository: TrailerRepository,
    trailerPlayerHolder: TrailerPreviewPlayerHolder,
    onClearPendingFocusRestore: () -> Unit,
    onStopHomePreviews: () -> Unit,
    onMoveToTopNav: () -> Boolean,
    onOpenDetail: (MediaItem, String) -> Unit,
    onResumeContinueWatching: (MediaItem, String) -> Unit,
    onRequestMoreRows: () -> Unit,
    onRequestRemoveContinue: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val scope = rememberCoroutineScope()
    val stageFocusRequester = remember { FocusRequester() }

    // Resolve any pending Back-from-Details position synchronously on frame 0 so the shared
    // element transition and resting showcase slot align immediately without a sweep.
    val initialRestore = remember { findCardPosition(rows, pendingFocusRestoreKey) }
    val activeRowByCategory = remember {
        mutableStateMapOf<HomeCategory, Int>().apply {
            if (initialRestore != null) put(category, initialRestore.first)
        }
    }
    val selectedColByRowId = remember {
        mutableStateMapOf<String, Int>().apply {
            if (initialRestore != null) {
                rows.getOrNull(initialRestore.first)?.let { put(it.id, initialRestore.second) }
            }
        }
    }

    var isContentFocused by remember { mutableStateOf(false) }
    var isStageAttached by remember { mutableStateOf(false) }
    var hasRequestedInitialFocus by remember { mutableStateOf(false) }
    var handledFocusTrigger by remember { mutableIntStateOf(focusContentTrigger) }
    var snapToken by remember { mutableIntStateOf(0) }
    var lastCategory by remember { mutableStateOf(category) }

    val safeActiveRow = if (rows.isEmpty()) 0 else (activeRowByCategory[category] ?: 0).coerceIn(0, rows.lastIndex)

    LaunchedEffect(safeActiveRow) {
        if (safeActiveRow >= 1) {
            onRequestMoreRows()
        }
    }

    // Soft ambient radial tint derived from the focused title's poster palette.
    val activeRowObj = rows.getOrNull(safeActiveRow)
    val activeColIdx = if (activeRowObj != null && activeRowObj.items.isNotEmpty()) {
        (selectedColByRowId[activeRowObj.id] ?: 0).coerceIn(0, activeRowObj.items.lastIndex)
    } else {
        0
    }
    val activeTitleItem = activeRowObj?.items?.getOrNull(activeColIdx)
    val activeTintKey = activeTitleItem?.let { "${it.resolvedMediaType.rawValue}:${it.id}" }
    val activeTintUrl = activeTitleItem?.cardPosterURL ?: activeTitleItem?.cardBackdropURL
    var targetAmbientColor by remember {
        mutableStateOf(
            activeTintKey?.let { key ->
                PosterColorExtractor.cachedPalette(key)?.let { p ->
                    lerp(p.primaryColor, p.accentColor, 0.24f).copy(alpha = 0.42f)
                }
            } ?: Color.Transparent
        )
    }
    val ambientColorState = animateColorAsState(
        targetValue = targetAmbientColor,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "homeAmbientBackdropTint"
    )
    LaunchedEffect(activeTintKey, activeTintUrl) {
        val key = activeTintKey ?: return@LaunchedEffect
        val cached = PosterColorExtractor.cachedPalette(key)
        if (cached != null) {
            targetAmbientColor = lerp(cached.primaryColor, cached.accentColor, 0.24f).copy(alpha = 0.42f)
            return@LaunchedEffect
        }
        val url = activeTintUrl ?: return@LaunchedEffect
        delay(220L)
        val extracted = PosterColorExtractor.extractPalette(
            context = context,
            imageLoader = context.imageLoader,
            cacheKey = key,
            url = url
        )
        if (extracted != null) {
            targetAmbientColor = lerp(extracted.primaryColor, extracted.accentColor, 0.24f).copy(alpha = 0.42f)
        }
    }

    // Single continuous vertical cursor driving BOTH row scrolling and row expansion in lockstep.
    val vPosAnim = remember { Animatable((initialRestore?.first ?: 0).toFloat()) }
    var lastAppliedSnap by remember { mutableIntStateOf(0) }

    LaunchedEffect(safeActiveRow, category, snapToken, rows.isEmpty()) {
        if (rows.isEmpty()) return@LaunchedEffect
        val target = safeActiveRow.toFloat()
        if (lastCategory != category || lastAppliedSnap != snapToken) {
            if (lastCategory != category) {
                onStopHomePreviews()
                lastCategory = category
            }
            lastAppliedSnap = snapToken
            vPosAnim.snapTo(target)
        } else if (abs(vPosAnim.value - target) > 0.0005f) {
            vPosAnim.animateTo(targetValue = target, animationSpec = SHOWCASE_SPRING)
        }
    }

    val autoplayAllowed = remember(autoplayPreviews, isRouteActive, networkConnected) {
        TrailerRepository.canAutoplay(
            context = context,
            autoplaySettingEnabled = autoplayPreviews && isRouteActive,
            networkMonitor = app.networkMonitor,
            isScrollingFast = false,
            isHeroTrailerPlaying = false
        )
    }

    // Drop focus from the top navigation bar (or Back-to-Home) straight onto the showcase stage.
    LaunchedEffect(focusContentTrigger, isCategorySynced, rows.isNotEmpty(), isStageAttached) {
        if (focusContentTrigger > handledFocusTrigger && isCategorySynced && rows.isNotEmpty() && isStageAttached) {
            handledFocusTrigger = focusContentTrigger
            withFrameNanos { }
            runCatching { stageFocusRequester.requestFocus() }
        }
    }

    // Focus the showcase stage once on initial launch (when no restore is pending).
    LaunchedEffect(rows.isNotEmpty(), isRouteActive, pendingFocusRestoreKey, isStageAttached) {
        if (!hasRequestedInitialFocus && rows.isNotEmpty() && isRouteActive && pendingFocusRestoreKey == null && isStageAttached) {
            withFrameNanos { }
            val focused = runCatching {
                stageFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (focused) hasRequestedInitialFocus = true
        }
    }

    // Restore exact row, card, and focus after returning from Details or the player.
    LaunchedEffect(pendingFocusRestoreKey, rows, isRouteActive, isStageAttached) {
        val restoreKey = pendingFocusRestoreKey ?: return@LaunchedEffect
        if (!isRouteActive || rows.isEmpty() || !isStageAttached) return@LaunchedEffect
        val match = findCardPosition(rows, restoreKey)
        if (match != null) {
            val matchedRow = rows[match.first]
            activeRowByCategory[category] = match.first
            selectedColByRowId[matchedRow.id] = match.second
            hasRequestedInitialFocus = true
            snapToken++
            withFrameNanos { }
            runCatching { stageFocusRequester.requestFocus() }
        }
        onClearPendingFocusRestore()
    }

    // Keep D-pad key handler state current without re-allocating focus modifiers per step.
    val latestRows by rememberUpdatedState(rows)
    val latestCategory by rememberUpdatedState(category)
    val latestActiveRow by rememberUpdatedState(safeActiveRow)
    val latestOnMoveToTopNav by rememberUpdatedState(onMoveToTopNav)
    val latestOnOpenDetail by rememberUpdatedState(onOpenDetail)
    val latestOnResume by rememberUpdatedState(onResumeContinueWatching)
    val latestOnRemove by rememberUpdatedState(onRequestRemoveContinue)

    var selectPressed by remember { mutableStateOf(false) }
    var longPressTriggered by remember { mutableStateOf(false) }
    var pendingSelectRow by remember { mutableStateOf<HomeRow?>(null) }
    var pendingSelectItem by remember { mutableStateOf<MediaItem?>(null) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }

    fun activateCard(row: HomeRow, item: MediaItem) {
        val cardKey = showcaseCardKeyFor(row.id, item)
        if (row.isContinueWatching) {
            latestOnResume(item, cardKey)
        } else {
            latestOnOpenDetail(item, cardKey)
        }
    }

    if (rows.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Nothing to show in ${category.label} yet.",
                color = CineTextSecondary,
                fontSize = 16.sp
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(CineObsidian)
                val ambient = ambientColorState.value
                if (ambient.alpha > 0.005f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to ambient,
                                0.50f to ambient.copy(alpha = ambient.alpha * 0.34f),
                                1.0f to Color.Transparent
                            ),
                            center = Offset(size.width * 0.14f, size.height * 0.06f),
                            radius = maxOf(size.width, size.height) * 0.92f
                        )
                    )
                }
            }
    ) {
        DisposableEffect(Unit) {
            isStageAttached = true
            onDispose {
                isStageAttached = false
                selectPressed = false
                longPressJob?.cancel()
            }
        }

        val density = LocalDensity.current
        val horizontalPadding = 48.dp
        val topPadding = 76.dp
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        val cardHeight = (viewportHeight * 0.51f).coerceIn(190.dp, 260.dp)
        val expandedWidth = (cardHeight * (16f / 9f)).coerceAtMost(viewportWidth * 0.49f)
        val posterWidth = (cardHeight * 0.65f).coerceIn(120.dp, 174.dp)

        val viewportWInt = with(density) { viewportWidth.roundToPx() }.coerceAtLeast(1)
        val viewportHInt = with(density) { viewportHeight.roundToPx() }.coerceAtLeast(1)
        val topPadPx = with(density) { topPadding.toPx() }
        val collapsedRowHPx = with(density) { (SHOWCASE_ROW_TITLE_HEIGHT + cardHeight).toPx() }
        val metaHPx = with(density) { SHOWCASE_META_HEIGHT.toPx() }
        val rowSpacingPx = with(density) { SHOWCASE_ROW_SPACING.toPx() }
        val expandedRowHInt = (collapsedRowHPx + metaHPx).roundToInt().coerceAtLeast(1)

        // Compose only the active row, one row above, and up to two peeking rows below.
        val visibleRowRange by remember(rows.size) {
            derivedStateOf {
                val vp = vPosAnim.value
                val start = (floor(vp).toInt() - 1).coerceIn(0, rows.lastIndex)
                val end = (ceil(vp).toInt() + 2).coerceIn(start, rows.lastIndex)
                start..end
            }
        }
        val visibleRowIndices = remember(visibleRowRange.first, visibleRowRange.last) {
            (visibleRowRange.first..visibleRowRange.last).toList()
        }
        val fixedRowConstraints = remember(viewportWInt, expandedRowHInt) {
            Constraints.fixed(viewportWInt, expandedRowHInt)
        }
        val isContentFocusedProvider = remember { { isContentFocused } }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .focusRequester(stageFocusRequester)
                .onFocusChanged { state ->
                    isContentFocused = state.hasFocus
                    if (!state.hasFocus) {
                        selectPressed = false
                        longPressJob?.cancel()
                    }
                }
                .onPreviewKeyEvent { event ->
                    val currentRows = latestRows
                    if (currentRows.isEmpty()) return@onPreviewKeyEvent false
                    val rIdx = latestActiveRow.coerceIn(0, currentRows.lastIndex)
                    val curRow = currentRows[rIdx]
                    val isSelectKey = event.key == Key.DirectionCenter ||
                        event.key == Key.Enter ||
                        event.key == Key.NumPadEnter

                    if (isSelectKey) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.repeatCount == 0 && curRow.items.isNotEmpty()) {
                                    val cIdx = (selectedColByRowId[curRow.id] ?: 0).coerceIn(0, curRow.items.lastIndex)
                                    val item = curRow.items[cIdx]
                                    selectPressed = true
                                    longPressTriggered = false
                                    pendingSelectRow = curRow
                                    pendingSelectItem = item
                                    longPressJob?.cancel()
                                    if (curRow.isContinueWatching) {
                                        longPressJob = scope.launch {
                                            delay(550L)
                                            if (selectPressed) {
                                                longPressTriggered = true
                                                selectPressed = false
                                                latestOnRemove(item)
                                            }
                                        }
                                    }
                                }
                                true
                            }
                            KeyEventType.KeyUp -> {
                                longPressJob?.cancel()
                                val wasPressed = selectPressed
                                val wasLong = longPressTriggered
                                val rowToOpen = pendingSelectRow
                                val itemToOpen = pendingSelectItem
                                selectPressed = false
                                longPressTriggered = false
                                if (wasPressed && !wasLong && rowToOpen != null && itemToOpen != null) {
                                    activateCard(rowToOpen, itemToOpen)
                                }
                                true
                            }
                            else -> false
                        }
                    } else if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.DirectionLeft -> {
                                if (curRow.items.isNotEmpty()) {
                                    val cIdx = (selectedColByRowId[curRow.id] ?: 0).coerceIn(0, curRow.items.lastIndex)
                                    if (cIdx > 0) {
                                        selectedColByRowId[curRow.id] = cIdx - 1
                                    }
                                }
                                true
                            }
                            Key.DirectionRight -> {
                                if (curRow.items.isNotEmpty()) {
                                    val cIdx = (selectedColByRowId[curRow.id] ?: 0).coerceIn(0, curRow.items.lastIndex)
                                    if (cIdx < curRow.items.lastIndex) {
                                        selectedColByRowId[curRow.id] = cIdx + 1
                                    }
                                }
                                true
                            }
                            Key.DirectionUp -> {
                                if (rIdx == 0) {
                                    latestOnMoveToTopNav()
                                } else {
                                    activeRowByCategory[latestCategory] = rIdx - 1
                                    true
                                }
                            }
                            Key.DirectionDown -> {
                                if (rIdx < currentRows.lastIndex) {
                                    activeRowByCategory[latestCategory] = rIdx + 1
                                }
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
        ) {
            Layout(
                content = {
                    for (rowIndex in visibleRowIndices) {
                        val row = rows[rowIndex]
                        val isRowActive = rowIndex == safeActiveRow
                        val isAdjacentRow = abs(rowIndex - safeActiveRow) == 1
                        val selectedCol = (selectedColByRowId[row.id] ?: 0).coerceIn(0, (row.items.lastIndex).coerceAtLeast(0))

                        key(row.id) {
                            val rowExpandProvider = remember(rowIndex, vPosAnim) {
                                { (1f - abs(rowIndex - vPosAnim.value)).coerceIn(0f, 1f) }
                            }
                            ShowcaseRowTV(
                                row = row,
                                isRowActive = isRowActive,
                                isAdjacentRow = isAdjacentRow,
                                rowExpandProvider = rowExpandProvider,
                                isContentFocusedProvider = isContentFocusedProvider,
                                isContentFocused = isContentFocused,
                                isRouteActive = isRouteActive,
                                selectedColIndex = selectedCol,
                                snapToken = snapToken,
                                horizontalPadding = horizontalPadding,
                                expandedWidth = expandedWidth,
                                posterWidth = posterWidth,
                                cardHeight = cardHeight,
                                progressByKey = progressByKey,
                                autoplayAllowed = autoplayAllowed,
                                trailerRepository = trailerRepository,
                                trailerPlayerHolder = trailerPlayerHolder,
                                onTapCard = { col ->
                                    runCatching { stageFocusRequester.requestFocus() }
                                    val curCol = (selectedColByRowId[row.id] ?: 0).coerceIn(0, (row.items.lastIndex).coerceAtLeast(0))
                                    if (rowIndex == latestActiveRow && col == curCol) {
                                        row.items.getOrNull(col)?.let { activateCard(row, it) }
                                    } else {
                                        activeRowByCategory[latestCategory] = rowIndex
                                        selectedColByRowId[row.id] = col
                                    }
                                },
                                onLongPressCard = if (row.isContinueWatching) {
                                    { col: Int ->
                                        val target = row.items.getOrNull(col)
                                        if (target != null) latestOnRemove(target)
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { measurables, _ ->
                val placeables = ArrayList<Placeable>(measurables.size)
                for (i in measurables.indices) {
                    placeables.add(measurables[i].measure(fixedRowConstraints))
                }
                layout(viewportWInt, viewportHInt) {
                    for (i in placeables.indices) {
                        val rowIndex = visibleRowIndices[i]
                        placeables[i].placeRelativeWithLayer(x = 0, y = 0) {
                            val vp = vPosAnim.value
                            translationY = topPadPx + showcaseRowOffsetPx(
                                dv = rowIndex - vp,
                                collapsedH = collapsedRowHPx,
                                metaH = metaHPx,
                                spacing = rowSpacingPx
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileHomeContent(
    category: HomeCategory,
    rows: List<HomeRow>,
    progressByKey: Map<String, PlaybackProgressItem>,
    trailerRepository: TrailerRepository,
    onSelectCategory: (HomeCategory) -> Unit,
    onOpenDetail: (MediaItem, String) -> Unit,
    onResumeContinueWatching: (MediaItem, String) -> Unit,
    onRequestMoreRows: () -> Unit,
    onRequestRemoveContinue: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    LaunchedEffect(category) {
        listState.scrollToItem(0)
    }
    LaunchedEffect(listState.firstVisibleItemIndex) {
        if (listState.firstVisibleItemIndex >= 2) {
            onRequestMoreRows()
        }
    }
    val featuredRow = rows.firstOrNull { !it.isContinueWatching } ?: rows.firstOrNull()
    val featuredItem = featuredRow?.items?.firstOrNull()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "mobile_header", contentType = "mobile_header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CineVault",
                        color = CineTextPrimary,
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CV",
                        color = CineGold,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeCategory.entries.forEach { cat ->
                        val selected = category == cat
                        val pillShape = RoundedCornerShape(50)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (selected) Color(0xFF2B2B33) else Color.Transparent, pillShape)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f),
                                    shape = pillShape
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelectCategory(cat) }
                                )
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = cat.label,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (featuredItem != null && featuredRow != null) {
            item(key = "mobile_featured_${category.name}_${featuredItem.id}", contentType = "mobile_featured") {
                val featuredKey = "mobile_feat_${featuredItem.resolvedMediaType.rawValue}_${featuredItem.id}"
                val itemCacheKey = "${featuredItem.resolvedMediaType.rawValue}:${featuredItem.id}"
                var meta by remember(itemCacheKey) {
                    mutableStateOf(trailerRepository.quickFallbackMetadata(featuredItem))
                }
                LaunchedEffect(itemCacheKey) {
                    delay(120L)
                    meta = trailerRepository.resolvePreviewMetadata(featuredItem, allowNetwork = true)
                }
                val artUrl = featuredItem.cardBackdropURL
                    ?: meta.backdropUrl?.replace("/t/p/w1280/", "/t/p/w780/")
                    ?: featuredItem.cardPosterURL
                val artRequest = remember(artUrl) {
                    artUrl?.let {
                        ImageRequest.Builder(context)
                            .data(it)
                            .size(780, 439)
                            .scale(Scale.FILL)
                            .crossfade(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                    }
                }
                val logoRequest = remember(meta.logoUrl) {
                    meta.logoUrl?.let {
                        ImageRequest.Builder(context)
                            .data(it)
                            .size(440, 140)
                            .scale(Scale.FIT)
                            .crossfade(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CineCard)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                            .clickable(onClick = { onOpenDetail(featuredItem, featuredKey) })
                    ) {
                        if (artRequest != null) {
                            Image(
                                painter = rememberAsyncImagePainter(model = artRequest),
                                contentDescription = featuredItem.displayTitle,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            PosterFallbackBox(title = featuredItem.displayTitle)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.50f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = 0.86f)
                                        )
                                    )
                                )
                        )
                        Box(
                            contentAlignment = Alignment.BottomStart,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                                .widthIn(max = 200.dp)
                                .heightIn(max = 56.dp)
                        ) {
                            val logoPainter = logoRequest?.let { rememberAsyncImagePainter(model = it) }
                            if (logoPainter != null && logoPainter.state is AsyncImagePainter.State.Success) {
                                Image(
                                    painter = logoPainter,
                                    contentDescription = featuredItem.displayTitle,
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.BottomStart,
                                    modifier = Modifier.widthIn(max = 196.dp).heightIn(max = 54.dp)
                                )
                            } else {
                                Text(
                                    text = featuredItem.displayTitle,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    ShowcaseMetadataPanel(
                        item = featuredItem,
                        metadata = meta,
                        progressItem = null,
                        isContinueWatching = false,
                        horizontalPadding = 16.dp,
                        maxWidth = 520.dp
                    )
                }
            }
        }

        items(items = rows, key = { it.id }, contentType = { "mobile_row" }) { row ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    if (row.isRanked) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CineAccentRed)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "TOP 10",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = row.title,
                        color = CineTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.35).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (row.isRanked) 8.dp else 10.dp)
                ) {
                    itemsIndexed(
                        items = row.items,
                        key = { _, it -> showcaseCardKeyFor(row.id, it) },
                        contentType = { _, _ -> if (row.isRanked) "mobile_ranked_poster" else "mobile_poster" }
                    ) { index, item ->
                        val cardKey = showcaseCardKeyFor(row.id, item)
                        val progress = progressByKey["${item.resolvedMediaType.rawValue}:${item.id}"]
                        val fraction = progress?.progressFraction?.toFloat()?.coerceIn(0f, 1f) ?: 0f
                        val posterRequest = remember(item.cardPosterURL) {
                            item.cardPosterURL?.let {
                                ImageRequest.Builder(context)
                                    .data(it)
                                    .size(342, 513)
                                    .scale(Scale.FILL)
                                    .crossfade(true)
                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                    .diskCachePolicy(CachePolicy.ENABLED)
                                    .build()
                            }
                        }
                        val posterContent: @Composable BoxScope.() -> Unit = {
                            if (posterRequest != null) {
                                val painter = rememberAsyncImagePainter(model = posterRequest)
                                if (painter.state is AsyncImagePainter.State.Error) {
                                    PosterFallbackBox(title = item.displayTitle)
                                } else {
                                    Image(
                                        painter = painter,
                                        contentDescription = item.displayTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                PosterFallbackBox(title = item.displayTitle)
                            }
                            if (fraction > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(Color.White.copy(alpha = 0.24f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction.coerceAtLeast(0.04f))
                                            .background(CineAccentRed)
                                    )
                                }
                            }
                        }
                        if (row.isRanked) {
                            Box(
                                modifier = Modifier
                                    .width(166.dp)
                                    .height(180.dp)
                                    .combinedClickable(
                                        onClick = { onOpenDetail(item, cardKey) }
                                    )
                            ) {
                                Top10RankNumber(
                                    rank = index + 1,
                                    isCompact = true,
                                    outlineAlphaProvider = { 0.80f },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .align(Alignment.BottomStart)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .height(171.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CineCard)
                                ) {
                                    posterContent()
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CineCard)
                                    .combinedClickable(
                                        onClick = {
                                            if (row.isContinueWatching) onResumeContinueWatching(item, cardKey)
                                            else onOpenDetail(item, cardKey)
                                        },
                                        onLongClick = if (row.isContinueWatching) {
                                            { onRequestRemoveContinue(item) }
                                        } else null
                                    )
                            ) {
                                posterContent()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSkeletonTV(isMobile: Boolean) {
    val hPad = if (isMobile) 16.dp else 48.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(start = hPad, end = hPad, top = if (isMobile) 12.dp else 80.dp)
    ) {
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CineSurface)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(if (isMobile) 280.dp else 420.dp)
                    .height(if (isMobile) 164.dp else 236.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CineSurface)
            )
            repeat(if (isMobile) 1 else 3) {
                Box(
                    modifier = Modifier
                        .width(if (isMobile) 110.dp else 154.dp)
                        .height(if (isMobile) 164.dp else 236.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CineCard)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(240.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CineSurface)
        )
        Box(
            modifier = Modifier
                .width(if (isMobile) 260.dp else 440.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CineCard)
        )
        Box(
            modifier = Modifier
                .width(if (isMobile) 220.dp else 380.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CineCard)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CineCard)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(if (isMobile) 3 else 5) {
                Box(
                    modifier = Modifier
                        .width(if (isMobile) 110.dp else 154.dp)
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CineCard)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeErrorTV(
    message: String,
    isKeyMissing: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit
) {
    val isMobile = LocalAppLayoutMode.current == AppLayoutMode.MOBILE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(if (isMobile) 24.dp else 48.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Icon(
                imageVector = if (isKeyMissing) Icons.Default.Key else Icons.Default.WifiOff,
                contentDescription = null,
                tint = CineGold,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = if (isKeyMissing) "TMDB Configuration Needed" else "Unable to Load Feed",
                color = CineTextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                color = CineTextSecondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isKeyMissing) {
                    CineTVButton(
                        text = "Open Settings & Add Key",
                        isPrimary = true,
                        onClick = onOpenSettings
                    )
                }
                CineTVButton(
                    text = "Retry",
                    isPrimary = !isKeyMissing,
                    onClick = onRetry
                )
            }
        }
    }
}
