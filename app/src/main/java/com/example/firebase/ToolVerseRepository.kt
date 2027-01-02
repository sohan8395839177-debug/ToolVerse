package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ToolVerseRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.handleListenerError(uid: String, path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeProfile(): Flow<UserProfileRecord?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/main"
        emitAll(
            userDoc(uid).collection("profile").document("main")
                .snapshots()
                .map { it.toObject(UserProfileRecord::class.java) }
                .handleListenerError(uid, path, OperationType.GET)
        )
    }

    suspend fun ensureUserProfile(displayName: String, email: String?, photoUrl: String?): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("profile").document("main")
        val snap = ref.get().await()
        if (!snap.exists()) {
            val data = hashMapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "photoUrl" to photoUrl,
                "planTier" to "FREE",
                "darkMode" to false,
                "notifyProcessing" to true,
                "notifyUpdates" to true,
                "notifySecurity" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(data).await()
            addNotification(
                title = "Welcome to ToolVerse!",
                message = "250 registered tools, US 2025 tax calculators, PDF compression, and Gemini AI Studio are ready.",
                kind = "NEW_TOOL"
            )
        }
    }

    suspend fun updateProfilePreferences(
        darkMode: Boolean? = null,
        notifyProcessing: Boolean? = null,
        notifyUpdates: Boolean? = null,
        notifySecurity: Boolean? = null
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        darkMode?.let { updates["darkMode"] = it }
        notifyProcessing?.let { updates["notifyProcessing"] = it }
        notifyUpdates?.let { updates["notifyUpdates"] = it }
        notifySecurity?.let { updates["notifySecurity"] = it }
        userDoc(uid).collection("profile").document("main").update(updates).await()
    }

    suspend fun updateProfileDetails(
        displayName: String,
        photoUrl: String?,
        phone: String,
        location: String,
        bio: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = displayName.trim().take(60)
        val cleanPhone = phone.trim().take(20)
        val cleanLocation = location.trim().take(80)
        val cleanBio = bio.trim().take(200)
        val ref = userDoc(uid).collection("profile").document("main")
        val snap = ref.get().await()
        if (snap.exists()) {
            val updates = mutableMapOf<String, Any?>(
                "displayName" to cleanName,
                "phone" to cleanPhone,
                "location" to cleanLocation,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoUrl != null) {
                updates["photoUrl"] = photoUrl
            }
            ref.update(updates).await()
        } else {
            val data = hashMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to cleanName,
                "email" to auth.currentUser?.email,
                "photoUrl" to (photoUrl ?: auth.currentUser?.photoUrl?.toString()),
                "phone" to cleanPhone,
                "location" to cleanLocation,
                "bio" to cleanBio,
                "planTier" to "FREE",
                "darkMode" to false,
                "notifyProcessing" to true,
                "notifyUpdates" to true,
                "notifySecurity" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(data).await()
        }
        try {
            val req = UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName)
                .build()
            auth.currentUser?.updateProfile(req)?.await()
        } catch (_: Exception) {
        }
    }

    fun observeFavorites(): Flow<List<FavoriteToolRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/favorites"
        emitAll(
            userDoc(uid).collection("favorites")
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(FavoriteToolRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun toggleFavorite(toolId: String, toolName: String, categoryId: String, currentlyFavorite: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("favorites").document(toolId)
        if (currentlyFavorite) {
            ref.delete().await()
        } else {
            ref.set(
                hashMapOf(
                    "userId" to uid,
                    "toolId" to toolId,
                    "toolName" to toolName,
                    "categoryId" to categoryId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeRecentTools(): Flow<List<RecentToolRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/recentTools"
        emitAll(
            userDoc(uid).collection("recentTools")
                .orderBy("lastUsedAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(RecentToolRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun recordToolUsage(toolId: String, toolName: String, categoryId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = userDoc(uid).collection("recentTools").document(toolId)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "useCount" to FieldValue.increment(1L),
                    "lastUsedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                hashMapOf(
                    "userId" to uid,
                    "toolId" to toolId,
                    "toolName" to toolName,
                    "categoryId" to categoryId,
                    "useCount" to 1L,
                    "lastUsedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeSavedReports(): Flow<List<SavedReportRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/savedReports"
        emitAll(
            userDoc(uid).collection("savedReports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(SavedReportRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveReport(toolId: String, toolName: String, title: String, summary: String, payloadText: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("savedReports").add(
            hashMapOf(
                "userId" to uid,
                "toolId" to toolId,
                "toolName" to toolName,
                "title" to title,
                "summary" to summary,
                "payloadText" to payloadText.take(15000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteReport(id: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("savedReports").document(id).delete().await()
    }

    fun observeNotifications(): Flow<List<ToolNotificationRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            userDoc(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(ToolNotificationRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun addNotification(title: String, message: String, kind: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notifications").add(
            hashMapOf(
                "userId" to uid,
                "title" to title,
                "message" to message,
                "kind" to kind,
                "readFlag" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markNotificationRead(id: String, read: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notifications").document(id).update("readFlag", read).await()
    }

    suspend fun markAllNotificationsRead(ids: List<String>): Result<Unit> = runCatching {
        val uid = requireUserId()
        val batch = db.batch()
        ids.forEach { id ->
            batch.update(userDoc(uid).collection("notifications").document(id), "readFlag", true)
        }
        batch.commit().await()
    }

    suspend fun deleteNotification(id: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notifications").document(id).delete().await()
    }

    fun observeNotes(): Flow<List<ProductivityNoteRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            userDoc(uid).collection("notes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(ProductivityNoteRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun addNote(title: String, body: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notes").add(
            hashMapOf(
                "userId" to uid,
                "title" to title,
                "body" to body,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateNote(id: String, title: String, body: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notes").document(id).update(
            mapOf(
                "title" to title.trim().ifBlank { "Untitled Note" }.take(120),
                "body" to body.trim().take(5000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun toggleNotePin(id: String, pinned: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notes").document(id).update(
            mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun deleteNote(id: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("notes").document(id).delete().await()
    }

    fun observeTodos(): Flow<List<TodoItemRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/todos"
        emitAll(
            userDoc(uid).collection("todos")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(TodoItemRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun addTodo(
        title: String,
        priority: String,
        dueDate: String = "",
        category: String = "General",
        notes: String = "",
        subtasksJson: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("todos").add(
            hashMapOf(
                "userId" to uid,
                "title" to title.trim().take(120),
                "completed" to false,
                "priority" to priority,
                "dueDate" to dueDate.trim().take(20),
                "category" to category.trim().ifBlank { "General" }.take(30),
                "notes" to notes.trim().take(500),
                "subtasksJson" to subtasksJson.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateTodo(
        id: String,
        title: String,
        priority: String,
        dueDate: String,
        category: String,
        notes: String,
        subtasksJson: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("todos").document(id).update(
            mapOf(
                "title" to title.trim().take(120),
                "priority" to priority,
                "dueDate" to dueDate.trim().take(20),
                "category" to category.trim().ifBlank { "General" }.take(30),
                "notes" to notes.trim().take(500),
                "subtasksJson" to subtasksJson.take(4000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun clearCompletedTodos(ids: List<String>): Result<Unit> = runCatching {
        if (ids.isEmpty()) return@runCatching
        val uid = requireUserId()
        val batch = db.batch()
        ids.forEach { id ->
            batch.delete(userDoc(uid).collection("todos").document(id))
        }
        batch.commit().await()
    }

    suspend fun toggleTodo(id: String, completed: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("todos").document(id).update(
            mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun deleteTodo(id: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("todos").document(id).delete().await()
    }

    fun observeHabits(): Flow<List<HabitRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/habits"
        emitAll(
            userDoc(uid).collection("habits")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(HabitRecord::class.java) } }
                .handleListenerError(uid, path, OperationType.LIST)
        )
    }

    suspend fun addHabit(name: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("habits").add(
            hashMapOf(
                "userId" to uid,
                "name" to name.trim().take(80),
                "streakDays" to 0L,
                "lastCompletedDate" to null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateHabitName(id: String, name: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("habits").document(id).update(
            mapOf(
                "name" to name.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun checkInHabit(habit: HabitRecord): Result<Unit> = runCatching {
        val uid = requireUserId()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (habit.lastCompletedDate == today) return@runCatching
        userDoc(uid).collection("habits").document(habit.id).update(
            mapOf(
                "streakDays" to (habit.streakDays + 1L),
                "lastCompletedDate" to today,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun undoHabitCheckIn(habit: HabitRecord): Result<Unit> = runCatching {
        val uid = requireUserId()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (habit.lastCompletedDate != today) return@runCatching
        userDoc(uid).collection("habits").document(habit.id).update(
            mapOf(
                "streakDays" to (habit.streakDays - 1L).coerceAtLeast(0L),
                "lastCompletedDate" to null,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteHabit(id: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("habits").document(id).delete().await()
    }

    suspend fun submitFeedback(category: String, message: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        userDoc(uid).collection("feedback").add(
            hashMapOf(
                "userId" to uid,
                "category" to category,
                "message" to message.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}
