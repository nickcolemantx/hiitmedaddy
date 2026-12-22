package com.hiitmedaddy.app.wear

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.util.Log
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.hiitmedaddy.app.di.AppScope
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.sync.ControlMessage
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.SyncJson
import com.hiitmedaddy.core.sync.forWatch
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

sealed interface WatchStatus {
    /** Play services' Wearable API isn't available on this phone. */
    data object Unavailable : WatchStatus
    data object NoWatch : WatchStatus
    data class AppNotInstalled(val name: String) : WatchStatus
    data class Connected(val name: String, val nodeId: String) : WatchStatus
}

/** Phone side of the Wearable Data Layer. Every call fails soft: no watch just means no watch. */
@Singleton
class PhoneWearSync @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope private val scope: CoroutineScope,
) {
    private val messageClient by lazy { Wearable.getMessageClient(context) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(context) }
    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val nodeClient by lazy { Wearable.getNodeClient(context) }
    private val remoteActivityHelper by lazy { RemoteActivityHelper(context, Executors.newSingleThreadExecutor()) }

    private val _status = MutableStateFlow<WatchStatus>(WatchStatus.NoWatch)
    val status: StateFlow<WatchStatus> = _status.asStateFlow()

    private var listening = false
    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info -> onCapability(info) }

    fun startListening() {
        if (listening) return
        listening = true
        runCatching { capabilityClient.addListener(capabilityListener, DataLayerPaths.CAPABILITY_WEAR) }
            .onFailure { _status.value = WatchStatus.Unavailable }
        refreshStatus()
    }

    fun refreshStatus() {
        scope.launch {
            _status.value = try {
                val reachable = wearNodes()
                val app = reachable.firstOrNull { it.isNearby } ?: reachable.firstOrNull()
                if (app != null) {
                    WatchStatus.Connected(app.displayName, app.id)
                } else {
                    val any = nodeClient.connectedNodes.await().firstOrNull()
                    if (any != null) WatchStatus.AppNotInstalled(any.displayName) else WatchStatus.NoWatch
                }
            } catch (e: Exception) {
                Log.i(TAG, "Wearable API unavailable: ${e.message}")
                WatchStatus.Unavailable
            }
        }
    }

    private fun onCapability(info: CapabilityInfo) {
        val node = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()
        if (node != null) _status.value = WatchStatus.Connected(node.displayName, node.id) else refreshStatus()
    }

    private suspend fun wearNodes(): Set<Node> =
        capabilityClient.getCapability(DataLayerPaths.CAPABILITY_WEAR, CapabilityClient.FILTER_REACHABLE).await().nodes

    /** Sends to every reachable watch running the app. Returns true if at least one got it. */
    suspend fun sendControl(msg: ControlMessage): Boolean = send(DataLayerPaths.CONTROL, SyncJson.encodeControl(msg))

    suspend fun send(path: String, bytes: ByteArray, nodeId: String? = null): Boolean = withContext(Dispatchers.IO) {
        try {
            val targets = if (nodeId != null) listOf(nodeId) else wearNodes().map { it.id }
            var ok = false
            for (id in targets) {
                runCatching { messageClient.sendMessage(id, path, bytes).await() }
                    .onSuccess { ok = true }
                    .onFailure { Log.w(TAG, "send $path to $id failed", it) }
            }
            ok
        } catch (e: Exception) {
            Log.w(TAG, "send $path failed: ${e.message}")
            false
        }
    }

    /** Publishes the preset list as a DataItem; the watch keeps its own copy even when offline. */
    suspend fun publishPresets(presets: List<Preset>, strideCm: Int?, units: DistanceUnit) = withContext(Dispatchers.IO) {
        try {
            val request = PutDataMapRequest.create(DataLayerPaths.PRESETS).apply {
                dataMap.putString(DataLayerPaths.KEY_PRESETS_JSON, SyncJson.encodePresets(presets.map { it.forWatch() }))
                dataMap.putInt(DataLayerPaths.KEY_STRIDE_CM, strideCm ?: 0)
                dataMap.putString(DataLayerPaths.KEY_UNITS, units.name)
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
        } catch (e: Exception) {
            Log.i(TAG, "publishPresets skipped: ${e.message}")
        }
    }

    /** Opens the watch app so it follows a workout started on the phone. */
    suspend fun openWatchApp(sessionId: String) = withContext(Dispatchers.IO) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setData("${DataLayerPaths.FOLLOW_URI}?session=$sessionId".toUri())
            for (node in wearNodes()) {
                runCatching { remoteActivityHelper.startRemoteActivity(intent, node.id).await() }
                    .onFailure { Log.w(TAG, "startRemoteActivity failed", it) }
            }
        } catch (e: Exception) {
            Log.i(TAG, "openWatchApp skipped: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "PhoneWearSync"
    }
}
