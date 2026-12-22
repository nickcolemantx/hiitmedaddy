package com.hiitmedaddy.wear.sync

import android.content.Context
import android.util.Log
import com.hiitmedaddy.core.sync.SyncJson
import com.hiitmedaddy.core.sync.WorkoutUpload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finished workouts waiting to reach the phone. Each is a JSON file, deleted only once the phone
 * acknowledges it, so nothing is lost if the phone is away or the watch restarts.
 */
@Singleton
class UploadQueue @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sync: WatchSync,
) {
    private val dir: File get() = File(context.filesDir, "pending_uploads").apply { mkdirs() }
    private val lock = Mutex()

    suspend fun enqueue(upload: WorkoutUpload) = withContext(Dispatchers.IO) {
        File(dir, fileName(upload.sessionId)).writeText(SyncJson.encodeUpload(upload))
    }

    suspend fun pendingCount(): Int = withContext(Dispatchers.IO) { dir.listFiles()?.size ?: 0 }

    /** Tries to send everything pending. Files stay until [acknowledge] is called. */
    suspend fun flush() = lock.withLock {
        val files = withContext(Dispatchers.IO) { dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty() }
        for (file in files) {
            val text = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() } ?: continue
            if (SyncJson.decodeUpload(text) == null) {
                Log.w(TAG, "Dropping unreadable upload ${file.name}")
                file.delete()
                continue
            }
            if (!sync.sendUpload(text)) break
        }
    }

    suspend fun acknowledge(sessionId: String) = withContext(Dispatchers.IO) {
        File(dir, fileName(sessionId)).delete()
    }

    private fun fileName(sessionId: String) = sessionId.filter { it.isLetterOrDigit() || it == '-' } + ".json"

    companion object {
        private const val TAG = "UploadQueue"
    }
}
