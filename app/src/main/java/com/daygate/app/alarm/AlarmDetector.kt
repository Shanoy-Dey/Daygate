package com.daygate.app.alarm

import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import com.daygate.app.model.AlarmIntegrationMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AlarmDetector {
    const val ALARMY_PACKAGE = "droom.sleepIfUCan"

    val CLOCK_PACKAGES = setOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.miui.deskclock",
        "com.coloros.alarmclock",
        "com.oppo.alarmclock"
    )

    fun isAlarmyInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(ALARMY_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun getIntegrationMode(context: Context): AlarmIntegrationMode {
        return if (isAlarmyInstalled(context)) {
            AlarmIntegrationMode.ALARMY_SECOND
        } else {
            AlarmIntegrationMode.SYSTEM_CLOCK
        }
    }

    /**
     * Packages that DayGate must NEVER cover or block.
     * Alarmy always gets front focus when ringing or dismissing alarms.
     */
    fun isPriorityAlarmPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return packageName == ALARMY_PACKAGE || CLOCK_PACKAGES.contains(packageName)
    }

    fun getNextSystemAlarmText(context: Context): String? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val next = alarmManager.nextAlarmClock ?: return null
        val formatter = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
        return formatter.format(Date(next.triggerTime))
    }
}
