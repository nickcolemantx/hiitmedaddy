package com.hiitmedaddy.app.workout

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.hiitmedaddy.app.MainActivity
import com.hiitmedaddy.app.R
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.formatClockCeil
import com.hiitmedaddy.core.timer.TimerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the workout alive with the screen off: foreground service (media playback, since it plays
 * the bells), a partial wake lock so the timer keeps ticking, and a notification with controls.
 */
@AndroidEntryPoint
class WorkoutService : LifecycleService() {

    @Inject lateinit var controller: WorkoutController

    private var wakeLock: PowerManager.WakeLock? = null
    private var inForeground = false

    @SuppressLint("MissingPermission") // notify() is a no-op without the permission
    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        lifecycleScope.launch {
            combine(controller.timerState, controller.active) { st, active -> st to active }
                .distinctUntilChanged { a, b -> a.first?.notificationKey() == b.first?.notificationKey() && a.second?.live?.heartRate == b.second?.live?.heartRate }
                .collect { (st, active) ->
                    if (active == null) {
                        stopSelfCleanly()
                    } else if (st != null) {
                        val n = buildNotification(this@WorkoutService, st, active)
                        if (inForeground) {
                            runCatching { NotificationManagerCompat.from(this@WorkoutService).notify(NOTIFICATION_ID, n) }
                        }
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_TOGGLE -> controller.togglePause()
            ACTION_SKIP -> controller.skipForward()
            ACTION_END -> controller.end()
        }
        if (!inForeground) goForeground()
        if (controller.active.value == null && intent?.action == null) stopSelfCleanly()
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val st = controller.timerState.value
        val active = controller.active.value
        val notification = if (st != null && active != null) buildNotification(this, st, active) else placeholder(this)
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
            )
            inForeground = true
            acquireWakeLock()
        } catch (e: Exception) {
            // Can happen when started from the background (watch-initiated workout); the timer
            // keeps running in-process and the user can open the app to bring it to the foreground.
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HiitMeDaddy:workout").apply {
            setReferenceCounted(false)
            // Upper bound in case something goes wrong; workouts longer than this re-acquire on the next start.
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun stopSelfCleanly() {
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
        private const val TAG = "WorkoutService"
        const val NOTIFICATION_ID = 42
        const val CHANNEL_WORKOUT = "workout"
        const val CHANNEL_WATCH = "watch"
        const val ACTION_TOGGLE = "com.hiitmedaddy.app.TOGGLE"
        const val ACTION_SKIP = "com.hiitmedaddy.app.SKIP"
        const val ACTION_END = "com.hiitmedaddy.app.END"
        const val EXTRA_OPEN_LIVE = "open_live"
        private const val WATCH_NOTIFICATION_ID = 43

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            } catch (e: Exception) {
                // Background start not allowed (Android 12+): ask the user to open the app instead.
                Log.w(TAG, "Couldn't start the workout service from the background", e)
                notifyOpenApp(context)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WorkoutService::class.java))
            NotificationManagerCompat.from(context).cancel(WATCH_NOTIFICATION_ID)
        }

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_WORKOUT, context.getString(R.string.notification_channel_workout), NotificationManager.IMPORTANCE_LOW).apply {
                    description = context.getString(R.string.notification_channel_workout_desc)
                    setShowBadge(false)
                },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_WATCH, context.getString(R.string.notification_channel_watch), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.notification_channel_watch_desc)
                },
            )
        }

        private fun openLiveIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN_LIVE, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun action(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getService(
            context,
            code,
            Intent(context, WorkoutService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun placeholder(context: Context): Notification =
            NotificationCompat.Builder(context, CHANNEL_WORKOUT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText("Workout starting…")
                .setOngoing(true)
                .setContentIntent(openLiveIntent(context))
                .build()

        fun buildNotification(context: Context, st: TimerState, active: ActiveWorkout): Notification {
            val step = st.interval
            val phase = step?.type?.label?.uppercase() ?: "DONE"
            val name = step?.name?.takeIf { it != step.type.label }
            val title = listOfNotNull(phase, name).joinToString(" · ")
            val detail = buildList {
                st.cycleNumber?.let { add("Cycle $it/${st.cyclesInSet}") }
                if (st.totalSets > 1) add("Set ${st.setNumber}/${st.totalSets}")
                active.live?.heartRate?.let { add("$it bpm") }
            }.joinToString(" · ")
            val color = when (step?.type) {
                PhaseType.WORK -> 0xFFFF7A1A.toInt()
                PhaseType.REST, PhaseType.REST_BETWEEN_SETS -> 0xFF3BA3FF.toInt()
                PhaseType.COOL_DOWN -> 0xFF5BD69B.toInt()
                else -> 0xFFC4C4CC.toInt()
            }
            val builder = NotificationCompat.Builder(context, CHANNEL_WORKOUT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(if (st.isPaused) "Paused · ${formatClockCeil(st.remainingMs)} left" else detail.ifEmpty { active.preset.title })
                .setSubText(active.preset.title)
                .setColor(color)
                .setColorized(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openLiveIntent(context))
                .addAction(0, if (st.isPaused) "Resume" else "Pause", action(context, ACTION_TOGGLE, 1))
                .addAction(0, "Skip", action(context, ACTION_SKIP, 2))
                .addAction(0, "End", action(context, ACTION_END, 3))
            if (!st.isPaused && !st.isFinished) {
                // The system counts down by itself, so we only update on phase changes.
                builder.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(System.currentTimeMillis() + st.remainingMs)
                    .setShowWhen(true)
            }
            return builder.build()
        }

        /** Shown when a watch-started workout couldn't bring the phone service up from the background. */
        @SuppressLint("MissingPermission")
        private fun notifyOpenApp(context: Context) {
            ensureChannels(context)
            val n = NotificationCompat.Builder(context, CHANNEL_WATCH)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Workout running on your watch")
                .setContentText("Tap to open Hiit Me Daddy and hear the bells")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openLiveIntent(context))
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(WATCH_NOTIFICATION_ID, n) }
        }

        private fun TimerState.notificationKey() = listOf(index, isPaused, isFinished, (remainingMs / 1000) / 10)
    }
}
