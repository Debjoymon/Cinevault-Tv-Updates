package com.cinevault.tv

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cinevault.tv.model.MediaItem
import com.cinevault.tv.model.WatchTarget
import com.cinevault.tv.player.TrailerPreviewPlayerHolder
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.screens.BrowseScreen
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
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineVaultTVTheme
import com.cinevault.tv.ui.theme.LocalAppLayoutMode
import com.cinevault.tv.util.PerfLogger
import com.cinevault.tv.viewmodel.HomeCategory
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicLong

private val detailNavCounter = AtomicLong(0L)

enum class TopTab(
    val label: String,
    val icon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SEARCH("Search", Icons.Default.Search, Icons.Outlined.Search),
    HOME("Home", Icons.Default.Home, Icons.Outlined.Home),
    SHOWS("TV Shows", Icons.Default.Tv, Icons.Outlined.Tv),
    MOVIES("Movies", Icons.Default.Movie, Icons.Outlined.Movie),
    BROWSE("Browse", Icons.Default.Explore, Icons.Outlined.Explore),
    LIBRARY("My List", Icons.Default.Bookmark, Icons.Outlined.BookmarkBorder),
    SETTINGS("Settings", Icons.Default.Settings, Icons.Outlined.Settings)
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
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.parseColor("#121212")
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        val decorView = window.decorView
        val firstFrameListener = object : ViewTreeObserver.OnDrawListener {
            private var recorded = false
            override fun onDraw() {
                if (recorded) return
                recorded = true
                PerfLogger.markFirstFrame()
                decorView.post {
                    if (decorView.viewTreeObserver.isAlive) {
                        decorView.viewTreeObserver.removeOnDrawListener(this)
                    }
                }
            }
        }
        decorView.viewTreeObserver.addOnDrawListener(firstFrameListener)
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

    var activeTab by remember { mutableStateOf(TopTab.HOME) }
    var homeFocusTrigger by remember { mutableIntStateOf(0) }
    var browseFocusTrigger by remember { mutableIntStateOf(0) }
    var hasHomeRows by remember { mutableStateOf(false) }
    val navTabFocusRequesters = remember { TopTab.entries.associateWith { FocusRequester() } }
    val attachedNavTabs = remember { mutableSetOf<TopTab>() }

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

    LaunchedEffect(pendingWatchId) {
        val watchId = pendingWatchId ?: return@LaunchedEffect
        if (activeLayoutMode == null) {
            layoutStore.switchActiveMode(AppLayoutMode.TV)
        }
        app.libraryStore.isHydrated.first { it }
        val item = app.libraryStore.continueWatching.value.firstOrNull { it.id == watchId }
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

    val isTvDevice = layoutStore.recommendedMode == AppLayoutMode.TV
    val showCloseOnDetail = !isTvDevice || chosenMode == AppLayoutMode.MOBILE
    val sharedTrailerPlayerHolder = remember(context.applicationContext) {
        TrailerPreviewPlayerHolder(context.applicationContext) { app.baseOkHttpClient }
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
        PerfLogger.markSelectTitle(item.id, item.resolvedMediaType.rawValue)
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
    androidx.activity.compose.BackHandler(enabled = backStack.size == 1 && activeTab != TopTab.HOME) {
        activeTab = TopTab.HOME
        if (chosenMode == AppLayoutMode.TV) {
            homeFocusTrigger++
        }
    }

    CompositionLocalProvider(LocalAppLayoutMode provides chosenMode) {
        val isHomeTabActive = activeTab == TopTab.HOME || activeTab == TopTab.SHOWS || activeTab == TopTab.MOVIES
        val isMobileEdgeToEdgeHome = chosenMode == AppLayoutMode.MOBILE &&
            currentRoute is TVRoute.Root &&
            isHomeTabActive

        val rootModifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .let { mod ->
                if (chosenMode == AppLayoutMode.MOBILE) {
                    val withNav = mod.navigationBarsPadding()
                    if (isMobileEdgeToEdgeHome) withNav else withNav.statusBarsPadding()
                } else {
                    mod
                }
            }

        Column(modifier = rootModifier) {
            OfflineStatusBanner(
                isMobile = chosenMode == AppLayoutMode.MOBILE,
                addStatusBarPadding = isMobileEdgeToEdgeHome
            )

            @Composable
            fun RouteContent(route: TVRoute, isRouteActive: Boolean) {
                saveableStateHolder.SaveableStateProvider(routeStateKeyFor(route)) {
                    when (route) {
                        is TVRoute.Root -> {
                            val isHomeTab = activeTab == TopTab.HOME || activeTab == TopTab.SHOWS || activeTab == TopTab.MOVIES
                            val homeCategory = when (activeTab) {
                                TopTab.SHOWS -> HomeCategory.SHOWS
                                TopTab.MOVIES -> HomeCategory.MOVIES
                                else -> HomeCategory.HOME
                            }
                            fun selectHomeCategory(category: HomeCategory) {
                                activeTab = when (category) {
                                    HomeCategory.HOME -> TopTab.HOME
                                    HomeCategory.SHOWS -> TopTab.SHOWS
                                    HomeCategory.MOVIES -> TopTab.MOVIES
                                }
                            }
                            fun requestTopNavFocus(): Boolean {
                                if (!attachedNavTabs.contains(activeTab)) return false
                                return runCatching {
                                    navTabFocusRequesters.getValue(activeTab).requestFocus()
                                    true
                                }.getOrDefault(false)
                            }
                            fun moveDownFromTopNav(): Boolean {
                                if (isHomeTab && hasHomeRows) {
                                    homeFocusTrigger++
                                    return true
                                }
                                if (activeTab == TopTab.BROWSE) {
                                    browseFocusTrigger++
                                    return true
                                }
                                return false
                            }

                            @Composable
                            fun ActiveTabContent() {
                                when (activeTab) {
                                    TopTab.HOME, TopTab.SHOWS, TopTab.MOVIES -> HomeScreen(
                                        category = homeCategory,
                                        onSelectCategory = ::selectHomeCategory,
                                        onOpenDetail = ::openDetail,
                                        onOpenWatch = { navigate(TVRoute.Watch(it)) },
                                        onOpenSettings = { activeTab = TopTab.SETTINGS },
                                        onOpenSearch = { activeTab = TopTab.SEARCH },
                                        onOpenMyList = { activeTab = TopTab.LIBRARY },
                                        onMoveToTopNav = ::requestTopNavFocus,
                                        onHasRowsChanged = { hasHomeRows = it },
                                        focusContentTrigger = homeFocusTrigger,
                                        sharedTrailerPlayerHolder = sharedTrailerPlayerHolder,
                                        isRouteActive = isRouteActive
                                    )
                                    TopTab.BROWSE -> BrowseScreen(
                                        onOpenDetail = ::openDetail,
                                        onMoveToTopNav = ::requestTopNavFocus,
                                        focusContentTrigger = browseFocusTrigger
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
                                val mobileTabs = remember {
                                    listOf(TopTab.HOME, TopTab.BROWSE, TopTab.SEARCH, TopTab.LIBRARY, TopTab.SETTINGS)
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        ActiveTabContent()
                                    }
                                    CineBottomNavBarMobile(
                                        tabs = mobileTabs,
                                        activeTab = activeTab,
                                        isHomeTab = isHomeTab,
                                        onSelectTab = { activeTab = it }
                                    )
                                }
                            } else {
                                if (isHomeTab) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        ActiveTabContent()
                                        CineTopNavBarTV(
                                            activeTab = activeTab,
                                            overHeroBackdrop = true,
                                            tabFocusRequesters = navTabFocusRequesters,
                                            onTabAttachmentChanged = { tab, attached ->
                                                if (attached) attachedNavTabs.add(tab) else attachedNavTabs.remove(tab)
                                            },
                                            onSelectTab = { activeTab = it },
                                            onMoveDown = ::moveDownFromTopNav,
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        )
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        CineTopNavBarTV(
                                            activeTab = activeTab,
                                            overHeroBackdrop = false,
                                            tabFocusRequesters = navTabFocusRequesters,
                                            onTabAttachmentChanged = { tab, attached ->
                                                if (attached) attachedNavTabs.add(tab) else attachedNavTabs.remove(tab)
                                            },
                                            onSelectTab = { activeTab = it },
                                            onMoveDown = ::moveDownFromTopNav
                                        )
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            ActiveTabContent()
                                        }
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

                        androidx.compose.animation.AnimatedVisibility(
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

@Composable
private fun OfflineStatusBanner(
    isMobile: Boolean,
    addStatusBarPadding: Boolean = false
) {
    val networkConnected by CineVaultApplication.instance.networkMonitor.isConnected.collectAsState()
    if (!networkConnected) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(CineCard)
                .border(1.dp, Color(0xFFFF9800).copy(alpha = 0.4f))
                .let { if (addStatusBarPadding) it.statusBarsPadding() else it }
                .padding(horizontal = if (isMobile) 16.dp else 24.dp, vertical = 8.dp)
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
}

@Composable
private fun CineBottomNavBarMobile(
    tabs: List<TopTab>,
    activeTab: TopTab,
    isHomeTab: Boolean,
    onSelectTab: (TopTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF121212))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Color.White.copy(alpha = 0.10f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 4.dp)
        ) {
            tabs.forEach { tab ->
                val selected = if (tab == TopTab.HOME) isHomeTab else activeTab == tab
                val tint = if (selected) Color.White else Color(0xFF8C8C8C)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                ) {
                    Icon(
                        imageVector = if (selected) tab.icon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CineTopNavBarTV(
    activeTab: TopTab,
    overHeroBackdrop: Boolean,
    tabFocusRequesters: Map<TopTab, FocusRequester>,
    onTabAttachmentChanged: (TopTab, Boolean) -> Unit,
    onSelectTab: (TopTab) -> Unit,
    onMoveDown: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val focusedFrostedColor = Color.White.copy(alpha = 0.20f)
    val inactiveTint = Color.White.copy(alpha = 0.74f)
    val settingsRequester = tabFocusRequesters.getValue(TopTab.SETTINGS)
    val searchRequester = tabFocusRequesters.getValue(TopTab.SEARCH)
    val categoryTabs = remember {
        listOf(TopTab.HOME, TopTab.SHOWS, TopTab.MOVIES, TopTab.LIBRARY, TopTab.BROWSE)
    }
    val scrimBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.Black.copy(alpha = 0.86f),
                0.55f to Color.Black.copy(alpha = 0.48f),
                1.0f to Color.Transparent
            )
        )
    }

    val barBackgroundModifier = if (overHeroBackdrop) {
        Modifier.background(scrimBrush)
    } else {
        Modifier.background(CineObsidian)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(barBackgroundModifier)
            .padding(
                start = 48.dp,
                end = 48.dp,
                top = 22.dp,
                bottom = if (overHeroBackdrop) 20.dp else 10.dp
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    onMoveDown()
                } else {
                    false
                }
            }
            .focusGroup()
    ) {
        // Left: Netflix-style red brand mark + CINEVAULT wordmark.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(CineAccentRed)
            )
            Text(
                text = "CINEVAULT",
                color = Color.White,
                fontSize = 15.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
                maxLines = 1
            )
        }

        // Center: Clean Netflix-style category pills (Home, TV Shows, Movies, My List, Browse).
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.Center)
        ) {
            categoryTabs.forEachIndexed { index, tab ->
                val selected = activeTab == tab
                var tabFocused by remember { mutableStateOf(false) }
                val requester = tabFocusRequesters.getValue(tab)
                val leftRequester = if (index == 0) FocusRequester.Cancel else tabFocusRequesters.getValue(categoryTabs[index - 1])
                val rightRequester = if (index == categoryTabs.lastIndex) searchRequester else tabFocusRequesters.getValue(categoryTabs[index + 1])

                DisposableEffect(tab) {
                    onTabAttachmentChanged(tab, true)
                    onDispose { onTabAttachmentChanged(tab, false) }
                }

                CineInteractiveSurface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(50),
                    containerColor = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                    focusedContainerColor = if (selected) Color.White else focusedFrostedColor,
                    borderWidth = if (tabFocused && !selected) 1.5.dp else 1.dp,
                    borderColor = when {
                        selected -> Color.White
                        tabFocused -> Color.White.copy(alpha = 0.72f)
                        else -> Color.White.copy(alpha = 0.16f)
                    },
                    glowColor = Color.Transparent,
                    focusedScale = 1.05f,
                    focusedElevation = 0.dp,
                    restingElevation = 0.dp,
                    isPill = true,
                    onFocusStateChange = { tabFocused = it },
                    modifier = Modifier
                        .focusRequester(requester)
                        .focusProperties {
                            up = FocusRequester.Cancel
                            left = leftRequester
                            right = rightRequester
                        }
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) CineObsidian else if (tabFocused) Color.White else inactiveTint,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Right: Clean circular Search & Settings buttons.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            val browseRequester = tabFocusRequesters.getValue(TopTab.BROWSE)
            val searchSelected = activeTab == TopTab.SEARCH
            var searchFocused by remember { mutableStateOf(false) }
            DisposableEffect(TopTab.SEARCH) {
                onTabAttachmentChanged(TopTab.SEARCH, true)
                onDispose { onTabAttachmentChanged(TopTab.SEARCH, false) }
            }
            CineInteractiveSurface(
                onClick = { onSelectTab(TopTab.SEARCH) },
                shape = CircleShape,
                containerColor = if (searchSelected) Color.White else Color.White.copy(alpha = 0.10f),
                focusedContainerColor = if (searchSelected) Color.White else focusedFrostedColor,
                borderWidth = 0.dp,
                borderColor = Color.Transparent,
                glowColor = Color.Transparent,
                focusedScale = 1.06f,
                focusedElevation = 0.dp,
                restingElevation = 0.dp,
                isCircle = true,
                onFocusStateChange = { searchFocused = it },
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(searchRequester)
                    .focusProperties {
                        up = FocusRequester.Cancel
                        left = browseRequester
                        right = settingsRequester
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = TopTab.SEARCH.label,
                        tint = if (searchSelected) CineObsidian else if (searchFocused) Color.White else inactiveTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            val settingsSelected = activeTab == TopTab.SETTINGS
            var settingsFocused by remember { mutableStateOf(false) }
            DisposableEffect(TopTab.SETTINGS) {
                onTabAttachmentChanged(TopTab.SETTINGS, true)
                onDispose { onTabAttachmentChanged(TopTab.SETTINGS, false) }
            }
            CineInteractiveSurface(
                onClick = { onSelectTab(TopTab.SETTINGS) },
                shape = CircleShape,
                containerColor = if (settingsSelected) Color.White else Color.White.copy(alpha = 0.10f),
                focusedContainerColor = if (settingsSelected) Color.White else focusedFrostedColor,
                borderWidth = 0.dp,
                borderColor = Color.Transparent,
                glowColor = Color.Transparent,
                focusedScale = 1.06f,
                focusedElevation = 0.dp,
                restingElevation = 0.dp,
                isCircle = true,
                onFocusStateChange = { settingsFocused = it },
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(settingsRequester)
                    .focusProperties {
                        up = FocusRequester.Cancel
                        left = searchRequester
                        right = FocusRequester.Cancel
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = TopTab.SETTINGS.label,
                        tint = if (settingsSelected) CineObsidian else if (settingsFocused) Color.White else inactiveTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
