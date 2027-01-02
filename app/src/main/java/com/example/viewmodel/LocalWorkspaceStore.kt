package com.example.viewmodel

import android.content.Context
import androidx.core.content.edit
import com.example.firebase.FavoriteToolRecord
import com.example.firebase.HabitRecord
import com.example.firebase.ProductivityNoteRecord
import com.example.firebase.RecentToolRecord
import com.example.firebase.SavedReportRecord
import com.example.firebase.TodoItemRecord
import com.example.firebase.ToolNotificationRecord
import com.example.firebase.UserProfileRecord
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject

/**
 * On-device persistence for ToolVerse when running without sign-in.
 * Keeps all user-created workspace items strictly local without calling Firestore.
 */
class LocalWorkspaceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(): UserProfileRecord = try {
        val raw = prefs.getString(KEY_PROFILE, null)
        if (raw.isNullOrBlank()) {
            defaultProfile()
        } else {
            val obj = JSONObject(raw)
            UserProfileRecord(
                id = "main",
                userId = GUEST_UID,
                displayName = obj.optString("displayName", "ToolVerse User"),
                email = obj.optString("email", "").ifBlank { null },
                photoUrl = if (obj.has("photoUrl")) obj.optString("photoUrl", "") else null,
                phone = obj.optString("phone", ""),
                location = obj.optString("location", ""),
                bio = obj.optString("bio", ""),
                planTier = "FREE",
                darkMode = obj.optBoolean("darkMode", false),
                notifyProcessing = obj.optBoolean("notifyProcessing", true),
                notifyUpdates = obj.optBoolean("notifyUpdates", true),
                notifySecurity = obj.optBoolean("notifySecurity", true)
            )
        }
    } catch (_: Exception) {
        defaultProfile()
    }

    fun saveProfile(profile: UserProfileRecord) {
        val obj = JSONObject()
            .put("displayName", profile.displayName)
            .put("email", profile.email ?: "")
            .put("phone", profile.phone)
            .put("location", profile.location)
            .put("bio", profile.bio)
            .put("darkMode", profile.darkMode)
            .put("notifyProcessing", profile.notifyProcessing)
            .put("notifyUpdates", profile.notifyUpdates)
            .put("notifySecurity", profile.notifySecurity)
        if (profile.photoUrl != null) {
            obj.put("photoUrl", profile.photoUrl)
        }
        prefs.edit { putString(KEY_PROFILE, obj.toString()) }
    }

    fun loadFavorites(): List<FavoriteToolRecord> = parseArray(KEY_FAVORITES) { o ->
        FavoriteToolRecord(
            id = o.optString("toolId"),
            userId = GUEST_UID,
            toolId = o.optString("toolId"),
            toolName = o.optString("toolName"),
            categoryId = o.optString("categoryId")
        )
    }

    fun saveFavorites(list: List<FavoriteToolRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("toolId", it.toolId)
                    .put("toolName", it.toolName)
                    .put("categoryId", it.categoryId)
            )
        }
        prefs.edit { putString(KEY_FAVORITES, arr.toString()) }
    }

    fun loadRecentTools(): List<RecentToolRecord> = parseArray(KEY_RECENTS) { o ->
        val millis = o.optLong("lastUsedMs", 0L)
        RecentToolRecord(
            id = o.optString("toolId"),
            userId = GUEST_UID,
            toolId = o.optString("toolId"),
            toolName = o.optString("toolName"),
            categoryId = o.optString("categoryId"),
            useCount = o.optLong("useCount", 1L),
            lastUsedAt = if (millis > 0L) Timestamp(millis / 1000L, ((millis % 1000L) * 1_000_000L).toInt()) else null
        )
    }

    fun saveRecentTools(list: List<RecentToolRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("toolId", it.toolId)
                    .put("toolName", it.toolName)
                    .put("categoryId", it.categoryId)
                    .put("useCount", it.useCount)
                    .put("lastUsedMs", it.lastUsedAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        prefs.edit { putString(KEY_RECENTS, arr.toString()) }
    }

    fun loadSavedReports(): List<SavedReportRecord> = parseArray(KEY_REPORTS) { o ->
        SavedReportRecord(
            id = o.optString("id"),
            userId = GUEST_UID,
            toolId = o.optString("toolId"),
            toolName = o.optString("toolName"),
            title = o.optString("title"),
            summary = o.optString("summary"),
            payloadText = o.optString("payloadText")
        )
    }

    fun saveReports(list: List<SavedReportRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("toolId", it.toolId)
                    .put("toolName", it.toolName)
                    .put("title", it.title)
                    .put("summary", it.summary)
                    .put("payloadText", it.payloadText)
            )
        }
        prefs.edit { putString(KEY_REPORTS, arr.toString()) }
    }

    fun loadNotifications(): List<ToolNotificationRecord> = parseArray(KEY_NOTIFS) { o ->
        ToolNotificationRecord(
            id = o.optString("id"),
            userId = GUEST_UID,
            title = o.optString("title"),
            message = o.optString("message"),
            kind = o.optString("kind", "NEW_TOOL"),
            readFlag = o.optBoolean("readFlag", false)
        )
    }

    fun saveNotifications(list: List<ToolNotificationRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("message", it.message)
                    .put("kind", it.kind)
                    .put("readFlag", it.readFlag)
            )
        }
        prefs.edit { putString(KEY_NOTIFS, arr.toString()) }
    }

    fun loadNotes(): List<ProductivityNoteRecord> = parseArray(KEY_NOTES) { o ->
        ProductivityNoteRecord(
            id = o.optString("id"),
            userId = GUEST_UID,
            title = o.optString("title"),
            body = o.optString("body"),
            pinned = o.optBoolean("pinned", false)
        )
    }

    fun saveNotes(list: List<ProductivityNoteRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("body", it.body)
                    .put("pinned", it.pinned)
            )
        }
        prefs.edit { putString(KEY_NOTES, arr.toString()) }
    }

    fun loadTodos(): List<TodoItemRecord> = parseArray(KEY_TODOS) { o ->
        TodoItemRecord(
            id = o.optString("id"),
            userId = GUEST_UID,
            title = o.optString("title"),
            completed = o.optBoolean("completed", false),
            priority = o.optString("priority", "MEDIUM"),
            dueDate = o.optString("dueDate", ""),
            category = o.optString("category", "General").ifBlank { "General" },
            notes = o.optString("notes", ""),
            subtasksJson = o.optString("subtasksJson", "")
        )
    }

    fun saveTodos(list: List<TodoItemRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("completed", it.completed)
                    .put("priority", it.priority)
                    .put("dueDate", it.dueDate)
                    .put("category", it.category)
                    .put("notes", it.notes)
                    .put("subtasksJson", it.subtasksJson)
            )
        }
        prefs.edit { putString(KEY_TODOS, arr.toString()) }
    }

    fun loadHabits(): List<HabitRecord> = parseArray(KEY_HABITS) { o ->
        val lastDate = o.optString("lastCompletedDate", "").ifBlank { null }
        HabitRecord(
            id = o.optString("id"),
            userId = GUEST_UID,
            name = o.optString("name"),
            streakDays = o.optLong("streakDays", 0L),
            lastCompletedDate = lastDate
        )
    }

    fun saveHabits(list: List<HabitRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("streakDays", it.streakDays)
                    .put("lastCompletedDate", it.lastCompletedDate ?: "")
            )
        }
        prefs.edit { putString(KEY_HABITS, arr.toString()) }
    }

    fun saveFeedback(category: String, message: String) {
        val arr = try {
            JSONArray(prefs.getString(KEY_FEEDBACK, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        arr.put(
            JSONObject()
                .put("category", category)
                .put("message", message)
                .put("createdMs", System.currentTimeMillis())
        )
        prefs.edit { putString(KEY_FEEDBACK, arr.toString()) }
    }

    private fun <T> parseArray(key: String, mapper: (JSONObject) -> T): List<T> = try {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(mapper(obj))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun defaultProfile() = UserProfileRecord(
        id = "main",
        userId = GUEST_UID,
        displayName = "ToolVerse User",
        planTier = "FREE"
    )

    companion object {
        const val GUEST_UID = "local_guest"
        private const val PREFS_NAME = "toolverse_local_workspace"
        private const val KEY_PROFILE = "profile"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_RECENTS = "recents"
        private const val KEY_REPORTS = "reports"
        private const val KEY_NOTIFS = "notifications"
        private const val KEY_NOTES = "notes"
        private const val KEY_TODOS = "todos"
        private const val KEY_HABITS = "habits"
        private const val KEY_FEEDBACK = "feedback"
    }
}
