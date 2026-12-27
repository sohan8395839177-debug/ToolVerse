package com.example.ui.screens

import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.HabitRecord
import com.example.firebase.ProductivityNoteRecord
import com.example.firebase.SavedReportRecord
import com.example.firebase.TodoItemRecord
import androidx.compose.ui.draw.shadow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.shareTextContent
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import kotlinx.coroutines.delay

@Composable
fun ProductivityScreen(
    notes: List<ProductivityNoteRecord>,
    todos: List<TodoItemRecord>,
    habits: List<HabitRecord>,
    savedReports: List<SavedReportRecord>,
    onAddNote: (String, String) -> Unit,
    onToggleNotePin: (ProductivityNoteRecord) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddTodo: (String, String) -> Unit,
    onToggleTodo: (TodoItemRecord) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onAddHabit: (String) -> Unit,
    onCheckInHabit: (HabitRecord) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onDeleteReport: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Notes", "Tasks", "Habits", "Focus Timer", "Reports")

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Productivity Hub", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Synced live with your ToolVerse cloud account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("prod_tab_$idx")
                )
            }
        }
        when (selectedTab) {
            0 -> NotesTab(notes, onAddNote, onToggleNotePin, onDeleteNote)
            1 -> TodosTab(todos, onAddTodo, onToggleTodo, onDeleteTodo)
            2 -> HabitsTab(habits, onAddHabit, onCheckInHabit, onDeleteHabit)
            3 -> FocusTimerTab()
            else -> ReportsTab(savedReports, onDeleteReport)
        }
    }
}

@Composable
private fun NotesTab(
    notes: List<ProductivityNoteRecord>,
    onAddNote: (String, String) -> Unit,
    onTogglePin: (ProductivityNoteRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Note title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("note_title_input"))
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Write note...") }, minLines = 2, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("note_body_input"))
                    GradientPrimaryButton(
                        text = "Save Note",
                        leadingIcon = Icons.Outlined.Add,
                        cornerRadius = 12.dp,
                        onClick = { if (title.isNotBlank() || body.isNotBlank()) { onAddNote(title.ifBlank { "Untitled Note" }, body); title = ""; body = "" } },
                        modifier = Modifier.fillMaxWidth().testTag("add_note_btn")
                    )
                }
            }
        }
        if (notes.isEmpty()) {
            item { EmptyStateCard("No notes yet", "Capture ideas, tax reminders, or meeting summaries above.") }
        } else {
            items(notes, key = { it.id }) { note ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, if (note.pinned) TvPrimary else MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(note.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onTogglePin(note) }) {
                                Icon(Icons.Outlined.PushPin, contentDescription = "Pin note", tint = if (note.pinned) TvPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(note.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (note.body.isNotBlank()) {
                            Text(note.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodosTab(
    todos: List<TodoItemRecord>,
    onAddTodo: (String, String) -> Unit,
    onToggleTodo: (TodoItemRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("MEDIUM") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("New task") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("todo_input"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LOW", "MEDIUM", "HIGH").forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                        }
                    }
                    GradientPrimaryButton(
                        text = "Add Task",
                        leadingIcon = Icons.Outlined.Add,
                        cornerRadius = 12.dp,
                        onClick = { if (title.isNotBlank()) { onAddTodo(title.trim(), priority); title = "" } },
                        modifier = Modifier.fillMaxWidth().testTag("add_todo_btn")
                    )
                }
            }
        }
        if (todos.isEmpty()) {
            item { EmptyStateCard("All clear!", "Add tasks to track deadlines and project checklists.") }
        } else {
            items(todos, key = { it.id }) { item ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.completed, onCheckedChange = { onToggleTodo(item) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                                color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(item.priority, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitsTab(
    habits: List<HabitRecord>,
    onAddHabit: (String) -> Unit,
    onCheckIn: (HabitRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("New daily habit") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = { if (name.isNotBlank()) { onAddHabit(name.trim()); name = "" } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) { Text("Add") }
            }
        }
        if (habits.isEmpty()) {
            item { EmptyStateCard("Build streaks", "Track daily habits like hydration, reading, or deep work.") }
        } else {
            items(habits, key = { it.id }) { habit ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.name, style = MaterialTheme.typography.titleSmall)
                            Text("${habit.streakDays} day streak", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onCheckIn(habit) }) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Check in", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDelete(habit.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTimerTab() {
    var modeMinutes by remember { mutableIntStateOf(25) }
    var secondsLeft by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running, secondsLeft) {
        if (running && secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        } else if (secondsLeft == 0) {
            running = false
        }
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15 to "15m", 25 to "25m Focus", 5 to "5m Break").forEach { (m, label) ->
                FilterChip(
                    selected = modeMinutes == m,
                    onClick = { modeMinutes = m; running = false; secondsLeft = m * 60 },
                    label = { Text(label) }
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        Surface(
            modifier = Modifier.size(220.dp),
            shape = RoundedCornerShape(44.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            shadowElevation = 4.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", mins, secs),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(if (running) "Focusing..." else "Ready", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GradientPrimaryButton(
                text = if (running) "Pause" else "Start",
                leadingIcon = if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                onClick = { running = !running },
                cornerRadius = 14.dp,
                modifier = Modifier.width(156.dp).testTag("pomodoro_start_btn")
            )
            OutlinedButton(
                onClick = { running = false; secondsLeft = modeMinutes * 60 },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Reset")
            }
        }
    }
}

@Composable
private fun ReportsTab(reports: List<SavedReportRecord>, onDelete: (String) -> Unit) {
    val context = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (reports.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No saved reports",
                    message = "Save results from Mortgage, Tax, Loan, or AI tools to review and share them anytime.",
                    icon = Icons.Outlined.Description
                )
            }
        } else {
            items(reports, key = { it.id }) { report ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(report.title, style = MaterialTheme.typography.titleSmall)
                                Text(report.toolName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { shareTextContent(context, report.title, report.payloadText.ifBlank { report.summary }) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share report", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(report.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(report.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
