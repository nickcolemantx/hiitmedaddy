package com.hiitmedaddy.wear.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.timer.Cue
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The watch only vibrates; sound comes from the phone (the headphones are paired to it). */
@Singleton
class Haptics @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val vibrator: Vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator

    fun play(cue: Cue) {
        val effect = when (cue) {
            is Cue.Countdown -> VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE)
            is Cue.PhaseChange -> when (cue.type) {
                // One long buzz to go, two short ones to rest
                PhaseType.WORK -> VibrationEffect.createWaveform(longArrayOf(0, 500), -1)
                else -> VibrationEffect.createWaveform(longArrayOf(0, 200, 120, 200), -1)
            }
            Cue.Finished -> VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 700), -1)
        }
        runCatching { vibrator.vibrate(effect) }
    }
}
