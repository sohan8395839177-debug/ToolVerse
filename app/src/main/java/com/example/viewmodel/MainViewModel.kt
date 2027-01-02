package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.FavoriteToolRecord
import com.example.firebase.HabitRecord
import com.example.firebase.ProductivityNoteRecord
import com.example.firebase.RecentToolRecord
import com.example.firebase.SavedReportRecord
import com.example.firebase.TodoItemRecord
import com.example.firebase.ToolNotificationRecord
import com.example.firebase.ToolVerseRepository
import com.example.firebase.UserProfileRecord
import com.example.registry.ToolDefinition
import com.example.registry.ToolRegistry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

class MainViewModel(
    private val repository: ToolVerseRepository?,
    private val localStore: LocalWorkspaceStore?,
    val userId: String,
    val userDisplayName: String,
    val userEmail: String?,
    val userPhotoUrl: String?,
    initialDisabledToolIds: Set<String> = emptySet(),
    private val onPersistDisabledToolIds: (Set<String>) -> Unit = {}
) : ViewModel() {

    val isGuestMode: Boolean get() = repository == null

    private fun <T> Flow<T>.toDataState(defaultError: String): StateFlow<DataState<T>> =
        map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataState.Error((firestoreError ?: error).message ?: defaultError))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    private val _localProfile = MutableStateFlow<DataState<UserProfileRecord?>>(DataState.Success(null))
    private val _localFavorites = MutableStateFlow<DataState<List<FavoriteToolRecord>>>(DataState.Success(emptyList()))
    private val _localRecents = MutableStateFlow<DataState<List<RecentToolRecord>>>(DataState.Success(emptyList()))
    private val _localReports = MutableStateFlow<DataState<List<SavedReportRecord>>>(DataState.Success(emptyList()))
    private val _localNotifs = MutableStateFlow<DataState<List<ToolNotificationRecord>>>(DataState.Success(emptyList()))
    private val _localNotes = MutableStateFlow<DataState<List<ProductivityNoteRecord>>>(DataState.Success(emptyList()))
    private val _localTodos = MutableStateFlow<DataState<List<TodoItemRecord>>>(DataState.Success(emptyList()))
    private val _localHabits = MutableStateFlow<DataState<List<HabitRecord>>>(DataState.Success(emptyList()))

    val profileState: StateFlow<DataState<UserProfileRecord?>> =
        repository?.observeProfile()?.toDataState("Failed to load profile.") ?: _localProfile.asStateFlow()
    val favoritesState: StateFlow<DataState<List<FavoriteToolRecord>>> =
        repository?.observeFavorites()?.toDataState("Failed to load favorites.") ?: _localFavorites.asStateFlow()
    val recentToolsState: StateFlow<DataState<List<RecentToolRecord>>> =
        repository?.observeRecentTools()?.toDataState("Failed to load recent tools.") ?: _localRecents.asStateFlow()
    val savedReportsState: StateFlow<DataState<List<SavedReportRecord>>> =
        repository?.observeSavedReports()?.toDataState("Failed to load saved reports.") ?: _localReports.asStateFlow()
    val notificationsState: StateFlow<DataState<List<ToolNotificationRecord>>> =
        repository?.observeNotifications()?.toDataState("Failed to load notifications.") ?: _localNotifs.asStateFlow()
    val notesState: StateFlow<DataState<List<ProductivityNoteRecord>>> =
        repository?.observeNotes()?.toDataState("Failed to load notes.") ?: _localNotes.asStateFlow()
    val todosState: StateFlow<DataState<List<TodoItemRecord>>> =
        repository?.observeTodos()?.toDataState("Failed to load tasks.") ?: _localTodos.asStateFlow()
    val habitsState: StateFlow<DataState<List<HabitRecord>>> =
        repository?.observeHabits()?.toDataState("Failed to load habits.") ?: _localHabits.asStateFlow()

    private val _disabledToolIds = MutableStateFlow(initialDisabledToolIds)
    val disabledToolIds: StateFlow<Set<String>> = _disabledToolIds.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        if (repository != null) {
            viewModelScope.launch { repository.ensureUserProfile(userDisplayName, userEmail, userPhotoUrl) }
        } else if (localStore != null) {
            viewModelScope.launch(Dispatchers.IO) {
                _localProfile.value = DataState.Success(localStore.loadProfile())
                _localFavorites.value = DataState.Success(localStore.loadFavorites())
                _localRecents.value = DataState.Success(localStore.loadRecentTools())
                _localReports.value = DataState.Success(localStore.loadSavedReports())
                _localNotifs.value = DataState.Success(localStore.loadNotifications())
                _localNotes.value = DataState.Success(localStore.loadNotes())
                _localTodos.value = DataState.Success(localStore.loadTodos())
                _localHabits.value = DataState.Success(localStore.loadHabits())
            }
        }
    }

    private fun <T> localList(state: StateFlow<DataState<List<T>>>): List<T> =
        (state.value as? DataState.Success)?.data.orEmpty()

    private fun currentDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun clearToast() { _toastMessage.value = null }
    fun showMessage(msg: String) { _toastMessage.value = msg }

    fun toggleFavorite(tool: ToolDefinition) {
        val isFav = localList(favoritesState).any { it.toolId == tool.id }
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.toggleFavorite(tool.id, tool.name, tool.categoryId, isFav)
                    .onSuccess { _toastMessage.value = if (isFav) "Removed from Favorites" else "Pinned to Favorites" }
                    .onFailure { _toastMessage.value = it.message ?: "Could not update favorite." }
            }
        } else {
            val updated = if (isFav) {
                localList(_localFavorites).filterNot { it.toolId == tool.id }
            } else {
                listOf(
                    FavoriteToolRecord(
                        id = tool.id,
                        userId = userId,
                        toolId = tool.id,
                        toolName = tool.name,
                        categoryId = tool.categoryId
                    )
                ) + localList(_localFavorites)
            }
            _localFavorites.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveFavorites(updated) }
            _toastMessage.value = if (isFav) "Removed from Favorites" else "Pinned to Favorites"
        }
    }

    fun recordToolOpened(tool: ToolDefinition) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.recordToolUsage(tool.id, tool.name, tool.categoryId) }
        } else {
            val current = localList(_localRecents)
            val existing = current.firstOrNull { it.toolId == tool.id }
            val record = RecentToolRecord(
                id = tool.id,
                userId = userId,
                toolId = tool.id,
                toolName = tool.name,
                categoryId = tool.categoryId,
                useCount = (existing?.useCount ?: 0L) + 1L,
                lastUsedAt = Timestamp.now()
            )
            val updated = (listOf(record) + current.filterNot { it.toolId == tool.id }).take(25)
            _localRecents.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveRecentTools(updated) }
        }
    }

    fun saveReport(tool: ToolDefinition, title: String, summary: String, payloadText: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.saveReport(tool.id, tool.name, title, summary, payloadText)
                    .onSuccess {
                        _toastMessage.value = "Report saved to your account."
                        repo.addNotification("Report Saved: ${tool.name}", summary.take(120), "PROCESSING")
                    }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to save report." }
            }
        } else {
            val report = SavedReportRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                toolId = tool.id,
                toolName = tool.name,
                title = title,
                summary = summary,
                payloadText = payloadText
            )
            val updatedReports = listOf(report) + localList(_localReports)
            val notif = ToolNotificationRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = "Report Saved: ${tool.name}",
                message = summary.take(120),
                kind = "PROCESSING",
                readFlag = false
            )
            val updatedNotifs = listOf(notif) + localList(_localNotifs)
            _localReports.value = DataState.Success(updatedReports)
            _localNotifs.value = DataState.Success(updatedNotifs)
            viewModelScope.launch(Dispatchers.IO) {
                localStore?.saveReports(updatedReports)
                localStore?.saveNotifications(updatedNotifs)
            }
            _toastMessage.value = "Report saved on this device."
        }
    }

    fun deleteReport(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.deleteReport(id) }
        } else {
            val updated = localList(_localReports).filterNot { it.id == id }
            _localReports.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveReports(updated) }
        }
    }

    fun markNotificationRead(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.markNotificationRead(id, true) }
        } else {
            val updated = localList(_localNotifs).map { if (it.id == id) it.copy(readFlag = true) else it }
            _localNotifs.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotifications(updated) }
        }
    }

    fun markAllNotificationsRead() {
        val ids = localList(notificationsState).filter { !it.readFlag }.map { it.id }
        if (ids.isEmpty()) return
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.markAllNotificationsRead(ids).onSuccess { _toastMessage.value = "All notifications marked read." } }
        } else {
            val updated = localList(_localNotifs).map { it.copy(readFlag = true) }
            _localNotifs.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotifications(updated) }
            _toastMessage.value = "All notifications marked read."
        }
    }

    fun deleteNotification(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.deleteNotification(id) }
        } else {
            val updated = localList(_localNotifs).filterNot { it.id == id }
            _localNotifs.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotifications(updated) }
        }
    }

    fun setDarkModePreference(enabled: Boolean) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.updateProfilePreferences(darkMode = enabled) }
        } else {
            val current = (_localProfile.value as? DataState.Success)?.data
                ?: UserProfileRecord(id = "main", userId = userId, displayName = userDisplayName)
            val updated = current.copy(darkMode = enabled)
            _localProfile.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveProfile(updated) }
        }
    }

    fun updateNotificationPrefs(processing: Boolean, updates: Boolean, security: Boolean) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.updateProfilePreferences(notifyProcessing = processing, notifyUpdates = updates, notifySecurity = security)
                    .onSuccess { _toastMessage.value = "Notification preferences saved." }
            }
        } else {
            val current = (_localProfile.value as? DataState.Success)?.data
                ?: UserProfileRecord(id = "main", userId = userId, displayName = userDisplayName)
            val updated = current.copy(
                notifyProcessing = processing,
                notifyUpdates = updates,
                notifySecurity = security
            )
            _localProfile.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveProfile(updated) }
            _toastMessage.value = "Notification preferences saved."
        }
    }

    fun updateProfileDetails(
        displayName: String,
        email: String?,
        photoUrl: String?,
        phone: String,
        location: String,
        bio: String,
        onComplete: (success: Boolean) -> Unit = {}
    ) {
        val cleanName = displayName.trim().take(60)
        val cleanPhone = phone.trim().take(20)
        val cleanLocation = location.trim().take(80)
        val cleanBio = bio.trim().take(200)
        val cleanEmail = email?.trim()?.ifBlank { null }
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.updateProfileDetails(
                    displayName = cleanName,
                    photoUrl = photoUrl,
                    phone = cleanPhone,
                    location = cleanLocation,
                    bio = cleanBio
                ).onSuccess {
                    _toastMessage.value = "Profile updated."
                    onComplete(true)
                }.onFailure { err ->
                    _toastMessage.value = err.message ?: "Could not update profile."
                    onComplete(false)
                }
            }
        } else {
            val current = (_localProfile.value as? DataState.Success)?.data
                ?: UserProfileRecord(id = "main", userId = userId, displayName = userDisplayName)
            val updated = current.copy(
                displayName = cleanName,
                email = cleanEmail,
                photoUrl = photoUrl ?: current.photoUrl,
                phone = cleanPhone,
                location = cleanLocation,
                bio = cleanBio
            )
            _localProfile.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveProfile(updated) }
            _toastMessage.value = "Profile updated."
            onComplete(true)
        }
    }

    fun addNote(title: String, body: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.addNote(title, body).onSuccess { _toastMessage.value = "Note saved." } }
        } else {
            val note = ProductivityNoteRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = title,
                body = body
            )
            val updated = listOf(note) + localList(_localNotes)
            _localNotes.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotes(updated) }
            _toastMessage.value = "Note saved."
        }
    }

    fun updateNote(id: String, title: String, body: String) {
        val cleanTitle = title.trim().ifBlank { "Untitled Note" }
        val cleanBody = body.trim()
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.updateNote(id, cleanTitle, cleanBody)
                    .onSuccess { _toastMessage.value = "Note updated." }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to update note." }
            }
        } else {
            val updated = localList(_localNotes).map {
                if (it.id == id) it.copy(title = cleanTitle, body = cleanBody) else it
            }
            _localNotes.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotes(updated) }
            _toastMessage.value = "Note updated."
        }
    }

    fun toggleNotePin(note: ProductivityNoteRecord) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.toggleNotePin(note.id, !note.pinned) }
        } else {
            val updated = localList(_localNotes)
                .map { if (it.id == note.id) it.copy(pinned = !note.pinned) else it }
                .sortedByDescending { it.pinned }
            _localNotes.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotes(updated) }
        }
    }

    fun deleteNote(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.deleteNote(id) }
        } else {
            val updated = localList(_localNotes).filterNot { it.id == id }
            _localNotes.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveNotes(updated) }
        }
    }

    fun addTodo(
        title: String,
        priority: String,
        dueDate: String = "",
        category: String = "General",
        notes: String = "",
        subtasksJson: String = ""
    ) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.addTodo(title, priority, dueDate, category, notes, subtasksJson)
                    .onSuccess { _toastMessage.value = "Task added." }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to add task." }
            }
        } else {
            val todo = TodoItemRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = title.trim(),
                priority = priority,
                dueDate = dueDate.trim(),
                category = category.trim().ifBlank { "General" },
                notes = notes.trim(),
                subtasksJson = subtasksJson
            )
            val updated = listOf(todo) + localList(_localTodos)
            _localTodos.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveTodos(updated) }
            _toastMessage.value = "Task added."
        }
    }

    fun updateTodo(
        id: String,
        title: String,
        priority: String,
        dueDate: String,
        category: String,
        notes: String,
        subtasksJson: String = ""
    ) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.updateTodo(id, title, priority, dueDate, category, notes, subtasksJson)
                    .onSuccess { _toastMessage.value = "Task updated." }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to update task." }
            }
        } else {
            val updated = localList(_localTodos).map {
                if (it.id == id) it.copy(
                    title = title.trim(),
                    priority = priority,
                    dueDate = dueDate.trim(),
                    category = category.trim().ifBlank { "General" },
                    notes = notes.trim(),
                    subtasksJson = subtasksJson
                ) else it
            }
            _localTodos.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveTodos(updated) }
            _toastMessage.value = "Task updated."
        }
    }

    fun clearCompletedTodos() {
        val completedIds = localList(todosState).filter { it.completed }.map { it.id }
        if (completedIds.isEmpty()) return
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.clearCompletedTodos(completedIds)
                    .onSuccess { _toastMessage.value = "Cleared ${completedIds.size} completed task(s)." }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to clear tasks." }
            }
        } else {
            val updated = localList(_localTodos).filterNot { it.completed }
            _localTodos.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveTodos(updated) }
            _toastMessage.value = "Cleared ${completedIds.size} completed task(s)."
        }
    }

    fun toggleTodo(todo: TodoItemRecord) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.toggleTodo(todo.id, !todo.completed) }
        } else {
            val updated = localList(_localTodos).map { if (it.id == todo.id) it.copy(completed = !todo.completed) else it }
            _localTodos.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveTodos(updated) }
        }
    }

    fun deleteTodo(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.deleteTodo(id) }
        } else {
            val updated = localList(_localTodos).filterNot { it.id == id }
            _localTodos.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveTodos(updated) }
        }
    }

    fun addHabit(name: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.addHabit(name) }
        } else {
            val habit = HabitRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                name = name.trim()
            )
            val updated = listOf(habit) + localList(_localHabits)
            _localHabits.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveHabits(updated) }
        }
    }

    fun updateHabitName(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.updateHabitName(id, clean)
                    .onSuccess { _toastMessage.value = "Habit updated." }
                    .onFailure { _toastMessage.value = it.message ?: "Failed to update habit." }
            }
        } else {
            val updated = localList(_localHabits).map { if (it.id == id) it.copy(name = clean) else it }
            _localHabits.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveHabits(updated) }
            _toastMessage.value = "Habit updated."
        }
    }

    fun checkInHabit(habit: HabitRecord) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.checkInHabit(habit).onSuccess { _toastMessage.value = "Checked in: ${habit.name}!" } }
        } else {
            val today = currentDateKey()
            val updated = localList(_localHabits).map {
                if (it.id == habit.id) {
                    val nextStreak = if (it.lastCompletedDate == today) it.streakDays else it.streakDays + 1L
                    it.copy(streakDays = nextStreak, lastCompletedDate = today)
                } else it
            }
            _localHabits.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveHabits(updated) }
            _toastMessage.value = "Checked in: ${habit.name}!"
        }
    }

    fun undoHabitCheckIn(habit: HabitRecord) {
        val today = currentDateKey()
        if (habit.lastCompletedDate != today) return
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.undoHabitCheckIn(habit).onSuccess { _toastMessage.value = "Check-in undone." } }
        } else {
            val updated = localList(_localHabits).map {
                if (it.id == habit.id) {
                    it.copy(streakDays = (it.streakDays - 1L).coerceAtLeast(0L), lastCompletedDate = null)
                } else it
            }
            _localHabits.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveHabits(updated) }
            _toastMessage.value = "Check-in undone."
        }
    }

    fun deleteHabit(id: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch { repo.deleteHabit(id) }
        } else {
            val updated = localList(_localHabits).filterNot { it.id == id }
            _localHabits.value = DataState.Success(updated)
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveHabits(updated) }
        }
    }

    fun submitFeedback(category: String, message: String) {
        val repo = repository
        if (repo != null) {
            viewModelScope.launch {
                repo.submitFeedback(category, message).onSuccess { _toastMessage.value = "Thanks! Feedback saved." }
            }
        } else {
            viewModelScope.launch(Dispatchers.IO) { localStore?.saveFeedback(category, message) }
            _toastMessage.value = "Thanks! Feedback saved locally."
        }
    }

    fun hydrateDisabledToolIds(ids: Set<String>) {
        if (_disabledToolIds.value != ids) _disabledToolIds.value = ids
    }

    fun toggleToolEnabledAdmin(toolId: String) {
        val current = _disabledToolIds.value.toMutableSet()
        if (!current.add(toolId)) current.remove(toolId)
        _disabledToolIds.value = current
        onPersistDisabledToolIds(current)
        val name = ToolRegistry.getToolById(toolId)?.name ?: toolId
        _toastMessage.value = if (toolId in current) "$name paused and saved on this device." else "$name enabled."
    }

    companion object {
        fun provideFactory(
            repository: ToolVerseRepository,
            userId: String,
            displayName: String,
            email: String?,
            photoUrl: String?,
            initialDisabledToolIds: Set<String> = emptySet(),
            onPersistDisabledToolIds: (Set<String>) -> Unit = {}
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MainViewModel(repository, null, userId, displayName, email, photoUrl, initialDisabledToolIds, onPersistDisabledToolIds)
                }
            }

        fun provideGuestFactory(
            localStore: LocalWorkspaceStore,
            initialDisabledToolIds: Set<String> = emptySet(),
            onPersistDisabledToolIds: (Set<String>) -> Unit = {}
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MainViewModel(
                        repository = null,
                        localStore = localStore,
                        userId = LocalWorkspaceStore.GUEST_UID,
                        userDisplayName = "ToolVerse User",
                        userEmail = null,
                        userPhotoUrl = null,
                        initialDisabledToolIds = initialDisabledToolIds,
                        onPersistDisabledToolIds = onPersistDisabledToolIds
                    )
                }
            }
    }
}
