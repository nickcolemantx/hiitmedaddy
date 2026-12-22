package com.hiitmedaddy.core.timer

import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.toIntervals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuesTest {

    // P10 W20 R10 W20
    private val plan = WorkoutPlan(
        Preset(prepareSec = 10, work = StepTemplate(20), rest = StepTemplate(10), cycles = 2).toIntervals(),
    )
    private val t0 = 0L

    @Test
    fun `countdown and phase change land on the exact second`() {
        val s = TimerSession.start(plan, t0)
        val cues = s.cuesBetween(t0, t0 + 10_000)
        assertEquals(
            listOf(
                ScheduledCue(7_000, Cue.Countdown(3, 0)),
                ScheduledCue(8_000, Cue.Countdown(2, 0)),
                ScheduledCue(9_000, Cue.Countdown(1, 0)),
                ScheduledCue(10_000, Cue.PhaseChange(1, PhaseType.WORK)),
            ),
            cues,
        )
    }

    @Test
    fun `whole workout produces every cue once and then finished`() {
        val s = TimerSession.start(plan, t0)
        val all = s.cuesBetween(t0, t0 + 100_000)
        assertEquals(3, all.count { it.cue is Cue.PhaseChange })
        assertEquals(12, all.count { it.cue is Cue.Countdown })
        assertEquals(ScheduledCue(60_000, Cue.Finished), all.last())
        // split windows give the same result
        val split = s.cuesBetween(t0, 25_000) + s.cuesBetween(25_000, 100_000)
        assertEquals(all, split)
    }

    @Test
    fun `countdown can be turned off`() {
        val s = TimerSession.start(plan, t0)
        assertTrue(s.cuesBetween(t0, 100_000, countdown = false).none { it.cue is Cue.Countdown })
    }

    @Test
    fun `no cues while paused`() {
        val s = TimerSession.start(plan, t0).pause(5_000)
        assertTrue(s.cuesBetween(5_000, 100_000).isEmpty())
        assertNull(s.nextCueTime(5_000))
    }

    @Test
    fun `pause shifts cue times`() {
        val s = TimerSession.start(plan, t0).pause(5_000).resume(65_000)
        val first = s.cuesBetween(65_000, 75_000)
        assertEquals(ScheduledCue(67_000, Cue.Countdown(3, 0)), first.first())
        assertEquals(ScheduledCue(70_000, Cue.PhaseChange(1, PhaseType.WORK)), first.last())
    }

    @Test
    fun `next cue time`() {
        val s = TimerSession.start(plan, t0)
        assertEquals(7_000L, s.nextCueTime(0))
        assertEquals(8_000L, s.nextCueTime(7_000))
        assertEquals(10_000L, s.nextCueTime(9_500))
        assertEquals(27_000L, s.nextCueTime(10_000))
    }

    @Test
    fun `countdown never beeps before a short interval starts`() {
        val short = WorkoutPlan(
            listOf(
                com.hiitmedaddy.core.model.IntervalStep(PhaseType.WORK, durationSec = 2),
                com.hiitmedaddy.core.model.IntervalStep(PhaseType.REST, durationSec = 5),
            ),
        )
        val cues = TimerSession.start(short, 0).cuesBetween(-1, 2_000)
        assertEquals(listOf(ScheduledCue(1_000, Cue.Countdown(1, 0)), ScheduledCue(2_000, Cue.PhaseChange(1, PhaseType.REST))), cues)
    }
}
