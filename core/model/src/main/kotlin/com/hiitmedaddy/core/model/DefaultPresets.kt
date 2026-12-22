package com.hiitmedaddy.core.model

/** Accent colours offered by the builder's colour picker. Phase colours stay fixed. */
val AccentPalette: List<Int> = listOf(
    0xFFFF7A1A, // orange
    0xFF3BA3FF, // blue
    0xFF5BD69B, // green
    0xFFC9B8FF, // lavender
    0xFFFF5A5F, // red
    0xFFFFC24A, // yellow
    0xFFF472B6, // pink
    0xFF2DD4BF, // teal
).map { it.toInt() }

/** Workouts seeded on first launch so the app isn't empty. */
object DefaultPresets {

    val tabata = Preset(
        title = "Tabata 20/10",
        accentColor = AccentPalette[0],
        prepareSec = 10,
        work = StepTemplate(20),
        rest = StepTemplate(10),
        cycles = 8,
        sets = 1,
    )

    val legCircuit: Preset = run {
        fun work(name: String, sec: Int, desc: String? = null) =
            IntervalStep(PhaseType.WORK, name = name, description = desc, durationSec = sec)
        fun rest() = IntervalStep(PhaseType.REST, durationSec = 20)
        val list = listOf(
            IntervalStep(PhaseType.PREPARE, durationSec = 10),
            work("Squat jumps", 40, "Land soft, chest up"), rest(),
            work("Lunges", 40, "Alternate legs"), rest(),
            work("Wall sit", 45, "Thighs parallel"), rest(),
            work("Skater hops", 30), rest(),
            work("Glute bridges", 30, "Squeeze at the top"), rest(),
            work("Calf raises", 25), rest(),
            IntervalStep(PhaseType.COOL_DOWN, durationSec = 60, description = "Walk it out"),
        ).mapIndexed { i, s -> s.copy(key = i + 1L) }
        Preset(
            title = "Leg circuit",
            accentColor = AccentPalette[1],
            customIntervals = list,
            customSets = 2,
            customRestBetweenSetsSec = 60,
        )
    }

    val pyramid: Preset = run {
        val works = listOf(20, 25, 30, 35, 40, 40, 35, 30, 25, 20)
        val list = buildList {
            add(IntervalStep(PhaseType.PREPARE, durationSec = 10))
            works.forEachIndexed { i, sec ->
                add(IntervalStep(PhaseType.WORK, durationSec = sec))
                if (i < works.lastIndex) add(IntervalStep(PhaseType.REST, durationSec = 20))
            }
            add(IntervalStep(PhaseType.COOL_DOWN, durationSec = 60))
        }.mapIndexed { i, s -> s.copy(key = i + 1L) }
        Preset(
            title = "Pyramid 20-40",
            accentColor = AccentPalette[2],
            customIntervals = list,
        )
    }

    val all: List<Preset> = listOf(tabata, legCircuit, pyramid)
}
