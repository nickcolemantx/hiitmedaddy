package com.hiitmeup.wear.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiitmeup.core.model.DistanceUnit
import com.hiitmeup.core.model.Preset
import com.hiitmeup.core.model.summary
import com.hiitmeup.core.timer.TimerState
import com.hiitmeup.wear.data.PresetCache
import com.hiitmeup.wear.health.Metrics
import com.hiitmeup.wear.sync.WatchSync
import com.hiitmeup.wear.workout.WatchSummary
import com.hiitmeup.wear.workout.WatchWorkout
import com.hiitmeup.wear.workout.WatchWorkoutController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class WatchPresetItem(val preset: Preset, val meta: String)

@HiltViewModel
class WatchViewModel @Inject constructor(
    private val controller: WatchWorkoutController,
    presets: PresetCache,
    private val sync: WatchSync,
) : ViewModel() {

    val presets: StateFlow<List<WatchPresetItem>> = presets.presets
        .map { list ->
            list.map { p ->
                val s = p.summary()
                val meta = if (s.sets > 1) "${com.hiitmeup.core.model.formatClock(s.totalSec)} • ${s.sets} sets"
                else "${com.hiitmeup.core.model.formatClock(s.totalSec)} • ${s.intervalCount} intervals"
                WatchPresetItem(p, meta)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val units: StateFlow<DistanceUnit> = presets.units.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DistanceUnit.KM)
    val phoneConnected: StateFlow<Boolean> = sync.phoneConnected
    val active: StateFlow<WatchWorkout?> = controller.active
    val timerState: StateFlow<TimerState?> = controller.timerState
    val metrics: StateFlow<Metrics> = controller.metrics
    val summary: StateFlow<WatchSummary?> = controller.summary
    val waitingForPhone: StateFlow<Boolean> = controller.waitingForPhone

    fun refresh() = sync.refresh()
    fun start(preset: Preset) = controller.startFromWatch(preset)
    fun togglePause() = controller.togglePause()
    fun skipForward() = controller.skipForward()
    fun skipBack() = controller.skipBack()
    fun end() = controller.end()
    fun dismissSummary() = controller.dismissSummary()
    fun cancelWaiting() = controller.cancelWaiting()
}
