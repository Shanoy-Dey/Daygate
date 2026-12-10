package com.daygate.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.daygate.app.R
import com.daygate.app.data.LocalStore
import com.daygate.app.model.MissReason
import com.daygate.app.model.TaskItem
import com.daygate.app.model.TaskStatus
import com.daygate.app.ui.theme.CardInk
import com.daygate.app.ui.theme.ClearedGreen
import com.daygate.app.ui.theme.DarkSwipeGreen
import com.daygate.app.ui.theme.DarkSwipeRed
import com.daygate.app.ui.theme.GateBlue
import com.daygate.app.ui.theme.MissedCoral
import com.daygate.app.ui.theme.SnoozeAmber
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorningGateScreen(
    store: LocalStore,
    onGateCleared: () -> Unit,
    onEmergencySnoozed: () -> Unit
) {
    val yesterdayTasks = remember {
        mutableStateListOf<TaskItem>().apply { addAll(store.getYesterdayTasks()) }
    }
    val todayTasks = remember {
        mutableStateListOf<TaskItem>()
    }
    var pendingMissTaskId by remember { mutableStateOf<String?>(null) }
    var newTaskText by remember { mutableStateOf("") }
    var newTaskPrivate by remember { mutableStateOf(false) }
    var snoozeFeedback by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            val parts = spoken.split(Regex("(,|\band\b|\bthen\b)", RegexOption.IGNORE_CASE))
                .map { it.trim() }
                .filter { it.isNotBlank() }
            parts.forEach { part ->
                todayTasks.add(TaskItem(title = part.replaceFirstChar { c -> c.uppercase() }))
            }
        }
    }

    val pendingYesterday = yesterdayTasks.filter { it.status == TaskStatus.PENDING }
    val gate1Done = pendingYesterday.isEmpty() && pendingMissTaskId == null

    fun markYesterday(task: TaskItem, status: TaskStatus, reason: MissReason? = null) {
        val idx = yesterdayTasks.indexOfFirst { it.id == task.id }
        if (idx >= 0) {
            yesterdayTasks[idx] = task.copy(status = status, missReason = reason)
        }
        if (status == TaskStatus.CARRIED_OVER) {
            if (todayTasks.none { it.title == task.title }) {
                todayTasks.add(TaskItem(title = task.title, isPrivate = task.isPrivate))
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Split-screen swipe highlight backdrop (shown when Gate 1 card is picked up)
            var activeDragX by remember { mutableFloatStateOf(0f) }
            var isCardPickedUp by remember { mutableStateOf(false) }

            if (!gate1Done && (isCardPickedUp || abs(activeDragX) > 10f)) {
                val rightIntensity = (activeDragX / 220f).coerceIn(0f, 1f)
                val leftIntensity = (-activeDragX / 220f).coerceIn(0f, 1f)

                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Half: Red Zone (Carry Over / Missed)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                Color(
                                    red = if (leftIntensity > 0.35f) 0.55f else 0.85f,
                                    green = 0.12f,
                                    blue = 0.12f,
                                    alpha = 0.22f + (leftIntensity * 0.52f)
                                )
                            ),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(
                                text = "NOT DONE",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Swipe Left to Carry Over",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    // Right Half: Green Zone (Done — darkens as you swipe right!)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                if (rightIntensity > 0.45f) {
                                    DarkSwipeGreen.copy(alpha = 0.55f + (rightIntensity * 0.35f))
                                } else {
                                    ClearedGreen.copy(alpha = 0.25f + (rightIntensity * 0.45f))
                                }
                            ),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "DONE",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Swipe Right to Complete",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header with DayGate Emblem + Emergency Snooze
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.daygate_emblem),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column {
                                Text(
                                    text = if (!gate1Done) "GATE 1 OF 2 • YESTERDAY" else "GATE 2 OF 2 • TODAY",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (!gate1Done) "Close Yesterday's Ledger" else "Commit Today's Tasks",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        TextButton(onClick = {
                            if (store.activateEmergencySnooze()) {
                                onEmergencySnoozed()
                            } else {
                                snoozeFeedback = "Weekly Emergency Snooze already used."
                            }
                        }) {
                            Icon(Icons.Default.Snooze, contentDescription = null, tint = SnoozeAmber)
                            Spacer(Modifier.padding(2.dp))
                            Text("15m Snooze", color = SnoozeAmber, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (snoozeFeedback != null) {
                        Text(snoozeFeedback!!, color = SnoozeAmber, style = MaterialTheme.typography.bodySmall)
                    }

                    LinearProgressIndicator(
                        progress = { if (!gate1Done) 0.5f else 1f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    if (!gate1Done) {
                        val currentCard = pendingYesterday.firstOrNull()
                        if (pendingMissTaskId != null) {
                            val missedTask = yesterdayTasks.firstOrNull { it.id == pendingMissTaskId }
                            if (missedTask != null) {
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Text(
                                            "Quick 1-tap tag for '${missedTask.title}':",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MissReason.entries.forEach { reason ->
                                                AssistChip(
                                                    onClick = {
                                                        markYesterday(missedTask, TaskStatus.MISSED, reason)
                                                        pendingMissTaskId = null
                                                    },
                                                    label = { Text(reason.label) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (currentCard != null) {
                            var offsetX by remember(currentCard.id) { mutableFloatStateOf(0f) }
                            var offsetY by remember(currentCard.id) { mutableFloatStateOf(0f) }

                            val borderColor = when {
                                offsetX > 30f -> if (offsetX > 140f) DarkSwipeGreen else ClearedGreen
                                offsetX < -30f -> if (offsetX < -140f) DarkSwipeRed else MissedCoral
                                else -> Color(0xFFD6CFC2)
                            }
                            val borderWidth = if (abs(offsetX) > 30f) 4.dp else 1.5.dp

                            Card(
                                shape = RoundedCornerShape(26.dp),
                                border = BorderStroke(borderWidth, borderColor),
                                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                                    .graphicsLayer {
                                        rotationZ = (offsetX / 30f).coerceIn(-12f, 12f)
                                    }
                                    .pointerInput(currentCard.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                isCardPickedUp = true
                                            },
                                            onDragCancel = {
                                                isCardPickedUp = false
                                                offsetX = 0f
                                                offsetY = 0f
                                                activeDragX = 0f
                                            },
                                            onDragEnd = {
                                                isCardPickedUp = false
                                                when {
                                                    offsetX > 150f -> markYesterday(currentCard, TaskStatus.DONE)
                                                    offsetX < -150f -> markYesterday(currentCard, TaskStatus.CARRIED_OVER)
                                                    offsetY > 140f -> pendingMissTaskId = currentCard.id
                                                }
                                                offsetX = 0f
                                                offsetY = 0f
                                                activeDragX = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                offsetX += dragAmount.x
                                                offsetY += dragAmount.y
                                                activeDragX = offsetX
                                            }
                                        )
                                    }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // Designed light textured card background with geometric border lines
                                    Image(
                                        painter = painterResource(id = R.drawable.swipe_card_bg),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Green line indicator on the right edge when swiping right
                                    if (offsetX > 25f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight()
                                                .widthIn(min = 8.dp)
                                                .background(if (offsetX > 140f) DarkSwipeGreen else ClearedGreen)
                                        )
                                    } else if (offsetX < -25f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxHeight()
                                                .widthIn(min = 8.dp)
                                                .background(if (offsetX < -140f) DarkSwipeRed else MissedCoral)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(32.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = CardInk.copy(alpha = 0.08f)
                                        ) {
                                            Text(
                                                text = "${pendingYesterday.size} TASK${if (pendingYesterday.size > 1) "S" else ""} LEFT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CardInk,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            text = currentCard.title,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CardInk,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(22.dp))
                                        val hintColor = when {
                                            offsetX > 40f -> DarkSwipeGreen
                                            offsetX < -40f -> DarkSwipeRed
                                            else -> GateBlue
                                        }
                                        val hint = when {
                                            offsetX > 70f -> "Release to mark DONE"
                                            offsetX < -70f -> "Release to CARRY OVER"
                                            offsetY > 70f -> "Release to mark MISSED"
                                            else -> "Drag Right = Done  •  Left = Carry Over  •  Down = Missed"
                                        }
                                        Text(
                                            text = hint,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = hintColor,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { markYesterday(currentCard, TaskStatus.CARRIED_OVER) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = GateBlue)
                                    Text(" Carry Over")
                                }
                                OutlinedButton(
                                    onClick = { pendingMissTaskId = currentCard.id },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = MissedCoral)
                                    Text(" Missed")
                                }
                                Button(
                                    onClick = { markYesterday(currentCard, TaskStatus.DONE) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = ClearedGreen),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Text(" Done")
                                }
                            }
                        }
                    } else {
                        // GATE 2: Today's Tasks + Voice Dump
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newTaskText,
                                onValueChange = { newTaskText = it },
                                placeholder = { Text("Add today's task...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(
                                        RecognizerIntent.EXTRA_PROMPT,
                                        "Speak today's tasks (e.g. Solve MCQs and go for a run)"
                                    )
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            }) {
                                Icon(Icons.Default.Mic, contentDescription = "Voice Dump", tint = MaterialTheme.colorScheme.primary)
                            }
                            FilledTonalButton(onClick = {
                                if (newTaskText.isNotBlank()) {
                                    todayTasks.add(TaskItem(title = newTaskText.trim(), isPrivate = newTaskPrivate))
                                    newTaskText = ""
                                    newTaskPrivate = false
                                }
                            }) {
                                Icon(Icons.Default.Add, contentDescription = "Add")
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = newTaskPrivate,
                                onClick = { newTaskPrivate = !newTaskPrivate },
                                label = { Text(if (newTaskPrivate) "Private in Pod" else "Visible in Pod") },
                                leadingIcon = {
                                    Icon(
                                        if (newTaskPrivate) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = null
                                    )
                                }
                            )
                            if (todayTasks.size >= 5) {
                                Text(
                                    "5-task cap reached — keep today realistic!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SnoozeAmber
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(todayTasks) { index, task ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (task.isPrivate) {
                                                Icon(
                                                    Icons.Default.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                        }
                                        IconButton(onClick = { todayTasks.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                store.completeMorningGate(yesterdayTasks.toList(), todayTasks.toList())
                                onGateCleared()
                            },
                            enabled = todayTasks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = ClearedGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Text(
                                if (todayTasks.isNotEmpty()) " Clear Morning Gate & Unlock Apps"
                                else " Add at least 1 task to unlock"
                            )
                        }
                    }
                }
            }
        }
    }
}
