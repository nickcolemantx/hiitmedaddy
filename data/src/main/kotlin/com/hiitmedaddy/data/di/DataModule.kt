package com.hiitmedaddy.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.hiitmedaddy.data.db.HiitDatabase
import com.hiitmedaddy.data.db.PresetDao
import com.hiitmedaddy.data.db.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): HiitDatabase =
        Room.databaseBuilder(context, HiitDatabase::class.java, HiitDatabase.NAME).build()

    @Provides
    fun presetDao(db: HiitDatabase): PresetDao = db.presetDao()

    @Provides
    fun workoutDao(db: HiitDatabase): WorkoutDao = db.workoutDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}
