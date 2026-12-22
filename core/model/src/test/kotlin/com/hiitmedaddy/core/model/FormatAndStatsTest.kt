package com.hiitmedaddy.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatAndStatsTest {

    @Test
    fun `summary time is zero padded`() {
        assertEquals("04:00", formatSummaryTime(240))
        assertEquals("12:30", formatSummaryTime(750))
        assertEquals("1:02:05", formatSummaryTime(3725))
    }

    @Test
    fun `clock`() {
        assertEquals("0:20", formatClock(20))
        assertEquals("3:24", formatClock(204))
        assertEquals("0:01", formatClockCeil(1))
        assertEquals("0:01", formatClockCeil(1000))
        assertEquals("0:02", formatClockCeil(1001))
        assertEquals("0:00", formatClockCeil(0))
    }

    @Test
    fun `stepper shows seconds up to a minute then m ss`() {
        assertEquals("10s", formatStepperDuration(10))
        assertEquals("60s", formatStepperDuration(60))
        assertEquals("1:05", formatStepperDuration(65))
        assertEquals("40", formatStepperDuration(40, withSuffix = false))
    }

    @Test
    fun `duration input parsing`() {
        assertEquals(90, parseDurationInput("90"))
        assertEquals(90, parseDurationInput("1:30"))
        assertEquals(45, parseDurationInput("45s"))
        assertEquals(120, parseDurationInput("2m"))
        assertNull(parseDurationInput("1:75"))
        assertNull(parseDurationInput("abc"))
        assertNull(parseDurationInput(""))
    }

    @Test
    fun `distance units`() {
        assertEquals("0.45", formatDistance(450.0, DistanceUnit.KM))
        assertEquals("1.00", formatDistance(1609.344, DistanceUnit.MI))
        assertEquals("–", formatDistance(null, DistanceUnit.KM))
    }

    @Test
    fun `hr zones`() {
        assertEquals(HrZone.Z1, HrZone.forBpm(80, 200))
        assertEquals(HrZone.Z2, HrZone.forBpm(120, 200))
        assertEquals(HrZone.Z4, HrZone.forBpm(162, 185))
        assertEquals(HrZone.Z5, HrZone.forBpm(190, 200))
        assertEquals(185, estimatedMaxHr(35))
    }

    @Test
    fun `time in zones weights each sample until the next`() {
        val samples = listOf(
            HrSample(timestampMs = 0, bpm = 100),      // Z1 (50%)
            HrSample(timestampMs = 2_000, bpm = 170),  // Z4 (85%)
            HrSample(timestampMs = 5_000, bpm = 190),  // Z5
        )
        val zones = timeInZones(samples, maxHr = 200, endMs = 6_000)
        assertEquals(2_000L, zones[HrZone.Z1])
        assertEquals(3_000L, zones[HrZone.Z4])
        assertEquals(1_000L, zones[HrZone.Z5])
    }

    @Test
    fun `segment stats`() {
        val segs = listOf(
            PhaseSegment(index = 0, type = PhaseType.WORK, name = "Work", cycle = 1, set = 1, startMs = 0, endMs = 10_000),
            PhaseSegment(index = 1, type = PhaseType.REST, name = "Rest", cycle = 1, set = 1, startMs = 10_000, endMs = 20_000),
        )
        val hr = listOf(
            HrSample(timestampMs = 1_000, bpm = 140),
            HrSample(timestampMs = 5_000, bpm = 160),
            HrSample(timestampMs = 12_000, bpm = 130),
        )
        val steps = listOf(
            StepSample(timestampMs = 0, cumulativeSteps = 0, distanceMeters = 0.0),
            StepSample(timestampMs = 10_000, cumulativeSteps = 30, distanceMeters = 20.0),
            StepSample(timestampMs = 20_000, cumulativeSteps = 35, distanceMeters = 23.0),
        )
        val stats = segmentStats(segs, hr, steps)
        assertEquals(150, stats[0].avgHr)
        assertEquals(160, stats[0].maxHr)
        assertEquals(30, stats[0].steps)
        assertEquals(130, stats[1].avgHr)
        assertEquals(5, stats[1].steps)
    }

    @Test
    fun `steps are interpolated`() {
        val steps = listOf(
            StepSample(timestampMs = 0, cumulativeSteps = 0, distanceMeters = 0.0),
            StepSample(timestampMs = 10_000, cumulativeSteps = 100, distanceMeters = 0.0),
        )
        assertEquals(50, stepsAt(steps, 5_000))
        assertEquals(100, stepsAt(steps, 20_000))
    }
}
