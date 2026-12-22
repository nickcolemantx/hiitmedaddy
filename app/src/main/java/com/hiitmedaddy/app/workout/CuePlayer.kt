package com.hiitmedaddy.app.workout

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.hiitmedaddy.app.R
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.timer.Cue
import com.hiitmedaddy.data.BellSound
import com.hiitmedaddy.data.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays bells and beeps through whatever the phone outputs to (Bluetooth headphones included).
 * Music ducks instead of stopping: transient "may duck" focus is requested just before each cue
 * and released right after.
 */
@Singleton
class CuePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { }
        .build()

    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Int, Int>()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var focusHeld = false
    private val releaseFocus = Runnable { abandonFocus() }

    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
    }

    /** Loads every sound up front so playback is instant. Safe to call repeatedly. */
    fun prepare(voice: Boolean) {
        if (pool == null) {
            pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build().also { p ->
                ALL_SOUNDS.forEach { res -> ids[res] = p.load(context, res, 1) }
            }
        }
        if (voice && tts == null) {
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.language = Locale.getDefault()
                    tts?.setAudioAttributes(attributes)
                }
            }
        }
    }

    /** Frees the text-to-speech engine; the (small) sound pool stays loaded for the next workout. */
    fun releaseVoice() {
        handler.removeCallbacks(releaseFocus)
        abandonFocus()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    fun release() {
        handler.removeCallbacks(releaseFocus)
        abandonFocus()
        pool?.release()
        pool = null
        ids.clear()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    fun play(cue: Cue, intervals: List<IntervalStep>, settings: Settings) {
        prepare(settings.voiceCues)
        when (cue) {
            is Cue.Countdown -> {
                if (settings.countdownBeeps) sound(R.raw.beep_short, settings.volume * 0.8f, holdMs = 400)
                if (settings.vibration) vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            is Cue.PhaseChange -> {
                val step = intervals.getOrNull(cue.index)
                sound(soundFor(cue.type, settings.sound), settings.volume, holdMs = 1_800)
                if (settings.voiceCues && step != null) speak(spokenName(step))
                if (settings.vibration) vibrate(vibrationFor(cue.type))
            }
            Cue.Finished -> {
                sound(R.raw.bell_finish, settings.volume, holdMs = 2_800)
                if (settings.voiceCues) speak("Workout complete")
                if (settings.vibration) vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 600), -1))
            }
        }
    }

    /** For the settings screen. */
    fun preview(sound: BellSound, volume: Float) {
        prepare(voice = false)
        // SoundPool loads asynchronously; give a first-time load a moment.
        handler.postDelayed({ sound(soundFor(PhaseType.WORK, sound), volume, holdMs = 1_800) }, if (ids.isEmpty()) 300 else 0)
    }

    private fun sound(res: Int, volume: Float, holdMs: Long) {
        val p = pool ?: return
        val id = ids[res] ?: return
        requestFocus(holdMs)
        val v = volume.coerceIn(0f, 1f)
        p.play(id, v, v, 1, 0, 1f)
    }

    private fun speak(text: String) {
        val t = tts ?: return
        if (!ttsReady) return
        requestFocus(2_000)
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cue")
    }

    private fun requestFocus(holdMs: Long) {
        handler.removeCallbacks(releaseFocus)
        if (!focusHeld) {
            focusHeld = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        handler.postDelayed(releaseFocus, holdMs)
    }

    private fun abandonFocus() {
        if (focusHeld) {
            audioManager.abandonAudioFocusRequest(focusRequest)
            focusHeld = false
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        runCatching { if (vibrator.hasVibrator()) vibrator.vibrate(effect) }
    }

    private fun vibrationFor(type: PhaseType): VibrationEffect = when (type) {
        PhaseType.WORK -> VibrationEffect.createWaveform(longArrayOf(0, 450), -1)
        else -> VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1)
    }

    private fun spokenName(step: IntervalStep): String =
        if (step.name.isNotBlank() && step.name != step.type.label) step.name else step.type.label

    companion object {
        private val ALL_SOUNDS = listOf(
            R.raw.bell_start, R.raw.bell_rest, R.raw.bell_finish, R.raw.beep_short,
            R.raw.boxing_start, R.raw.boxing_rest, R.raw.chime_start, R.raw.chime_rest,
        )

        fun soundFor(type: PhaseType, choice: BellSound): Int {
            val start = type == PhaseType.WORK
            return when (choice) {
                BellSound.CLASSIC -> if (start) R.raw.bell_start else R.raw.bell_rest
                BellSound.BOXING -> if (start) R.raw.boxing_start else R.raw.boxing_rest
                BellSound.CHIME -> if (start) R.raw.chime_start else R.raw.chime_rest
            }
        }
    }
}
