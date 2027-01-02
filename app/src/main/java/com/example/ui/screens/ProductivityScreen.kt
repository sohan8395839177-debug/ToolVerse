package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.firebase.HabitRecord
import com.example.firebase.ProductivityNoteRecord
import com.example.firebase.SavedReportRecord
import com.example.firebase.TodoItemRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning

private data class ProductivityTabItem(
    val label: String,
    val icon: ImageVector,
    val count: Int? = null
)

@Composable
fun ProductivityScreen(
    notes: List<ProductivityNoteRecord>,
    todos: List<TodoItemRecord>,
    habits: List<HabitRecord>,
    savedReports: List<SavedReportRecord>,
    onAddNote: (String, String) -> Unit,
    onUpdateNote: (id: String, title: String, body: String) -> Unit,
    onToggleNotePin: (ProductivityNoteRecord) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddTodo: (title: String, priority: String, dueDate: String, category: String, notes: String, subtasksJson: String) -> Unit,
    onToggleTodo: (TodoItemRecord) -> Unit,
    onUpdateTodo: (id: String, title: String, priority: String, dueDate: String, category: String, notes: String, subtasksJson: String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onClearCompletedTodos: () -> Unit,
    onAddHabit: (String) -> Unit,
    onUpdateHabitName: (String, String) -> Unit,
    onCheckInHabit: (HabitRecord) -> Unit,
    onUndoHabitCheckIn: (HabitRecord) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onDeleteReport: (String) -> Unit,
    initialTab: Int = 1,
    onToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var showCreateTaskSheet by remember { mutableStateOf(false) }
    var showCreateNoteSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab.coerceIn(0, 4)
    }

    val activeTasks = remember(todos) { todos.filter { !it.completed } }
    val todayKey = remember { todayDateKey() }
    val habitsDoneToday = remember(habits, todayKey) { habits.count { it.lastCompletedDate == todayKey } }
    val habitsRemaining = (habits.size - habitsDoneToday).coerceAtLeast(0)

    // Preserve exact indices: 0=Notes, 1=Tasks, 2=Habits, 3=Focus, 4=Reports
    val tabs = remember(notes.size, activeTasks.size, habitsRemaining, savedReports.size) {
        listOf(
            ProductivityTabItem("Notes", Icons.Outlined.NoteAlt, notes.size.takeIf { it > 0 }),
            ProductivityTabItem("Tasks", Icons.Outlined.CheckCircle, activeTasks.size.takeIf { it > 0 }),
            ProductivityTabItem("Habits", Icons.Outlined.LocalFireDepartment, habitsRemaining.takeIf { it > 0 }),
            ProductivityTabItem("Focus", Icons.Outlined.Timer, null),
            ProductivityTabItem("Reports", Icons.Outlined.Description, savedReports.size.takeIf { it > 0 })
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact modern header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Notes"
                            1 -> "Tasks"
                            2 -> "Habits"
                            3 -> "Focus Timer"
                            else -> "Saved Reports"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when (selectedTab) {
                            0 -> "${notes.size} note${if (notes.size == 1) "" else "s"} • Tap any card to edit"
                            1 -> "${activeTasks.size} open • ${todos.size - activeTasks.size} done"
                            2 -> "$habitsDoneToday of ${habits.size} checked in today"
                            3 -> "Deep work sprints linked to your tasks"
                            else -> "${savedReports.size} saved calculator & AI reports"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedTab == 1 && activeTasks.isNotEmpty()) {
                    val donePct = if (todos.isNotEmpty()) ((todos.size - activeTasks.size) * 100 / todos.size) else 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (donePct == 100) TvSuccess.copy(alpha = 0.14f) else TvPrimary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "$donePct%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (donePct == 100) TvSuccess else TvPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Modern pill tab bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                itemsIndexed(tabs) { idx, tab ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) TvPrimary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) TvPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedTab = idx }
                            .testTag("prod_tab_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = null,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            if (tab.count != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${tab.count}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active tab body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> NotesTab(
                        notes = notes,
                        showCreateSheet = showCreateNoteSheet,
                        onDismissCreateSheet = { showCreateNoteSheet = false },
                        onAddNote = onAddNote,
                        onUpdateNote = onUpdateNote,
                        onTogglePin = onToggleNotePin,
                        onDelete = onDeleteNote,
                        onToast = onToast
                    )
                    1 -> TodosTab(
                        todos = todos,
                        showCreateSheet = showCreateTaskSheet,
                        onOpenCreateSheet = { showCreateTaskSheet = true },
                        onDismissCreateSheet = { showCreateTaskSheet = false },
                        onAddTodo = onAddTodo,
                        onToggleTodo = onToggleTodo,
                        onUpdateTodo = onUpdateTodo,
                        onDeleteTodo = onDeleteTodo,
                        onClearCompleted = onClearCompletedTodos,
                        onToast = onToast
                    )
                    2 -> HabitsTab(
                        habits = habits,
                        onAddHabit = onAddHabit,
                        onUpdateHabitName = onUpdateHabitName,
                        onCheckIn = onCheckInHabit,
                        onUndoCheckIn = onUndoHabitCheckIn,
                        onDelete = onDeleteHabit
                    )
                    3 -> FocusTimerTab(
                        activeTasks = activeTasks,
                        onCompleteTask = { task ->
                            if (!task.completed) onToggleTodo(task)
                            onToast("Completed: ${task.title}")
                        }
                    )
                    else -> ReportsTab(savedReports, onDeleteReport, onToast)
                }
            }
        }

        // Context-aware Floating Action Button on Tasks & Notes tabs
        if (selectedTab == 1) {
            ExtendedFloatingActionButton(
                onClick = { showCreateTaskSheet = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("New Task", fontWeight = FontWeight.SemiBold) },
                containerColor = TvPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("fab_new_task")
            )
        } else if (selectedTab == 0) {
            ExtendedFloatingActionButton(
                onClick = { showCreateNoteSheet = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("New Note", fontWeight = FontWeight.SemiBold) },
                containerColor = TvPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("fab_new_note")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    editingNote: ProductivityNoteRecord?,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingNote?.id) { mutableStateOf(editingNote?.title.orEmpty()) }
    var body by remember(editingNote?.id) { mutableStateOf(editingNote?.body.orEmpty()) }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (editingNote == null) "New Note" else "Edit Note",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close note editor")
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_title_input")
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Write note...") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_body_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (editingNote != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(editingNote.id); onDismiss() },
                        modifier = Modifier.testTag("note_editor_delete")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = TvError)
                    }
                }
                GradientPrimaryButton(
                    text = if (editingNote == null) "Save Note" else "Update Note",
                    leadingIcon = if (editingNote == null) Icons.Outlined.Add else null,
                    enabled = title.isNotBlank() || body.isNotBlank(),
                    cornerRadius = 14.dp,
                    onClick = {
                        onSave(title.trim().ifBlank { "Untitled Note" }, body.trim())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("add_note_btn")
                )
            }
        }
    }
}

@Composable
private fun NotesTab(
    notes: List<ProductivityNoteRecord>,
    showCreateSheet: Boolean,
    onDismissCreateSheet: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onUpdateNote: (id: String, title: String, body: String) -> Unit,
    onTogglePin: (ProductivityNoteRecord) -> Unit,
    onDelete: (String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<ProductivityNoteRecord?>(null) }

    val filtered = remember(notes, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) notes else notes.filter {
            it.title.lowercase().contains(q) || it.body.lowercase().contains(q)
        }
    }
    val pinned = remember(filtered) { filtered.filter { it.pinned } }
    val others = remember(filtered) { filtered.filterNot { it.pinned } }

    if (showCreateSheet) {
        NoteEditorSheet(
            editingNote = null,
            onDismiss = onDismissCreateSheet,
            onSave = { title, body -> onAddNote(title, body) }
        )
    }

    editingNote?.let { note ->
        NoteEditorSheet(
            editingNote = note,
            onDismiss = { editingNote = null },
            onSave = { title, body -> onUpdateNote(note.id, title, body) },
            onDelete = onDelete
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (notes.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search notes...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("note_search_input")
                )
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    if (notes.isEmpty()) "No notes yet" else "No matching notes",
                    if (notes.isEmpty()) "Tap + New Note to capture ideas, checklists, or meeting summaries." else "Try a different search term.",
                    icon = Icons.Outlined.NoteAlt
                )
            }
        } else {
            if (pinned.isNotEmpty()) {
                item {
                    Text(
                        "Pinned",
                        style = MaterialTheme.typography.labelLarge,
                        color = TvPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }
                items(pinned, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        onEdit = { editingNote = note },
                        onTogglePin = onTogglePin,
                        onDelete = onDelete,
                        onShare = { shareTextContent(context, note.title, "${note.title}\n\n${note.body}") },
                        onCopy = {
                            copyToClipboard(context, note.title, note.body.ifBlank { note.title })
                            onToast("Copied note")
                        }
                    )
                }
            }
            if (others.isNotEmpty()) {
                if (pinned.isNotEmpty()) {
                    item {
                        Text(
                            "All Notes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }
                }
                items(others, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        onEdit = { editingNote = note },
                        onTogglePin = onTogglePin,
                        onDelete = onDelete,
                        onShare = { shareTextContent(context, note.title, "${note.title}\n\n${note.body}") },
                        onCopy = {
                            copyToClipboard(context, note.title, note.body.ifBlank { note.title })
                            onToast("Copied note")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: ProductivityNoteRecord,
    onEdit: () -> Unit,
    onTogglePin: (ProductivityNoteRecord) -> Unit,
    onDelete: (String) -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    val words = remember(note.body) {
        if (note.body.isBlank()) 0 else note.body.trim().split(Regex("\\s+")).size
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (note.pinned) TvPrimary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    note.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onTogglePin(note) }) {
                    Icon(Icons.Outlined.PushPin, contentDescription = "Pin note", tint = if (note.pinned) TvPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy note", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share note", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onDelete(note.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = TvError, modifier = Modifier.size(18.dp))
                }
            }
            if (note.body.isNotBlank()) {
                Text(
                    note.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Text(
                "$words words",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun ReportsTab(
    reports: List<SavedReportRecord>,
    onDelete: (String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(reports, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) reports else reports.filter {
            it.title.lowercase().contains(q) || it.toolName.lowercase().contains(q) || it.summary.lowercase().contains(q)
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (reports.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search saved reports...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("report_search_input")
                )
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (reports.isEmpty()) "No saved reports" else "No matching reports",
                    message = if (reports.isEmpty()) "Save results from Mortgage, Tax, Loan, or AI tools to review and share them anytime."
                    else "Try a different search keyword.",
                    icon = Icons.Outlined.Description
                )
            }
        } else {
            items(filtered, key = { it.id }) { report ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(report.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(report.toolName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                copyToClipboard(context, report.title, report.payloadText.ifBlank { report.summary })
                                onToast("Copied report")
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy report", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { shareTextContent(context, report.title, report.payloadText.ifBlank { report.summary }) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share report", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(report.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete report", tint = TvError, modifier = Modifier.size(18.dp))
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
