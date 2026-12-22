package com.hiitmedaddy.wear.workout

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.hiitmedaddy.core.timer.TimerState
import com.hiitmedaddy.wear.MainActivity
import com.hiitmedaddy.wear.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the Health Services session and timer alive with the screen off, and shows the workout as
 * an Ongoing Activity on the watch face and in recents.
 */
@AndroidEntryPoint
class ExerciseService : LifecycleService() {

    @Inject lateinit var controller: WatchWorkoutController

    private var wakeLock: PowerManager.WakeLock? = null
    private var inForeground = false
    private var ongoing: OngoingActivity? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        lifecycleScope.launch {
            combine(controller.timerState, controller.active) { st, w -> st to w }
                .distinctUntilChanged { a, b -> a.first?.index == b.first?.index && a.first?.isPaused == b.first?.isPaused && (a.second == null) == (b.second == null) }
                .collect { (st, w) ->
                    if (w == null) stopCleanly() else if (st != null) updateStatus(st)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!inForeground) goForeground()
        return START_NOT_STICKY
    }

    @SuppressLint("WakelockTimeout")
    private fun goForeground() {
        val builder = notificationBuilder("Starting…")
        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                else ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
            ServiceCompat.startForeground(this, NOTIFICATION_ID, builder.build(), type)
            inForeground = true
        } catch (e: Exception) {
            // Missing sensor permission or a background start: the timer still runs while the app is open.
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
            return
        }
        ongoing = OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, builder)
            .setStaticIcon(R.drawable.ic_notification)
            .setTouchIntent(openIntent())
            .setStatus(status("Workout", 0))
            .build()
            .also { it.apply(applicationContext) }
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HiitMeDaddy:exercise")
            .apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L)
            }
    }

    private fun updateStatus(st: TimerState) {
        val label = when {
            st.isPaused -> "Paused"
            else -> st.interval?.name ?: "Workout"
        }
        // Updating the Ongoing Activity re-posts its notification.
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ongoing?.update(applicationContext, status(label, st.elapsedMs))
    }

    /** "Work · 3:24" with a live elapsed stopwatch. */
    private fun status(label: String, elapsedMs: Long): Status =
        Status.Builder()
            .addTemplate("#type# · #time#")
            .addPart("type", Status.TextPart(label))
            .addPart("time", Status.StopwatchPart(SystemClock.elapsedRealtime() - elapsedMs))
            .build()

    private fun notificationBuilder(text: String) =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(openIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun stopCleanly() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        if (inForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            inForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ExerciseService"
        private const val NOTIFICATION_ID = 7
        private const val CHANNEL = "workout"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, ExerciseService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't start the exercise service from the background", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ExerciseService::class.java))
        }

        fun ensureChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.notification_channel_workout), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }
}
