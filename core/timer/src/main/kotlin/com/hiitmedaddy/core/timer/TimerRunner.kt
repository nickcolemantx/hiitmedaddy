package com.hiitmedaddy.core.timer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Drives a [TimerSession] in real time: publishes [state] a few times a second and emits [cues]
 * exactly when they are due. Shared by the phone and the watch.
 *
 * Not thread-safe: call every method from the thread [scope] runs on (the main thread in the apps).
 */
class TimerRunner(
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val countdownEnabled: () -> Boolean = { true },
    private val tickMs: Long = 250,
) {
    private val _session = MutableStateFlow<TimerSession?>(null)
    val session: StateFlow<TimerSession?> = _session.asStateFlow()

    private val _state = MutableStateFlow<TimerState?>(null)
    val state: StateFlow<TimerState?> = _state.asStateFlow()

    private val _cues = MutableSharedFlow<Cue>(extraBufferCapacity = 64)
    val cues: SharedFlow<Cue> = _cues.asSharedFlow()

    private var loop: Job? = null
    private var lastCueCheck = 0L

    val isActive: Boolean get() = _session.value?.isFinished == false

    fun now(): Long = clock()

    fun start(plan: WorkoutPlan, startIndex: Int = 0) {
        val now = clock()
        val s = TimerSession.start(plan, now, startIndex)
        set(s, now)
        s.plan[s.index]?.let { emit(Cue.PhaseChange(s.index, it.type)) }
        if (s.isFinished) emit(Cue.Finished)
        ensureLoop()
    }

    /** Joins a workout another device is already running. */
    fun join(plan: WorkoutPlan, snapshot: SyncSnapshot) {
        val now = clock()
        set(TimerSession.join(plan, now, snapshot), now)
        ensureLoop()
    }

    fun pause() = apply { s, now -> s.pause(now) }

    fun resume() = apply { s, now -> s.resume(now) }

    fun togglePause() = apply { s, now -> s.togglePause(now) }

    fun skipForward() = applyWithPhaseCue { s, now -> s.skipForward(now) }

    fun skipBack() = applyWithPhaseCue { s, now -> s.skipBack(now) }

    fun end() {
        val before = _session.value ?: return
        if (before.isFinished) return
        apply { s, now -> s.end(now) }
        emit(Cue.Finished)
    }

    fun resync(snapshot: SyncSnapshot, endedEarly: Boolean = false) =
        applyWithPhaseCue { s, now -> s.resync(now, snapshot, endedEarly) }

    fun snapshot(): SyncSnapshot? = _session.value?.snapshot(clock())

    /** Clears the finished session. */
    fun clear() {
        loop?.cancel()
        loop = null
        _session.value = null
        _state.value = null
    }

    private fun apply(op: (TimerSession, Long) -> TimerSession) {
        val s = _session.value ?: return
        val now = clock()
        flushCues(s, now)
        set(op(s, now), now)
        ensureLoop()
    }

    /** Like [apply], plus the bell for the interval we land on (skips don't cross a boundary naturally). */
    private fun applyWithPhaseCue(op: (TimerSession, Long) -> TimerSession) {
        val s = _session.value ?: return
        val now = clock()
        flushCues(s, now)
        val before = s.advance(now)
        val after = op(s, now)
        set(after, now)
        when {
            after.isFinished && !before.isFinished -> emit(Cue.Finished)
            after.index != before.index -> after.plan[after.index]?.let { emit(Cue.PhaseChange(after.index, it.type)) }
        }
        ensureLoop()
    }

    private fun set(s: TimerSession, now: Long) {
        val advanced = s.advance(now)
        _session.value = advanced
        _state.value = advanced.stateAt(now)
        lastCueCheck = now
    }

    private fun flushCues(s: TimerSession, now: Long) {
        s.cuesBetween(lastCueCheck, now, countdownEnabled()).forEach { emit(it.cue) }
        lastCueCheck = now
    }

    private fun emit(cue: Cue) {
        _cues.tryEmit(cue)
    }

    private fun ensureLoop() {
        if (loop?.isActive == true) return
        if (_session.value?.isFinished != false) return
        loop = scope.launch {
            while (isActive) {
                val s = _session.value ?: break
                val now = clock()
                flushCues(s, now)
                val advanced = s.advance(now)
                _session.value = advanced
                _state.value = advanced.stateAt(now)
                if (advanced.isFinished) break
                val next = advanced.nextCueTime(now, countdownEnabled())
                val wait = if (next == null) tickMs else (next - now).coerceIn(1, tickMs)
                delay(wait)
            }
        }
    }
}
