package com.hiitmedaddy.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hiitmedaddy.app.ui.nav.HiitNavHost
import com.hiitmedaddy.app.ui.theme.HiitTheme
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.app.workout.WorkoutService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var controller: WorkoutController

    /** Set when the workout notification is tapped. */
    private val openLiveRequest = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            HiitTheme {
                HiitNavHost(
                    openLiveRequest = openLiveRequest,
                    onOpenLiveHandled = { openLiveRequest.value = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        // A watch-started workout may not have been able to start the service from the background.
        controller.ensureServiceRunning()
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkoutService.EXTRA_OPEN_LIVE, false) == true) {
            openLiveRequest.value = true
            intent.removeExtra(WorkoutService.EXTRA_OPEN_LIVE)
        }
    }
}
