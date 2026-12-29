package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.SessionDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepDndScreen
import com.example.ui.screens.SleepScreen
import com.example.ui.screens.SoundsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SleepMonitorTheme
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.SettingsViewModel
import com.example.viewmodel.SleepViewModel
import com.example.viewmodel.SoundsViewModel
import com.example.viewmodel.TrendsViewModel

private object Routes {
    const val SLEEP = "sleep"
    const val TRENDS = "trends"
    const val SOUNDS = "sounds"
    const val SETTINGS = "settings"
    const val SLEEP_DND = "sleep_dnd"
    const val SESSION_DETAIL = "session_detail/{sessionId}"
    fun sessionDetail(id: Long) = "session_detail/$id"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val mainTabs = listOf(
    BottomTab(Routes.SLEEP, "Sleep", Icons.Filled.Bedtime, Icons.Outlined.Bedtime),
    BottomTab(Routes.TRENDS, "Trends", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    BottomTab(Routes.SOUNDS, "Sounds", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    BottomTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        val container = (application as SleepMonitorApp).container
        setContent {
            SleepMonitorTheme {
                SleepMonitorRoot(container = container)
            }
        }
    }
}

@Composable
private fun SleepMonitorRoot(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showMainChrome = mainTabs.any { it.route == currentRoute }

    val sleepViewModel: SleepViewModel = viewModel(
        factory = SleepViewModel.Factory(
            context = container.appContext,
            sleepRepository = container.sleepRepository,
            prefsRepository = container.prefsRepository,
            geminiRepository = container.geminiRepository,
            dndManager = container.sleepDndManager,
            clipPlayer = container.audioClipPlayer,
        )
    )
    val trendsViewModel: TrendsViewModel = viewModel(
        factory = TrendsViewModel.Factory(
            sleepRepository = container.sleepRepository,
            prefsRepository = container.prefsRepository,
            geminiRepository = container.geminiRepository,
        )
    )
    val soundsViewModel: SoundsViewModel = viewModel(
        factory = SoundsViewModel.Factory(
            context = container.appContext,
            engine = container.ambientSoundEngine,
            prefsRepository = container.prefsRepository,
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            context = container.appContext,
            prefsRepository = container.prefsRepository,
            geminiRepository = container.geminiRepository,
            sleepRepository = container.sleepRepository,
            dndManager = container.sleepDndManager,
            clipPlayer = container.audioClipPlayer,
        )
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val sleepDraft by sleepViewModel.draft.collectAsStateWithLifecycle()
    val soundsStatus by soundsViewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(sleepDraft.snackbarMessage) {
        val msg = sleepDraft.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            sleepViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(soundsStatus) {
        val msg = soundsStatus
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            soundsViewModel.clearStatusMessage()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = OledBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showMainChrome && !useNavRail) {
                    NavigationBar(
                        containerColor = SurfaceObsidian,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = IndigoMist,
                                    selectedTextColor = IndigoMist,
                                    indicatorColor = IndigoContainer,
                                    unselectedIconColor = TextTertiary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showMainChrome && useNavRail) {
                    NavigationRail(
                        containerColor = SurfaceObsidian,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = IndigoMist,
                                    selectedTextColor = IndigoMist,
                                    indicatorColor = IndigoContainer,
                                    unselectedIconColor = TextTertiary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.SLEEP,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(Routes.SLEEP) {
                        SleepScreen(
                            viewModel = sleepViewModel,
                            onOpenSession = { id -> navController.navigate(Routes.sessionDetail(id)) },
                            onOpenDndSettings = { navController.navigate(Routes.SLEEP_DND) },
                        )
                    }
                    composable(Routes.TRENDS) {
                        TrendsScreen(
                            viewModel = trendsViewModel,
                            onGoToSettings = { navigateToTab(Routes.SETTINGS) },
                        )
                    }
                    composable(Routes.SOUNDS) {
                        SoundsScreen(viewModel = soundsViewModel)
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onOpenSleepDnd = { navController.navigate(Routes.SLEEP_DND) },
                        )
                    }
                    composable(Routes.SLEEP_DND) {
                        SleepDndScreen(
                            viewModel = settingsViewModel,
                            dndManager = container.sleepDndManager,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Routes.SESSION_DETAIL,
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                    ) { entry ->
                        val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
                        SessionDetailScreen(
                            sessionId = sessionId,
                            viewModel = sleepViewModel,
                            onBack = { navController.popBackStack() },
                            onGoToSettings = { navigateToTab(Routes.SETTINGS) },
                        )
                    }
                }
            }
        }
    }
}
