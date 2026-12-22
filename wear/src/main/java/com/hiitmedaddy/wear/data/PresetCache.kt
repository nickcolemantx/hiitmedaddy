package com.hiitmedaddy.wear.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.hiitmedaddy.core.model.DefaultPresets
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.SyncJson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The watch's copy of the phone's presets (plus stride calibration), so workouts can start
 * without the phone. Falls back to the built-in examples before the first sync.
 */
@Singleton
class PresetCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: DataStore<Preferences>,
) {
    private val keyJson = stringPreferencesKey("presets_json")
    private val keyStride = intPreferencesKey("stride_cm")
    private val keyLastUsedTitle = stringPreferencesKey("last_used_title")
    private val keyUnits = stringPreferencesKey("units")

    /** Most recently used first. */
    val presets: Flow<List<Preset>> = store.data.map { p ->
        val synced = p[keyJson]?.let { SyncJson.decodePresets(it) }.orEmpty()
        val list = synced.ifEmpty { DefaultPresets.all }
        val lastTitle = p[keyLastUsedTitle]
        list.sortedWith(
            compareByDescending<Preset> { it.title == lastTitle && it.lastUsedMs == 0L }
                .thenByDescending { it.lastUsedMs }
                .thenBy { it.createdMs },
        )
    }

    /** Stride in metres, or null to use Health Services' estimate. */
    val strideMeters: Flow<Double?> = store.data.map { p -> p[keyStride]?.takeIf { it > 0 }?.let { it / 100.0 } }

    suspend fun currentStrideMeters(): Double? = strideMeters.first()

    val units: Flow<DistanceUnit> = store.data.map { p ->
        p[keyUnits]?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() } ?: DistanceUnit.KM
    }

    suspend fun update(json: String, strideCm: Int, units: String?) {
        store.edit {
            it[keyJson] = json
            it[keyStride] = strideCm
            if (units != null) it[keyUnits] = units
        }
    }

    suspend fun markUsed(preset: Preset) {
        store.edit { it[keyLastUsedTitle] = preset.title }
    }

    /** Reads the phone's DataItem directly (the Data Layer keeps a local copy even when offline). */
    suspend fun refreshFromDataLayer() {
        try {
            val items = Wearable.getDataClient(context).dataItems.await()
            try {
                items.firstOrNull { it.uri.path == DataLayerPaths.PRESETS }?.let { item ->
                    val map = DataMapItem.fromDataItem(item).dataMap
                    map.getString(DataLayerPaths.KEY_PRESETS_JSON)?.let { json ->
                        update(json, map.getInt(DataLayerPaths.KEY_STRIDE_CM, 0), map.getString(DataLayerPaths.KEY_UNITS))
                    }
                }
            } finally {
                items.release()
            }
        } catch (e: Exception) {
            Log.i(TAG, "No presets from the Data Layer: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "PresetCache"
    }
}
