package com.hiitmedaddy.data.db

import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.model.Workout
import kotlinx.serialization.json.Json

internal val DbJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun Preset.toEntity(): PresetEntity = PresetEntity(
    id = id,
    title = title,
    accentColor = accentColor,
    isCustom = isCustom,
    json = DbJson.encodeToString(Preset.serializer(), this),
    createdMs = createdMs,
    lastUsedMs = lastUsedMs,
)

internal fun PresetEntity.toModel(): Preset =
    runCatching { DbJson.decodeFromString(Preset.serializer(), json) }
        .getOrElse { Preset(title = title, accentColor = accentColor) }
        .copy(id = id, title = title, accentColor = accentColor, createdMs = createdMs, lastUsedMs = lastUsedMs)

internal fun Workout.toEntity(): WorkoutEntity = WorkoutEntity(
    id = id,
    sessionId = sessionId,
    title = presetSnapshot.title,
    accentColor = presetSnapshot.accentColor,
    presetJson = DbJson.encodeToString(Preset.serializer(), presetSnapshot),
    startMs = startMs,
    endMs = endMs,
    activeMs = activeMs,
    distanceMeters = distanceMeters,
    steps = steps,
    avgHr = avgHr,
    maxHr = maxHr,
    calories = calories,
    completed = completed,
)

internal fun WorkoutEntity.toModel(): Workout = Workout(
    id = id,
    sessionId = sessionId,
    presetSnapshot = runCatching { DbJson.decodeFromString(Preset.serializer(), presetJson) }
        .getOrElse { Preset(title = title, accentColor = accentColor) },
    startMs = startMs,
    endMs = endMs,
    activeMs = activeMs,
    distanceMeters = distanceMeters,
    steps = steps,
    avgHr = avgHr,
    maxHr = maxHr,
    calories = calories,
    completed = completed,
)

internal fun PhaseSegment.toEntity(): PhaseSegmentEntity = PhaseSegmentEntity(
    workoutId = workoutId,
    position = index,
    type = type,
    name = name,
    cycle = cycle,
    setNumber = set,
    startMs = startMs,
    endMs = endMs,
    skipped = skipped,
)

internal fun PhaseSegmentEntity.toModel(): PhaseSegment = PhaseSegment(
    workoutId = workoutId,
    index = position,
    type = type,
    name = name,
    cycle = cycle,
    set = setNumber,
    startMs = startMs,
    endMs = endMs,
    skipped = skipped,
)

internal fun HrSample.toEntity() = HrSampleEntity(workoutId = workoutId, timestampMs = timestampMs, bpm = bpm)
internal fun HrSampleEntity.toModel() = HrSample(workoutId, timestampMs, bpm)

internal fun StepSample.toEntity() =
    StepSampleEntity(workoutId = workoutId, timestampMs = timestampMs, cumulativeSteps = cumulativeSteps, distanceMeters = distanceMeters)

internal fun StepSampleEntity.toModel() = StepSample(workoutId, timestampMs, cumulativeSteps, distanceMeters)
