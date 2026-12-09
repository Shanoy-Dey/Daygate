package com.daygate.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.daygate.app.alarm.AlarmDetector
import com.daygate.app.ui.theme.ClearedGreen
import com.daygate.app.util.PermissionHelper

@Composable
fun PermissionsOnboardingScreen(onComplete: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    // Re-read on refreshTick
    val hasOverlay = remember(refreshTick) { PermissionHelper.hasOverlayPermission(context) }
    val hasUsage = remember(refreshTick) { PermissionHelper.hasUsageStatsPermission(context) }
    val hasNotif = remember(refreshTick) { PermissionHelper.hasNotificationPermission(context) }
    val hasMic = remember(refreshTick) { PermissionHelper.hasRecordAudioPermission(context) }
    val hasBattery = remember(refreshTick) { PermissionHelper.isBatteryOptimizationIgnored(context) }

    val alarmyInstalled = remember { AlarmDetector.isAlarmyInstalled(context) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Enable Morning Gate Powers",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (alarmyInstalled) {
                        "Alarmy detected! DayGate will stay second to Alarmy and pop up right after you dismiss your alarm or unlock your tablet."
                    } else {
                        "System Clock mode active. Grant these permissions so DayGate can pop up on unlock and gate distracting apps."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PermissionRowCard(
                    title = "1. Display Over Other Apps",
                    description = "Lets DayGate appear immediately on unlock or right after Alarmy closes.",
                    granted = hasOverlay,
                    onGrant = { context.startActivity(PermissionHelper.overlaySettingsIntent(context)) }
                )

                PermissionRowCard(
                    title = "2. Usage Access",
                    description = "Detects when Alarmy finishes or when a gated app is opened.",
                    granted = hasUsage,
                    onGrant = { context.startActivity(PermissionHelper.usageAccessSettingsIntent()) }
                )

                PermissionRowCard(
                    title = "3. Notifications",
                    description = "Keeps the lightweight Morning Monitor alive and delivers Pod nudges.",
                    granted = hasNotif,
                    onGrant = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )

                PermissionRowCard(
                    title = "4. Microphone (Voice Dump)",
                    description = "Lets you speak today's tasks in 10 seconds half-asleep.",
                    granted = hasMic,
                    onGrant = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )

                PermissionRowCard(
                    title = "5. Battery Optimization Exemption",
                    description = "Prevents Android from killing the morning unlock listener overnight.",
                    granted = hasBattery,
                    onGrant = { context.startActivity(PermissionHelper.batteryOptimizationIntent(context)) }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onComplete,
                    enabled = hasOverlay && hasUsage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (hasOverlay && hasUsage) "Continue to DayGate"
                        else "Grant Overlay & Usage Access to Continue"
                    )
                }

                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Skip for UI Preview Only")
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (granted) ClearedGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!granted) {
                OutlinedButton(onClick = onGrant) {
                    Text("Grant")
                }
            } else {
                Text("Ready", color = ClearedGreen, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
