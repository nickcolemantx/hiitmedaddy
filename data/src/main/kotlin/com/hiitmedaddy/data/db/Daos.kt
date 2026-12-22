package com.hiitmedaddy.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY createdMs ASC, id ASC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets ORDER BY createdMs ASC, id ASC")
    suspend fun getAll(): List<PresetEntity>

    @Query("SELECT * FROM presets WHERE id = :id")
    suspend fun get(id: Long): PresetEntity?

    @Query("SELECT * FROM presets WHERE id = :id")
    fun observe(id: Long): Flow<PresetEntity?>

    @Insert
    suspend fun insert(entity: PresetEntity): Long

    @Update
    suspend fun update(entity: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE presets SET lastUsedMs = :ms WHERE id = :id")
    suspend fun markUsed(id: Long, ms: Long)

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun count(): Int
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY startMs DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts ORDER BY startMs DESC LIMIT 1")
    fun observeLatest(): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE sessionId = :sessionId")
    suspend fun getBySession(sessionId: String): WorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: WorkoutEntity): Long

    @Update
    suspend fun update(entity: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM phase_segments WHERE workoutId = :workoutId ORDER BY startMs, position")
    fun observeSegments(workoutId: Long): Flow<List<PhaseSegmentEntity>>

    @Query("SELECT * FROM phase_segments WHERE workoutId = :workoutId ORDER BY startMs, position")
    suspend fun getSegments(workoutId: Long): List<PhaseSegmentEntity>

    @Query("SELECT * FROM hr_samples WHERE workoutId = :workoutId ORDER BY timestampMs")
    fun observeHr(workoutId: Long): Flow<List<HrSampleEntity>>

    @Query("SELECT * FROM hr_samples WHERE workoutId = :workoutId ORDER BY timestampMs")
    suspend fun getHr(workoutId: Long): List<HrSampleEntity>

    @Query("SELECT * FROM step_samples WHERE workoutId = :workoutId ORDER BY timestampMs")
    fun observeSteps(workoutId: Long): Flow<List<StepSampleEntity>>

    @Query("SELECT * FROM step_samples WHERE workoutId = :workoutId ORDER BY timestampMs")
    suspend fun getSteps(workoutId: Long): List<StepSampleEntity>

    @Insert
    suspend fun insertSegments(list: List<PhaseSegmentEntity>)

    @Insert
    suspend fun insertHr(list: List<HrSampleEntity>)

    @Insert
    suspend fun insertSteps(list: List<StepSampleEntity>)

    @Query("DELETE FROM phase_segments WHERE workoutId = :workoutId")
    suspend fun deleteSegments(workoutId: Long)

    @Query("DELETE FROM hr_samples WHERE workoutId = :workoutId")
    suspend fun deleteHr(workoutId: Long)

    @Query("DELETE FROM step_samples WHERE workoutId = :workoutId")
    suspend fun deleteSteps(workoutId: Long)

    @Upsert
    suspend fun markDiscarded(entity: DiscardedSessionEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM discarded_sessions WHERE sessionId = :sessionId)")
    suspend fun isDiscarded(sessionId: String): Boolean

    @Transaction
    suspend fun insertFull(
        workout: WorkoutEntity,
        segments: List<PhaseSegmentEntity>,
        hr: List<HrSampleEntity>,
        steps: List<StepSampleEntity>,
    ): Long {
        val id = insert(workout)
        insertSegments(segments.map { it.copy(workoutId = id) })
        insertHr(hr.map { it.copy(workoutId = id) })
        insertSteps(steps.map { it.copy(workoutId = id) })
        return id
    }

    @Transaction
    suspend fun replaceSamples(workout: WorkoutEntity, hr: List<HrSampleEntity>, steps: List<StepSampleEntity>) {
        update(workout)
        deleteHr(workout.id)
        deleteSteps(workout.id)
        insertHr(hr.map { it.copy(workoutId = workout.id) })
        insertSteps(steps.map { it.copy(workoutId = workout.id) })
    }

    @Transaction
    suspend fun replaceSegments(workoutId: Long, segments: List<PhaseSegmentEntity>) {
        deleteSegments(workoutId)
        insertSegments(segments.map { it.copy(workoutId = workoutId) })
    }
}
