package com.hiitmeup.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PresetEntity::class,
        WorkoutEntity::class,
        PhaseSegmentEntity::class,
        HrSampleEntity::class,
        StepSampleEntity::class,
        DiscardedSessionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class HiitDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun workoutDao(): WorkoutDao

    companion object {
        const val NAME = "hiitmeup.db"
    }
}
