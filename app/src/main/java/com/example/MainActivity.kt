package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.example.ui.components.VistaXBottomBar
import com.example.ui.components.VistaXNavigationRail
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.ProfileAccountDialog
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.AccentLime
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.VistaXTheme
import com.example.ui.viewmodel.VistaXViewModel
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object SearchRoute
@Serializable object LiveRoute
@Serializable object MyListRoute
@Serializable data class DetailRoute(val programmeId: String, val origin: String = "home")
@Serializable data class PlayerRoute(
    val targetType: String,
    val targetId: String,
    val restartFromZero: Boolean = false
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(DarkBackground.toArgb())
        )
        setContent {
            val app = application as VistaXApplication
            val viewModel: VistaXViewModel = viewModel { VistaXViewModel(app.repository) }
            VistaXTheme {
                VistaXRootApp(
                    viewModel = viewModel,
                    app = app,
                    initialIntent = intent
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun VistaXRootApp(
    viewModel: VistaXViewModel,
    app: VistaXApplication,
    initialIntent: Intent? = null
) {
    val state by viewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val currentTab = when {
        destination?.hasRoute<SearchRoute>() == true -> "search"
        destination?.hasRoute<LiveRoute>() == true -> "live"
        destination?.hasRoute<MyListRoute>() == true -> "mylist"
        destination?.hasRoute<HomeRoute>() == true -> "home"
        else -> "other"
    }
    val showTopLevelNav = currentTab != "other"

    // Show status/rollback/sync banners gracefully
    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissStatusBanner()
    }

    // Deep-link support for vistax://programme/{id} and vistax://episode/{id}
    LaunchedEffect(initialIntent?.data) {
        val data = initialIntent?.data ?: return@LaunchedEffect
        val targetId = data.lastPathSegment ?: return@LaunchedEffect
        when (data.host) {
            "programme" -> navController.navigate(DetailRoute(targetId, origin = "deeplink"))
            "episode" -> navController.navigate(PlayerRoute("episode", targetId, false))
        }
    }

    fun navigateTopTab(tabKey: String) {
        val route: Any = when (tabKey) {
            "search" -> SearchRoute
            "live" -> LiveRoute
            "mylist" -> MyListRoute
            else -> HomeRoute
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        val useRail = maxWidth >= 600.dp && showTopLevelNav

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DarkBackground,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = DarkSurface,
                        contentColor = PrimaryText,
                        actionColor = AccentLime
                    )
                }
            },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    VistaXBottomBar(
                        currentTab = currentTab,
                        onTabSelected = ::navigateTopTab
                    )
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    VistaXNavigationRail(
                        currentTab = currentTab,
                        brandConfig = state.brandConfig,
                        onTabSelected = ::navigateTopTab
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(
                            bottom = if (showTopLevelNav && !useRail) innerPadding.calculateBottomPadding() else 0.dp
                        )
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateDetail = { id -> navController.navigate(DetailRoute(id, origin = "home")) },
                                onWatchNow = { prog ->
                                    val firstEp = prog.episodes.firstOrNull { it.isAvailable } ?: prog.episodes.firstOrNull()
                                    if (firstEp != null) {
                                        navController.navigate(PlayerRoute("episode", firstEp.id, false))
                                    } else {
                                        navController.navigate(DetailRoute(prog.id, origin = "home"))
                                    }
                                },
                                onNavigateSearch = { navigateTopTab("search") },
                                onNavigateLiveChannel = { channelId ->
                                    navController.navigate(PlayerRoute("channel", channelId, false))
                                }
                            )
                        }
                        composable<SearchRoute> {
                            SearchScreen(
                                viewModel = viewModel,
                                onNavigateDetail = { id -> navController.navigate(DetailRoute(id, origin = "search")) },
                                onPlayEpisode = { epId -> navController.navigate(PlayerRoute("episode", epId, false)) }
                            )
                        }
                        composable<LiveRoute> {
                            LiveScreen(
                                viewModel = viewModel,
                                onPlayChannel = { channelId ->
                                    navController.navigate(PlayerRoute("channel", channelId, false))
                                }
                            )
                        }
                        composable<MyListRoute> {
                            MyListScreen(
                                viewModel = viewModel,
                                onNavigateDetail = { id -> navController.navigate(DetailRoute(id, origin = "mylist")) }
                            )
                        }
                        composable<DetailRoute>(
                            deepLinks = listOf(navDeepLink<DetailRoute>(basePath = "vistax://programme"))
                        ) { entry ->
                            val route = entry.toRoute<DetailRoute>()
                            DetailScreen(
                                programmeId = route.programmeId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onPlayEpisode = { epId, restart ->
                                    navController.navigate(PlayerRoute("episode", epId, restart))
                                }
                            )
                        }
                        composable<PlayerRoute>(
                            deepLinks = listOf(navDeepLink<PlayerRoute>(basePath = "vistax://episode"))
                        ) { entry ->
                            val route = entry.toRoute<PlayerRoute>()
                            PlayerScreen(
                                targetType = route.targetType,
                                targetId = route.targetId,
                                restartFromZero = route.restartFromZero,
                                viewModel = viewModel,
                                playbackController = app.playbackController,
                                onSelectNextEpisode = { nextId ->
                                    navController.navigate(PlayerRoute("episode", nextId, false)) {
                                        popUpTo<PlayerRoute> { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    if (state.showProfileSheet) {
                        ProfileAccountDialog(
                            state = state,
                            viewModel = viewModel,
                            onDismiss = { viewModel.setShowProfileSheet(false) }
                        )
                    }
                }
            }
        }
    }
}
