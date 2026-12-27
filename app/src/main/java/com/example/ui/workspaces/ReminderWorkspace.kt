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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.shareTextContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("rem_title_input"))
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") }, minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Text("Notify In", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "1m", 15 to "15m", 60 to "1h", 1440 to "1d").forEach { (mins, label) ->
                FilterChip(selected = delayMinutes == mins, onClick = { delayMinutes = mins }, label = { Text(label) })
            }
        }
        GradientPrimaryButton(
            text = "Schedule Device Notification",
            leadingIcon = Icons.Outlined.NotificationsActive,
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
            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Share as Team Calendar (.ICS)") }

        if (reminders.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Scheduled Reminders (${reminders.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    reminders.forEachIndexed { idx, r ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(fmt.format(Date(r.triggerAtMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                ReminderSchedulerEngine.cancelReminder(context, r.id)
                                reminders = ReminderSchedulerEngine.listReminders(context)
                                onToast("Reminder canceled")
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Cancel reminder")
                            }
                        }
                        if (idx < reminders.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
