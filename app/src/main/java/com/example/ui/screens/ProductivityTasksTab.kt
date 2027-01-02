package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.firebase.TaskSubtaskCodec
import com.example.firebase.TodoItemRecord
import com.example.ui.components.AnalyticsCard
import com.example.ui.components.BarMetricItem
import com.example.ui.components.ChartSlice
import com.example.ui.components.DonutBreakdownChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HorizontalProgressBars
import com.example.ui.components.shareTextContent
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import java.util.Locale

private enum class TaskSmartView(val label: String) {
    ALL("All"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    HIGH("High"),
    DONE("Done")
}

private enum class TaskSortMode(val label: String) {
    PRIORITY("Priority"),
    DUE_DATE("Due Date"),
    NEWEST("Newest")
}

@Composable
fun TodosTab(
    todos: List<TodoItemRecord>,
    showCreateSheet: Boolean,
    onOpenCreateSheet: () -> Unit,
    onDismissCreateSheet: () -> Unit,
    onAddTodo: (title: String, priority: String, dueDate: String, category: String, notes: String, subtasksJson: String) -> Unit,
    onToggleTodo: (TodoItemRecord) -> Unit,
    onUpdateTodo: (id: String, title: String, priority: String, dueDate: String, category: String, notes: String, subtasksJson: String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val todayKey = remember { todayDateKey() }

    var quickTitle by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var smartView by remember { mutableStateOf(TaskSmartView.ALL) }
    var selectedCategory by remember { mutableStateOf("All") }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(TaskSortMode.PRIORITY) }
    var showAnalytics by remember { mutableStateOf(false) }
    var completedExpanded by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoItemRecord?>(null) }
    var pendingRemindTask by remember { mutableStateOf<TodoItemRecord?>(null) }

    fun shareTask(task: TodoItemRecord) {
        val subs = TaskSubtaskCodec.decode(task.subtasksJson)
        val body = buildString {
            appendLine(task.title)
            appendLine("Priority: ${taskPriorityLabel(task.priority)} | Category: ${task.category.ifBlank { "General" }}")
            if (task.dueDate.isNotBlank()) appendLine("Due: ${formatFriendlyDueDate(task.dueDate, todayKey)}")
            if (task.notes.isNotBlank()) {
                appendLine()
                appendLine(task.notes)
            }
            if (subs.isNotEmpty()) {
                appendLine()
                appendLine("Checklist:")
                subs.forEach { appendLine("${if (it.done) "[x]" else "[ ]"} ${it.title}") }
            }
        }.trim()
        shareTextContent(context, task.title, body)
    }

    fun duplicateTask(task: TodoItemRecord) {
        val resetSubtasks = TaskSubtaskCodec.decode(task.subtasksJson).map { it.copy(done = false) }
        onAddTodo(
            "${task.title} (Copy)",
            task.priority,
            task.dueDate,
            task.category.ifBlank { "General" },
            task.notes,
            TaskSubtaskCodec.encode(resetSubtasks)
        )
    }

    fun scheduleQuickReminderFor(task: TodoItemRecord) {
        ReminderSchedulerEngine.scheduleReminder(
            context = context,
            title = task.title,
            note = task.notes.ifBlank {
                if (task.dueDate.isNotBlank()) "Due: ${formatFriendlyDueDate(task.dueDate, todayKey)}" else "ToolVerse task reminder"
            },
            delayMinutes = 60
        ).onSuccess {
            onToast("Reminder set for 1 hour: ${task.title}")
        }.onFailure {
            onToast(it.message ?: "Could not set reminder.")
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val task = pendingRemindTask
        pendingRemindTask = null
        if (granted && task != null) {
            scheduleQuickReminderFor(task)
        } else if (!granted) {
            onToast("Enable notifications to receive task reminders.")
        }
    }

    fun requestRemindInHour(task: TodoItemRecord) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) {
                pendingRemindTask = task
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        scheduleQuickReminderFor(task)
    }

    // Derived metrics
    val totalCount = todos.size
    val doneCount = remember(todos) { todos.count { it.completed } }
    val activeCount = totalCount - doneCount
    val doneRatioTarget = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f
    val doneRatio by animateFloatAsState(
        targetValue = doneRatioTarget,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "task_progress"
    )
    val overdueCount = remember(todos, todayKey) {
        todos.count { !it.completed && it.dueDate.isNotBlank() && it.dueDate < todayKey }
    }
    val todayDueCount = remember(todos, todayKey) {
        todos.count { !it.completed && it.dueDate == todayKey }
    }
    val upcomingCount = remember(todos, todayKey) {
        todos.count { !it.completed && it.dueDate.isNotBlank() && it.dueDate > todayKey }
    }
    val highActiveCount = remember(todos) {
        todos.count { !it.completed && it.priority.equals("HIGH", true) }
    }
    val mediumActiveCount = remember(todos) {
        todos.count { !it.completed && it.priority.equals("MEDIUM", true) }
    }
    val lowActiveCount = remember(todos) {
        todos.count { !it.completed && it.priority.equals("LOW", true) }
    }

    val categoryCounts = remember(todos) {
        todos.filter { !it.completed }
            .groupingBy { it.category.ifBlank { "General" } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }

    fun priorityRank(p: String): Int = when (p.uppercase(Locale.US)) {
        "HIGH" -> 0
        "MEDIUM" -> 1
        else -> 2
    }

    val comparator = remember(sortMode) {
        when (sortMode) {
            TaskSortMode.PRIORITY -> compareBy<TodoItemRecord>({ priorityRank(it.priority) }, { it.dueDate.ifBlank { "9999-99-99" } })
            TaskSortMode.DUE_DATE -> compareBy<TodoItemRecord>({ it.dueDate.ifBlank { "9999-99-99" } }, { priorityRank(it.priority) })
            TaskSortMode.NEWEST -> compareByDescending<TodoItemRecord> { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    val filteredTodos = remember(todos, smartView, selectedCategory, searchQuery, sortMode, todayKey) {
        val q = searchQuery.trim().lowercase(Locale.US)
        todos.filter { item ->
            val viewMatch = when (smartView) {
                TaskSmartView.ALL -> true
                TaskSmartView.TODAY -> !item.completed && item.dueDate == todayKey
                TaskSmartView.UPCOMING -> !item.completed && item.dueDate.isNotBlank() && item.dueDate > todayKey
                TaskSmartView.OVERDUE -> !item.completed && item.dueDate.isNotBlank() && item.dueDate < todayKey
                TaskSmartView.HIGH -> !item.completed && item.priority.equals("HIGH", true)
                TaskSmartView.DONE -> item.completed
            }
            val catMatch = selectedCategory == "All" || item.category.ifBlank { "General" } == selectedCategory
            val qMatch = q.isEmpty() ||
                item.title.lowercase(Locale.US).contains(q) ||
                item.notes.lowercase(Locale.US).contains(q) ||
                item.category.lowercase(Locale.US).contains(q)
            viewMatch && catMatch && qMatch
        }.sortedWith(comparator)
    }

    val activeFiltered = remember(filteredTodos) { filteredTodos.filter { !it.completed } }
    val doneFiltered = remember(filteredTodos) { filteredTodos.filter { it.completed } }

    // Grouped sections for ALL view
    val overdueGroup = remember(activeFiltered, todayKey) {
        activeFiltered.filter { it.dueDate.isNotBlank() && it.dueDate < todayKey }
    }
    val todayGroup = remember(activeFiltered, todayKey) {
        activeFiltered.filter { it.dueDate == todayKey }
    }
    val upcomingGroup = remember(activeFiltered, todayKey) {
        activeFiltered.filter { it.dueDate.isNotBlank() && it.dueDate > todayKey }
    }
    val inboxGroup = remember(activeFiltered) {
        activeFiltered.filter { it.dueDate.isBlank() }
    }

    if (showCreateSheet) {
        TaskEditorSheet(
            editingTask = null,
            defaultCategory = if (selectedCategory != "All") selectedCategory else "General",
            defaultDueDate = if (smartView == TaskSmartView.TODAY) todayKey else "",
            onDismiss = onDismissCreateSheet,
            onSave = { title, priority, dueDate, category, notes, subtasksJson ->
                onAddTodo(title, priority, dueDate, category, notes, subtasksJson)
            },
            onToast = onToast
        )
    }

    editingTask?.let { task ->
        TaskEditorSheet(
            editingTask = task,
            onDismiss = { editingTask = null },
            onSave = { title, priority, dueDate, category, notes, subtasksJson ->
                onUpdateTodo(task.id, title, priority, dueDate, category, notes, subtasksJson)
            },
            onDuplicate = ::duplicateTask,
            onShare = ::shareTask,
            onDelete = onDeleteTodo,
            onToast = onToast
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Compact Daily Progress Strip + Analytics toggle
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (totalCount == 0) "Ready to plan" else "$doneCount of $totalCount completed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (overdueCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TvError.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = TvError, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = "$overdueCount overdue",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TvError,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = when {
                                    totalCount == 0 -> "Add a task below to start your day."
                                    activeCount == 0 -> "All caught up! Great momentum."
                                    todayDueCount > 0 -> "$todayDueCount due today • $activeCount open"
                                    else -> "$activeCount active task${if (activeCount == 1) "" else "s"} remaining"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showAnalytics) TvPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (showAnalytics) TvPrimary.copy(alpha = 0.5f) else Color.Transparent
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showAnalytics = !showAnalytics }
                                .testTag("task_stats_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.BarChart,
                                    contentDescription = "Toggle analytics",
                                    tint = if (showAnalytics) TvPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Stats",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showAnalytics) TvPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { doneRatio },
                        color = if (doneCount == totalCount && totalCount > 0) TvSuccess else TvPrimary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }
            }
        }

        // Expandable Analytics Panel
        item {
            AnimatedVisibility(
                visible = showAnalytics && todos.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val pct = if (totalCount > 0) (doneCount * 100 / totalCount) else 0
                AnalyticsCard(
                    title = "Task Insights",
                    subtitle = "$highActiveCount high priority • $overdueCount overdue"
                ) {
                    DonutBreakdownChart(
                        slices = listOf(
                            ChartSlice("Completed", doneCount.toDouble(), TvSuccess, "$doneCount done"),
                            ChartSlice("Active", activeCount.toDouble(), TvPrimary, "$activeCount open")
                        ),
                        centerValue = "$pct%",
                        centerLabel = "Done",
                        chartSize = 112.dp,
                        strokeWidth = 14.dp
                    )
                    if (activeCount > 0) {
                        HorizontalProgressBars(
                            items = listOf(
                                BarMetricItem("High Priority", highActiveCount.toDouble(), "$highActiveCount", TvError, activeCount.toDouble()),
                                BarMetricItem("Medium Priority", mediumActiveCount.toDouble(), "$mediumActiveCount", TvWarning, activeCount.toDouble()),
                                BarMetricItem("Low Priority", lowActiveCount.toDouble(), "$lowActiveCount", TvSuccess, activeCount.toDouble())
                            ),
                            barHeight = 7.dp
                        )
                    }
                    if (categoryCounts.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Text(
                            text = "Open by Category",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalProgressBars(
                            items = categoryCounts.take(4).mapIndexed { i, (cat, count) ->
                                val col = when (i % 4) {
                                    0 -> TvPrimary
                                    1 -> TvSecondary
                                    2 -> TvSuccess
                                    else -> TvWarning
                                }
                                BarMetricItem(cat, count.toDouble(), "$count", col, activeCount.coerceAtLeast(1).toDouble())
                            },
                            barHeight = 6.dp
                        )
                    }
                }
            }
        }

        // 2. Instant Inline Quick-Add Row
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        placeholder = { Text("Quick add a task...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val clean = quickTitle.trim()
                            if (clean.isNotEmpty()) {
                                val defDue = if (smartView == TaskSmartView.TODAY) todayKey else ""
                                val defCat = if (selectedCategory != "All") selectedCategory else "General"
                                onAddTodo(clean, "MEDIUM", defDue, defCat, "", "")
                                quickTitle = ""
                            }
                        }),
                        modifier = Modifier.weight(1f).testTag("todo_quick_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (quickTitle.isNotBlank()) TvPrimary else TvPrimary.copy(alpha = 0.14f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val clean = quickTitle.trim()
                                if (clean.isNotEmpty()) {
                                    val defDue = if (smartView == TaskSmartView.TODAY) todayKey else ""
                                    val defCat = if (selectedCategory != "All") selectedCategory else "General"
                                    onAddTodo(clean, "MEDIUM", defDue, defCat, "", "")
                                    quickTitle = ""
                                } else {
                                    onOpenCreateSheet()
                                }
                            },
                            modifier = Modifier.testTag("add_todo_btn")
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "Add task",
                                tint = if (quickTitle.isNotBlank()) Color.White else TvPrimary
                            )
                        }
                    }
                }
            }
        }

        // 3. Smart View Filter Pills with live counts
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val viewCounts = mapOf(
                    TaskSmartView.ALL to activeCount,
                    TaskSmartView.TODAY to todayDueCount,
                    TaskSmartView.UPCOMING to upcomingCount,
                    TaskSmartView.OVERDUE to overdueCount,
                    TaskSmartView.HIGH to highActiveCount,
                    TaskSmartView.DONE to doneCount
                )
                items(TaskSmartView.entries) { view ->
                    val count = viewCounts[view] ?: 0
                    val isAlert = view == TaskSmartView.OVERDUE && count > 0
                    FilterChip(
                        selected = smartView == view,
                        onClick = { smartView = view },
                        label = {
                            Text(
                                text = if (count > 0) "${view.label} ($count)" else view.label,
                                fontWeight = if (smartView == view) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = if (isAlert && smartView != view) {
                            FilterChipDefaults.filterChipColors(
                                labelColor = TvError,
                                containerColor = TvError.copy(alpha = 0.08f)
                            )
                        } else FilterChipDefaults.filterChipColors(),
                        modifier = Modifier.testTag("task_view_${view.name.lowercase(Locale.US)}")
                    )
                }
            }
        }

        // 4. Compact Toolbar (Category dropdown, Sort toggle, Search toggle, Clear Done)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCategory != "All") TvSecondary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { categoryMenuOpen = true }
                            .testTag("task_category_filter")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = null,
                                tint = if (selectedCategory != "All") TvSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = selectedCategory,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedCategory != "All") TvSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    DropdownMenu(expanded = categoryMenuOpen, onDismissRequest = { categoryMenuOpen = false }) {
                        (listOf("All") + TaskCategories).forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal) },
                                onClick = { selectedCategory = cat; categoryMenuOpen = false }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val entries = TaskSortMode.entries
                            sortMode = entries[(entries.indexOf(sortMode) + 1) % entries.size]
                        }
                        .testTag("task_sort_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Cycle sort order",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = sortMode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (doneCount > 0) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("clear_done_tasks_btn")
                    ) {
                        Text("Clear Done", color = TvError, style = MaterialTheme.typography.labelMedium)
                    }
                }

                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    },
                    modifier = Modifier.testTag("task_search_toggle")
                ) {
                    Icon(
                        if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = if (searchExpanded) "Close search" else "Search tasks",
                        tint = if (searchExpanded || searchQuery.isNotBlank()) TvPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Expandable search bar
        item {
            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search title, notes, or category...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("task_search_input")
                )
            }
        }

        // 5. Task List Content (Empty / Filtered / Grouped)
        if (filteredTodos.isEmpty()) {
            item {
                val (emptyTitle, emptyMsg) = when {
                    todos.isEmpty() -> "No tasks yet" to "Use Quick Add above or tap + New Task to create your first checklist."
                    smartView == TaskSmartView.OVERDUE -> "No overdue tasks" to "Everything with a due date is right on track!"
                    smartView == TaskSmartView.TODAY -> "Clear schedule today" to "No tasks are due today. Tap + New Task to plan ahead."
                    smartView == TaskSmartView.DONE -> "Nothing completed yet" to "Check off tasks to see your completed progress here."
                    else -> "No matching tasks" to "Try switching filters or clearing your search query."
                }
                EmptyStateCard(emptyTitle, emptyMsg, icon = Icons.Outlined.TaskAlt)
            }
        } else if (smartView == TaskSmartView.DONE) {
            items(doneFiltered, key = { it.id }) { task ->
                ModernTaskCard(
                    task = task,
                    todayKey = todayKey,
                    onToggle = { onToggleTodo(task) },
                    onEdit = { editingTask = task },
                    onRemind = { requestRemindInHour(task) },
                    onDuplicate = { duplicateTask(task) },
                    onShare = { shareTask(task) },
                    onDelete = { onDeleteTodo(task.id) }
                )
            }
        } else if (smartView == TaskSmartView.ALL) {
            // Smart grouped sections
            if (overdueGroup.isNotEmpty()) {
                item { TaskSectionHeader("Overdue", overdueGroup.size, TvError) }
                items(overdueGroup, key = { it.id }) { task ->
                    ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
                }
            }
            if (todayGroup.isNotEmpty()) {
                item { TaskSectionHeader("Today", todayGroup.size, TvPrimary) }
                items(todayGroup, key = { it.id }) { task ->
                    ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
                }
            }
            if (upcomingGroup.isNotEmpty()) {
                item { TaskSectionHeader("Upcoming", upcomingGroup.size, TvSecondary) }
                items(upcomingGroup, key = { it.id }) { task ->
                    ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
                }
            }
            if (inboxGroup.isNotEmpty()) {
                val showHeader = overdueGroup.isNotEmpty() || todayGroup.isNotEmpty() || upcomingGroup.isNotEmpty()
                if (showHeader) {
                    item { TaskSectionHeader("Inbox / Any Time", inboxGroup.size, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(inboxGroup, key = { it.id }) { task ->
                    ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
                }
            }
            if (doneFiltered.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { completedExpanded = !completedExpanded }
                            .testTag("completed_section_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = TvSuccess, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Completed (${doneFiltered.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                if (completedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (completedExpanded) "Collapse completed" else "Expand completed",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (completedExpanded) {
                    items(doneFiltered, key = { it.id }) { task ->
                        ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
                    }
                }
            }
        } else {
            items(activeFiltered, key = { it.id }) { task ->
                ModernTaskCard(task, todayKey, { onToggleTodo(task) }, { editingTask = task }, { requestRemindInHour(task) }, { duplicateTask(task) }, { shareTask(task) }, { onDeleteTodo(task.id) })
            }
        }
    }
}

@Composable
private fun TaskSectionHeader(title: String, count: Int, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModernTaskCard(
    task: TodoItemRecord,
    todayKey: String,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onRemind: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = taskPriorityColor(task.priority)
    val isOverdue = !task.completed && task.dueDate.isNotBlank() && task.dueDate < todayKey
    val isDueToday = !task.completed && task.dueDate == todayKey
    val subtasks = remember(task.subtasksJson) { TaskSubtaskCodec.decode(task.subtasksJson) }
    val subtasksDone = remember(subtasks) { subtasks.count { it.done } }
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (task.completed) MaterialTheme.colorScheme.surface.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) TvError.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (task.completed) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Dynamic-height left priority stripe
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (task.completed) TvSuccess.copy(alpha = 0.55f) else priorityColor)
            )

            // Circular check toggle with 48dp touch target
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .testTag("task_toggle_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (task.completed) TvSuccess else Color.Transparent,
                    border = BorderStroke(
                        width = 2.dp,
                        color = if (task.completed) TvSuccess else priorityColor
                    ),
                    modifier = Modifier.size(22.dp)
                ) {
                    if (task.completed) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = "Completed",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Text & meta pills
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Category pill
                    TaskMetaBadge(
                        text = task.category.ifBlank { "General" },
                        color = TvSecondary
                    )

                    // Priority pill (only when not completed)
                    if (!task.completed) {
                        TaskMetaBadge(
                            text = taskPriorityLabel(task.priority),
                            color = priorityColor
                        )
                    }

                    // Due date badge
                    if (task.dueDate.isNotBlank()) {
                        val dueColor = when {
                            isOverdue -> TvError
                            isDueToday -> TvPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val dueText = if (isOverdue) {
                            "Overdue • ${formatFriendlyDueDate(task.dueDate, todayKey)}"
                        } else {
                            formatFriendlyDueDate(task.dueDate, todayKey)
                        }
                        TaskMetaBadge(
                            text = dueText,
                            color = dueColor,
                            icon = Icons.Outlined.CalendarMonth
                        )
                    }

                    // Subtask progress badge
                    if (subtasks.isNotEmpty()) {
                        TaskMetaBadge(
                            text = "$subtasksDone/${subtasks.size}",
                            color = if (subtasksDone == subtasks.size) TvSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.Outlined.Checklist
                        )
                    }
                }
            }

            // Single clean overflow menu (48dp touch target)
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("task_menu_${task.id}")
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "More task actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    if (!task.completed) {
                        DropdownMenuItem(
                            text = { Text("Remind in 1h") },
                            leadingIcon = { Icon(Icons.Outlined.Alarm, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = { menuOpen = false; onRemind() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onShare() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete", color = TvError) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = TvError, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskMetaBadge(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.11f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
