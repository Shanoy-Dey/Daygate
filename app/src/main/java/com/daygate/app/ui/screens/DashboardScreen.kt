package com.daygate.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daygate.app.alarm.AlarmDetector
import com.daygate.app.data.LocalStore
import com.daygate.app.model.AlarmIntegrationMode
import com.daygate.app.model.GateBadgeState
import com.daygate.app.model.TaskStatus
import com.daygate.app.ui.theme.ClearedGreen
import com.daygate.app.ui.theme.GateBlue
import com.daygate.app.ui.theme.SnoozeAmber
import com.daygate.app.util.PermissionHelper

@Composable
fun DashboardScreen(
    store: LocalStore,
    onOpenPermissions: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val streaks = remember(refreshTick) { store.getStreaks() }
    val todayTasks = remember(refreshTick) { store.getTodayTasks() }
    val podMembers = remember(refreshTick) { store.getPodMembersWithSelf() }
    val gatedPackages = remember(refreshTick) { store.getGatedPackages() }
    val alarmMode = remember { AlarmDetector.getIntegrationMode(context) }
    val nextSystemAlarm = remember { AlarmDetector.getNextSystemAlarmText(context) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Today, contentDescription = null) },
                    label = { Text("Today") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Group, contentDescription = null) },
                    label = { Text("Pod Board") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Apps, contentDescription = null) },
                    label = { Text("App Gate") }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedTab == 0) {
                item {
                    Text(
                        text = "DayGate",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Alarmy / System Clock Integration Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = if (alarmMode == AlarmIntegrationMode.ALARMY_SECOND) {
                                        "Alarmy Primary • DayGate Second"
                                    } else {
                                        "System Clock Linked"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (alarmMode == AlarmIntegrationMode.ALARMY_SECOND) {
                                        "Alarmy stays in front while ringing or repeating. DayGate pops right after you dismiss it."
                                    } else {
                                        "Alarmy not found. Connected to System Clock" +
                                            (nextSystemAlarm?.let { " (Next: $it)" } ?: ".")
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // Dual-Track Streak Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "Gate Streak",
                            value = "${streaks.gateStreak}d",
                            icon = { Icon(Icons.Default.LocalFireDepartment, null, tint = SnoozeAmber) },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Exec (70%+)",
                            value = "${streaks.executionStreak}d",
                            icon = { Icon(Icons.Default.CheckCircle, null, tint = ClearedGreen) },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Shields",
                            value = "${streaks.shields}/2",
                            icon = { Icon(Icons.Default.Shield, null, tint = GateBlue) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Instant Test Trigger
                item {
                    Button(
                        onClick = {
                            store.triggerSimulatedMorningGate()
                            context.startActivity(Intent(context, GateActivity::class.java))
                            refreshTick++
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text(" Simulate Morning Gate Now")
                    }
                }

                item {
                    Text(
                        text = "Today's Committed Tasks (${todayTasks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (todayTasks.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Text(
                                text = "No tasks committed yet today. Tap 'Simulate Morning Gate Now' to run the morning check-in!",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(todayTasks) { task ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.status == TaskStatus.DONE,
                                    onCheckedChange = { checked ->
                                        val updated = todayTasks.map {
                                            if (it.id == task.id) {
                                                it.copy(status = if (checked) TaskStatus.DONE else TaskStatus.PENDING)
                                            } else it
                                        }
                                        store.saveTodayTasks(updated)
                                        refreshTick++
                                    }
                                )
                                Text(task.title, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            } else if (selectedTab == 1) {
                // POD BOARD
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Accountability Pod",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("Pod Combo: ${streaks.podCombo}d") }
                        )
                    }
                }

                items(podMembers) { member ->
                    val badgeColor = when (member.gateState) {
                        GateBadgeState.CLEARED -> ClearedGreen
                        GateBadgeState.SNOOZED -> SnoozeAmber
                        GateBadgeState.LOCKED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Yesterday: ${member.yesterdayPercent}% done",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = member.gateState.label,
                                    color = badgeColor,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            member.todayTasks.forEach { task ->
                                val label = if (task.isPrivate && !member.isCurrentUser) "Private Task" else task.title
                                Text("• $label", style = MaterialTheme.typography.bodyMedium)
                            }

                            if (!member.isCurrentUser) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (member.gateState != GateBadgeState.CLEARED) {
                                        OutlinedButton(
                                            onClick = {
                                                store.nudgePodMember(member.id)
                                                Toast.makeText(context, "Nudged ${member.name}!", Toast.LENGTH_SHORT).show()
                                                refreshTick++
                                            },
                                            enabled = !member.nudgedToday
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, null)
                                            Text(if (member.nudgedToday) " Nudged" else " Nudge")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            store.givePropsPodMember(member.id)
                                            Toast.makeText(context, "Sent props to ${member.name}!", Toast.LENGTH_SHORT).show()
                                            refreshTick++
                                        },
                                        enabled = !member.propsGiven
                                    ) {
                                        Icon(Icons.Default.ThumbUp, null)
                                        Text(if (member.propsGiven) " Props Sent" else " Props")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // APP GATE & SETTINGS
                item {
                    Text(
                        text = "App Gate & Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Permission Health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val overlayOk = PermissionHelper.hasOverlayPermission(context)
                            val usageOk = PermissionHelper.hasUsageStatsPermission(context)
                            Text("Overlay: ${if (overlayOk) "Granted" else "Missing"} • Usage Access: ${if (usageOk) "Granted" else "Missing"}")
                            OutlinedButton(onClick = onOpenPermissions) {
                                Text("Manage Permissions")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Gated Distraction Apps",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(LocalStore.DEFAULT_GATED_APPS.entries.toList()) { (pkg, appName) ->
                    val isGated = gatedPackages.contains(pkg)
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(appName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = isGated,
                                onCheckedChange = { enabled ->
                                    val updated = gatedPackages.toMutableSet()
                                    if (enabled) updated.add(pkg) else updated.remove(pkg)
                                    store.saveGatedPackages(updated)
                                    refreshTick++
                                }
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign Out (${store.getSession().email})")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon()
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
