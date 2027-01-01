package com.vknxworks.skyctrl.ui.nav

import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.ui.components.CtrlBottomBar
import com.vknxworks.skyctrl.ui.components.LocalBottomClearance
import com.vknxworks.skyctrl.ui.components.TabItem
import com.vknxworks.skyctrl.ui.places.PlacesGate
import com.vknxworks.skyctrl.ui.places.PlacesScreen
import com.vknxworks.skyctrl.ui.places.SearchScreen
import com.vknxworks.skyctrl.ui.settings.SettingsScreen
import com.vknxworks.skyctrl.ui.settings.WidgetOptionsScreen
import com.vknxworks.skyctrl.ui.settings.YouScreen
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.LocalCtrlColors
import com.vknxworks.skyctrl.ui.theme.PulseStatusBar
import com.vknxworks.skyctrl.ui.theme.islandSource
import com.vknxworks.skyctrl.ui.theme.pulseBackground
import com.vknxworks.skyctrl.ui.theme.pulseGlow
import com.vknxworks.skyctrl.ui.weather.AirScreen
import com.vknxworks.skyctrl.ui.weather.AlertsScreen
import com.vknxworks.skyctrl.ui.weather.DailyScreen
import com.vknxworks.skyctrl.ui.weather.DayScreen
import com.vknxworks.skyctrl.ui.weather.HourlyScreen
import com.vknxworks.skyctrl.ui.weather.TodayScreen
import kotlinx.coroutines.flow.MutableStateFlow

/** Selects a tab: 0 Today, 1 Hourly, 2 Daily, 3 Places. */
val LocalTabs = staticCompositionLocalOf<(Int) -> Unit> { {} }

@Composable
fun AppRoot() {
    Surface(Modifier.fillMaxSize().pulseBackground(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
        MainScaffold()
        if (com.vknxworks.skyctrl.ui.lock.AppLock.request == null) com.vknxworks.skyctrl.ui.components.SettingsNotice(androidx.compose.ui.platform.LocalContext.current.container.settings.safe)
    }
}

private data class TopDest(val route: Any, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

/** The tab's icon and its name in the phone's language. */
@Composable
private fun TopDest.item(): TabItem = TabItem(stringResource(label), icon, selectedIcon)

/** Only content tabs: Settings, Backup and About open from the profile picture. */
private val topDestinations = listOf(
    TopDest(TodayRoute, R.string.tab_today, Icons.Outlined.WbCloudy, Icons.Filled.WbCloudy),
    TopDest(HourlyRoute, R.string.tab_hourly, Icons.Outlined.Schedule, Icons.Filled.Schedule),
    TopDest(DailyRoute, R.string.tab_daily, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    TopDest(PlacesRoute, R.string.places, Icons.Outlined.Place, Icons.Filled.Place),
)

/**
 * What to open, from a notification ("place/<id>", "alerts/<id>"), an app shortcut ("places", "search", "daily")
 * or another launch; run once the tabs show (after the lock screen).
 */
object LaunchTargets {
    val pending = MutableStateFlow<String?>(null)
}

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    val navigator = remember(navController) { Navigator(navController) }
    val backStack by navController.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val selectedIndex = topDestinations.indexOfFirst { top -> dest?.hierarchy?.any { it.hasRoute(top.route::class) } == true }
    val c = androidx.compose.ui.platform.LocalContext.current.container
    // The kept forecast of the shown place, read here for every screen: after Android ended the process, a restored
    // day, air quality or warnings page comes back before (or without) the tab that used to read it.
    val placesNow by c.places.places.collectAsStateWithLifecycle()
    val shownPlace = placesNow.selectedPlace()?.id
    LaunchedEffect(shownPlace) { shownPlace?.let { c.weather.ensureLoaded(it) } }

    /** For requests from outside: they can come before this page knows which tab is shown. */
    fun openTab(i: Int) = navController.navigate(topDestinations[i].route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        // Today is always there; a page that lay on it doesn't come back over what was asked for.
        restoreState = i != 0
    }

    fun selectTab(i: Int) {
        // The tab you're already on: back to the top of its page.
        if (i == selectedIndex) { TabReselect.fire(topDestinations[i].route); return }
        navController.navigate(topDestinations[i].route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        // Opened while closed: the pages have to exist before one can be opened.
        LaunchTargets.pending.handEach(ready = { navController.currentBackStackEntryFlow.first() }) { target ->
            val parts = target.split('/')
            val id = parts.getOrNull(1).orEmpty()
            if (parts[0] == "place" || parts[0] == "alerts") c.places.load();
            {
                when (parts[0]) {
                    "today" -> openTab(0)
                    "hourly" -> openTab(1)
                    "daily" -> openTab(2)
                    "places" -> openTab(3)
                    "search" -> {
                        openTab(3)
                        navigator.navigate(SearchRoute)
                    }
                    "place", "alerts" -> {
                        if (c.places.find(id) != null) c.places.select(id)
                        openTab(0)
                        if (parts[0] == "alerts") navigator.navigate(AlertsRoute)
                    }
                }
            }
        }
    }

    // What is being typed stays while a page opened from outside lies on top.
    val shelf = remember(navController) { EditorShelf() }
    CompositionLocalProvider(LocalNavigator provides navigator, LocalTabs provides ::selectTab, LocalEditorShelf provides shelf) {
        // One navigation host for both layouts: turning the phone keeps the page you were on.
        val host = remember(navController) { androidx.compose.runtime.movableContentOf { AppNavHost(navController) } }
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pulseGlow(LocalCtrlColors.current.isDark).windowInsetsPadding(sideInsets())) {
            if (maxWidth >= 600.dp) {
                // Tablets and unfolded foldables: a side rail.
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                    ) {
                        Spacer(Modifier.weight(1f))
                        topDestinations.forEachIndexed { i, d ->
                            val top = d.item()
                            val selected = i == selectedIndex
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(i) },
                                icon = { Icon(if (selected) top.selectedIcon else top.icon, contentDescription = top.label) },
                                label = { Text(top.label, Modifier.padding(horizontal = 8.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CtrlColors.OnAccent,
                                    selectedTextColor = CtrlColors.Text,
                                    indicatorColor = CtrlColors.Accent,
                                    unselectedIconColor = CtrlColors.Muted,
                                    unselectedTextColor = CtrlColors.Muted,
                                ),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().navigationBarsPadding()) { host() }
                }
            } else {
                PhoneLayout(host, showTabs = selectedIndex >= 0, selectedIndex = selectedIndex, onSelect = ::selectTab)
            }
            PulseStatusBar(LocalCtrlColors.current.isDark)
        }
    }
}

/**
 * Phones: content runs edge to edge and scrolls under the floating bottom bar (20dp from the sides, 28dp above the
 * navigation bar). The bar shows on the main tabs; pushed screens get the full height.
 */
@Composable
private fun PhoneLayout(host: @Composable () -> Unit, showTabs: Boolean, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val density = LocalDensity.current
    var overlayHeight by remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(LocalBottomClearance provides if (showTabs) overlayHeight else 0.dp) {
        Box(Modifier.fillMaxSize()) {
            host()
            AnimatedVisibility(
                visible = showTabs,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { overlayHeight = with(density) { it.height.toDp() } },
            ) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                    CtrlBottomBar(items = topDestinations.map { it.item() }, selectedIndex = selectedIndex, onSelect = onSelect)
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    NavHost(navController, startDestination = TodayRoute, modifier = Modifier.islandSource()) {
        composable<TodayRoute> { PlacesGate { TodayScreen() } }
        composable<HourlyRoute> { PlacesGate { HourlyScreen() } }
        composable<DailyRoute> { PlacesGate { DailyScreen() } }
        composable<PlacesRoute> { PlacesGate { PlacesScreen() } }
        composable<YouRoute> { YouScreen() }
        composable<SettingsRoute> { SettingsScreen() }
        composable<AirRoute> { AirScreen() }
        composable<AlertsRoute> { AlertsScreen() }
        composable<SearchRoute> { SearchScreen() }
        composable<WidgetRoute> { WidgetOptionsScreen(it.toRoute<WidgetRoute>().id, onBack = LocalNavigator.current::back) }
        composable<DayRoute> { DayScreen(it.toRoute<DayRoute>().index) }
    }
}

/**
 * Sideways, the navigation buttons and the camera cutout sit at the left or right edge: the screens keep clear of
 * them (the background still runs edge to edge).
 */
@Composable
private fun sideInsets(): androidx.compose.foundation.layout.WindowInsets =
    androidx.compose.foundation.layout.WindowInsets.navigationBars.union(androidx.compose.foundation.layout.WindowInsets.displayCutout)
        .only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal)
