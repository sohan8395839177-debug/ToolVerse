package com.example.ui.workspaces

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.engine.LiveNetworkAndIcsEngine
import com.example.engine.ReminderSchedulerEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.shareTextContent
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatCountdown(triggerAtMs: Long): String {
    val diffMin = ((triggerAtMs - System.currentTimeMillis()) / 60_000L)
    return when {
        diffMin <= 0 -> "Due now"
        diffMin < 60 -> "in ${diffMin}m"
        diffMin < 1440 -> "in ${diffMin / 60}h ${diffMin % 60}m"
        else -> "in ${diffMin / 1440}d"
    }
}

@Composable
fun ReminderSchedulerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("Standup / Review") }
    var note by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(15) }
    var reminders by remember { mutableStateOf(ReminderSchedulerEngine.listReminders(context)) }
    val fmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            ReminderSchedulerEngine.scheduleReminder(context, title, note, delayMinutes)
                .onSuccess {
                    reminders = ReminderSchedulerEngine.listReminders(context)
                    onToast("Reminder set for ${fmt.format(Date(it.triggerAtMs))}")
                }
                .onFailure { onToast(it.message ?: "Failed to schedule reminder") }
        } else {
            onToast("Notification permission denied — enable it in Settings to receive alerts.")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rem_title_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Notify In", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(1 to "1m", 15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h", 1440 to "1d")) { (mins, label) ->
                        FilterChip(selected = delayMinutes == mins, onClick = { delayMinutes = mins }, label = { Text(label) })
                    }
                }
                GradientPrimaryButton(
                    text = "Schedule Device Notification",
                    leadingIcon = Icons.Outlined.NotificationsActive,
                    enabled = title.isNotBlank(),
                    onClick = {
                        val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        if (needsPerm) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ReminderSchedulerEngine.scheduleReminder(context, title, note, delayMinutes)
                                .onSuccess {
                                    reminders = ReminderSchedulerEngine.listReminders(context)
                                    onToast("Reminder set for ${fmt.format(Date(it.triggerAtMs))}")
                                }
                                .onFailure { onToast(it.message ?: "Failed to schedule") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("rem_schedule_btn")
                )
                OutlinedButton(
                    onClick = {
                        val trigger = Date(System.currentTimeMillis() + delayMinutes * 60_000L)
                        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(trigger)
                        val t = SimpleDateFormat("HH:mm", Locale.US).format(trigger)
                        LiveNetworkAndIcsEngine.buildIcsContent(title, d, t, 15, "", note)
                            .onSuccess { shareTextContent(context, "$title.ics", it) }
                            .onFailure { onToast(it.message ?: "Failed to build invite") }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share as Calendar (.ICS)")
                }
            }
        }

        if (reminders.isEmpty()) {
            EmptyStateCard(
                title = "No scheduled reminders",
                message = "Set a quick notification above or share a calendar invite with your team.",
                icon = Icons.Outlined.NotificationsActive
            )
        } else {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scheduled Reminders (${reminders.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    reminders.forEachIndexed { idx, r ->
                        val countdown = formatCountdown(r.triggerAtMs)
                        val pillColor = if (countdown == "Due now") TvSuccess else TvPrimary
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fmt.format(Date(r.triggerAtMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Surface(shape = RoundedCornerShape(6.dp), color = pillColor.copy(alpha = 0.14f)) {
                                        Text(countdown, style = MaterialTheme.typography.labelSmall, color = pillColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            IconButton(onClick = {
                                ReminderSchedulerEngine.cancelReminder(context, r.id)
                                reminders = ReminderSchedulerEngine.listReminders(context)
                                onToast("Reminder canceled")
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Cancel reminder", tint = TvError)
                            }
                        }
                        if (idx < reminders.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
