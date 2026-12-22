package com.hiitmedaddy.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hiitmedaddy.app.ui.nav.DetailRoute
import com.hiitmedaddy.core.model.HrZone
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.SegmentStats
import com.hiitmedaddy.core.model.WorkoutDetail
import com.hiitmedaddy.core.model.segmentStats
import com.hiitmedaddy.core.model.timeInZones
import com.hiitmedaddy.data.Settings
import com.hiitmedaddy.data.SettingsRepository
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUi(
    val loaded: Boolean = false,
    val detail: WorkoutDetail? = null,
    val settings: Settings = Settings(),
    val stats: List<SegmentStats> = emptyList(),
    val zones: Map<HrZone, Long> = emptyMap(),
) {
    val workStats get() = stats.filter { it.segment.type == PhaseType.WORK }
    val restStats get() = stats.filter { it.segment.type.isRestLike }
}

/** Shared by the detail and summary screens. */
fun buildDetailUi(detail: WorkoutDetail?, settings: Settings): DetailUi {
    if (detail == null) return DetailUi(loaded = true, settings = settings)
    return DetailUi(
        loaded = true,
        detail = detail,
        settings = settings,
        stats = segmentStats(detail.segments, detail.hrSamples, detail.stepSamples),
        zones = timeInZones(detail.hrSamples, settings.maxHr, detail.workout.endMs),
    )
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workouts: WorkoutRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val id = savedStateHandle.toRoute<DetailRoute>().workoutId

    val ui: StateFlow<DetailUi> = combine(workouts.observeDetail(id), settings.settings, ::buildDetailUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUi())

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            workouts.discard(id)
            onDeleted()
        }
    }
}
