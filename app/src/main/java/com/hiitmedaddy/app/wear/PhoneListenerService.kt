package com.hiitmedaddy.app.wear

import android.util.Log
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.hiitmedaddy.app.di.AppScope
import com.hiitmedaddy.app.workout.WorkoutController
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.SyncJson
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Receives control messages, live stats and the end-of-workout upload from the watch. */
@AndroidEntryPoint
class PhoneListenerService : WearableListenerService() {

    @Inject lateinit var controller: WorkoutController
    @Inject lateinit var workouts: WorkoutRepository
    @Inject lateinit var wear: PhoneWearSync
    @Inject @AppScope lateinit var scope: CoroutineScope

    override fun onMessageReceived(event: MessageEvent) {
        when (event.path) {
            DataLayerPaths.CONTROL -> SyncJson.decodeControl(event.data)?.let { msg ->
                scope.launch { controller.onRemoteControl(msg, event.sourceNodeId) }
            }
            DataLayerPaths.LIVE_STATS -> SyncJson.decodeLive(event.data)?.let { stats ->
                scope.launch { controller.onLiveStats(stats) }
            }
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path != DataLayerPaths.UPLOAD) return
        val channelClient = Wearable.getChannelClient(applicationContext)
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    channelClient.getInputStream(channel).await().use { it.readBytes().decodeToString() }
                }
                val upload = SyncJson.decodeUpload(text)
                if (upload == null) {
                    Log.w(TAG, "Unreadable upload (${text.length} chars)")
                    return@launch
                }
                workouts.mergeUpload(upload)
                // Acknowledge even when discarded so the watch stops retrying.
                wear.send(DataLayerPaths.UPLOAD_ACK, upload.sessionId.encodeToByteArray(), channel.nodeId)
            } catch (e: Exception) {
                Log.w(TAG, "Upload failed", e)
            } finally {
                runCatching { channelClient.close(channel) }
            }
        }
    }

    override fun onCapabilityChanged(info: CapabilityInfo) {
        wear.refreshStatus()
    }

    companion object {
        private const val TAG = "PhoneListener"
    }
}
