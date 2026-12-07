package com.iraqies.rawi.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iraqies.rawi.AppContainer
import com.iraqies.rawi.audio.ModelInstaller
import com.iraqies.rawi.ui.screens.DetailScreen
import com.iraqies.rawi.ui.screens.HomeScreen
import com.iraqies.rawi.ui.screens.LibraryScreen
import com.iraqies.rawi.ui.screens.LiveScreen
import com.iraqies.rawi.ui.screens.ProcessingScreen
import com.iraqies.rawi.ui.screens.SettingsScreen
import com.iraqies.rawi.ui.screens.SetupScreen
import java.util.UUID

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val LIVE = "live"
    const val PROCESSING = "processing/{workId}"
    const val DETAIL = "detail/{id}"

    fun processing(workId: UUID) = "processing/$workId"
    fun detail(id: Long) = "detail/$id"
}

@Composable
fun RawiRoot(container: AppContainer) {
    val context = LocalContext.current
    var modelReady by remember { mutableStateOf(ModelInstaller.isInstalled(context)) }
    if (modelReady) {
        RawiNavHost(container)
    } else {
        SetupScreen(onReady = { modelReady = true })
    }
}

@Composable
private fun RawiNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val currentRoute = destination?.route ?: Routes.HOME
    val topLevel = currentRoute in setOf(Routes.HOME, Routes.LIBRARY, Routes.SETTINGS)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = topLevel,
                enter = fadeIn(tween(200)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
            ) {
                RawiBottomBar(navController = navController, destination = destination)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(250)) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(250)) },
            popExitTransition = { fadeOut(tween(200)) },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onOpenLive = { navController.navigate(Routes.LIVE) },
                    onStartProcessing = { workId -> navController.navigate(Routes.processing(workId)) },
                    onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    onOpenLibrary = { navController.navigateTopLevel(Routes.LIBRARY) },
                )
            }
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    container = container,
                    onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container = container)
            }
            composable(Routes.LIVE) {
                LiveScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onSaved = { id ->
                        navController.navigate(Routes.detail(id)) { popUpTo(Routes.HOME) }
                    },
                )
            }
            composable(
                route = Routes.PROCESSING,
                arguments = listOf(navArgument("workId") { type = NavType.StringType }),
            ) { entry ->
                val workId = UUID.fromString(entry.arguments?.getString("workId"))
                ProcessingScreen(
                    container = container,
                    workId = workId,
                    onDone = { id -> navController.navigate(Routes.detail(id)) { popUpTo(Routes.HOME) } },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                DetailScreen(
                    container = container,
                    id = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun RawiBottomBar(navController: NavHostController, destination: NavDestination?) {
    val items = listOf(
        BottomItem(Routes.HOME, "Home", Icons.Rounded.Home),
        BottomItem(Routes.LIBRARY, "Library", Icons.Rounded.VideoLibrary),
        BottomItem(Routes.SETTINGS, "Settings", Icons.Rounded.Tune),
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        items.forEach { item ->
            val selected = destination?.hierarchy?.any { it.route == item.route } == true
            NavigationBarItem(
                selected = selected,
                onClick = { navController.navigateTopLevel(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
            )
        }
    }
}
