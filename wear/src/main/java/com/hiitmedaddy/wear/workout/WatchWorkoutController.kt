package com.hiitmedaddy.wear.workout

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.hrSummary
import com.hiitmedaddy.core.model.toIntervals
import com.hiitmedaddy.core.sync.ControlAction
import com.hiitmedaddy.core.sync.ControlMessage
import com.hiitmedaddy.core.sync.Device
import com.hiitmedaddy.core.sync.LiveStats
import com.hiitmedaddy.core.sync.WorkoutUpload
import com.hiitmedaddy.core.sync.compensated
import com.hiitmedaddy.core.timer.SyncSnapshot
import com.hiitmedaddy.core.timer.TimerRunner
import com.hiitmedaddy.core.timer.TimerSession
import com.hiitmedaddy.core.timer.TimerState
import com.hiitmedaddy.core.timer.WorkoutPlan
import com.hiitmedaddy.wear.data.PresetCache
import com.hiitmedaddy.wear.di.AppScope
import com.hiitmedaddy.wear.health.HealthTracker
import com.hiitmedaddy.wear.health.Metrics
import com.hiitmedaddy.wear.sync.UploadQueue
import com.hiitmedaddy.wear.sync.WatchSync
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class WatchWorkout(
    val sessionId: String,
    val preset: Preset,
    val intervals: List<IntervalStep>,
    val startWallMs: Long,
    val origin: Device,
)

/** Shown on the summary screen after a workout. */
data class WatchSummary(
    val title: String,
    val activeMs: Long,
    val completed: Boolean,
    val avgHr: Int?,
    val maxHr: Int?,
    val steps: Int?,
    val distanceMeters: Double?,
    val calories: Double?,
    val sentToPhone: Boolean,
)

/**
 * Owns the workout on the watch: the shared timer engine, haptic cues, the Health Services
 * session, live stats to the phone and the end-of-workout upload.
 */
@Singleton
class WatchWorkoutController @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope private val scope: CoroutineScope,
    private val health: HealthTracker,
    private val sync: WatchSync,
    private val uploads: UploadQueue,
    private val presets: PresetCache,
    private val haptics: Haptics,
) {
    private val clock: () -> Long = SystemClock::elapsedRealtime
    private val runner = TimerRunner(scope, clock)

    val timerState: StateFlow<TimerState?> = runner.state
    val metrics: StateFlow<Metrics> = health.metrics

    private val _active = MutableStateFlow<WatchWorkout?>(null)
    val active: StateFlow<WatchWorkout?> = _active.asStateFlow()

    private val _summary = MutableStateFlow<WatchSummary?>(null)
    val summary: StateFlow<WatchSummary?> = _summary.asStateFlow()

    /** The phone opened us to follow a workout; waiting for its start message. */
    private val _waitingForPhone = MutableStateFlow(false)
    val waitingForPhone: StateFlow<Boolean> = _waitingForPhone.asStateFlow()

    private var liveJob: Job? = null
    private var finishingSessionId: String? = null

    private fun toWall(clockMs: Long): Long = System.currentTimeMillis() - (clock() - clockMs)

    init {
        scope.launch { runner.cues.collect { haptics.play(it) } }
        scope.launch { runner.state.collect { st -> if (st?.isFinished == true) onFinished() } }
    }

    fun startFromWatch(preset: Preset) {
        if (_active.value != null) return
        val intervals = preset.toIntervals()
        if (intervals.none { it.type == PhaseType.WORK }) return
        val workout = WatchWorkout(UUID.randomUUID().toString(), preset, intervals, System.currentTimeMillis(), Device.WATCH)
        begin(workout)
        runner.start(WorkoutPlan(intervals))
        scope.launch { presets.markUsed(preset) }
        val snap = runner.snapshot() ?: return
        scope.launch {
            sync.sendControl(
                ControlMessage.Start(
                    sessionId = workout.sessionId,
                    preset = preset,
                    intervals = intervals,
                    startedAtWallMs = workout.startWallMs,
                    snapshot = snap,
                    origin = Device.WATCH,
                    sentAtWallMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun expectPhoneStart() {
        if (_active.value == null) _waitingForPhone.value = true
    }

    fun cancelWaiting() {
        _waitingForPhone.value = false
    }

    private fun begin(workout: WatchWorkout) {
        _summary.value = null
        _waitingForPhone.value = false
        finishingSessionId = null
        _active.value = workout
        ExerciseService.start(context)
        scope.launch { health.start(presets.currentStrideMeters()) }
        startLiveUpdates(workout.sessionId)
    }

    /** Sends HR/steps/distance to the phone about once a second. */
    private fun startLiveUpdates(sessionId: String) {
        liveJob?.cancel()
        liveJob = scope.launch {
            while (isActive && _active.value?.sessionId == sessionId) {
                val m = health.metrics.value
                if (m.sensorsActive) {
                    sync.sendLive(LiveStats(sessionId, m.heartRate, m.steps, m.distanceMeters, m.calories, System.currentTimeMillis()))
                }
                delay(1_000)
            }
        }
    }

    fun togglePause() {
        val wasPaused = runner.state.value?.isPaused ?: return
        runner.togglePause()
        scope.launch { if (wasPaused) health.resume() else health.pause() }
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

    fun dismissSummary() {
        _summary.value = null
    }

    private fun broadcast(action: ControlAction) {
        val w = _active.value ?: return
        val snap = runner.snapshot() ?: return
        scope.launch {
            sync.sendControl(ControlMessage.Update(w.sessionId, action, snap, Device.WATCH, System.currentTimeMillis()))
        }
    }

    /** A control message from the phone. */
    fun onRemoteControl(msg: ControlMessage) {
        val w = _active.value
        when (msg) {
            is ControlMessage.Start -> when {
                w?.sessionId == msg.sessionId -> resyncFrom(msg.snapshot, msg.sentAtWallMs, endedEarly = false)
                w == null -> follow(msg)
                else -> Log.i(TAG, "Ignoring phone start: watch already running ${w.sessionId}")
            }
            is ControlMessage.Update -> if (w?.sessionId == msg.sessionId) {
                val wasPaused = runner.state.value?.isPaused
                resyncFrom(msg.snapshot, msg.sentAtWallMs, endedEarly = msg.action == ControlAction.END)
                val nowPaused = runner.state.value?.isPaused
                if (wasPaused != nowPaused) scope.launch { if (nowPaused == true) health.pause() else health.resume() }
            }
        }
    }

    /** The phone (re)started and asks what we're doing: answer with a start message. */
    fun onStateRequested(nodeId: String) {
        val w = _active.value ?: return
        val snap = runner.snapshot() ?: return
        scope.launch {
            sync.sendControl(
                ControlMessage.Start(w.sessionId, w.preset, w.intervals, w.startWallMs, snap, w.origin, System.currentTimeMillis()),
                nodeId,
            )
        }
    }

    private fun resyncFrom(snapshot: SyncSnapshot, sentAtWallMs: Long, endedEarly: Boolean) {
        val plan = runner.session.value?.plan ?: return
        runner.resync(snapshot.compensated(sentAtWallMs, System.currentTimeMillis(), plan.totalMs), endedEarly)
    }

    private fun follow(msg: ControlMessage.Start) {
        val plan = WorkoutPlan(msg.intervals)
        val snap = msg.snapshot.compensated(msg.sentAtWallMs, System.currentTimeMillis(), plan.totalMs)
        if (snap.finished) return
        begin(WatchWorkout(msg.sessionId, msg.preset, msg.intervals, msg.startedAtWallMs, msg.origin))
        runner.join(plan, snap)
    }

    /** Called when the UI comes to the foreground, in case the service couldn't start from the background. */
    fun ensureServiceRunning() {
        if (_active.value != null) ExerciseService.start(context)
    }

    private fun onFinished() {
        val w = _active.value ?: return
        if (finishingSessionId == w.sessionId) return
        finishingSessionId = w.sessionId
        val session = runner.session.value ?: return
        liveJob?.cancel()
        scope.launch {
            health.end()
            val upload = buildUpload(w, session)
            uploads.enqueue(upload)
            val summary = upload.hrSamples.hrSummary()
            _summary.value = WatchSummary(
                title = w.preset.title,
                activeMs = upload.activeMs,
                completed = upload.completed,
                avgHr = summary.avg,
                maxHr = summary.max,
                steps = upload.steps,
                distanceMeters = upload.distanceMeters,
                calories = upload.calories,
                sentToPhone = false,
            )
            _active.value = null
            runner.clear()
            ExerciseService.stop(context)
            uploads.flush()
        }
    }

    /** The phone stored the workout. */
    fun onUploadAcknowledged(sessionId: String) {
        scope.launch { uploads.acknowledge(sessionId) }
        _summary.value = _summary.value?.copy(sentToPhone = true)
    }

    private fun buildUpload(w: WatchWorkout, session: TimerSession): WorkoutUpload {
        val now = clock()
        val st = session.stateAt(now)
        val m = health.metrics.value
        return WorkoutUpload(
            sessionId = w.sessionId,
            preset = w.preset,
            startWallMs = w.startWallMs,
            endWallMs = toWall(session.finishedAtClockMs ?: now),
            activeMs = st.elapsedMs,
            completed = !session.endedEarly,
            segments = session.phaseSegments(now, ::toWall),
            hrSamples = health.hrSamples(),
            stepSamples = health.stepSamples(),
            steps = m.steps,
            distanceMeters = m.distanceMeters,
            calories = m.calories,
        )
    }

    companion object {
        private const val TAG = "WatchController"
    }
}
