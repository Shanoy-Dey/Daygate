package com.daygate.app.ui.screens

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import com.daygate.app.data.LocalStore
import com.daygate.app.service.GateMonitorService
import com.daygate.app.ui.theme.DayGateTheme
import com.daygate.app.widget.DayGateWidgetProvider

class GateActivity : ComponentActivity() {

    private val yieldReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == GateMonitorService.ACTION_YIELD_TO_ALARMY) {
                // Immediately yield front focus to Alarmy if another alarm rings
                moveTaskToBack(true)
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = LocalStore(this)

        val nm = getSystemService(NotificationManager::class.java)
        nm.cancel(1002)

        val filter = IntentFilter(GateMonitorService.ACTION_YIELD_TO_ALARMY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(yieldReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(yieldReceiver, filter)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(
                    this@GateActivity,
                    "Clear your Morning Gate or tap 15m Snooze",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })

        setContent {
            DayGateTheme {
                MorningGateScreen(
                    store = store,
                    onGateCleared = {
                        DayGateWidgetProvider.refreshAll(this)
                        Toast.makeText(this, "Morning Gate Cleared! Apps unlocked.", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onEmergencySnoozed = {
                        DayGateWidgetProvider.refreshAll(this)
                        Toast.makeText(this, "15-minute Emergency Snooze active.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(yieldReceiver) }
        super.onDestroy()
    }
}
