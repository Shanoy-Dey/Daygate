package com.daygate.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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

    private val screenUnlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> {
                    // Wait 350ms for Alarmy/launcher to settle after unlock, then pop Gate
                    handler.postDelayed({
                        val currentFg = queryForegroundPackage()
                        if (!AlarmDetector.isPriorityAlarmPackage(currentFg) && shouldEnforceGate()) {
                            launchGateOverlay()
                        }
                    }, 350L)
                }
                Intent.ACTION_SCREEN_ON -> {
                    val currentFg = queryForegroundPackage()
                    if (AlarmDetector.isPriorityAlarmPackage(currentFg)) {
                        lastForegroundPackage = currentFg
                    }
                }
            }
        }
    }

    companion object {
        private const val MONITOR_CHANNEL_ID = "daygate_monitor_channel"
        private const val WAKEUP_CHANNEL_ID = "daygate_wakeup_channel"
        private const val NOTIFICATION_ID = 1001
        private const val WAKEUP_NOTIF_ID = 1002
        private const val POLL_INTERVAL_MS = 650L
        const val ACTION_UNLOCK_TRIGGER = "com.daygate.app.ACTION_UNLOCK_TRIGGER"
        const val ACTION_YIELD_TO_ALARMY = "com.daygate.app.ACTION_YIELD_TO_ALARMY"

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
        createNotificationChannels()
        startForeground(NOTIFICATION_ID, buildMonitorNotification())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenUnlockReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(screenUnlockReceiver, filter)
        }

        handler.post(pollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UNLOCK_TRIGGER) {
            handler.postDelayed({
                val currentFg = queryForegroundPackage()
                if (!AlarmDetector.isPriorityAlarmPackage(currentFg) && shouldEnforceGate()) {
                    launchGateOverlay()
                }
            }, 350L)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        runCatching { unregisterReceiver(screenUnlockReceiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun shouldEnforceGate(): Boolean {
        if (!store.getSession().isLoggedIn) return false
        if (!store.isWithinMorningWindow()) return false
        if (store.isMorningGateClearedToday()) return false
        if (store.isSnoozedNow()) return false
        return true
    }

    private fun checkForegroundAndEnforceGate() {
        if (!PermissionHelper.hasUsageStatsPermission(this)) return
        val currentPkg = queryForegroundPackage() ?: return

        // If Alarmy or System Clock comes to the front, yield immediately!
        if (AlarmDetector.isPriorityAlarmPackage(currentPkg)) {
            if (lastForegroundPackage == packageName) {
                sendBroadcast(Intent(ACTION_YIELD_TO_ALARMY).setPackage(packageName))
            }
            lastForegroundPackage = currentPkg
            return
        }

        if (currentPkg == packageName) {
            lastForegroundPackage = currentPkg
            return
        }

        if (!shouldEnforceGate()) {
            lastForegroundPackage = currentPkg
            return
        }

        val justDismissedAlarm = AlarmDetector.isPriorityAlarmPackage(lastForegroundPackage)
        val openedGatedApp = store.getGatedPackages().contains(currentPkg)

        if (justDismissedAlarm || openedGatedApp) {
            launchGateOverlay()
        }

        lastForegroundPackage = currentPkg
    }

    private fun launchGateOverlay() {
        val now = System.currentTimeMillis()
        if (now - lastGateLaunchMillis < 2000L) return
        lastGateLaunchMillis = now

        val gateIntent = Intent(this, GateActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        if (PermissionHelper.hasOverlayPermission(this)) {
            runCatching { startActivity(gateIntent) }
        }

        val fullScreenPending = PendingIntent.getActivity(
            this,
            2,
            gateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val wakeupNotif = NotificationCompat.Builder(this, WAKEUP_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("DayGate Morning Check-In")
            .setContentText("Log yesterday & commit today's tasks to unlock your tablet.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setFullScreenIntent(fullScreenPending, true)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(WAKEUP_NOTIF_ID, wakeupNotif)
    }

    private fun queryForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val begin = end - 30_000L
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
        if (latestPkg != null) return latestPkg

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 120_000L, end)
        return stats?.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    MONITOR_CHANNEL_ID,
                    "DayGate Morning Monitor",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps DayGate armed right after unlock or Alarmy dismissal."
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    WAKEUP_CHANNEL_ID,
                    "DayGate Wakeup Gate",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Wakes DayGate immediately after Alarmy."
                }
            )
        }
    }

    private fun buildMonitorNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val modeText = if (AlarmDetector.isAlarmyInstalled(this)) {
            "Alarmy Primary • DayGate armed for unlock/dismiss"
        } else {
            "System Clock linked • Armed for unlock"
        }
        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setContentTitle("DayGate Active")
            .setContentText(modeText)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }
}
