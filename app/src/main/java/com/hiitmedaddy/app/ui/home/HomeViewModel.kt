package com.hiitmedaddy.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.app.workout.ActiveWorkout
import com.hiitmedaddy.app.workout.HeadphoneMonitor
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.Workout
import com.hiitmedaddy.core.model.summary
import com.hiitmedaddy.data.PresetRepository
import com.hiitmedaddy.data.SettingsRepository
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PresetItem(val preset: Preset, val meta: String)

data class HomeUi(
    val loaded: Boolean = false,
    val presets: List<PresetItem> = emptyList(),
    val last: Workout? = null,
    val units: DistanceUnit = DistanceUnit.KM,
    val watch: WatchStatus = WatchStatus.NoWatch,
    val headphones: Boolean = false,
    val active: ActiveWorkout? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val presets: PresetRepository,
    workouts: WorkoutRepository,
    settings: SettingsRepository,
    private val wear: PhoneWearSync,
    headphones: HeadphoneMonitor,
    private val controller: WorkoutController,
) : ViewModel() {

    private val items = presets.presets.map { list -> list.map { PresetItem(it, it.summary().label()) } }

    val ui: StateFlow<HomeUi> = combine(
        items,
        workouts.latest,
        settings.settings,
        combine(wear.status, headphones.connected) { w, h -> w to h },
        controller.active,
    ) { list, last, s, (watch, phones), active ->
        HomeUi(true, list, last, s.units, watch, phones, active)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    init {
        controller.warmUp()
    }

    fun refreshWatch() = wear.refreshStatus()

    fun start(presetId: Long, onStarted: () -> Unit) {
        viewModelScope.launch { if (controller.start(presetId)) onStarted() }
    }

    fun duplicate(id: Long) {
        viewModelScope.launch { presets.duplicate(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { presets.delete(id) }
    }
}
