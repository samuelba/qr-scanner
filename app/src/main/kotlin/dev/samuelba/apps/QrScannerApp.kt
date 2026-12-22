package dev.samuelba.apps

import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.samuelba.apps.feature.create.CreateDestination
import dev.samuelba.apps.feature.create.createScreen
import dev.samuelba.apps.feature.history.HistoryDestination
import dev.samuelba.apps.feature.history.historyScreen
import dev.samuelba.apps.feature.result.ResultDestination
import dev.samuelba.apps.feature.result.resultScreen
import dev.samuelba.apps.feature.scanner.ScanDestination
import dev.samuelba.apps.feature.scanner.scannerScreen
import dev.samuelba.apps.feature.settings.SettingsDestination
import dev.samuelba.apps.feature.settings.settingsScreen
import kotlin.reflect.KClass

private enum class TopLevel(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    SCAN(ScanDestination, ScanDestination::class, R.string.nav_scan, Icons.Rounded.QrCodeScanner, Icons.Rounded.QrCodeScanner),
    CREATE(CreateDestination, CreateDestination::class, R.string.nav_create, Icons.Rounded.AddBox, Icons.Outlined.AddBox),
    HISTORY(HistoryDestination, HistoryDestination::class, R.string.nav_history, Icons.Rounded.History, Icons.Rounded.History),
    SETTINGS(SettingsDestination, SettingsDestination::class, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@Composable
fun QrScannerApp(darkTheme: Boolean) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val current = TopLevel.entries.firstOrNull { destination.isOn(it.routeClass) }
    val showNavigation = current != null || destination == null
    val useRail = LocalConfiguration.current.screenWidthDp >= 600
    val activity = LocalActivity.current as? ComponentActivity
    val lightBarIcons = darkTheme || current == TopLevel.SCAN

    LaunchedEffect(lightBarIcons, darkTheme) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { lightBarIcons },
            navigationBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { darkTheme },
        )
    }

    val navigate: (TopLevel) -> Unit = { navController.navigateToTopLevel(it.route) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(
                visible = showNavigation && !useRail,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopLevel.entries.forEach { item ->
                        val selected = item == current
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigate(item) },
                            icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
            AnimatedVisibility(
                visible = showNavigation && useRail,
                enter = slideInHorizontally { -it },
                exit = slideOutHorizontally { -it },
            ) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopLevel.entries.forEach { item ->
                        val selected = item == current
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigate(item) },
                            icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
            NavHost(
                navController = navController,
                startDestination = ScanDestination,
                modifier = Modifier.weight(1f),
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(160)) },
            ) {
                scannerScreen(onOpenResult = { rawValue, format, historyId ->
                    navController.navigate(ResultDestination(rawValue, format.name, historyId ?: -1L))
                })
                createScreen()
                historyScreen(
                    onOpen = { rawValue, format, historyId ->
                        navController.navigate(ResultDestination(rawValue, format.name, historyId))
                    },
                    onScan = { navigate(TopLevel.SCAN) },
                )
                settingsScreen(onOpenLicenses = { navController.navigate(LicensesDestination) })
                resultScreen(onBack = { navController.popBackStack() })
                licensesScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun NavDestination?.isOn(route: KClass<*>): Boolean =
    this?.hierarchy?.any { it.hasRoute(route) } == true

private val NavDestination.hierarchy: Sequence<NavDestination>
    get() = generateSequence(this) { it.parent }

private fun NavHostController.navigateToTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
