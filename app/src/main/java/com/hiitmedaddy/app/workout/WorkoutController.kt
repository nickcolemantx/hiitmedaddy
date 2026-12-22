package com.hiitmedaddy.app.workout

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.hiitmedaddy.app.di.AppScope
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.model.Workout
import com.hiitmedaddy.core.model.toIntervals
import com.hiitmedaddy.core.sync.ControlAction
import com.hiitmedaddy.core.sync.ControlMessage
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.Device
import com.hiitmedaddy.core.sync.LiveStats
import com.hiitmedaddy.core.sync.compensated
import com.hiitmedaddy.core.sync.forWatch
import com.hiitmedaddy.core.timer.TimerRunner
import com.hiitmedaddy.core.timer.TimerSession
import com.hiitmedaddy.core.timer.TimerState
import com.hiitmedaddy.core.timer.WorkoutPlan
import com.hiitmedaddy.data.PresetRepository
import com.hiitmedaddy.data.Settings
import com.hiitmedaddy.data.SettingsRepository
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** The workout currently running on the phone (as leader or following the watch). */
data class ActiveWorkout(
    val sessionId: String,
    val preset: Preset,
    val intervals: List<IntervalStep>,
    val startWallMs: Long,
    val origin: Device,
    val live: LiveStats? = null,
)

/**
 * Owns the running workout on the phone: drives the shared timer engine, plays cues, mirrors
 * controls to and from the watch, collects live sensor values and saves the result.
 */
@Singleton
class WorkoutController @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope private val scope: CoroutineScope,
    private val presets: PresetRepository,
    private val workouts: WorkoutRepository,
    settingsRepository: SettingsRepository,
    private val cuePlayer: CuePlayer,
    private val wear: PhoneWearSync,
) {
    private var settings = Settings()
    private val clock: () -> Long = SystemClock::elapsedRealtime
    private val runner = TimerRunner(scope, clock, countdownEnabled = { settings.countdownBeeps })

    val timerState: StateFlow<TimerState?> = runner.state

    private val _active = MutableStateFlow<ActiveWorkout?>(null)
    val active: StateFlow<ActiveWorkout?> = _active.asStateFlow()

    /** Set when a workout has been saved; the UI shows its summary and then calls [consumeFinished]. */
    private val _finishedWorkoutId = MutableStateFlow<Long?>(null)
    val finishedWorkoutId: StateFlow<Long?> = _finishedWorkoutId.asStateFlow()

    private val hrSamples = mutableListOf<HrSample>()
    private val stepSamples = mutableListOf<StepSample>()
    private var savingSessionId: String? = null
    private var lastIntervals: List<IntervalStep> = emptyList()

    /** Converts the monotonic clock to wall-clock time for history records. */
    private fun toWall(clockMs: Long): Long = System.currentTimeMillis() - (clock() - clockMs)

    init {
        scope.launch { settingsRepository.settings.collect { settings = it } }
        scope.launch {
            // The finish bell can arrive after the workout was cleared, so keep the last list around.
            runner.cues.collect { cue -> cuePlayer.play(cue, _active.value?.intervals ?: lastIntervals, settings) }
        }
        scope.launch {
            runner.state.collect { st -> if (st?.isFinished == true) onFinished() }
        }
    }

    val isRunning: Boolean get() = _active.value != null

    /** Loads the sounds ahead of time so the first bell isn't lost while SoundPool decodes. */
    fun warmUp() = cuePlayer.prepare(settings.voiceCues)

    /** Starts a saved preset on the phone; the watch is asked to follow. */
    suspend fun start(presetId: Long): Boolean {
        if (_active.value != null) return false
        val preset = presets.get(presetId) ?: return false
        val intervals = preset.toIntervals()
        if (intervals.none { it.type == PhaseType.WORK }) return false

        val active = ActiveWorkout(
            sessionId = UUID.randomUUID().toString(),
            preset = preset,
            intervals = intervals,
            startWallMs = System.currentTimeMillis(),
            origin = Device.PHONE,
        )
        begin(active)
        cuePlayer.prepare(settings.voiceCues)
        runner.start(WorkoutPlan(intervals))
        WorkoutService.start(context)
        presets.markUsed(presetId)

        val snap = runner.snapshot() ?: return true
        scope.launch {
            wear.sendControl(
                ControlMessage.Start(
                    sessionId = active.sessionId,
                    preset = preset.forWatch(),
                    intervals = intervals.forWatch(),
                    startedAtWallMs = active.startWallMs,
                    snapshot = snap,
                    origin = Device.PHONE,
                    sentAtWallMs = System.currentTimeMillis(),
                ),
            )
            wear.openWatchApp(active.sessionId)
        }
        return true
    }

    private fun begin(active: ActiveWorkout) {
        hrSamples.clear()
        stepSamples.clear()
        savingSessionId = null
        _finishedWorkoutId.value = null
        lastIntervals = active.intervals
        _active.value = active
    }

    fun togglePause() {
        val wasPaused = runner.state.value?.isPaused ?: return
        runner.togglePause()
        broadcast(if (wasPaused) ControlAction.RESUME else ControlAction.PAUSE)
    }

    fun skipForward() {
        runner.skipForward()
        broadcast(ControlAction.SKIP_FORWARD)
    }

    fun skipBack() {
        runner.skipBack()
        broadcast(ControlAction.SKIP_BACK)
    }

    fun end() {
        if (_active.value == null) return
        broadcast(ControlAction.END)
        runner.end()
    }

    private fun broadcast(action: ControlAction) {
        val a = _active.value ?: return
        val snap = runner.snapshot() ?: return
        scope.launch {
            wear.sendControl(ControlMessage.Update(a.sessionId, action, snap, Device.PHONE, System.currentTimeMillis()))
        }
    }

    /** A control message from the watch. */
    fun onRemoteControl(msg: ControlMessage, fromNodeId: String) {
        val a = _active.value
        when (msg) {
            is ControlMessage.Start -> {
                if (a?.sessionId == msg.sessionId) {
                    resyncFrom(msg.snapshot, msg.sentAtWallMs, endedEarly = false)
                } else if (a == null) {
                    follow(msg)
                } else {
                    Log.i(TAG, "Ignoring watch start: phone already running ${a.sessionId}")
                }
            }
            is ControlMessage.Update -> {
                if (a?.sessionId == msg.sessionId) {
                    resyncFrom(msg.snapshot, msg.sentAtWallMs, endedEarly = msg.action == ControlAction.END)
                } else if (a == null && !msg.snapshot.finished) {
                    // We missed the start (e.g. the phone app was restarted): ask for it.
                    scope.launch { wear.send(DataLayerPaths.REQUEST_STATE, ByteArray(0), fromNodeId) }
                }
            }
        }
    }

    private fun resyncFrom(snapshot: com.hiitmedaddy.core.timer.SyncSnapshot, sentAtWallMs: Long, endedEarly: Boolean) {
        val plan = runner.session.value?.plan ?: return
        runner.resync(snapshot.compensated(sentAtWallMs, System.currentTimeMillis(), plan.totalMs), endedEarly)
    }

    /** The watch started a workout: follow it so the bells play through the headphones. */
    private fun follow(msg: ControlMessage.Start) {
        val plan = WorkoutPlan(msg.intervals)
        val snap = msg.snapshot.compensated(msg.sentAtWallMs, System.currentTimeMillis(), plan.totalMs)
        if (snap.finished) return
        begin(
            ActiveWorkout(
                sessionId = msg.sessionId,
                preset = msg.preset,
                intervals = msg.intervals,
                startWallMs = msg.startedAtWallMs,
                origin = msg.origin,
            ),
        )
        cuePlayer.prepare(settings.voiceCues)
        runner.join(plan, snap)
        WorkoutService.start(context)
        if (msg.preset.id != 0L) scope.launch { presets.markUsed(msg.preset.id) }
    }

    fun onLiveStats(stats: LiveStats) {
        val a = _active.value ?: return
        if (stats.sessionId != a.sessionId) return
        _active.value = a.copy(live = stats)
        stats.heartRate?.takeIf { it > 0 }?.let { hrSamples += HrSample(timestampMs = stats.timestampMs, bpm = it) }
        if (stats.steps != null) {
            stepSamples += StepSample(
                timestampMs = stats.timestampMs,
                cumulativeSteps = stats.steps!!,
                distanceMeters = stats.distanceMeters ?: 0.0,
            )
        }
    }

    /** Called from the UI when the app comes to the foreground, in case the service couldn't start from the background. */
    fun ensureServiceRunning() {
        if (_active.value != null) WorkoutService.start(context)
    }

    fun consumeFinished() {
        _finishedWorkoutId.value = null
    }

    private fun onFinished() {
        val a = _active.value ?: return
        if (savingSessionId == a.sessionId) return
        savingSessionId = a.sessionId
        val session = runner.session.value ?: return
        scope.launch {
            val id = runCatching { save(a, session) }
                .onFailure { Log.e(TAG, "Saving workout failed", it) }
                .getOrNull()
            _active.value = null
            runner.clear()
            _finishedWorkoutId.value = id
            WorkoutService.stop(context)
            delay(3_000) // let the finish bell ring out
            if (_active.value == null) cuePlayer.releaseVoice()
        }
    }

    private suspend fun save(a: ActiveWorkout, session: TimerSession): Long? {
        val now = clock()
        val st = session.stateAt(now)
        val endClock = session.finishedAtClockMs ?: now
        val workout = Workout(
            sessionId = a.sessionId,
            presetSnapshot = a.preset,
            startMs = a.startWallMs,
            endMs = toWall(endClock),
            activeMs = st.elapsedMs,
            distanceMeters = a.live?.distanceMeters,
            steps = a.live?.steps,
            calories = a.live?.calories,
            completed = !session.endedEarly,
        )
        return workouts.saveFromPhone(
            workout = workout,
            segments = session.phaseSegments(now, ::toWall),
            hr = hrSamples.toList(),
            steps = stepSamples.toList(),
        )
    }

    companion object {
        private const val TAG = "WorkoutController"
    }
}
