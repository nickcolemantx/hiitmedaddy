package com.hiitmedaddy.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hiitmedaddy.core.model.DEFAULT_AGE
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.estimatedMaxHr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class BellSound(val label: String) {
    CLASSIC("Classic bell"),
    BOXING("Boxing bell"),
    CHIME("Soft chime"),
}

data class Settings(
    val age: Int = DEFAULT_AGE,
    /** Measured max HR; null = estimate from age. */
    val maxHrOverride: Int? = null,
    val sound: BellSound = BellSound.CLASSIC,
    val volume: Float = 0.9f,
    val countdownBeeps: Boolean = true,
    val voiceCues: Boolean = false,
    val vibration: Boolean = true,
    val units: DistanceUnit = DistanceUnit.KM,
    /** Stride-length calibration in cm; null = use Health Services' estimate. */
    val strideLengthCm: Int? = null,
    val onboardingDone: Boolean = false,
) {
    val maxHr: Int get() = maxHrOverride ?: estimatedMaxHr(age)
}

@Singleton
class SettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) {
    private object Keys {
        val age = intPreferencesKey("age")
        val maxHr = intPreferencesKey("max_hr")
        val sound = stringPreferencesKey("sound")
        val volume = floatPreferencesKey("volume")
        val countdown = booleanPreferencesKey("countdown_beeps")
        val voice = booleanPreferencesKey("voice_cues")
        val vibration = booleanPreferencesKey("vibration")
        val units = stringPreferencesKey("units")
        val stride = intPreferencesKey("stride_cm")
        val onboarding = booleanPreferencesKey("onboarding_done")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            age = p[Keys.age] ?: DEFAULT_AGE,
            maxHrOverride = p[Keys.maxHr],
            sound = p[Keys.sound]?.let { runCatching { BellSound.valueOf(it) }.getOrNull() } ?: BellSound.CLASSIC,
            volume = p[Keys.volume] ?: 0.9f,
            countdownBeeps = p[Keys.countdown] ?: true,
            voiceCues = p[Keys.voice] ?: false,
            vibration = p[Keys.vibration] ?: true,
            units = p[Keys.units]?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() } ?: DistanceUnit.KM,
            strideLengthCm = p[Keys.stride],
            onboardingDone = p[Keys.onboarding] ?: false,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setAge(age: Int) = store.edit { it[Keys.age] = age.coerceIn(10, 100) }

    suspend fun setMaxHrOverride(bpm: Int?) = store.edit {
        if (bpm == null) it.remove(Keys.maxHr) else it[Keys.maxHr] = bpm.coerceIn(100, 230)
    }

    suspend fun setSound(sound: BellSound) = store.edit { it[Keys.sound] = sound.name }

    suspend fun setVolume(volume: Float) = store.edit { it[Keys.volume] = volume.coerceIn(0f, 1f) }

    suspend fun setCountdownBeeps(on: Boolean) = store.edit { it[Keys.countdown] = on }

    suspend fun setVoiceCues(on: Boolean) = store.edit { it[Keys.voice] = on }

    suspend fun setVibration(on: Boolean) = store.edit { it[Keys.vibration] = on }

    suspend fun setUnits(units: DistanceUnit) = store.edit { it[Keys.units] = units.name }

    suspend fun setStrideLengthCm(cm: Int?) = store.edit {
        if (cm == null) it.remove(Keys.stride) else it[Keys.stride] = cm.coerceIn(30, 200)
    }

    suspend fun setOnboardingDone() = store.edit { it[Keys.onboarding] = true }
}
