package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.engine.ReminderSchedulerEngine
import com.example.firebase.TaskSubtask
import com.example.firebase.TaskSubtaskCodec
import com.example.firebase.TodoItemRecord
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

val TaskCategories = listOf("General", "Work", "Personal", "Finance", "Study", "Health", "Shopping")
val TaskPriorities = listOf("LOW", "MEDIUM", "HIGH")

fun taskPriorityColor(priority: String): Color = when (priority.uppercase(Locale.US)) {
    "HIGH" -> TvError
    "LOW" -> TvSuccess
    else -> TvWarning
}

fun taskPriorityLabel(priority: String): String = when (priority.uppercase(Locale.US)) {
    "HIGH" -> "High"
    "LOW" -> "Low"
    else -> "Medium"
}

fun todayDateKey(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Calendar.getInstance().time)
}

fun offsetDateKey(daysAhead: Int): String {
    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysAhead) }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun formatFriendlyDueDate(raw: String, todayKey: String = todayDateKey()): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val tomorrowKey = offsetDateKey(1)
    val yesterdayKey = offsetDateKey(-1)
    return when (trimmed) {
        todayKey -> "Today"
        tomorrowKey -> "Tomorrow"
        yesterdayKey -> "Yesterday"
        else -> {
            runCatching {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
                val date = parser.parse(trimmed) ?: return trimmed
                SimpleDateFormat("EEE, MMM d", Locale.US).format(date)
            }.getOrDefault(trimmed)
        }
    }
}

private fun dateKeyToUtcMillis(raw: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        fmt.parse(trimmed)?.time
    }.getOrNull()
}

private fun utcMillisToDateKey(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(java.util.Date(millis))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingTask: TodoItemRecord?,
    defaultCategory: String = "General",
    defaultDueDate: String = "",
    onDismiss: () -> Unit,
    onSave: (title: String, priority: String, dueDate: String, category: String, notes: String, subtasksJson: String) -> Unit,
    onDuplicate: ((TodoItemRecord) -> Unit)? = null,
    onShare: ((TodoItemRecord) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    onToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingTask?.id) { mutableStateOf(editingTask?.title.orEmpty()) }
    var priority by remember(editingTask?.id) { mutableStateOf(editingTask?.priority?.ifBlank { "MEDIUM" } ?: "MEDIUM") }
    var category by remember(editingTask?.id) {
        mutableStateOf(editingTask?.category?.ifBlank { defaultCategory } ?: defaultCategory)
    }
    var dueDate by remember(editingTask?.id) { mutableStateOf(editingTask?.dueDate ?: defaultDueDate) }
    var notes by remember(editingTask?.id) { mutableStateOf(editingTask?.notes.orEmpty()) }
    var newSubtaskText by remember(editingTask?.id) { mutableStateOf("") }
    val subtasks = remember(editingTask?.id) {
        mutableStateListOf<TaskSubtask>().apply {
            addAll(TaskSubtaskCodec.decode(editingTask?.subtasksJson.orEmpty()))
        }
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingReminderMinutes by remember { mutableIntStateOf(0) }

    val todayKey = remember { todayDateKey() }
    val tomorrowKey = remember { offsetDateKey(1) }
    val nextWeekKey = remember { offsetDateKey(7) }

    fun scheduleReminderNow(minutes: Int) {
        val reminderTitle = title.trim().ifBlank { editingTask?.title?.trim().orEmpty() }
        if (reminderTitle.isEmpty()) {
            onToast("Enter a task title first to set a reminder.")
            return
        }
        val note = notes.trim().ifBlank {
            if (dueDate.isNotBlank()) "Due: ${formatFriendlyDueDate(dueDate, todayKey)}" else "ToolVerse task reminder"
        }
        ReminderSchedulerEngine.scheduleReminder(context, reminderTitle, note, minutes)
            .onSuccess {
                val label = when (minutes) {
                    15 -> "15 min"
                    60 -> "1 hour"
                    180 -> "3 hours"
                    1440 -> "1 day"
                    else -> "${minutes}m"
                }
                onToast("Reminder scheduled in $label.")
            }
            .onFailure { onToast(it.message ?: "Could not schedule reminder.") }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val mins = pendingReminderMinutes
        pendingReminderMinutes = 0
        if (granted && mins > 0) {
            scheduleReminderNow(mins)
        } else if (!granted) {
            onToast("Notification permission denied — enable it in Settings to receive alerts.")
        }
    }

    fun triggerReminder(minutes: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingReminderMinutes = minutes
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        scheduleReminderNow(minutes)
    }

    fun addSubtask() {
        val clean = newSubtaskText.trim()
        if (clean.isEmpty()) return
        subtasks.add(TaskSubtask(id = UUID.randomUUID().toString().take(8), title = clean, done = false))
        newSubtaskText = ""
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dateKeyToUtcMillis(dueDate) ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dueDate = utcMillisToDateKey(it) }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("task_datepicker_confirm")
                ) {
                    Text("Set Date", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingTask == null) "New Task" else "Edit Task",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (editingTask == null) "Organize priority, due date, checklist & alerts." else "Update details or schedule a quick reminder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("task_sheet_close")) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close editor")
                }
            }

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                placeholder = { Text("e.g., Pay electricity bill") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("task_editor_title")
            )

            // Priority selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text("Priority", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriorities.forEach { p ->
                        val selected = priority == p
                        val color = taskPriorityColor(p)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) color else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { priority = p }
                                .testTag("task_priority_${p.lowercase(Locale.US)}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = taskPriorityLabel(p),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Due date row with real DatePicker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text("Due Date", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    if (dueDate.isNotBlank()) {
                        Text(
                            text = formatFriendlyDueDate(dueDate, todayKey),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = dueDate.isBlank(),
                        onClick = { dueDate = "" },
                        label = { Text("No Date") },
                        modifier = Modifier.testTag("task_due_none")
                    )
                    FilterChip(
                        selected = dueDate == todayKey,
                        onClick = { dueDate = todayKey },
                        label = { Text("Today") },
                        modifier = Modifier.testTag("task_due_today")
                    )
                    FilterChip(
                        selected = dueDate == tomorrowKey,
                        onClick = { dueDate = tomorrowKey },
                        label = { Text("Tomorrow") },
                        modifier = Modifier.testTag("task_due_tomorrow")
                    )
                    FilterChip(
                        selected = dueDate == nextWeekKey,
                        onClick = { dueDate = nextWeekKey },
                        label = { Text("Next Week") },
                        modifier = Modifier.testTag("task_due_next_week")
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("task_due_pick_date")
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (dueDate.isNotBlank() && dueDate !in listOf(todayKey, tomorrowKey, nextWeekKey)) {
                                formatFriendlyDueDate(dueDate, todayKey)
                            } else "Pick Date"
                        )
                    }
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TaskCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("task_cat_${cat.lowercase(Locale.US)}")
                        )
                    }
                }
            }

            // Interactive Subtasks checklist
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtasks / Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        if (subtasks.isNotEmpty()) {
                            val done = subtasks.count { it.done }
                            Surface(shape = RoundedCornerShape(8.dp), color = TvPrimary.copy(alpha = 0.14f)) {
                                Text(
                                    text = "$done/${subtasks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TvPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    subtasks.forEachIndexed { idx, st ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { subtasks[idx] = st.copy(done = !st.done) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { subtasks[idx] = st.copy(done = !st.done) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (st.done) TvSuccess else Color.Transparent,
                                    border = BorderStroke(1.5.dp, if (st.done) TvSuccess else MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    if (st.done) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Check, contentDescription = "Subtask done", tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                            Text(
                                text = st.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (st.done) TextDecoration.LineThrough else null,
                                color = if (st.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { subtasks.removeAt(idx) }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove subtask", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubtaskText,
                            onValueChange = { newSubtaskText = it },
                            placeholder = { Text("Add a step...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addSubtask() }),
                            modifier = Modifier.weight(1f).testTag("task_subtask_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TvPrimary,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(onClick = { addSubtask() }, modifier = Modifier.testTag("task_subtask_add_btn")) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add subtask", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Links, details, or extra context...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("task_editor_notes")
            )

            // Quick Reminder Scheduler
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Alarm, contentDescription = null, tint = TvSecondary, modifier = Modifier.size(16.dp))
                    Text("Quick Reminder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(15 to "In 15m", 60 to "In 1h", 180 to "In 3h", 1440 to "In 1d")) { (mins, label) ->
                        OutlinedButton(
                            onClick = { triggerReminder(mins) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TvSecondary.copy(alpha = 0.45f)),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("task_remind_$mins")
                        ) {
                            Icon(Icons.Outlined.Alarm, contentDescription = null, tint = TvSecondary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(label, color = TvSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Footer actions
            if (editingTask != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onDuplicate != null) {
                        IconButton(
                            onClick = { onDuplicate(editingTask); onDismiss() },
                            modifier = Modifier.testTag("task_editor_duplicate")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate task", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (onShare != null) {
                        IconButton(
                            onClick = { onShare(editingTask) },
                            modifier = Modifier.testTag("task_editor_share")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share task", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = { onDelete(editingTask.id); onDismiss() },
                            modifier = Modifier.testTag("task_editor_delete")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = TvError)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    GradientPrimaryButton(
                        text = "Save Changes",
                        enabled = title.trim().isNotEmpty(),
                        cornerRadius = 14.dp,
                        onClick = {
                            onSave(
                                title.trim(),
                                priority,
                                dueDate.trim(),
                                category,
                                notes.trim(),
                                TaskSubtaskCodec.encode(subtasks.toList())
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).testTag("task_editor_save")
                    )
                }
            } else {
                GradientPrimaryButton(
                    text = "Create Task",
                    leadingIcon = Icons.Outlined.Add,
                    enabled = title.trim().isNotEmpty(),
                    cornerRadius = 14.dp,
                    onClick = {
                        onSave(
                            title.trim(),
                            priority,
                            dueDate.trim(),
                            category,
                            notes.trim(),
                            TaskSubtaskCodec.encode(subtasks.toList())
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("task_editor_create")
                )
            }
        }
    }
}
