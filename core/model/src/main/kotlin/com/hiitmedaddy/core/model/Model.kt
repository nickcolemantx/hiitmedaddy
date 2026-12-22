package com.hiitmedaddy.core.model

import kotlinx.serialization.Serializable

/** The kind of interval. Drives the icon, the live-screen colour and the cue that plays. */
@Serializable
enum class PhaseType(val label: String) {
    PREPARE("Prepare"),
    WORK("Work"),
    REST("Rest"),
    REST_BETWEEN_SETS("Rest between sets"),
    COOL_DOWN("Cool down");

    val isRestLike: Boolean get() = this == REST || this == REST_BETWEEN_SETS
}

/** Work or Rest row in the simple builder. */
@Serializable
data class StepTemplate(
    val durationSec: Int,
    val description: String? = null,
    val imageUri: String? = null,
)

/** One row in "Customize intervals", and one entry of the flat list the timer runs. */
@Serializable
data class IntervalStep(
    val type: PhaseType,
    val name: String = type.label,
    val description: String? = null,
    val imageUri: String? = null,
    val durationSec: Int,
    /** 1-based cycle within its set; only set for WORK and the rests that follow it. */
    val cycle: Int? = null,
    /** 1-based set number. */
    val set: Int? = null,
    /** Stable identity for list editing (LazyColumn keys, drag and drop). Not shown to the user. */
    val key: Long = 0,
)

@Serializable
data class Preset(
    val id: Long = 0,
    val title: String = DEFAULT_TITLE,
    val accentColor: Int = DEFAULT_ACCENT,
    val prepareSec: Int = 10,
    val work: StepTemplate = StepTemplate(20),
    val rest: StepTemplate = StepTemplate(10),
    val cycles: Int = 8,
    val sets: Int = 1,
    val restBetweenSetsSec: Int = 0,
    val coolDownSec: Int = 0,
    /** Non-null = "Custom". One set; overrides the simple fields. */
    val customIntervals: List<IntervalStep>? = null,
    /** Times the custom list repeats (Number of sets dialog). */
    val customSets: Int = 1,
    val customRestBetweenSetsSec: Int = 0,
    val lastUsedMs: Long = 0,
    val createdMs: Long = 0,
) {
    val isCustom: Boolean get() = customIntervals != null

    companion object {
        const val DEFAULT_TITLE = "Workout"
        const val DEFAULT_ACCENT: Int = 0xFFFF7A1A.toInt()
    }
}

/** One entry per interval actually performed. Times are wall-clock epoch millis. */
@Serializable
data class PhaseSegment(
    val workoutId: Long = 0,
    val index: Int,
    val type: PhaseType,
    val name: String,
    val cycle: Int?,
    val set: Int?,
    val startMs: Long,
    val endMs: Long,
    val skipped: Boolean = false,
) {
    val durationMs: Long get() = endMs - startMs
}

@Serializable
data class Workout(
    val id: Long = 0,
    /** Shared by phone and watch so both halves of a session can be merged. */
    val sessionId: String,
    /** Copy, so later preset edits don't change history. */
    val presetSnapshot: Preset,
    val startMs: Long,
    val endMs: Long,
    /** Active (not paused) time. */
    val activeMs: Long = endMs - startMs,
    /** Estimated from steps. */
    val distanceMeters: Double? = null,
    val steps: Int? = null,
    val avgHr: Int? = null,
    val maxHr: Int? = null,
    val calories: Double? = null,
    val completed: Boolean,
)

@Serializable
data class HrSample(val workoutId: Long = 0, val timestampMs: Long, val bpm: Int)

@Serializable
data class StepSample(
    val workoutId: Long = 0,
    val timestampMs: Long,
    val cumulativeSteps: Int,
    val distanceMeters: Double,
)

/** A saved workout plus everything recorded during it. */
data class WorkoutDetail(
    val workout: Workout,
    val segments: List<PhaseSegment>,
    val hrSamples: List<HrSample>,
    val stepSamples: List<StepSample>,
)

enum class DistanceUnit { KM, MI }
