package com.hiitmedaddy.core.sync

import com.hiitmedaddy.core.model.DefaultPresets
import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.toIntervals
import com.hiitmedaddy.core.timer.SyncSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncJsonTest {

    private val snap = SyncSnapshot(index = 2, positionMs = 31_000, elapsedMs = 32_000, paused = false, finished = false)

    @Test
    fun `start message round trip`() {
        val preset = DefaultPresets.legCircuit
        val msg = ControlMessage.Start(
            sessionId = "abc",
            preset = preset,
            intervals = preset.toIntervals(),
            startedAtWallMs = 1_700_000_000_000,
            snapshot = snap,
            origin = Device.PHONE,
            sentAtWallMs = 1_700_000_000_100,
        )
        assertEquals(msg, SyncJson.decodeControl(SyncJson.encodeControl(msg)))
    }

    @Test
    fun `update message round trip`() {
        val msg = ControlMessage.Update("abc", ControlAction.SKIP_FORWARD, snap, Device.WATCH, 5)
        val bytes = SyncJson.encodeControl(msg)
        assertTrue(bytes.decodeToString().contains("\"kind\":\"update\""))
        assertEquals(msg, SyncJson.decodeControl(bytes))
    }

    @Test
    fun `garbage decodes to null`() {
        assertNull(SyncJson.decodeControl("nope".encodeToByteArray()))
        assertNull(SyncJson.decodeLive(byteArrayOf(1, 2, 3)))
        assertNull(SyncJson.decodeUpload("{}"))
    }

    @Test
    fun `unknown fields are ignored`() {
        val json = """{"sessionId":"s","heartRate":150,"timestampMs":1,"futureField":true}"""
        assertEquals(150, SyncJson.decodeLive(json.encodeToByteArray())?.heartRate)
    }

    @Test
    fun `upload round trip`() {
        val upload = WorkoutUpload(
            sessionId = "s1",
            preset = DefaultPresets.tabata,
            startWallMs = 1000,
            endWallMs = 241_000,
            activeMs = 240_000,
            completed = true,
            segments = listOf(PhaseSegment(index = 0, type = PhaseType.PREPARE, name = "Prepare", cycle = null, set = 1, startMs = 1000, endMs = 11_000)),
            hrSamples = listOf(HrSample(timestampMs = 2000, bpm = 120)),
            stepSamples = listOf(StepSample(timestampMs = 2000, cumulativeSteps = 3, distanceMeters = 2.1)),
            steps = 612,
            distanceMeters = 450.0,
            calories = 48.5,
        )
        assertEquals(upload, SyncJson.decodeUpload(SyncJson.encodeUpload(upload)))
    }

    @Test
    fun `presets for the watch drop images`() {
        val p = DefaultPresets.tabata.copy(work = StepTemplate(20, "Squats", "/data/img.jpg"))
        val list = SyncJson.decodePresets(SyncJson.encodePresets(listOf(p.forWatch())))
        assertEquals("Squats", list.single().work.description)
        assertNull(list.single().work.imageUri)
    }

    @Test
    fun `transit compensation`() {
        val c = snap.compensated(sentAtWallMs = 1_000, nowWallMs = 1_250, totalMs = 240_000)
        assertEquals(31_250, c.positionMs)
        assertEquals(32_250, c.elapsedMs)
        // paused, negative or huge deltas are left alone
        assertEquals(snap.copy(paused = true), snap.copy(paused = true).compensated(0, 500, 240_000))
        assertEquals(snap, snap.compensated(1_000, 900, 240_000))
        assertEquals(snap, snap.compensated(1_000, 60_000, 240_000))
    }
}
