package com.hiitmedaddy.core.model

import com.hiitmedaddy.core.model.PhaseType.COOL_DOWN
import com.hiitmedaddy.core.model.PhaseType.PREPARE
import com.hiitmedaddy.core.model.PhaseType.REST
import com.hiitmedaddy.core.model.PhaseType.REST_BETWEEN_SETS
import com.hiitmedaddy.core.model.PhaseType.WORK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervalsTest {

    private val tabata = Preset(prepareSec = 10, work = StepTemplate(20), rest = StepTemplate(10), cycles = 8, sets = 1)

    private fun List<IntervalStep>.types() = map { it.type }

    @Test
    fun `spec example - 16 intervals, 4 minutes`() {
        val list = tabata.toIntervals()
        assertEquals(16, list.size)
        assertEquals(240, list.sumOf { it.durationSec })
        assertEquals("04:00 • 16 intervals", tabata.summary().label())
        assertEquals(PREPARE, list.first().type)
        assertEquals(WORK, list.last().type)
        assertEquals(8, list.count { it.type == WORK })
        assertEquals(7, list.count { it.type == REST })
    }

    @Test
    fun `last work goes straight to cool down`() {
        val list = tabata.copy(coolDownSec = 60).toIntervals()
        assertEquals(listOf(WORK, COOL_DOWN), list.takeLast(2).types())
        assertEquals(17, list.size)
    }

    @Test
    fun `zero fields are left out`() {
        val list = tabata.copy(prepareSec = 0, rest = StepTemplate(0)).toIntervals()
        assertEquals(List(8) { WORK }, list.types())
    }

    @Test
    fun `rest between sets replaces the last rest of a set`() {
        val list = tabata.copy(cycles = 2, sets = 3, restBetweenSetsSec = 60).toIntervals()
        assertEquals(
            listOf(PREPARE, WORK, REST, WORK, REST_BETWEEN_SETS, WORK, REST, WORK, REST_BETWEEN_SETS, WORK, REST, WORK),
            list.types(),
        )
        assertEquals(60, list[4].durationSec)
    }

    @Test
    fun `without rest between sets the normal rest runs between sets`() {
        val list = tabata.copy(cycles = 2, sets = 2).toIntervals()
        assertEquals(listOf(PREPARE, WORK, REST, WORK, REST, WORK, REST, WORK), list.types())
    }

    @Test
    fun `rest between sets is ignored with one set`() {
        val list = tabata.copy(restBetweenSetsSec = 60).toIntervals()
        assertFalse(list.any { it.type == REST_BETWEEN_SETS })
    }

    @Test
    fun `cycles and sets are numbered`() {
        val list = tabata.copy(cycles = 2, sets = 2, restBetweenSetsSec = 30).toIntervals()
        val works = list.filter { it.type == WORK }
        assertEquals(listOf(1, 2, 1, 2), works.map { it.cycle })
        assertEquals(listOf(1, 1, 2, 2), works.map { it.set })
        assertEquals(2, tabata.copy(cycles = 2, sets = 2).summary().sets)
    }

    @Test
    fun `work description and image are carried to every work interval`() {
        val list = tabata.copy(work = StepTemplate(20, "Squats", "img.jpg")).toIntervals()
        list.filter { it.type == WORK }.forEach {
            assertEquals("Work", it.name)
            assertEquals("Squats", it.description)
            assertEquals("img.jpg", it.imageUri)
        }
    }

    @Test
    fun `spec example - custom list repeated twice is 31 intervals, 7 50`() {
        val custom = tabata.copy(customIntervals = tabata.toCustomList(), customSets = 2)
        val list = custom.toIntervals()
        assertEquals(31, list.size)
        assertEquals(470, list.sumOf { it.durationSec })
        assertEquals("07:50 • 2 sets • 31 intervals", custom.summary().label())
        // prepare once
        assertEquals(1, list.count { it.type == PREPARE })
        assertEquals(2, list.maxOf { it.set ?: 0 })
    }

    @Test
    fun `custom list - prepare and cool down run once, rest between sets inserted`() {
        val custom = Preset(
            customIntervals = listOf(
                IntervalStep(PREPARE, durationSec = 10),
                IntervalStep(WORK, name = "Burpees", durationSec = 30),
                IntervalStep(REST, durationSec = 15),
                IntervalStep(WORK, name = "Squats", durationSec = 30),
                IntervalStep(REST, durationSec = 15),
                IntervalStep(COOL_DOWN, durationSec = 60),
            ),
            customSets = 2,
            customRestBetweenSetsSec = 45,
        )
        val list = custom.toIntervals()
        assertEquals(
            listOf(PREPARE, WORK, REST, WORK, REST_BETWEEN_SETS, WORK, REST, WORK, COOL_DOWN),
            list.types(),
        )
        assertEquals(listOf("Burpees", "Squats", "Burpees", "Squats"), list.filter { it.type == WORK }.map { it.name })
        assertEquals(45, list[4].durationSec)
        assertEquals(listOf(1, 1, 1, 1, 1, 2, 2, 2, 2), list.map { it.set })
        assertEquals(listOf(null, 1, 1, 2, null, 1, 1, 2, null), list.map { it.cycle })
    }

    @Test
    fun `custom list - trailing rest kept between repeats when no rest between sets`() {
        val custom = Preset(
            customIntervals = listOf(
                IntervalStep(WORK, durationSec = 30),
                IntervalStep(REST, durationSec = 15),
            ),
            customSets = 3,
        )
        assertEquals(listOf(WORK, REST, WORK, REST, WORK), custom.toIntervals().types())
    }

    @Test
    fun `manual rest between sets starts a new set`() {
        val custom = Preset(
            customIntervals = listOf(
                IntervalStep(WORK, durationSec = 30),
                IntervalStep(REST_BETWEEN_SETS, durationSec = 60),
                IntervalStep(WORK, durationSec = 30),
            ),
        )
        val list = custom.toIntervals()
        assertEquals(listOf(1, 1, 2), list.map { it.set })
        assertEquals(listOf(1, null, 1), list.map { it.cycle })
    }

    @Test
    fun `simple to custom conversion keeps the same timeline`() {
        val variants = listOf(
            tabata,
            tabata.copy(coolDownSec = 30),
            tabata.copy(sets = 3, cycles = 4),
            tabata.copy(sets = 3, cycles = 4, restBetweenSetsSec = 60, coolDownSec = 45),
            tabata.copy(prepareSec = 0, rest = StepTemplate(0), sets = 2),
            tabata.copy(cycles = 1, sets = 4, restBetweenSetsSec = 20),
        )
        for (p in variants) {
            val simple = p.toIntervals().map { Triple(it.type, it.durationSec, it.cycle to it.set) }
            val custom = p.toCustom().toIntervals().map { Triple(it.type, it.durationSec, it.cycle to it.set) }
            assertEquals("for $p", simple, custom)
        }
    }

    @Test
    fun `split custom list`() {
        val parts = splitCustom(
            listOf(
                IntervalStep(PREPARE, durationSec = 5),
                IntervalStep(PREPARE, durationSec = 5),
                IntervalStep(WORK, durationSec = 5),
                IntervalStep(COOL_DOWN, durationSec = 5),
            ),
        )
        assertEquals(2, parts.lead.size)
        assertEquals(1, parts.middle.size)
        assertEquals(1, parts.trail.size)
    }

    @Test
    fun `validity requires a work interval`() {
        assertTrue(tabata.isValid())
        assertFalse(Preset(customIntervals = listOf(IntervalStep(REST, durationSec = 10))).isValid())
        assertFalse(Preset(customIntervals = emptyList()).isValid())
    }

    @Test
    fun `expanded intervals have unique keys`() {
        val list = DefaultPresets.legCircuit.toIntervals()
        assertEquals(list.size, list.map { it.key }.toSet().size)
    }

    @Test
    fun `default presets match the mockups`() {
        assertEquals("04:00 • 16 intervals", DefaultPresets.tabata.summary().label())
        assertEquals("12:30 • 2 sets • 25 intervals", DefaultPresets.legCircuit.summary().label())
        assertEquals("09:10 • 21 intervals", DefaultPresets.pyramid.summary().label())
    }

    @Test
    fun `empty custom list expands to nothing`() {
        assertTrue(Preset(customIntervals = emptyList()).toIntervals().isEmpty())
        assertNull(Preset(customIntervals = emptyList()).toIntervals().firstOrNull())
    }
}
