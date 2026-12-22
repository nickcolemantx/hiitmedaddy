package com.hiitmedaddy.core.timer

import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.toIntervals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerSessionTest {

    // Prepare 10 + (Work 20 / Rest 10) x 3, last rest skipped: P W R W R W = 10+20+10+20+10+20 = 90 s
    private val plan = WorkoutPlan(
        Preset(prepareSec = 10, work = StepTemplate(20), rest = StepTemplate(10), cycles = 3).toIntervals(),
    )
    private val t0 = 1_000_000L

    private fun start() = TimerSession.start(plan, t0)

    @Test
    fun `plan offsets and lookup`() {
        assertEquals(6, plan.size)
        assertEquals(90_000, plan.totalMs)
        assertEquals(0, plan.indexAt(0))
        assertEquals(0, plan.indexAt(9_999))
        assertEquals(1, plan.indexAt(10_000))
        assertEquals(5, plan.indexAt(89_999))
        assertEquals(6, plan.indexAt(90_000))
        assertEquals(3, plan.cyclesInSet(1))
        assertEquals(1, plan.totalSets)
    }

    @Test
    fun `natural phase transitions`() {
        val s = start()
        val st = s.stateAt(t0 + 4_200)
        assertEquals(0, st.index)
        assertEquals(PhaseType.PREPARE, st.phase)
        assertEquals(5_800, st.remainingMs)
        assertEquals(PhaseType.WORK, st.nextInterval?.type)

        val inWork = s.stateAt(t0 + 15_000)
        assertEquals(1, inWork.index)
        assertEquals(PhaseType.WORK, inWork.phase)
        assertEquals(15_000, inWork.remainingMs)
        assertEquals(1, inWork.cycleNumber)
        assertEquals(15_000, inWork.elapsedMs)
        assertEquals(75_000, inWork.totalRemainingMs)

        val rest2 = s.stateAt(t0 + 65_000)
        assertEquals(4, rest2.index)
        assertEquals(PhaseType.REST, rest2.phase)
        assertEquals(2, rest2.cycleNumber)
    }

    @Test
    fun `finishes at the end of the plan and records segments`() {
        val s = start().advance(t0 + 120_000)
        assertTrue(s.isFinished)
        assertEquals(t0 + 90_000, s.finishedAtClockMs)
        assertFalse(s.endedEarly)
        assertEquals(6, s.segments.size)
        assertEquals(listOf(0L, 10_000L, 30_000L, 40_000L, 60_000L, 70_000L), s.segments.map { it.startClockMs - t0 })
        assertTrue(s.segments.none { it.skipped })
        val st = s.stateAt(t0 + 120_000)
        assertTrue(st.isFinished)
        assertEquals(90_000, st.elapsedMs)
        assertEquals(0, st.totalRemainingMs)
        assertNull(st.interval)
    }

    @Test
    fun `pause freezes the clock and resume continues`() {
        val paused = start().pause(t0 + 5_000)
        assertEquals(5_000, paused.stateAt(t0 + 60_000).remainingMs)
        assertTrue(paused.stateAt(t0 + 60_000).isPaused)
        assertEquals(5_000, paused.stateAt(t0 + 60_000).elapsedMs)

        val resumed = paused.resume(t0 + 60_000)
        val st = resumed.stateAt(t0 + 62_000)
        assertEquals(0, st.index)
        assertEquals(3_000, st.remainingMs)
        assertEquals(7_000, st.elapsedMs)
        // Pause time stays inside the segment it happened in
        val done = resumed.advance(t0 + 65_000)
        assertEquals(1, done.index)
        assertEquals(t0 + 65_000, done.segments.single().endClockMs)
    }

    @Test
    fun `pause and resume are idempotent`() {
        val p = start().pause(t0 + 1_000).pause(t0 + 2_000)
        assertEquals(1_000, p.positionAt(t0 + 9_000))
        val r = p.resume(t0 + 3_000).resume(t0 + 4_000)
        assertEquals(2_000, r.positionAt(t0 + 4_000))
    }

    @Test
    fun `skip forward jumps to the next interval and marks the segment skipped`() {
        val s = start().skipForward(t0 + 3_000)
        assertEquals(1, s.index)
        val st = s.stateAt(t0 + 3_000)
        assertEquals(20_000, st.remainingMs)
        assertEquals(3_000, st.elapsedMs)
        assertTrue(s.segments.single().skipped)
        // Timeline continues from the start of the work interval
        assertEquals(2, s.stateAt(t0 + 23_000).index)
    }

    @Test
    fun `skip forward on the last interval finishes`() {
        val s = start().jumpTo(5, t0).skipForward(t0 + 1_000)
        assertTrue(s.isFinished)
        assertFalse(s.endedEarly)
    }

    @Test
    fun `skip back restarts the current interval or goes to the previous one`() {
        val inWork = start().advance(t0 + 15_000)
        val restarted = inWork.skipBack(t0 + 15_000)
        assertEquals(1, restarted.index)
        assertEquals(20_000, restarted.stateAt(t0 + 15_000).remainingMs)

        val previous = restarted.skipBack(t0 + 16_000)
        assertEquals(0, previous.index)
        assertEquals(10_000, previous.stateAt(t0 + 16_000).remainingMs)

        val first = previous.skipBack(t0 + 16_500)
        assertEquals(0, first.index)
    }

    @Test
    fun `skip while paused stays paused`() {
        val s = start().pause(t0 + 2_000).skipForward(t0 + 3_000)
        assertTrue(s.paused)
        assertEquals(20_000, s.stateAt(t0 + 50_000).remainingMs)
    }

    @Test
    fun `end stops early`() {
        val s = start().end(t0 + 25_000)
        assertTrue(s.isFinished)
        assertTrue(s.endedEarly)
        val last = s.segments.last()
        assertEquals(1, last.index)
        assertTrue(last.skipped)
        assertEquals(25_000, s.stateAt(t0 + 99_000).elapsedMs)
    }

    @Test
    fun `operations after finishing are ignored`() {
        val s = start().end(t0 + 1_000)
        assertEquals(s, s.pause(t0 + 2_000))
        assertEquals(s, s.skipForward(t0 + 2_000))
        assertEquals(s, s.resume(t0 + 2_000))
    }

    @Test
    fun `snapshot and resync line two devices up`() {
        val leader = start().advance(t0 + 33_000)
        val snap = leader.snapshot(t0 + 33_000)
        assertEquals(2, snap.index)

        // The follower's clock is different and it is slightly behind (still in interval 1)
        val f0 = 50_000L
        val follower = TimerSession.start(plan, f0).advance(f0 + 29_500)
        assertEquals(1, follower.index)
        val synced = follower.resync(f0 + 29_600, snap)
        assertEquals(2, synced.index)
        assertEquals(leader.stateAt(t0 + 40_000).remainingMs, synced.stateAt(f0 + 29_600 + 7_000).remainingMs)
        // catching up by one interval counts as a natural transition
        assertFalse(synced.segments.last().skipped)
    }

    @Test
    fun `join rebuilds a session in progress`() {
        val snap = SyncSnapshot(index = 3, positionMs = 45_000, elapsedMs = 47_000, paused = true, finished = false)
        val s = TimerSession.join(plan, 7_000, snap)
        val st = s.stateAt(9_000)
        assertEquals(3, st.index)
        assertTrue(st.isPaused)
        assertEquals(15_000, st.remainingMs)
        assertEquals(47_000, st.elapsedMs)
    }

    @Test
    fun `phase segments convert to wall clock`() {
        val s = start().advance(t0 + 95_000)
        val segs = s.phaseSegments(t0 + 95_000) { it - t0 + 1_700_000_000_000 }
        assertEquals(6, segs.size)
        assertEquals(1_700_000_000_000, segs.first().startMs)
        assertEquals(PhaseType.WORK, segs[1].type)
        assertEquals(1, segs[1].cycle)
    }

    @Test
    fun `segments up to now include the interval in progress`() {
        val segs = start().segmentsUpTo(t0 + 12_000)
        assertEquals(2, segs.size)
        assertEquals(t0 + 12_000, segs.last().endClockMs)
    }

    @Test
    fun `empty plan is finished immediately`() {
        assertTrue(TimerSession.start(WorkoutPlan(emptyList()), t0).isFinished)
    }
}
