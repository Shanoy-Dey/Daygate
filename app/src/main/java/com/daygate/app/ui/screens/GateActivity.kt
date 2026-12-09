package com.daygate.app.ui.screens

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import com.daygate.app.data.LocalStore
import com.daygate.app.ui.theme.DayGateTheme

class GateActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = LocalStore(this)

        // Prevent dismissing the gate with the Back button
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
                        Toast.makeText(this, "Morning Gate Cleared! Apps unlocked.", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onEmergencySnoozed = {
                        Toast.makeText(this, "15-minute Emergency Snooze active.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                )
            }
        }
    }
}
