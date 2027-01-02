package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.HabitRecord
import com.example.firebase.TodoItemRecord
import com.example.ui.components.AnalyticsCard
import com.example.ui.components.BarMetricItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HorizontalProgressBars
import com.example.ui.components.KpiMetricTile
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HabitsTab(
    habits: List<HabitRecord>,
    onAddHabit: (String) -> Unit,
    onUpdateHabitName: (String, String) -> Unit,
    onCheckIn: (HabitRecord) -> Unit,
    onUndoCheckIn: (HabitRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var editingHabit by remember { mutableStateOf<HabitRecord?>(null) }
    var editNameText by remember { mutableStateOf("") }
    val todayKey = remember { todayDateKey() }
    val doneToday = remember(habits, todayKey) { habits.count { it.lastCompletedDate == todayKey } }
    val bestStreak = remember(habits) { habits.maxOfOrNull { it.streakDays } ?: 0L }

    editingHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = { editingHabit = null },
            title = { Text("Rename Habit") },
            text = {
                OutlinedTextField(
                    value = editNameText,
                    onValueChange = { editNameText = it },
                    label = { Text("Habit name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("habit_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = editNameText.trim()
                        if (clean.isNotEmpty()) onUpdateHabitName(habit.id, clean)
                        editingHabit = null
                    },
                    modifier = Modifier.testTag("habit_rename_save")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingHabit = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (habits.isNotEmpty()) {
            item {
                AnalyticsCard("Streak Analytics", "$doneToday of ${habits.size} checked in today") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricTile("Done Today", "$doneToday/${habits.size}", TvSuccess, Modifier.weight(1f))
                        KpiMetricTile("Top Streak", "${bestStreak}d", TvWarning, Modifier.weight(1f))
                    }
                    HorizontalProgressBars(
                        items = habits.take(6).map { h ->
                            val target = when {
                                h.streakDays < 7 -> 7.0
                                h.streakDays < 21 -> 21.0
                                else -> 30.0
                            }
                            BarMetricItem(
                                label = h.name,
                                value = h.streakDays.toDouble(),
                                displayValue = "${h.streakDays} / ${target.toInt()}d",
                                color = if (h.lastCompletedDate == todayKey) TvSuccess else TvPrimary,
                                maxOverride = target
                            )
                        },
                        barHeight = 8.dp
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("New daily habit") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("habit_input")
                )
                Button(
                    onClick = { if (name.isNotBlank()) { onAddHabit(name.trim()); name = "" } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp).testTag("add_habit_btn")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        if (habits.isEmpty()) {
            item { EmptyStateCard("Build streaks", "Track daily habits like hydration, reading, or deep work.") }
        } else {
            items(habits, key = { it.id }) { habit ->
                val isDoneToday = habit.lastCompletedDate == todayKey
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isDoneToday) TvSuccess.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            editingHabit = habit
                            editNameText = habit.name
                        }
                        .testTag("habit_card_${habit.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (habit.streakDays > 0) TvWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(habit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${habit.streakDays} day streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isDoneToday) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = TvSuccess.copy(alpha = 0.14f)) {
                                        Text(
                                            "Done Today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TvSuccess,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (isDoneToday) {
                            IconButton(
                                onClick = { onUndoCheckIn(habit) },
                                modifier = Modifier.testTag("habit_undo_${habit.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.Undo,
                                    contentDescription = "Undo today's check-in",
                                    tint = TvWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { onCheckIn(habit) },
                                modifier = Modifier.testTag("habit_checkin_${habit.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Check in habit",
                                    tint = TvPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                editingHabit = habit
                                editNameText = habit.name
                            },
                            modifier = Modifier.testTag("habit_edit_${habit.id}")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Edit habit name",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDelete(habit.id) },
                            modifier = Modifier.testTag("habit_delete_${habit.id}")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete habit", tint = TvError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerTab(
    activeTasks: List<TodoItemRecord>,
    onCompleteTask: (TodoItemRecord) -> Unit = {}
) {
    var modeMinutes by remember { mutableIntStateOf(25) }
    var secondsLeft by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var sessionsCompleted by remember { mutableIntStateOf(0) }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var dropdownOpen by remember { mutableStateOf(false) }

    val selectedTask = remember(activeTasks, selectedTaskId) {
        activeTasks.firstOrNull { it.id == selectedTaskId }
    }

    LaunchedEffect(running, secondsLeft) {
        if (running && secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        } else if (running && secondsLeft == 0) {
            running = false
            sessionsCompleted += 1
        }
    }

    val totalSecs = (modeMinutes * 60).coerceAtLeast(1)
    val rawProgress = (secondsLeft.toFloat() / totalSecs).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "focus_ring"
    )
    val ringTrack = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val ringColor = when {
        modeMinutes == 5 -> TvSuccess
        running -> TvPrimary
        else -> TvSecondary
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(5 to "5m Break", 15 to "15m Sprint", 25 to "25m Focus", 45 to "45m Deep")) { (m, label) ->
                    FilterChip(
                        selected = modeMinutes == m,
                        onClick = { modeMinutes = m; running = false; secondsLeft = m * 60 },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (activeTasks.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownOpen,
                        onExpandedChange = { dropdownOpen = !dropdownOpen },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedTask?.title ?: "Link an active task (optional)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Focusing On") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownOpen) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("No specific task") },
                                onClick = { selectedTaskId = null; dropdownOpen = false }
                            )
                            activeTasks.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.title) },
                                    onClick = { selectedTaskId = t.id; dropdownOpen = false }
                                )
                            }
                        }
                    }

                    if (selectedTask != null) {
                        OutlinedButton(
                            onClick = {
                                onCompleteTask(selectedTask)
                                selectedTaskId = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TvSuccess.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("focus_mark_task_done")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = TvSuccess, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark \"${selectedTask.title}\" Done", color = TvSuccess, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier.size(236.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(236.dp)) {
                    val strokePx = 18.dp.toPx()
                    val pad = strokePx / 2f + 4f
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)
                    drawArc(
                        color = ringTrack,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mins, secs),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = ringColor
                    )
                    Text(
                        text = when {
                            secondsLeft == 0 -> "Session Complete!"
                            running && modeMinutes == 5 -> "Recharging..."
                            running -> "Deep Focus"
                            else -> "Ready"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientPrimaryButton(
                    text = if (running) "Pause" else if (secondsLeft == 0) "Restart" else "Start",
                    leadingIcon = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    onClick = {
                        if (secondsLeft == 0) {
                            secondsLeft = modeMinutes * 60
                            running = true
                        } else {
                            running = !running
                        }
                    },
                    cornerRadius = 14.dp,
                    modifier = Modifier.width(164.dp).testTag("pomodoro_start_btn")
                )
                OutlinedButton(
                    onClick = { running = false; secondsLeft = modeMinutes * 60 },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reset timer")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricTile("Sessions Done", "$sessionsCompleted", TvSuccess, Modifier.weight(1f), "this visit")
                KpiMetricTile("Mode", "${modeMinutes}m", ringColor, Modifier.weight(1f), if (modeMinutes == 5) "Break" else "Focus")
            }
        }
    }
}
