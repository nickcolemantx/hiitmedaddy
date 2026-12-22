package com.hiitmedaddy.app.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.app.workout.ActiveWorkout
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.core.timer.TimerState
import com.hiitmedaddy.data.Settings
import com.hiitmedaddy.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LiveUi(
    val state: TimerState? = null,
    val active: ActiveWorkout? = null,
    val settings: Settings = Settings(),
    val watch: WatchStatus = WatchStatus.NoWatch,
)

@HiltViewModel
class LiveViewModel @Inject constructor(
    private val controller: WorkoutController,
    settings: SettingsRepository,
    wear: PhoneWearSync,
) : ViewModel() {

    val ui: StateFlow<LiveUi> = combine(controller.timerState, controller.active, settings.settings, wear.status) { st, a, s, w ->
        LiveUi(st, a, s, w)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveUi(controller.timerState.value, controller.active.value))

    fun togglePause() = controller.togglePause()
    fun skipForward() = controller.skipForward()
    fun skipBack() = controller.skipBack()
    fun end() = controller.end()
}
