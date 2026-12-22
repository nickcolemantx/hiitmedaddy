package com.hiitmedaddy.app.ui.builder

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hiitmedaddy.app.ui.nav.BuilderRoute
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.core.model.DURATION_STEP_SEC
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.MAX_CYCLES
import com.hiitmedaddy.core.model.MAX_DURATION_SEC
import com.hiitmedaddy.core.model.MAX_SETS
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.PresetSummary
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.isValid
import com.hiitmedaddy.core.model.summary
import com.hiitmedaddy.core.model.toCustom
import com.hiitmedaddy.data.PresetRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BuilderState(
    val loaded: Boolean = false,
    val isNew: Boolean = true,
    val preset: Preset = Preset(),
    val summary: PresetSummary = Preset().summary(),
    val dirty: Boolean = false,
) {
    val isCustom: Boolean get() = preset.isCustom
    val intervals: List<IntervalStep> get() = preset.customIntervals.orEmpty()
    val canSave: Boolean get() = loaded && preset.title.isNotBlank() && preset.isValid()
}

/** Which image/description is being edited in the simple builder. */
enum class SimpleStep { WORK, REST }

/** Something removed by a swipe, kept for Undo. */
data class Removed(val step: IntervalStep, val index: Int)

@HiltViewModel
class BuilderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val presets: PresetRepository,
    private val images: ImageStore,
    private val controller: WorkoutController,
) : ViewModel() {

    private val presetId = savedStateHandle.toRoute<BuilderRoute>().presetId
    private val _state = MutableStateFlow(BuilderState())
    val state: StateFlow<BuilderState> = _state.asStateFlow()

    private var nextKey = 1L

    init {
        controller.warmUp()
        viewModelScope.launch {
            val loaded = if (presetId != 0L) presets.get(presetId) else null
            val preset = loaded ?: Preset()
            nextKey = (preset.customIntervals?.maxOfOrNull { it.key } ?: 0) + 1
            // Make sure every row has a distinct key (older data or hand-made lists).
            val keyed = preset.customIntervals?.let { list ->
                if (list.map { it.key }.toSet().size == list.size && list.none { it.key == 0L }) list
                else list.map { it.copy(key = nextKey++) }
            }
            val p = preset.copy(customIntervals = keyed)
            _state.value = BuilderState(loaded = true, isNew = loaded == null, preset = p, summary = p.summary())
        }
    }

    private fun update(f: (Preset) -> Preset) = _state.update { s ->
        val p = f(s.preset)
        if (p == s.preset) s else s.copy(preset = p, summary = p.summary(), dirty = true)
    }

    // ---- Common --------------------------------------------------------------------------------

    fun setTitle(title: String) = update { it.copy(title = title.take(60)) }

    fun setColor(color: Int) = update { it.copy(accentColor = color) }

    /** Saves and returns the preset id, or null when the workout isn't valid. */
    suspend fun save(): Long? {
        val s = _state.value
        if (!s.canSave) return null
        val p = s.preset.copy(title = s.preset.title.trim())
        val id = presets.save(p)
        _state.update { it.copy(preset = it.preset.copy(id = id), isNew = false, dirty = false) }
        return id
    }

    fun saveAndStart(onStarted: () -> Unit) {
        viewModelScope.launch {
            val id = save() ?: return@launch
            if (controller.start(id)) onStarted()
        }
    }

    suspend fun importImage(uri: Uri): String? = images.import(uri)

    fun newCameraUri(): Uri = images.newCameraUri()

    // ---- Simple builder ------------------------------------------------------------------------

    fun setPrepare(sec: Int) = update { it.copy(prepareSec = clampDuration(sec, min = 0)) }
    fun setWork(sec: Int) = update { it.copy(work = it.work.copy(durationSec = clampDuration(sec, min = DURATION_STEP_SEC))) }
    fun setRest(sec: Int) = update { it.copy(rest = it.rest.copy(durationSec = clampDuration(sec, min = 0))) }
    fun setCycles(n: Int) = update { it.copy(cycles = n.coerceIn(1, MAX_CYCLES)) }
    fun setSets(n: Int) = update { it.copy(sets = n.coerceIn(1, MAX_SETS)) }
    fun setRestBetweenSets(sec: Int) = update { it.copy(restBetweenSetsSec = clampDuration(sec, min = 0)) }
    fun setCoolDown(sec: Int) = update { it.copy(coolDownSec = clampDuration(sec, min = 0)) }

    fun setStepDetails(step: SimpleStep, description: String?, imageUri: String?) = update {
        val t: (StepTemplate) -> StepTemplate = { tpl -> tpl.copy(description = description?.ifBlank { null }, imageUri = imageUri) }
        when (step) {
            SimpleStep.WORK -> it.copy(work = t(it.work))
            SimpleStep.REST -> it.copy(rest = t(it.rest))
        }
    }

    /** Expands the simple settings into the editable list. */
    fun customize() = update { p ->
        val c = p.toCustom()
        c.copy(customIntervals = c.customIntervals?.map { it.copy(key = nextKey++) })
    }

    /** Back to the simple builder; per-interval edits are lost. */
    fun discardCustomizations() = update { it.copy(customIntervals = null, customSets = 1, customRestBetweenSetsSec = 0) }

    // ---- Custom intervals ----------------------------------------------------------------------

    private fun updateList(f: MutableList<IntervalStep>.() -> Unit) = update { p ->
        p.copy(customIntervals = (p.customIntervals ?: emptyList()).toMutableList().apply(f))
    }

    private fun MutableList<IntervalStep>.indexOfKey(key: Long) = indexOfFirst { it.key == key }

    fun setCustomSets(sets: Int, restBetweenSetsSec: Int) = update {
        it.copy(customSets = sets.coerceIn(1, MAX_SETS), customRestBetweenSetsSec = clampDuration(restBetweenSetsSec, min = 0))
    }

    fun updateInterval(key: Long, f: (IntervalStep) -> IntervalStep) = updateList {
        val i = indexOfKey(key)
        if (i >= 0) this[i] = f(this[i])
    }

    fun setDuration(key: Long, sec: Int) = updateInterval(key) { it.copy(durationSec = clampDuration(sec, min = DURATION_STEP_SEC)) }

    fun stepDuration(key: Long, delta: Int) = updateInterval(key) {
        it.copy(durationSec = clampDuration(stepped(it.durationSec, delta), min = DURATION_STEP_SEC))
    }

    fun setDetails(key: Long, name: String, description: String?, imageUri: String?) = updateInterval(key) {
        it.copy(name = name.ifBlank { it.type.label }.take(40), description = description?.ifBlank { null }, imageUri = imageUri)
    }

    fun setImage(key: Long, imageUri: String?) = updateInterval(key) { it.copy(imageUri = imageUri) }

    /** Changes the type; a default name follows the type, a custom name ("Burpees") is kept. */
    fun changeType(key: Long, type: PhaseType) = updateInterval(key) {
        it.copy(type = type, name = if (it.name == it.type.label) type.label else it.name)
    }

    fun moveBy(key: Long, delta: Int) = updateList {
        val from = indexOfKey(key)
        val to = (from + delta).coerceIn(0, lastIndex)
        if (from >= 0 && from != to) add(to, removeAt(from))
    }

    fun moveTo(key: Long, toIndex: Int) = updateList {
        val from = indexOfKey(key)
        val to = toIndex.coerceIn(0, lastIndex)
        if (from >= 0 && from != to) add(to, removeAt(from))
    }

    fun moveToTop(key: Long) = moveTo(key, 0)

    fun moveToBottom(key: Long) = moveTo(key, Int.MAX_VALUE)

    fun duplicate(key: Long) = updateList {
        val i = indexOfKey(key)
        if (i >= 0) add(i + 1, this[i].copy(key = nextKey++))
    }

    fun delete(key: Long): Removed? {
        val list = _state.value.intervals
        val i = list.indexOfFirst { it.key == key }
        if (i < 0) return null
        val removed = Removed(list[i], i)
        updateList { removeAt(i) }
        return removed
    }

    fun restore(removed: Removed) = updateList {
        if (none { it.key == removed.step.key }) add(removed.index.coerceIn(0, size), removed.step)
    }

    /** "+" on a row: after a Work insert a Rest, otherwise another Work. */
    fun insertAfter(key: Long) = updateList {
        val i = indexOfKey(key)
        if (i < 0) return@updateList
        val step = if (this[i].type == PhaseType.WORK) {
            lastOrNull { it.type == PhaseType.REST }?.copy(key = nextKey++)
                ?: IntervalStep(PhaseType.REST, durationSec = 10, key = nextKey++)
        } else {
            lastWorkCopy()
        }
        add(i + 1, step)
    }

    /** FAB: a copy of the last Work interval at the end. */
    fun addAtEnd() = updateList { add(lastWorkCopy()) }

    private fun List<IntervalStep>.lastWorkCopy(): IntervalStep =
        lastOrNull { it.type == PhaseType.WORK }?.copy(key = nextKey++, cycle = null, set = null)
            ?: IntervalStep(PhaseType.WORK, durationSec = 20, key = nextKey++)

    companion object {
        fun clampDuration(sec: Int, min: Int): Int = sec.coerceIn(min, MAX_DURATION_SEC)

        /** Steps by 5 s, snapping to the grid first (e.g. 23 + 5 → 25). */
        fun stepped(current: Int, delta: Int): Int {
            val step = DURATION_STEP_SEC
            return if (delta > 0) (current / step + 1) * step
            else if (current % step != 0) (current / step) * step
            else current - step
        }
    }
}
