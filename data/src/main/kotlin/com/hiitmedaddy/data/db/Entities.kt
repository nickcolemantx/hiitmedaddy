package com.hiitmedaddy.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hiitmedaddy.core.model.PhaseType

/** The preset itself is stored as JSON; a few columns are pulled out for sorting and listing. */
@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val accentColor: Int,
    val isCustom: Boolean,
    val json: String,
    val createdMs: Long,
    val lastUsedMs: Long,
)

@Entity(
    tableName = "workouts",
    indices = [Index(value = ["sessionId"], unique = true), Index("startMs")],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val title: String,
    val accentColor: Int,
    /** Snapshot of the preset as it was run, so later edits don't change history. */
    val presetJson: String,
    val startMs: Long,
    val endMs: Long,
    val activeMs: Long,
    val distanceMeters: Double?,
    val steps: Int?,
    val avgHr: Int?,
    val maxHr: Int?,
    val calories: Double?,
    val completed: Boolean,
)

@Entity(
    tableName = "phase_segments",
    foreignKeys = [ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId")],
)
data class PhaseSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val position: Int,
    val type: PhaseType,
    val name: String,
    val cycle: Int?,
    val setNumber: Int?,
    val startMs: Long,
    val endMs: Long,
    val skipped: Boolean,
)

@Entity(
    tableName = "hr_samples",
    foreignKeys = [ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId")],
)
data class HrSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val timestampMs: Long,
    val bpm: Int,
)

@Entity(
    tableName = "step_samples",
    foreignKeys = [ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId")],
)
data class StepSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val timestampMs: Long,
    val cumulativeSteps: Int,
    val distanceMeters: Double,
)

/** Sessions the user discarded, so a late upload from the watch doesn't bring them back. */
@Entity(tableName = "discarded_sessions")
data class DiscardedSessionEntity(
    @PrimaryKey val sessionId: String,
    val discardedMs: Long,
)
