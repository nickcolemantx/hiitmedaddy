package com.hiitmedaddy.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hiitmedaddy.app.ui.builder.BuilderScreen
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.detail.DetailScreen
import com.hiitmedaddy.app.ui.history.HistoryScreen
import com.hiitmedaddy.app.ui.home.HomeScreen
import com.hiitmedaddy.app.ui.live.LiveScreen
import com.hiitmedaddy.app.ui.onboarding.OnboardingScreen
import com.hiitmedaddy.app.ui.settings.SettingsScreen
import com.hiitmedaddy.app.ui.summary.SummaryScreen
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable object HomeRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute
@Serializable object OnboardingRoute
@Serializable object LiveRoute
@Serializable data class BuilderRoute(val presetId: Long = 0)
@Serializable data class SummaryRoute(val workoutId: Long)
@Serializable data class DetailRoute(val workoutId: Long)

@HiltViewModel
class RootViewModel @Inject constructor(
    settings: SettingsRepository,
    val controller: WorkoutController,
) : ViewModel() {
    /** null while loading, then whether onboarding has been completed. */
    val onboardingDone: StateFlow<Boolean?> = settings.settings
        .map { it.onboardingDone }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

private data class Tab(val route: Any, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, "Workouts", HiitIcons.Workouts),
    Tab(HistoryRoute, "History", HiitIcons.History),
    Tab(SettingsRoute, "Profile", HiitIcons.Profile),
)

@Composable
fun HiitNavHost(
    openLiveRequest: StateFlow<Boolean>,
    onOpenLiveHandled: () -> Unit,
    vm: RootViewModel = hiltViewModel(),
) {
    val onboardingDone by vm.onboardingDone.collectAsStateWithLifecycle()
    val done = onboardingDone ?: run {
        Box(Modifier.fillMaxSize().background(Hiit.Background))
        return
    }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showTabs = tabs.any { tab -> destination?.hasRoute(tab.route::class) == true }

    val openLive by openLiveRequest.collectAsStateWithLifecycle()
    val active by vm.controller.active.collectAsStateWithLifecycle()
    val finishedId by vm.controller.finishedWorkoutId.collectAsStateWithLifecycle()

    LaunchedEffect(openLive, active) {
        if (openLive) {
            if (active != null && destination?.hasRoute(LiveRoute::class) != true) nav.navigate(LiveRoute) { launchSingleTop = true }
            onOpenLiveHandled()
        }
    }
    LaunchedEffect(finishedId) {
        val id = finishedId ?: return@LaunchedEffect
        nav.navigate(SummaryRoute(id)) {
            popUpTo(HomeRoute) { inclusive = false }
            launchSingleTop = true
        }
        vm.controller.consumeFinished()
    }

    Scaffold(
        containerColor = Hiit.Background,
        bottomBar = { if (showTabs) BottomBar(nav, destination) },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (done) HomeRoute else OnboardingRoute,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()).fillMaxSize(),
        ) {
            composable<OnboardingRoute> {
                OnboardingScreen(onDone = {
                    nav.navigate(HomeRoute) { popUpTo(OnboardingRoute) { inclusive = true } }
                })
            }
            composable<HomeRoute> {
                HomeScreen(
                    onNewWorkout = { nav.navigate(BuilderRoute()) },
                    onEdit = { nav.navigate(BuilderRoute(it)) },
                    onStarted = { nav.navigate(LiveRoute) { launchSingleTop = true } },
                    onOpenLive = { nav.navigate(LiveRoute) { launchSingleTop = true } },
                    onOpenSettings = { nav.navigateToTab(SettingsRoute) },
                    onOpenWorkout = { nav.navigate(DetailRoute(it)) },
                )
            }
            composable<HistoryRoute> {
                HistoryScreen(onOpen = { nav.navigate(DetailRoute(it)) })
            }
            composable<SettingsRoute> { SettingsScreen() }
            composable<BuilderRoute> {
                BuilderScreen(
                    onClose = { nav.popBackStack() },
                    onStarted = {
                        nav.navigate(LiveRoute) {
                            popUpTo(HomeRoute)
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<LiveRoute> {
                LiveScreen(onMinimise = {
                    if (!nav.popBackStack()) nav.navigate(HomeRoute)
                })
            }
            composable<SummaryRoute> {
                SummaryScreen(
                    onDone = { nav.navigateToTab(HomeRoute) },
                    onDetails = { id -> nav.navigate(DetailRoute(id)) { popUpTo(HomeRoute) } },
                )
            }
            composable<DetailRoute> {
                DetailScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BottomBar(nav: NavHostController, destination: androidx.navigation.NavDestination?) {
    Column(Modifier.fillMaxWidth().background(Hiit.Bar)) {
        HorizontalDivider(color = Hiit.Border, thickness = 1.dp)
        NavigationBar(
            containerColor = Hiit.Bar,
            tonalElevation = 0.dp,
            modifier = Modifier.navigationBarsPadding().height(68.dp),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        ) {
            tabs.forEach { tab ->
                val selected = destination?.hasRoute(tab.route::class) == true
                NavigationBarItem(
                    selected = selected,
                    onClick = { nav.navigateToTab(tab.route) },
                    icon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    label = {
                        Text(tab.label, style = HiitType.body(12, if (selected) FontWeight.SemiBold else FontWeight.Medium))
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Hiit.OrangeLight,
                        selectedTextColor = Hiit.OrangeLight,
                        unselectedIconColor = Hiit.TextMuted,
                        unselectedTextColor = Hiit.TextMuted,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}
