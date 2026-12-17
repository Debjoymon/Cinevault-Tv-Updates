@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cinevault.tv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.cinevault.tv.CineVaultApplication
import com.cinevault.tv.LocalActiveSharedCardKey
import com.cinevault.tv.data.TrailerRepository
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.PlaybackProgressItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineTVButton
import com.cinevault.tv.ui.components.NoOpBringIntoViewSpec
import com.cinevault.tv.ui.components.PosterFallbackBox
import com.cinevault.tv.ui.components.ShowcaseMetadataPanel
import com.cinevault.tv.ui.components.ShowcaseRowTV
import com.cinevault.tv.ui.components.showcaseCardKeyFor
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.viewmodel.HomeCategory
import com.cinevault.tv.viewmodel.HomeRow
import com.cinevault.tv.viewmodel.HomeViewModel
import kotlinx.coroutines.delay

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
    val pendingFocusRestoreKey by homeViewModel.pendingFocusRestoreKey.collectAsState()
    val autoplayPreviews by app.layoutModeStore.autoplayPreviews.collectAsState()
    val networkConnected by app.networkMonitor.isConnected.collectAsState()

    var pendingRemoveContinue by remember { mutableStateOf<PlaybackProgressItem?>(null) }

    val trailerRepository = remember { TrailerRepository(app.tmdbService) }
    val localTrailerPlayerHolder = if (sharedTrailerPlayerHolder == null) {
        remember(context.applicationContext) { TrailerPreviewPlayerHolder(context.applicationContext) }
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
    onRequestRemoveContinue: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    val activeRowByCategory = remember { mutableStateMapOf<HomeCategory, Int>() }
    val selectedColByRowId = remember { mutableStateMapOf<String, Int>() }
    val cardFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val composedCardKeys = remember { mutableSetOf<String>() }

    var isContentFocused by remember { mutableStateOf(false) }
    var hasRequestedInitialFocus by remember { mutableStateOf(false) }
    var handledFocusTrigger by remember { mutableIntStateOf(focusContentTrigger) }
    var rowJumpToken by remember { mutableIntStateOf(0) }
    var pendingRowJump by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val focusRequesterForKey = remember {
        { key: String -> cardFocusRequesters.getOrPut(key) { FocusRequester() } }
    }
    val isCardComposed = remember {
        { key: String -> composedCardKeys.contains(key) }
    }
    val onCardComposed: (String, Boolean) -> Unit = remember {
        { key: String, attached: Boolean ->
            if (attached) composedCardKeys.add(key) else composedCardKeys.remove(key)
        }
    }

    val safeActiveRow = if (rows.isEmpty()) 0 else (activeRowByCategory[category] ?: 0).coerceIn(0, rows.lastIndex)

    val isParentScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    val autoplayAllowed = remember(autoplayPreviews, isRouteActive, networkConnected, isParentScrolling) {
        TrailerRepository.canAutoplay(
            context = context,
            autoplaySettingEnabled = autoplayPreviews && isRouteActive,
            networkMonitor = app.networkMonitor,
            isScrollingFast = isParentScrolling,
            isHeroTrailerPlaying = false
        )
    }

    LaunchedEffect(isParentScrolling) {
        if (isParentScrolling) {
            onStopHomePreviews()
        }
    }

    // Align the vertical list to the remembered active row when switching top categories.
    LaunchedEffect(category) {
        onStopHomePreviews()
        val savedRow = (activeRowByCategory[category] ?: 0).coerceIn(0, (rows.lastIndex).coerceAtLeast(0))
        listState.scrollToItem(index = savedRow, scrollOffset = 0)
    }

    // Smoothly align the newly focused row to the top edge beneath the navigation bar.
    LaunchedEffect(safeActiveRow, rows.size, rowJumpToken) {
        if (rows.isNotEmpty() && (listState.firstVisibleItemIndex != safeActiveRow || listState.firstVisibleItemScrollOffset != 0)) {
            listState.animateScrollToItem(index = safeActiveRow, scrollOffset = 0)
        }
    }

    // Handle explicit D-pad Up/Down jumps between rows (including rows scrolling back into composition).
    LaunchedEffect(rowJumpToken) {
        if (rowJumpToken == 0) return@LaunchedEffect
        val target = pendingRowJump ?: return@LaunchedEffect
        val targetRow = target.first.coerceIn(0, (rows.lastIndex).coerceAtLeast(0))
        val row = rows.getOrNull(targetRow) ?: return@LaunchedEffect
        if (row.items.isEmpty()) return@LaunchedEffect
        val targetCol = target.second.coerceIn(0, row.items.lastIndex)
        val targetKey = showcaseCardKeyFor(row.id, row.items[targetCol])
        for (attempt in 0 until 26) {
            withFrameNanos { }
            if (composedCardKeys.contains(targetKey)) {
                val moved = runCatching {
                    focusRequesterForKey(targetKey).requestFocus()
                    true
                }.getOrDefault(false)
                if (moved) break
            }
        }
    }

    // Drop focus from the top navigation bar (or Back-to-Home) straight onto the active row's selected card.
    LaunchedEffect(focusContentTrigger, isCategorySynced, rows.isNotEmpty()) {
        if (focusContentTrigger > handledFocusTrigger && isCategorySynced && rows.isNotEmpty()) {
            handledFocusTrigger = focusContentTrigger
            val row = rows[safeActiveRow]
            if (row.items.isNotEmpty()) {
                val col = (selectedColByRowId[row.id] ?: 0).coerceIn(0, row.items.lastIndex)
                pendingRowJump = safeActiveRow to col
                rowJumpToken++
            }
        }
    }

    // Focus the first expanded showcase card once on initial launch.
    LaunchedEffect(rows.isNotEmpty(), isRouteActive, pendingFocusRestoreKey) {
        if (!hasRequestedInitialFocus && rows.isNotEmpty() && isRouteActive && pendingFocusRestoreKey == null) {
            val row = rows[safeActiveRow]
            val col = (selectedColByRowId[row.id] ?: 0).coerceIn(0, row.items.lastIndex)
            val targetKey = showcaseCardKeyFor(row.id, row.items[col])
            for (attempt in 0 until 16) {
                withFrameNanos { }
                if (composedCardKeys.contains(targetKey)) {
                    val focused = runCatching {
                        focusRequesterForKey(targetKey).requestFocus()
                        true
                    }.getOrDefault(false)
                    if (focused) {
                        hasRequestedInitialFocus = true
                        break
                    }
                }
            }
        }
    }

    // Restore exact row, card, and focus after returning from Details or the player.
    LaunchedEffect(pendingFocusRestoreKey, rows, isRouteActive) {
        val restoreKey = pendingFocusRestoreKey ?: return@LaunchedEffect
        if (!isRouteActive || rows.isEmpty()) return@LaunchedEffect
        var matchedRowIdx = -1
        var matchedColIdx = -1
        for (rIdx in rows.indices) {
            val row = rows[rIdx]
            val cIdx = row.items.indexOfFirst { showcaseCardKeyFor(row.id, it) == restoreKey }
            if (cIdx >= 0) {
                matchedRowIdx = rIdx
                matchedColIdx = cIdx
                break
            }
        }
        if (matchedRowIdx >= 0) {
            val matchedRow = rows[matchedRowIdx]
            activeRowByCategory[category] = matchedRowIdx
            selectedColByRowId[matchedRow.id] = matchedColIdx
            hasRequestedInitialFocus = true
            listState.scrollToItem(index = matchedRowIdx, scrollOffset = 0)
            for (attempt in 0 until 16) {
                withFrameNanos { }
                if (composedCardKeys.contains(restoreKey)) {
                    val restored = runCatching {
                        focusRequesterForKey(restoreKey).requestFocus()
                        true
                    }.getOrDefault(false)
                    if (restored) break
                }
            }
        }
        onClearPendingFocusRestore()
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val horizontalPadding = 48.dp
            val viewportWidth = maxWidth
            val viewportHeight = maxHeight
            val cardHeight = (viewportHeight * 0.51f).coerceIn(190.dp, 260.dp)
            val expandedWidth = (cardHeight * (16f / 9f)).coerceAtMost(viewportWidth * 0.49f)
            val posterWidth = (cardHeight * 0.65f).coerceIn(120.dp, 174.dp)
            val bottomPadding = (viewportHeight * 0.46f).coerceAtLeast(180.dp)

            CompositionLocalProvider(LocalBringIntoViewSpec provides NoOpBringIntoViewSpec) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .onFocusChanged { isContentFocused = it.hasFocus }
                ) {
                    itemsIndexed(
                        items = rows,
                        key = { _, row -> row.id },
                        contentType = { _, _ -> "showcase_row" }
                    ) { rowIndex, row ->
                        val isRowActive = rowIndex == safeActiveRow
                        val selectedCol = (selectedColByRowId[row.id] ?: 0).coerceIn(0, row.items.lastIndex)

                        ShowcaseRowTV(
                            row = row,
                            rowIndex = rowIndex,
                            totalRows = rows.size,
                            isRowActive = isRowActive,
                            isContentFocused = isContentFocused,
                            isRouteActive = isRouteActive,
                            selectedColIndex = selectedCol,
                            horizontalPadding = horizontalPadding,
                            viewportWidth = viewportWidth,
                            expandedWidth = expandedWidth,
                            posterWidth = posterWidth,
                            cardHeight = cardHeight,
                            progressByKey = progressByKey,
                            autoplayAllowed = autoplayAllowed,
                            trailerRepository = trailerRepository,
                            trailerPlayerHolder = trailerPlayerHolder,
                            focusRequesterForKey = focusRequesterForKey,
                            isCardComposed = isCardComposed,
                            onCardComposed = onCardComposed,
                            onSelectedColChanged = { newCol ->
                                selectedColByRowId[row.id] = newCol
                                activeRowByCategory[category] = rowIndex
                            },
                            onRowCardFocused = { colIndex ->
                                activeRowByCategory[category] = rowIndex
                                selectedColByRowId[row.id] = colIndex
                                hasRequestedInitialFocus = true
                            },
                            onMoveUpFromRow = {
                                if (rowIndex == 0) {
                                    onMoveToTopNav()
                                } else {
                                    val prevIndex = rowIndex - 1
                                    val prevRow = rows.getOrNull(prevIndex)
                                    if (prevRow != null && prevRow.items.isNotEmpty()) {
                                        val prevCol = (selectedColByRowId[prevRow.id] ?: 0).coerceIn(0, prevRow.items.lastIndex)
                                        activeRowByCategory[category] = prevIndex
                                        pendingRowJump = prevIndex to prevCol
                                        rowJumpToken++
                                        true
                                    } else {
                                        false
                                    }
                                }
                            },
                            onMoveDownFromRow = {
                                val nextIndex = rowIndex + 1
                                val nextRow = rows.getOrNull(nextIndex)
                                if (nextRow != null && nextRow.items.isNotEmpty()) {
                                    val nextCol = (selectedColByRowId[nextRow.id] ?: 0).coerceIn(0, nextRow.items.lastIndex)
                                    activeRowByCategory[category] = nextIndex
                                    pendingRowJump = nextIndex to nextCol
                                    rowJumpToken++
                                    true
                                } else {
                                    false
                                }
                            },
                            onSelectItem = { item, cardKey ->
                                if (row.isContinueWatching) {
                                    onResumeContinueWatching(item, cardKey)
                                } else {
                                    onOpenDetail(item, cardKey)
                                }
                            },
                            onLongClickItem = if (row.isContinueWatching) onRequestRemoveContinue else null
                        )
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
    onRequestRemoveContinue: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    LaunchedEffect(category) {
        listState.scrollToItem(0)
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
                val artUrl = meta.backdropUrl ?: featuredItem.backdropURL ?: featuredItem.posterURL
                val artRequest = remember(artUrl) {
                    artUrl?.let {
                        ImageRequest.Builder(context)
                            .data(it)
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
                            .crossfade(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .size(420, 140)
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
                Text(
                    text = row.title,
                    color = CineTextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = row.items,
                        key = { showcaseCardKeyFor(row.id, it) },
                        contentType = { "mobile_poster" }
                    ) { item ->
                        val cardKey = showcaseCardKeyFor(row.id, item)
                        val progress = progressByKey["${item.resolvedMediaType.rawValue}:${item.id}"]
                        val fraction = progress?.progressFraction?.toFloat()?.coerceIn(0f, 1f) ?: 0f
                        val posterRequest = remember(item.posterURL) {
                            item.posterURL?.let {
                                ImageRequest.Builder(context)
                                    .data(it)
                                    .crossfade(true)
                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                    .diskCachePolicy(CachePolicy.ENABLED)
                                    .size(300, 450)
                                    .build()
                            }
                        }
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
                                            .background(CineGold)
                                    )
                                }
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
            .padding(start = hPad, end = hPad, top = 12.dp)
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
