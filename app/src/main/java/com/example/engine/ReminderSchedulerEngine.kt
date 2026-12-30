package com.example.engine

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.example.MainActivity
import org.json.JSONArray
import org.json.JSONObject

data class LocalReminderItem(
    val id: Int,
    val title: String,
    val note: String,
    val triggerAtMs: Long
)

class ToolVerseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "ToolVerse Reminder"
        val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
        val id = intent.getIntExtra(EXTRA_ID, 1)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ToolVerse Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled local reminders from ToolVerse"
            }
            nm.createNotificationChannel(channel)
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context, id, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(note.ifBlank { "Scheduled ToolVerse alert" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()
        try {
            nm.notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked after scheduling; avoid crashing the broadcast receiver.
        }
    }

    companion object {
        const val CHANNEL_ID = "toolverse_reminders"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_NOTE = "extra_note"
        const val EXTRA_ID = "extra_id"
    }
}

object ReminderSchedulerEngine {
    private const val PREFS = "toolverse_reminders_prefs"
    private const val KEY_LIST = "items"

    fun listReminders(context: Context): List<LocalReminderItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LIST, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val now = System.currentTimeMillis()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optLong("triggerAtMs", 0L)
            if (t <= now - 86_400_000L) null else LocalReminderItem(
                id = o.optInt("id"),
                title = o.optString("title"),
                note = o.optString("note"),
                triggerAtMs = t
            )
        }.sortedBy { it.triggerAtMs }
    }

    private fun saveReminders(context: Context, items: List<LocalReminderItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("note", it.note)
                put("triggerAtMs", it.triggerAtMs)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_LIST, arr.toString()) }
    }

    fun scheduleReminder(context: Context, title: String, note: String, delayMinutes: Int): Result<LocalReminderItem> = runCatching {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Enter a reminder title." }
        val id = (System.currentTimeMillis() % 1_000_000L).toInt()
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 10080) * 60_000L
        val intent = Intent(context, ToolVerseReminderReceiver::class.java).apply {
            putExtra(ToolVerseReminderReceiver.EXTRA_ID, id)
            putExtra(ToolVerseReminderReceiver.EXTRA_TITLE, clean)
            putExtra(ToolVerseReminderReceiver.EXTRA_NOTE, note.trim())
        }
        val pi = PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        val item = LocalReminderItem(id, clean, note.trim(), triggerAt)
        saveReminders(context, listReminders(context) + item)
        item
    }

    fun cancelReminder(context: Context, id: Int) {
        val intent = Intent(context, ToolVerseReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
        saveReminders(context, listReminders(context).filterNot { it.id == id })
    }
}
