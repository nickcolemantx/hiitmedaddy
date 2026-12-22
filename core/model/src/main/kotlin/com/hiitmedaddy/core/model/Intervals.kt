package com.hiitmedaddy.core.model

const val MAX_CYCLES = 99
const val MAX_SETS = 20
const val DURATION_STEP_SEC = 5
const val MAX_DURATION_SEC = 99 * 60 + 55

/** Single source of truth for what actually runs. */
fun Preset.toIntervals(): List<IntervalStep> =
    if (customIntervals != null) expandCustom() else expandSimple()

/**
 * Expands the simple builder fields (section 2.1.1).
 *
 * Skip-rest rules:
 * - after the last work interval of the workout, go straight into cool down (or finish);
 * - after the last work interval of a set, the normal rest is replaced by
 *   "rest between sets" when that is above 0.
 */
fun Preset.expandSimple(): List<IntervalStep> {
    val out = mutableListOf<IntervalStep>()
    val setCount = sets.coerceIn(1, MAX_SETS)
    val cycleCount = cycles.coerceIn(1, MAX_CYCLES)
    if (prepareSec > 0) out += IntervalStep(PhaseType.PREPARE, durationSec = prepareSec, set = 1)
    if (work.durationSec > 0) {
        for (s in 1..setCount) {
            for (c in 1..cycleCount) {
                out += IntervalStep(
                    type = PhaseType.WORK,
                    description = work.description,
                    imageUri = work.imageUri,
                    durationSec = work.durationSec,
                    cycle = c,
                    set = s,
                )
                val lastOfWorkout = s == setCount && c == cycleCount
                val lastOfSet = c == cycleCount
                when {
                    lastOfWorkout -> Unit
                    lastOfSet && restBetweenSetsSec > 0 -> out += IntervalStep(
                        type = PhaseType.REST_BETWEEN_SETS,
                        durationSec = restBetweenSetsSec,
                        set = s,
                    )
                    rest.durationSec > 0 -> out += IntervalStep(
                        type = PhaseType.REST,
                        description = rest.description,
                        imageUri = rest.imageUri,
                        durationSec = rest.durationSec,
                        cycle = c,
                        set = s,
                    )
                }
            }
        }
    }
    if (coolDownSec > 0) out += IntervalStep(PhaseType.COOL_DOWN, durationSec = coolDownSec, set = setCount)
    return out.withKeys()
}

/** A custom list split into the parts that run once and the part that repeats. */
data class CustomParts(
    val lead: List<IntervalStep>,
    val middle: List<IntervalStep>,
    val trail: List<IntervalStep>,
)

/** Prepare intervals at the start run once, cool downs at the end run once; the rest repeats. */
fun splitCustom(list: List<IntervalStep>): CustomParts {
    val lead = list.takeWhile { it.type == PhaseType.PREPARE }
    val remainder = list.drop(lead.size)
    val trail = remainder.takeLastWhile { it.type == PhaseType.COOL_DOWN }
    return CustomParts(lead, remainder.dropLast(trail.size), trail)
}

/**
 * Expands a custom list (section 2.1.2): the middle of the list repeats [Preset.customSets] times,
 * with [Preset.customRestBetweenSetsSec] inserted between repeats. The last rest before a
 * rest-between-sets, the cool down or the end of the workout is skipped.
 *
 * Each Work starts a new cycle; each repeat, or a manual "Rest between sets" interval, starts a new set.
 */
fun Preset.expandCustom(): List<IntervalStep> {
    val list = customIntervals ?: return emptyList()
    val (lead, middle, trail) = splitCustom(list)
    val repeats = customSets.coerceIn(1, MAX_SETS)
    val out = mutableListOf<IntervalStep>()
    lead.forEach { out += it.copy(cycle = null, set = 1) }

    var setNo = 1
    var cycle = 0
    var setHasContent = false
    var newSetPending = false

    fun add(step: IntervalStep) {
        if (step.type == PhaseType.REST_BETWEEN_SETS) {
            out += step.copy(cycle = null, set = setNo)
            if (setHasContent) newSetPending = true
            return
        }
        if (newSetPending) {
            setNo++
            cycle = 0
            newSetPending = false
        }
        setHasContent = true
        out += when (step.type) {
            PhaseType.WORK -> step.copy(cycle = ++cycle, set = setNo)
            PhaseType.REST -> step.copy(cycle = cycle.takeIf { it > 0 }, set = setNo)
            else -> step.copy(cycle = null, set = setNo)
        }
    }

    if (middle.isNotEmpty()) {
        for (r in 1..repeats) {
            val last = r == repeats
            val autoRest = !last && customRestBetweenSetsSec > 0
            var body = middle
            if ((last || autoRest) && body.last().type.isRestLike) body = body.dropLast(1)
            body.forEach(::add)
            if (!last) {
                if (autoRest && body.lastOrNull()?.type != PhaseType.REST_BETWEEN_SETS) {
                    add(IntervalStep(PhaseType.REST_BETWEEN_SETS, durationSec = customRestBetweenSetsSec))
                }
                if (setHasContent) newSetPending = true
            }
        }
    }
    trail.forEach { out += it.copy(cycle = null, set = setNo) }
    return out.withKeys()
}

/**
 * Expands the simple settings into the one-set list shown on the "Customize intervals" screen.
 * Running the result through [expandCustom] gives exactly what [expandSimple] gives.
 */
fun Preset.toCustomList(): List<IntervalStep> {
    val out = mutableListOf<IntervalStep>()
    val setCount = sets.coerceIn(1, MAX_SETS)
    val cycleCount = cycles.coerceIn(1, MAX_CYCLES)
    if (prepareSec > 0) out += IntervalStep(PhaseType.PREPARE, durationSec = prepareSec)
    if (work.durationSec > 0) {
        for (c in 1..cycleCount) {
            out += IntervalStep(
                type = PhaseType.WORK,
                description = work.description,
                imageUri = work.imageUri,
                durationSec = work.durationSec,
            )
            // Between sets with no dedicated rest, the normal rest still runs, so keep it on the end.
            val keepRest = c < cycleCount || (setCount > 1 && restBetweenSetsSec == 0)
            if (keepRest && rest.durationSec > 0) {
                out += IntervalStep(
                    type = PhaseType.REST,
                    description = rest.description,
                    imageUri = rest.imageUri,
                    durationSec = rest.durationSec,
                )
            }
        }
    }
    if (coolDownSec > 0) out += IntervalStep(PhaseType.COOL_DOWN, durationSec = coolDownSec)
    return out.withKeys()
}

/** Turns a simple preset into a custom one with the same timeline. */
fun Preset.toCustom(): Preset = if (isCustom) this else copy(
    customIntervals = toCustomList(),
    customSets = sets.coerceIn(1, MAX_SETS),
    customRestBetweenSetsSec = restBetweenSetsSec,
)

private fun List<IntervalStep>.withKeys(): List<IntervalStep> =
    mapIndexed { i, step -> step.copy(key = i + 1L) }

data class PresetSummary(val totalSec: Int, val intervalCount: Int, val sets: Int) {
    /** e.g. `04:00 • 16 intervals` or `12:30 • 2 sets • 25 intervals`. */
    fun label(): String = buildString {
        append(formatSummaryTime(totalSec))
        if (sets > 1) append(" • $sets sets")
        append(" • $intervalCount ")
        append(if (intervalCount == 1) "interval" else "intervals")
    }
}

fun List<IntervalStep>.summary(): PresetSummary = PresetSummary(
    totalSec = sumOf { it.durationSec },
    intervalCount = size,
    sets = maxOfOrNull { it.set ?: 1 } ?: 1,
)

fun Preset.summary(): PresetSummary = toIntervals().summary()

/** Minimum for a valid workout: at least one Work interval. */
fun Preset.isValid(): Boolean = toIntervals().any { it.type == PhaseType.WORK && it.durationSec > 0 }
