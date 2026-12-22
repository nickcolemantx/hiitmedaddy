package com.hiitmedaddy.app

import android.app.Application
import com.hiitmedaddy.app.di.AppScope
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.app.workout.WorkoutService
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.data.PresetRepository
import com.hiitmedaddy.data.SettingsRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class HiitApp : Application() {

    @Inject lateinit var presets: PresetRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var wear: PhoneWearSync
    @Inject @AppScope lateinit var scope: CoroutineScope

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        WorkoutService.ensureChannels(this)
        wear.startListening()
        scope.launch {
            presets.seedIfEmpty()
            // Keep the watch's preset list (and stride calibration) in step with the phone.
            combine(presets.presets, settings.settings.map { it.strideLengthCm to it.units }) { list, s -> Triple(list, s.first, s.second) }
                .debounce(500)
                .distinctUntilChanged()
                .collect { (list, stride, units) -> wear.publishPresets(list, stride, units) }
        }
        // If the watch is mid-workout (e.g. this process was restarted), it answers with a start message.
        scope.launch { wear.send(DataLayerPaths.REQUEST_STATE, ByteArray(0)) }
    }
}
