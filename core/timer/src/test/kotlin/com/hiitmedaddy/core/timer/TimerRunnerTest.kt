package com.hiitmedaddy.core.timer

import app.cash.turbine.test
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.toIntervals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerRunnerTest {

    // P5 W10 R5 W10 = 30 s
    private val plan = WorkoutPlan(
        Preset(prepareSec = 5, work = StepTemplate(10), rest = StepTemplate(5), cycles = 2).toIntervals(),
    )

    private fun TestScope.runner(countdown: Boolean = true) =
        TimerRunner(backgroundScope, clock = { testScheduler.currentTime }, countdownEnabled = { countdown })

    @Test
    fun `emits cues on time through the whole workout`() = runTest {
        val runner = runner()
        runner.cues.test {
            runner.start(plan)
            assertEquals(Cue.PhaseChange(0, PhaseType.PREPARE), awaitItem())

            advanceTimeBy(2_000); runCurrent()
            assertEquals(Cue.Countdown(3, 0), awaitItem())
            assertEquals(2_000L, testScheduler.currentTime)

            advanceTimeBy(3_000); runCurrent()
            assertEquals(Cue.Countdown(2, 0), awaitItem())
            assertEquals(Cue.Countdown(1, 0), awaitItem())
            assertEquals(Cue.PhaseChange(1, PhaseType.WORK), awaitItem())

            advanceTimeBy(30_000); runCurrent()
            val rest = cancelAndConsumeRemainingEvents().map { (it as app.cash.turbine.Event.Item).value }
            assertEquals(Cue.Finished, rest.last())
            assertEquals(2, rest.count { it is Cue.PhaseChange })
        }
        assertTrue(runner.state.value!!.isFinished)
    }

    @Test
    fun `state updates while running and freezes while paused`() = runTest {
        val runner = runner(countdown = false)
        runner.start(plan)
        advanceTimeBy(7_000); runCurrent()
        assertEquals(1, runner.state.value!!.index)
        runner.pause()
        val frozen = runner.state.value!!.remainingMs
        advanceTimeBy(20_000); runCurrent()
        assertEquals(frozen, runner.state.value!!.remainingMs)
        assertTrue(runner.state.value!!.isPaused)
        runner.resume()
        advanceTimeBy(1_000); runCurrent()
        assertEquals(frozen - 1_000, runner.state.value!!.remainingMs)
    }

    @Test
    fun `skip plays the bell for the new interval`() = runTest {
        val runner = runner(countdown = false)
        runner.cues.test {
            runner.start(plan)
            awaitItem()
            runner.skipForward()
            assertEquals(Cue.PhaseChange(1, PhaseType.WORK), awaitItem())
            runner.skipBack()
            runner.skipBack()
            assertEquals(Cue.PhaseChange(0, PhaseType.PREPARE), awaitItem())
            runner.end()
            assertEquals(Cue.Finished, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(runner.state.value!!.endedEarly)
    }

    @Test
    fun `follower resyncs to the leader`() = runTest {
        val leader = runner(countdown = false)
        val follower = runner(countdown = false)
        leader.start(plan)
        advanceTimeBy(12_000); runCurrent()
        follower.join(plan, leader.snapshot()!!)
        runCurrent()
        assertEquals(leader.state.value!!.index, follower.state.value!!.index)
        assertEquals(leader.state.value!!.remainingMs, follower.state.value!!.remainingMs)

        leader.pause()
        follower.resync(leader.snapshot()!!)
        advanceTimeBy(5_000); runCurrent()
        assertTrue(follower.state.value!!.isPaused)
        assertEquals(leader.state.value!!.positionMs, follower.state.value!!.positionMs)
    }
}
