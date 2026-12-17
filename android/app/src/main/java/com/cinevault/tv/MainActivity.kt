package com.cinevault.tv

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.screens.DetailScreen
import com.cinevault.tv.ui.screens.HomeScreen
import com.cinevault.tv.ui.screens.LayoutChooserScreen
import com.cinevault.tv.ui.screens.LibraryScreen
import com.cinevault.tv.ui.screens.PersonScreen
import com.cinevault.tv.ui.screens.SearchScreen
import com.cinevault.tv.ui.screens.SeeAllScreen
import com.cinevault.tv.ui.screens.SettingsScreen
import com.cinevault.tv.ui.screens.WatchScreen
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineGold
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary
import com.cinevault.tv.ui.theme.CineVaultTVTheme
import com.cinevault.tv.ui.theme.LayoutModeStore
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import java.util.concurrent.atomic.AtomicLong

private val detailNavCounter = AtomicLong(0L)

enum class TopTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    SEARCH("Search", Icons.Default.Search),
    LIBRARY("Library", Icons.Default.Bookmark),
    SETTINGS("Settings", Icons.Default.Settings)
}

sealed interface TVRoute {
    data object Root : TVRoute
    data class Detail(
        val item: MediaItem,
        val sourceCardKey: String? = null,
        val navId: Long = 0L
    ) : TVRoute
    data class Watch(val target: WatchTarget) : TVRoute
    data class Person(val personId: Int) : TVRoute
    data class SeeAll(val title: String, val items: List<MediaItem>) : TVRoute
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = androidx.compose.runtime.staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = androidx.compose.runtime.staticCompositionLocalOf<AnimatedVisibilityScope?> { null }
val LocalActiveSharedCardKey = androidx.compose.runtime.staticCompositionLocalOf<MutableState<String?>?> { null }

class MainActivity : ComponentActivity() {
    private val deepLinkWatchId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.parseColor("#07070A")
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.parseColor("#0E0E13")
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        handleWatchIntent(intent)
        setContent {
            CineVaultTVTheme {
                val pendingId by deepLinkWatchId
                CineVaultTVRoot(
                    pendingWatchId = pendingId,
                    onConsumePendingWatch = { deepLinkWatchId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWatchIntent(intent)
    }

    private fun handleWatchIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "cinevault" && uri.host == "watch") {
            val id = uri.getQueryParameter("id")?.takeIf { it.isNotBlank() }
            if (id != null) {
                deepLinkWatchId.value = id
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun CineVaultTVRoot(
    pendingWatchId: String? = null,
    onConsumePendingWatch: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = CineVaultApplication.instance
    val layoutStore = app.layoutModeStore
    val activeLayoutMode by layoutStore.activeMode.collectAsState()
    val rememberLayoutChoice by layoutStore.rememberChoice.collectAsState()

    val networkConnected by app.networkMonitor.isConnected.collectAsState()
    val continueWatching by app.libraryStore.continueWatching.collectAsState()
    var activeTab by remember { mutableStateOf(TopTab.HOME) }
    var accentColor by remember { mutableStateOf(CineGold) }
    var railExpanded by remember { mutableStateOf(false) }

    val backStack = remember { mutableStateListOf<TVRoute>(TVRoute.Root) }
    val currentRoute = backStack.lastOrNull() ?: TVRoute.Root

    LaunchedEffect(activeLayoutMode) {
        val activity = context as? Activity ?: return@LaunchedEffect
        activity.requestedOrientation = if (activeLayoutMode == AppLayoutMode.TV) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(pendingWatchId, continueWatching) {
        val watchId = pendingWatchId ?: return@LaunchedEffect
        if (activeLayoutMode == null) {
            layoutStore.switchActiveMode(AppLayoutMode.TV)
        }
        val item = continueWatching.firstOrNull { it.id == watchId }
        onConsumePendingWatch()
        if (item != null) {
            backStack.clear()
            backStack.add(TVRoute.Root)
            backStack.add(TVRoute.Watch(item.toWatchTarget()))
        }
    }

    val chosenMode = activeLayoutMode
    if (chosenMode == null) {
        LayoutChooserScreen(
            recommendedMode = layoutStore.recommendedMode,
            initialRememberChoice = rememberLayoutChoice,
            onSelectMode = { mode, remember ->
                layoutStore.chooseAtStartup(mode, remember)
            }
        )
        return
    }

    val isTvDevice = remember(context) { LayoutModeStore.isTelevisionDevice(context) }
    val showCloseOnDetail = !isTvDevice || chosenMode == AppLayoutMode.MOBILE
    val sharedTrailerPlayerHolder = remember(context.applicationContext) {
        TrailerPreviewPlayerHolder(context.applicationContext)
    }
    val activeSharedCardKey = remember { mutableStateOf<String?>(null) }
    val saveableStateHolder = rememberSaveableStateHolder()

    DisposableEffect(sharedTrailerPlayerHolder) {
        onDispose {
            sharedTrailerPlayerHolder.release()
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute is TVRoute.Watch) {
            sharedTrailerPlayerHolder.stopAndDetach()
        }
    }

    fun routeStateKeyFor(route: TVRoute): String = when (route) {
        is TVRoute.Root -> "root"
        is TVRoute.Detail -> "detail_${route.navId}_${route.item.resolvedMediaType.rawValue}_${route.item.id}"
        is TVRoute.Watch -> "watch_${route.target.id}"
        is TVRoute.Person -> "person_${route.personId}"
        is TVRoute.SeeAll -> "seeall_${route.title}"
    }

    fun navigate(route: TVRoute) {
        backStack.add(route)
    }

    fun openDetail(item: MediaItem) {
        backStack.add(
            TVRoute.Detail(
                item = item,
                sourceCardKey = activeSharedCardKey.value,
                navId = detailNavCounter.incrementAndGet()
            )
        )
    }

    fun popBack() {
        if (backStack.size > 1) {
            val popped = backStack.removeAt(backStack.lastIndex)
            if (popped is TVRoute.Detail) {
                activeSharedCardKey.value = popped.sourceCardKey
            } else {
                val top = backStack.lastOrNull()
                if (top is TVRoute.Detail) {
                    activeSharedCardKey.value = top.sourceCardKey
                }
            }
            saveableStateHolder.removeState(routeStateKeyFor(popped))
        }
    }

    androidx.activity.compose.BackHandler(enabled = backStack.size > 1) {
        popBack()
    }

    CompositionLocalProvider(LocalAppLayoutMode provides chosenMode) {
        val rootModifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .let { mod ->
                if (chosenMode == AppLayoutMode.MOBILE) {
                    mod.statusBarsPadding().navigationBarsPadding()
                } else {
                    mod
                }
            }

        Column(modifier = rootModifier) {
            if (!networkConnected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CineCard)
                        .border(1.dp, Color(0xFFFF9800).copy(alpha = 0.4f))
                        .padding(horizontal = if (chosenMode == AppLayoutMode.MOBILE) 16.dp else 24.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color(0xFFFF9800), modifier = Modifier.size(16.dp))
                    Text(
                        text = "Offline Mode · Showing cached & Media3 downloaded content",
                        color = CineTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            @Composable
            fun RouteContent(route: TVRoute, isRouteActive: Boolean) {
                saveableStateHolder.SaveableStateProvider(routeStateKeyFor(route)) {
                    when (route) {
                        is TVRoute.Root -> {
                            @Composable
                            fun ActiveTabContent() {
                                when (activeTab) {
                                    TopTab.HOME -> HomeScreen(
                                        onOpenDetail = ::openDetail,
                                        onOpenWatch = { navigate(TVRoute.Watch(it)) },
                                        onOpenSeeAll = { title, items -> navigate(TVRoute.SeeAll(title, items)) },
                                        onOpenSettings = { activeTab = TopTab.SETTINGS },
                                        onAccentChanged = { accentColor = it },
                                        sharedTrailerPlayerHolder = sharedTrailerPlayerHolder,
                                        isRouteActive = isRouteActive
                                    )
                                    TopTab.SEARCH -> SearchScreen(
                                        onOpenDetail = ::openDetail,
                                        onOpenPerson = { navigate(TVRoute.Person(it)) }
                                    )
                                    TopTab.LIBRARY -> LibraryScreen(
                                        onOpenDetail = ::openDetail
                                    )
                                    TopTab.SETTINGS -> SettingsScreen()
                                }
                            }

                                if (chosenMode == AppLayoutMode.MOBILE) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            ActiveTabContent()
                                        }
                                        NavigationBar(
                                            containerColor = CineCard,
                                            contentColor = CineTextPrimary,
                                            windowInsets = WindowInsets(0, 0, 0, 0)
                                        ) {
                                            TopTab.entries.forEach { tab ->
                                                val selected = activeTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { activeTab = tab },
                                                    icon = {
                                                        Icon(
                                                            imageVector = tab.icon,
                                                            contentDescription = tab.label,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = tab.label,
                                                            fontSize = 11.sp,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            maxLines = 1
                                                        )
                                                    },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = CineObsidian,
                                                        selectedTextColor = accentColor,
                                                        indicatorColor = accentColor,
                                                        unselectedIconColor = CineTextSecondary,
                                                        unselectedTextColor = CineTextSecondary
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        // Collapsible Left TV Navigation Rail
                                        val railWidth by animateDpAsState(
                                            targetValue = if (railExpanded) 224.dp else 86.dp,
                                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                                            label = "railWidth"
                                        )
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .padding(start = 20.dp, top = 20.dp, bottom = 20.dp)
                                                .width(railWidth)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(CineCard)
                                                .border(1.dp, CineBorder, RoundedCornerShape(20.dp))
                                                .padding(horizontal = 14.dp, vertical = 20.dp)
                                                .onFocusChanged { railExpanded = it.hasFocus }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.Movie, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                                                if (railExpanded) {
                                                    Text(
                                                        text = "CineVault",
                                                        color = CineTextPrimary,
                                                        fontSize = 18.sp,
                                                        fontFamily = FontFamily.Serif,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            TopTab.entries.forEach { tab ->
                                                val selected = activeTab == tab
                                                var tabFocused by remember { mutableStateOf(false) }
                                                val tabShape = RoundedCornerShape(12.dp)
                                                val tabBorderColor by animateColorAsState(
                                                    targetValue = if (tabFocused) Color.White else Color.Transparent,
                                                    animationSpec = tween(durationMillis = 180),
                                                    label = "railTabBorder"
                                                )
                                                CineInteractiveSurface(
                                                    onClick = { activeTab = tab },
                                                    shape = tabShape,
                                                    containerColor = if (selected) accentColor else Color.Transparent,
                                                    focusedContainerColor = if (selected) accentColor else CineSurface,
                                                    borderWidth = if (tabFocused) 3.dp else 0.dp,
                                                    borderColor = tabBorderColor,
                                                    glowColor = accentColor,
                                                    focusedScale = 1.05f,
                                                    focusedElevation = 14.dp,
                                                    restingElevation = 0.dp,
                                                    cornerRadius = 12.dp,
                                                    pulseGlow = false,
                                                    onFocusStateChange = { focused ->
                                                        tabFocused = focused
                                                        if (focused) railExpanded = true
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = tab.icon,
                                                            contentDescription = tab.label,
                                                            tint = if (selected) CineObsidian else CineTextPrimary,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                        if (railExpanded) {
                                                            Text(
                                                                text = tab.label,
                                                                color = if (selected) CineObsidian else CineTextPrimary,
                                                                fontSize = 15.sp,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Active Tab Viewport
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            ActiveTabContent()
                                        }
                                    }
                                }
                            }

                        is TVRoute.Detail -> DetailScreen(
                            item = route.item,
                            onBack = ::popBack,
                            onOpenDetail = ::openDetail,
                            onOpenWatch = { navigate(TVRoute.Watch(it)) },
                            onOpenPerson = { navigate(TVRoute.Person(it)) },
                            sharedTrailerPlayerHolder = sharedTrailerPlayerHolder,
                            isOverlayPanel = false,
                            showCloseButton = showCloseOnDetail,
                            isRouteActive = isRouteActive
                        )

                        is TVRoute.Watch -> WatchScreen(
                            target = route.target,
                            onBack = ::popBack
                        )

                        is TVRoute.Person -> PersonScreen(
                            personId = route.personId,
                            onBack = ::popBack,
                            onOpenDetail = ::openDetail
                        )

                        is TVRoute.SeeAll -> SeeAllScreen(
                            title = route.title,
                            items = route.items,
                            onBack = ::popBack,
                            onOpenDetail = ::openDetail
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val useDetailModal = !isTvDevice && maxWidth >= 600.dp

                if (useDetailModal) {
                    val baseRoute = backStack.lastOrNull { it !is TVRoute.Detail } ?: TVRoute.Root
                    val overlayDetailRoute = currentRoute as? TVRoute.Detail

                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .focusProperties {
                                    enter = {
                                        if (overlayDetailRoute != null) FocusRequester.Cancel
                                        else FocusRequester.Default
                                    }
                                }
                                .focusGroup()
                        ) {
                            AnimatedContent(
                                targetState = baseRoute,
                                contentKey = ::routeStateKeyFor,
                                transitionSpec = {
                                    fadeIn(tween(260, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                                },
                                label = "modalBaseRouteTransition"
                            ) { route ->
                                CompositionLocalProvider(
                                    LocalSharedTransitionScope provides null,
                                    LocalAnimatedVisibilityScope provides this@AnimatedContent,
                                    LocalActiveSharedCardKey provides activeSharedCardKey
                                ) {
                                    RouteContent(
                                        route = route,
                                        isRouteActive = overlayDetailRoute == null && route == currentRoute
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = overlayDetailRoute != null,
                            enter = fadeIn(tween(240, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.74f))
                                    .focusProperties { canFocus = false }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = ::popBack
                                    )
                            )
                        }

                        AnimatedContent(
                            targetState = overlayDetailRoute,
                            contentKey = { it?.let(::routeStateKeyFor) ?: "detail_overlay_empty" },
                            transitionSpec = {
                                if (targetState != null) {
                                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                        scaleIn(
                                            initialScale = 0.94f,
                                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                                        )) togetherWith
                                        (fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                            scaleOut(
                                                targetScale = 0.96f,
                                                animationSpec = tween(200, easing = FastOutSlowInEasing)
                                            ))
                                } else {
                                    fadeIn(tween(120)) togetherWith
                                        (fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                            scaleOut(
                                                targetScale = 0.95f,
                                                animationSpec = tween(200, easing = FastOutSlowInEasing)
                                            ))
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "detailModalTransition"
                        ) { detailRoute ->
                            if (detailRoute != null) {
                                val panelShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                                Box(
                                    contentAlignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 24.dp, end = 24.dp, top = 24.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .widthIn(max = 880.dp)
                                            .fillMaxHeight()
                                            .shadow(28.dp, panelShape, clip = false)
                                            .clip(panelShape)
                                            .background(CineObsidian, panelShape)
                                            .focusProperties { canFocus = false }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {}
                                            )
                                    ) {
                                        CompositionLocalProvider(
                                            LocalSharedTransitionScope provides null,
                                            LocalAnimatedVisibilityScope provides this@AnimatedContent,
                                            LocalActiveSharedCardKey provides activeSharedCardKey
                                        ) {
                                            saveableStateHolder.SaveableStateProvider(routeStateKeyFor(detailRoute)) {
                                                DetailScreen(
                                                    item = detailRoute.item,
                                                    onBack = ::popBack,
                                                    onOpenDetail = ::openDetail,
                                                    onOpenWatch = { navigate(TVRoute.Watch(it)) },
                                                    onOpenPerson = { navigate(TVRoute.Person(it)) },
                                                    sharedTrailerPlayerHolder = sharedTrailerPlayerHolder,
                                                    isOverlayPanel = true,
                                                    showCloseButton = true,
                                                    isRouteActive = currentRoute == detailRoute
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentRoute,
                            contentKey = ::routeStateKeyFor,
                            transitionSpec = {
                                val involvesDetail = targetState is TVRoute.Detail || initialState is TVRoute.Detail
                                if (involvesDetail) {
                                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                        scaleIn(
                                            initialScale = 0.94f,
                                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                                        )) togetherWith
                                        (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                                            scaleOut(
                                                targetScale = 0.97f,
                                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                                            ))
                                } else {
                                    fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(200, easing = FastOutSlowInEasing))
                                }
                            },
                            label = "tvRouteNavTransition"
                        ) { route ->
                            CompositionLocalProvider(
                                LocalSharedTransitionScope provides this@SharedTransitionLayout,
                                LocalAnimatedVisibilityScope provides this@AnimatedContent,
                                LocalActiveSharedCardKey provides activeSharedCardKey
                            ) {
                                RouteContent(
                                    route = route,
                                    isRouteActive = route == currentRoute
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
