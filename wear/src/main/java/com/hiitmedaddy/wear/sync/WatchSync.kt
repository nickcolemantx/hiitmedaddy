package com.hiitmedaddy.wear.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.hiitmedaddy.core.sync.ControlMessage
import com.hiitmedaddy.core.sync.DataLayerPaths
import com.hiitmedaddy.core.sync.LiveStats
import com.hiitmedaddy.core.sync.SyncJson
import com.hiitmedaddy.wear.di.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Watch side of the Wearable Data Layer. Every call fails soft: no phone just means no phone. */
@Singleton
class WatchSync @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope private val scope: CoroutineScope,
) {
    private val messageClient by lazy { Wearable.getMessageClient(context) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(context) }
    private val channelClient by lazy { Wearable.getChannelClient(context) }

    private val _phoneConnected = MutableStateFlow(false)
    val phoneConnected: StateFlow<Boolean> = _phoneConnected.asStateFlow()

    private var listening = false

    fun startListening() {
        if (listening) return
        listening = true
        runCatching {
            capabilityClient.addListener({ info -> _phoneConnected.value = info.nodes.isNotEmpty() }, DataLayerPaths.CAPABILITY_PHONE)
        }
        refresh()
    }

    fun refresh() {
        scope.launch { _phoneConnected.value = phoneNodes().isNotEmpty() }
    }

    suspend fun phoneNodes(): Set<Node> = try {
        capabilityClient.getCapability(DataLayerPaths.CAPABILITY_PHONE, CapabilityClient.FILTER_REACHABLE).await().nodes
    } catch (e: Exception) {
        emptySet()
    }

    suspend fun sendControl(msg: ControlMessage, nodeId: String? = null): Boolean =
        send(DataLayerPaths.CONTROL, SyncJson.encodeControl(msg), nodeId)

    suspend fun sendLive(stats: LiveStats): Boolean = send(DataLayerPaths.LIVE_STATS, SyncJson.encodeLive(stats))

    private suspend fun send(path: String, bytes: ByteArray, nodeId: String? = null): Boolean = withContext(Dispatchers.IO) {
        val targets = nodeId?.let { listOf(it) } ?: phoneNodes().map { it.id }
        if (nodeId == null) _phoneConnected.value = targets.isNotEmpty()
        var ok = false
        for (id in targets) {
            runCatching { messageClient.sendMessage(id, path, bytes).await() }
                .onSuccess { ok = true }
                .onFailure { Log.w(TAG, "send $path failed", it) }
        }
        ok
    }

    /** Streams [text] to the phone over a channel. Returns true when it was fully written. */
    suspend fun sendUpload(text: String): Boolean = withContext(Dispatchers.IO) {
        val node = phoneNodes().firstOrNull() ?: return@withContext false
        try {
            val channel = channelClient.openChannel(node.id, DataLayerPaths.UPLOAD).await()
            try {
                channelClient.getOutputStream(channel).await().use { it.write(text.encodeToByteArray()) }
                true
            } finally {
                runCatching { channelClient.close(channel).await() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Upload failed", e)
            false
        }
    }

    companion object {
        private const val TAG = "WatchSync"
    }
}
