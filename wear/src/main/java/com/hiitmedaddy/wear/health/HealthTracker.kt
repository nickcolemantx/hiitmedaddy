package com.hiitmedaddy.wear.health

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.StepSample
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Latest sensor values during a workout. */
data class Metrics(
    val heartRate: Int? = null,
    val steps: Int? = null,
    val distanceMeters: Double? = null,
    val calories: Double? = null,
    /** False when Health Services isn't available or permission is missing: timer-only mode. */
    val sensorsActive: Boolean = false,
)

/** Wearable sensor permissions: heart rate (name depends on the Wear OS version) and steps. */
object SensorPermissions {
    val heartRate: String =
        if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE" else Manifest.permission.BODY_SENSORS

    val all: Array<String> = buildList {
        add(heartRate)
        add(Manifest.permission.ACTIVITY_RECOGNITION)
        add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasSensors(context: Context) = granted(context, heartRate) || granted(context, Manifest.permission.ACTIVITY_RECOGNITION)
}

/**
 * Owns the Health Services exercise session: exercise type HIIT, GPS off, heart rate, steps,
 * step-based distance and calories. Keeps every sample for the end-of-workout upload.
 */
@Singleton
class HealthTracker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val exerciseClient by lazy { HealthServices.getClient(context).exerciseClient }

    private val _metrics = MutableStateFlow(Metrics())
    val metrics: StateFlow<Metrics> = _metrics.asStateFlow()

    private val hr = mutableListOf<HrSample>()
    private val steps = mutableListOf<StepSample>()
    private var running = false
    private var supportsDistance = false
    private var strideMeters: Double? = null

    /** Boot time as a wall-clock instant, to convert Health Services' timestamps. */
    private val bootInstant: Instant
        get() = Instant.ofEpochMilli(System.currentTimeMillis() - SystemClock.elapsedRealtime())

    private val callback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) = onUpdate(update)
        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) = Unit
        override fun onRegistered() = Unit
        override fun onRegistrationFailed(throwable: Throwable) {
            Log.w(TAG, "Exercise callback registration failed", throwable)
        }
        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) = Unit
    }

    /**
     * Starts recording. Returns false (timer-only mode) when sensors can't be used.
     * [strideMeters] overrides Health Services' distance with steps × stride.
     */
    suspend fun start(strideMeters: Double?): Boolean {
        reset()
        this.strideMeters = strideMeters
        if (!SensorPermissions.hasSensors(context)) {
            Log.i(TAG, "No sensor permission: timer-only mode")
            return false
        }
        return try {
            val capabilities = exerciseClient.getCapabilitiesAsync().await()
            val type = ExerciseType.HIGH_INTENSITY_INTERVAL_TRAINING
                .takeIf { it in capabilities.supportedExerciseTypes } ?: ExerciseType.WORKOUT
            val supported = capabilities.getExerciseTypeCapabilities(type).supportedDataTypes
            val wanted = buildSet<DataType<*, *>> {
                if (SensorPermissions.granted(context, SensorPermissions.heartRate)) add(DataType.HEART_RATE_BPM)
                if (SensorPermissions.granted(context, Manifest.permission.ACTIVITY_RECOGNITION)) {
                    add(DataType.STEPS_TOTAL)
                    add(DataType.DISTANCE_TOTAL)
                }
                add(DataType.CALORIES_TOTAL)
            }.filter { it in supported }.toSet()
            supportsDistance = DataType.DISTANCE_TOTAL in wanted
            val config = ExerciseConfig.builder(type)
                .setDataTypes(wanted)
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
                .build()
            exerciseClient.setUpdateCallback(callback)
            exerciseClient.startExerciseAsync(config).await()
            running = true
            _metrics.value = Metrics(sensorsActive = true)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Health Services unavailable: timer-only mode", e)
            false
        }
    }

    suspend fun pause() {
        if (running) runCatching { exerciseClient.pauseExerciseAsync().await() }
    }

    suspend fun resume() {
        if (running) runCatching { exerciseClient.resumeExerciseAsync().await() }
    }

    suspend fun end() {
        if (!running) return
        running = false
        runCatching { exerciseClient.endExerciseAsync().await() }
        runCatching { exerciseClient.clearUpdateCallbackAsync(callback).await() }
    }

    fun hrSamples(): List<HrSample> = synchronized(hr) { hr.toList() }

    fun stepSamples(): List<StepSample> = synchronized(steps) { steps.toList() }

    private fun reset() {
        synchronized(hr) { hr.clear() }
        synchronized(steps) { steps.clear() }
        _metrics.value = Metrics()
    }

    private fun onUpdate(update: ExerciseUpdate) {
        val m = update.latestMetrics
        val boot = bootInstant
        var current = _metrics.value

        val hrPoints = m.getData(DataType.HEART_RATE_BPM)
        if (hrPoints.isNotEmpty()) {
            synchronized(hr) {
                hrPoints.forEach { p ->
                    val bpm = p.value.toInt()
                    if (bpm > 0) hr += HrSample(timestampMs = p.getTimeInstant(boot).toEpochMilli(), bpm = bpm)
                }
            }
            hrPoints.lastOrNull()?.value?.toInt()?.takeIf { it > 0 }?.let { current = current.copy(heartRate = it) }
        }

        val stepTotal = m.getData(DataType.STEPS_TOTAL)
        val distanceTotal = m.getData(DataType.DISTANCE_TOTAL)
        if (stepTotal != null) {
            val count = stepTotal.total.toInt()
            val distance = strideMeters?.let { count * it }
                ?: distanceTotal?.total
                ?: if (!supportsDistance) count * DEFAULT_STRIDE_M else current.distanceMeters ?: 0.0
            current = current.copy(steps = count, distanceMeters = distance)
            synchronized(steps) {
                steps += StepSample(timestampMs = stepTotal.end.toEpochMilli(), cumulativeSteps = count, distanceMeters = distance)
            }
        } else if (distanceTotal != null && strideMeters == null) {
            current = current.copy(distanceMeters = distanceTotal.total)
        }

        m.getData(DataType.CALORIES_TOTAL)?.let { current = current.copy(calories = it.total) }
        _metrics.value = current
    }

    companion object {
        private const val TAG = "HealthTracker"

        /** Used only when the device reports steps but no distance and no calibration is set. */
        private const val DEFAULT_STRIDE_M = 0.75
    }
}
