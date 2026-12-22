package com.hiitmedaddy.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.hiitmedaddy.core.model.DefaultPresets
import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.model.Workout
import com.hiitmedaddy.core.sync.WorkoutUpload
import com.hiitmedaddy.data.db.HiitDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryTest {

    private lateinit var db: HiitDatabase
    private lateinit var presets: PresetRepository
    private lateinit var workouts: WorkoutRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HiitDatabase::class.java).allowMainThreadQueries().build()
        presets = PresetRepository(db.presetDao())
        workouts = WorkoutRepository(db.workoutDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `seed adds the example workouts once`() = runTest {
        presets.seedIfEmpty()
        presets.seedIfEmpty()
        val all = presets.getAll()
        assertEquals(listOf("Tabata 20/10", "Leg circuit", "Pyramid 20-40"), all.map { it.title })
        assertEquals(DefaultPresets.legCircuit.customIntervals, all[1].customIntervals)
    }

    @Test
    fun `save inserts then updates`() = runTest {
        val id = presets.save(DefaultPresets.tabata.copy(title = "Mine"))
        val custom = presets.get(id)!!.copy(
            title = "Renamed",
            customIntervals = listOf(IntervalStep(PhaseType.WORK, name = "Burpees", durationSec = 30)),
        )
        assertEquals(id, presets.save(custom))
        val loaded = presets.get(id)!!
        assertEquals("Renamed", loaded.title)
        assertTrue(loaded.isCustom)
        assertEquals("Burpees", loaded.customIntervals!!.single().name)
    }

    @Test
    fun `presets flow emits changes`() = runTest {
        presets.presets.test {
            assertEquals(0, awaitItem().size)
            presets.save(DefaultPresets.tabata)
            assertEquals(1, awaitItem().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `duplicate and delete`() = runTest {
        val id = presets.save(DefaultPresets.pyramid)
        val copy = presets.duplicate(id)!!
        assertEquals("Pyramid 20-40 copy", presets.get(copy)!!.title)
        presets.delete(id)
        assertNull(presets.get(id))
    }

    private fun phoneWorkout(session: String) = Workout(
        sessionId = session,
        presetSnapshot = DefaultPresets.tabata,
        startMs = 1_000,
        endMs = 241_000,
        activeMs = 240_000,
        completed = true,
    )

    private val segments = listOf(
        PhaseSegment(index = 0, type = PhaseType.PREPARE, name = "Prepare", cycle = null, set = 1, startMs = 1_000, endMs = 11_000),
        PhaseSegment(index = 1, type = PhaseType.WORK, name = "Work", cycle = 1, set = 1, startMs = 11_000, endMs = 31_000),
    )

    private fun upload(session: String) = WorkoutUpload(
        sessionId = session,
        preset = DefaultPresets.tabata,
        startWallMs = 1_050,
        endWallMs = 241_100,
        activeMs = 240_000,
        completed = true,
        segments = segments.map { it.copy(startMs = it.startMs + 50, endMs = it.endMs + 50) },
        hrSamples = listOf(HrSample(timestampMs = 5_000, bpm = 120), HrSample(timestampMs = 20_000, bpm = 160)),
        stepSamples = listOf(StepSample(timestampMs = 20_000, cumulativeSteps = 40, distanceMeters = 30.0)),
        steps = 612,
        distanceMeters = 450.0,
        calories = 50.0,
    )

    @Test
    fun `phone save then watch upload merge into one workout`() = runTest {
        val id = workouts.saveFromPhone(phoneWorkout("s1"), segments)!!
        assertEquals(id, workouts.mergeUpload(upload("s1")))
        val detail = workouts.getDetail(id)!!
        assertEquals(140, detail.workout.avgHr)
        assertEquals(160, detail.workout.maxHr)
        assertEquals(612, detail.workout.steps)
        assertEquals(2, detail.hrSamples.size)
        // phone segments are kept
        assertEquals(1_000, detail.segments.first().startMs)
    }

    @Test
    fun `watch upload first then phone save`() = runTest {
        val id = workouts.mergeUpload(upload("s2"))!!
        assertEquals(id, workouts.saveFromPhone(phoneWorkout("s2"), segments))
        val detail = workouts.getDetail(id)!!
        assertEquals(2, detail.hrSamples.size)
        assertEquals(1_000, detail.segments.first().startMs) // phone segments replace the watch's
        assertEquals(612, detail.workout.steps)
    }

    @Test
    fun `watch only workout is created from the upload`() = runTest {
        val id = workouts.mergeUpload(upload("s3"))!!
        val w = workouts.getDetail(id)!!
        assertEquals("Tabata 20/10", w.workout.presetSnapshot.title)
        assertEquals(2, w.segments.size)
    }

    @Test
    fun `discarded sessions stay discarded`() = runTest {
        val id = workouts.saveFromPhone(phoneWorkout("s4"), segments)!!
        workouts.discard(id)
        assertNull(workouts.mergeUpload(upload("s4")))
        assertNull(workouts.findBySession("s4"))
        assertNull(workouts.saveFromPhone(phoneWorkout("s4"), segments))
    }

    @Test
    fun `watch segments win when the phone joined late`() = runTest {
        // The phone only saw the second interval (it joined a watch-started workout late)
        val id = workouts.saveFromPhone(phoneWorkout("s6"), segments.drop(1))!!
        workouts.mergeUpload(upload("s6"))
        val detail = workouts.getDetail(id)!!
        assertEquals(2, detail.segments.size)
        assertEquals(PhaseType.PREPARE, detail.segments.first().type)
    }

    @Test
    fun `detail flow`() = runTest {
        val id = workouts.saveFromPhone(phoneWorkout("s5"), segments)!!
        workouts.observeDetail(id).test {
            val d = awaitItem()
            assertNotNull(d)
            assertEquals(2, d!!.segments.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
