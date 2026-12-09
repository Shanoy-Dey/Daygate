package com.daygate.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.daygate.app.MainActivity
import com.daygate.app.alarm.AlarmDetector
import com.daygate.app.data.LocalStore
import com.daygate.app.ui.screens.GateActivity
import com.daygate.app.util.PermissionHelper

class GateMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: LocalStore
    private var lastForegroundPackage: String? = null
    private var lastGateLaunchMillis: Long = 0L

    companion object {
        private const val CHANNEL_ID = "daygate_monitor_channel"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 1200L
        const val ACTION_UNLOCK_TRIGGER = "com.daygate.app.ACTION_UNLOCK_TRIGGER"

        fun start(context: Context, fromUnlock: Boolean = false) {
            val intent = Intent(context, GateMonitorService::class.java).apply {
                if (fromUnlock) action = ACTION_UNLOCK_TRIGGER
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            checkForegroundAndEnforceGate()
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = LocalStore(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        handler.post(pollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UNLOCK_TRIGGER) {
            // Exact moment the lock screen is dismissed:
            // Only pop DayGate if Alarmy/Clock is NOT currently in the foreground.
            val currentFg = queryForegroundPackage()
            if (!AlarmDetector.isPriorityAlarmPackage(currentFg) && shouldEnforceGate()) {
                launchGateOverlay()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun shouldEnforceGate(): Boolean {
        if (!store.getSession().isLoggedIn) return false
        if (store.isMorningGateClearedToday()) return false
        if (store.isSnoozedNow()) return false
        return true
    }

    private fun checkForegroundAndEnforceGate() {
        if (!PermissionHelper.hasUsageStatsPermission(this)) return
        val currentPkg = queryForegroundPackage() ?: return

        // 1. NEVER interrupt or cover Alarmy, System Clock, or DayGate itself.
        if (currentPkg == packageName || AlarmDetector.isPriorityAlarmPackage(currentPkg)) {
            lastForegroundPackage = currentPkg
            return
        }

        if (!shouldEnforceGate()) {
            lastForegroundPackage = currentPkg
            return
        }

        // 2. Alarmy-Second Rule:
        // If user just dismissed Alarmy (or System Clock) and left it, pop DayGate immediately!
        val justDismissedAlarm = AlarmDetector.isPriorityAlarmPackage(lastForegroundPackage)
        val openedGatedApp = store.getGatedPackages().contains(currentPkg)

        if (justDismissedAlarm || openedGatedApp) {
            launchGateOverlay()
        }

        lastForegroundPackage = currentPkg
    }

    private fun launchGateOverlay() {
        if (!PermissionHelper.hasOverlayPermission(this)) return
        val now = System.currentTimeMillis()
        if (now - lastGateLaunchMillis < 2500L) return
        lastGateLaunchMillis = now

        val intent = Intent(this, GateActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun queryForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val begin = end - 10_000L
        val events = usm.queryEvents(begin, end)
        val event = UsageEvents.Event()
        var latestPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                latestPkg = event.packageName
            }
        }
        return latestPkg
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "DayGate Morning Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps DayGate ready right after unlock or Alarmy dismissal."
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val modeText = if (AlarmDetector.isAlarmyInstalled(this)) {
            "Alarmy detected (DayGate yields to Alarmy)"
        } else {
            "System Clock linked"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("DayGate Active")
            .setContentText(modeText)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }
}
