package com.hiitmeup.wear

import android.app.Application
import com.hiitmeup.wear.data.PresetCache
import com.hiitmeup.wear.di.AppScope
import com.hiitmeup.wear.sync.UploadQueue
import com.hiitmeup.wear.sync.WatchSync
import com.hiitmeup.wear.workout.ExerciseService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class WearApp : Application() {

    @Inject lateinit var sync: WatchSync
    @Inject lateinit var presets: PresetCache
    @Inject lateinit var uploads: UploadQueue
    @Inject @AppScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        ExerciseService.ensureChannel(this)
        sync.startListening()
        scope.launch {
            presets.refreshFromDataLayer()
            uploads.flush()
        }
    }
}
