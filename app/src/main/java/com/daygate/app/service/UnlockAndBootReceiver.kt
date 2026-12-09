package com.daygate.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daygate.app.data.LocalStore

class UnlockAndBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = LocalStore(context)
        if (!store.getSession().isLoggedIn) return

        when (intent.action) {
            Intent.ACTION_USER_PRESENT -> {
                GateMonitorService.start(context, fromUnlock = true)
            }
            Intent.ACTION_BOOT_COMPLETED,
            "android.app.action.NEXT_ALARM_CLOCK_CHANGED" -> {
                GateMonitorService.start(context, fromUnlock = false)
            }
        }
    }
}
