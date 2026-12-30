package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val planTier: String = "FREE",
    val adsRemoved: Boolean = false,
    val darkMode: Boolean = false,
    val notifyProcessing: Boolean = true,
    val notifyUpdates: Boolean = true,
    val notifySecurity: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteToolRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolId: String = "",
    val toolName: String = "",
    val categoryId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentToolRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolId: String = "",
    val toolName: String = "",
    val categoryId: String = "",
    val useCount: Long = 1L,
    @ServerTimestamp val lastUsedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedReportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolId: String = "",
    val toolName: String = "",
    val title: String = "",
    val summary: String = "",
    val payloadText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ToolNotificationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val kind: String = "NEW_TOOL",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductivityNoteRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TodoItemRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val completed: Boolean = false,
    val priority: String = "MEDIUM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val streakDays: Long = 0L,
    val lastCompletedDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedbackRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "General",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
