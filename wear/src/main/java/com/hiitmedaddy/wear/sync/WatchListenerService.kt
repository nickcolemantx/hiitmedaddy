package com.hiitmedaddy.wear.sync

import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.SyncJson
import com.hiitmedaddy.wear.data.PresetCache
import com.hiitmedaddy.wear.di.AppScope
import com.hiitmedaddy.wear.workout.WatchWorkoutController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Control messages from the phone, preset updates and upload acknowledgements. */
@AndroidEntryPoint
class WatchListenerService : WearableListenerService() {

    @Inject lateinit var controller: WatchWorkoutController
    @Inject lateinit var presets: PresetCache
    @Inject lateinit var sync: WatchSync
    @Inject lateinit var uploads: UploadQueue
    @Inject @AppScope lateinit var scope: CoroutineScope

    override fun onMessageReceived(event: MessageEvent) {
        when (event.path) {
            DataLayerPaths.CONTROL -> SyncJson.decodeControl(event.data)?.let { msg ->
                scope.launch { controller.onRemoteControl(msg) }
            }
            DataLayerPaths.REQUEST_STATE -> scope.launch { controller.onStateRequested(event.sourceNodeId) }
            DataLayerPaths.UPLOAD_ACK -> {
                val sessionId = event.data.decodeToString()
                scope.launch {
                    controller.onUploadAcknowledged(sessionId)
                    uploads.flush()
                }
            }
        }
    }

    override fun onDataChanged(events: DataEventBuffer) {
        val updates = events
            .filter { it.dataItem.uri.path == DataLayerPaths.PRESETS }
            .mapNotNull { e ->
                val map = DataMapItem.fromDataItem(e.dataItem).dataMap
                map.getString(DataLayerPaths.KEY_PRESETS_JSON)?.let {
                    Triple(it, map.getInt(DataLayerPaths.KEY_STRIDE_CM, 0), map.getString(DataLayerPaths.KEY_UNITS))
                }
            }
        updates.lastOrNull()?.let { (json, stride, units) -> scope.launch { presets.update(json, stride, units) } }
    }

    override fun onCapabilityChanged(info: CapabilityInfo) {
        sync.refresh()
        // The phone is back: send anything still waiting.
        if (info.nodes.isNotEmpty()) scope.launch { uploads.flush() }
    }
}
