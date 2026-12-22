package com.hiitmedaddy.wear

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.currentBackStackEntryAsState
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.wear.health.SensorPermissions
import com.hiitmedaddy.wear.ui.HiitWearTheme
import com.hiitmedaddy.wear.ui.PermissionScreen
import com.hiitmedaddy.wear.ui.PickerScreen
import com.hiitmedaddy.wear.ui.SummaryScreen
import com.hiitmedaddy.wear.ui.WaitingScreen
import com.hiitmedaddy.wear.ui.WatchViewModel
import com.hiitmedaddy.wear.ui.WorkoutPager
import com.hiitmedaddy.wear.workout.WatchWorkoutController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var controller: WatchWorkoutController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent { HiitWearTheme { WatchRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        controller.ensureServiceRunning()
    }

    /** Opened by the phone to follow a workout it started. */
    private fun handle(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.toString().startsWith(DataLayerPaths.FOLLOW_URI)) controller.expectPhoneStart()
    }
}

private object Routes {
    const val PICKER = "picker"
    const val WORKOUT = "workout"
    const val SUMMARY = "summary"
    const val WAITING = "waiting"
    const val PERMISSIONS = "permissions"
}

@Composable
private fun WatchRoot(vm: WatchViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val presets by vm.presets.collectAsStateWithLifecycle()
    val phone by vm.phoneConnected.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val st by vm.timerState.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val waiting by vm.waitingForPhone.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()

    val nav = rememberSwipeDismissableNavController()
    val entry by nav.currentBackStackEntryAsState()
    var pendingStart by remember { mutableStateOf<Preset?>(null) }
    var askedPermissions by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedPermissions = true
        nav.popBackStack(Routes.PICKER, inclusive = false)
        pendingStart?.let(vm::start)
        pendingStart = null
    }

    LaunchedEffect(Unit) { vm.refresh() }

    // Follow the workout state: running → timer, finished → summary, phone starting → waiting.
    LaunchedEffect(active?.sessionId, summary != null, waiting) {
        val target = when {
            active != null -> Routes.WORKOUT
            summary != null -> Routes.SUMMARY
            waiting -> Routes.WAITING
            else -> null
        }
        val current = entry?.destination?.route
        if (target != null && current != target) {
            nav.navigate(target) { popUpTo(Routes.PICKER) }
        } else if (target == null && current in setOf(Routes.WORKOUT, Routes.SUMMARY, Routes.WAITING)) {
            nav.popBackStack(Routes.PICKER, inclusive = false)
        }
    }

    AppScaffold(timeText = { TimeText() }) {
        SwipeDismissableNavHost(navController = nav, startDestination = Routes.PICKER) {
            composable(Routes.PICKER) {
                PickerScreen(
                    presets = presets,
                    phoneConnected = phone,
                    workoutRunning = active != null,
                    onStart = { item ->
                        if (!askedPermissions && !SensorPermissions.hasSensors(context)) {
                            pendingStart = item.preset
                            nav.navigate(Routes.PERMISSIONS)
                        } else {
                            vm.start(item.preset)
                        }
                    },
                    onResume = { nav.navigate(Routes.WORKOUT) },
                )
            }
            composable(Routes.PERMISSIONS) {
                PermissionScreen(
                    onAllow = { permissionLauncher.launch(SensorPermissions.all) },
                    onSkip = {
                        askedPermissions = true
                        nav.popBackStack()
                        pendingStart?.let(vm::start)
                        pendingStart = null
                    },
                )
            }
            composable(Routes.WORKOUT) {
                val state = st
                if (state != null) {
                    WorkoutPager(
                        st = state,
                        metrics = metrics,
                        units = units,
                        onToggle = vm::togglePause,
                        onSkip = vm::skipForward,
                        onPrevious = vm::skipBack,
                        onEnd = vm::end,
                    )
                }
            }
            composable(Routes.SUMMARY) {
                summary?.let { s ->
                    SummaryScreen(s, units, onDone = {
                        vm.dismissSummary()
                        nav.popBackStack(Routes.PICKER, inclusive = false)
                    })
                }
            }
            composable(Routes.WAITING) {
                WaitingScreen(onCancel = {
                    vm.cancelWaiting()
                    nav.popBackStack(Routes.PICKER, inclusive = false)
                })
            }
        }
    }
}
