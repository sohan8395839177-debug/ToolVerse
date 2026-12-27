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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
    private val repository: ToolVerseRepository,
    val userId: String,
    val userDisplayName: String,
    val userEmail: String?,
    val userPhotoUrl: String?,
    initialDisabledToolIds: Set<String> = emptySet(),
    private val onPersistDisabledToolIds: (Set<String>) -> Unit = {}
) : ViewModel() {

    private fun <T> Flow<T>.toDataState(defaultError: String): StateFlow<DataState<T>> =
        map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataState.Error((firestoreError ?: error).message ?: defaultError))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    val profileState: StateFlow<DataState<UserProfileRecord?>> = repository.observeProfile().toDataState("Failed to load profile.")
    val favoritesState: StateFlow<DataState<List<FavoriteToolRecord>>> = repository.observeFavorites().toDataState("Failed to load favorites.")
    val recentToolsState: StateFlow<DataState<List<RecentToolRecord>>> = repository.observeRecentTools().toDataState("Failed to load recent tools.")
    val savedReportsState: StateFlow<DataState<List<SavedReportRecord>>> = repository.observeSavedReports().toDataState("Failed to load saved reports.")
    val notificationsState: StateFlow<DataState<List<ToolNotificationRecord>>> = repository.observeNotifications().toDataState("Failed to load notifications.")
    val notesState: StateFlow<DataState<List<ProductivityNoteRecord>>> = repository.observeNotes().toDataState("Failed to load notes.")
    val todosState: StateFlow<DataState<List<TodoItemRecord>>> = repository.observeTodos().toDataState("Failed to load tasks.")
    val habitsState: StateFlow<DataState<List<HabitRecord>>> = repository.observeHabits().toDataState("Failed to load habits.")

    private val _disabledToolIds = MutableStateFlow(initialDisabledToolIds)
    val disabledToolIds: StateFlow<Set<String>> = _disabledToolIds.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init { viewModelScope.launch { repository.ensureUserProfile(userDisplayName, userEmail, userPhotoUrl) } }

    fun clearToast() { _toastMessage.value = null }
    fun showMessage(msg: String) { _toastMessage.value = msg }

    fun toggleFavorite(tool: ToolDefinition) {
        val isFav = (favoritesState.value as? DataState.Success)?.data.orEmpty().any { it.toolId == tool.id }
        viewModelScope.launch {
            repository.toggleFavorite(tool.id, tool.name, tool.categoryId, isFav)
                .onSuccess { _toastMessage.value = if (isFav) "Removed from Favorites" else "Pinned to Favorites" }
                .onFailure { _toastMessage.value = it.message ?: "Could not update favorite." }
        }
    }

    fun recordToolOpened(tool: ToolDefinition) { viewModelScope.launch { repository.recordToolUsage(tool.id, tool.name, tool.categoryId) } }

    fun saveReport(tool: ToolDefinition, title: String, summary: String, payloadText: String) {
        viewModelScope.launch {
            repository.saveReport(tool.id, tool.name, title, summary, payloadText)
                .onSuccess {
                    _toastMessage.value = "Report saved to your account."
                    repository.addNotification("Report Saved: ${tool.name}", summary.take(120), "PROCESSING")
                }
                .onFailure { _toastMessage.value = it.message ?: "Failed to save report." }
        }
    }

    fun deleteReport(id: String) { viewModelScope.launch { repository.deleteReport(id) } }
    fun markNotificationRead(id: String) { viewModelScope.launch { repository.markNotificationRead(id, true) } }
    fun markAllNotificationsRead() {
        val ids = (notificationsState.value as? DataState.Success)?.data?.filter { !it.readFlag }?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch { repository.markAllNotificationsRead(ids).onSuccess { _toastMessage.value = "All notifications marked read." } }
    }
    fun deleteNotification(id: String) { viewModelScope.launch { repository.deleteNotification(id) } }
    fun setDarkModePreference(enabled: Boolean) { viewModelScope.launch { repository.updateProfilePreferences(darkMode = enabled) } }
    fun updateNotificationPrefs(processing: Boolean, updates: Boolean, security: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(notifyProcessing = processing, notifyUpdates = updates, notifySecurity = security)
                .onSuccess { _toastMessage.value = "Notification preferences saved." }
        }
    }
    fun addNote(title: String, body: String) { viewModelScope.launch { repository.addNote(title, body).onSuccess { _toastMessage.value = "Note saved." } } }
    fun toggleNotePin(note: ProductivityNoteRecord) { viewModelScope.launch { repository.toggleNotePin(note.id, !note.pinned) } }
    fun deleteNote(id: String) { viewModelScope.launch { repository.deleteNote(id) } }
    fun addTodo(title: String, priority: String) { viewModelScope.launch { repository.addTodo(title, priority) } }
    fun toggleTodo(todo: TodoItemRecord) { viewModelScope.launch { repository.toggleTodo(todo.id, !todo.completed) } }
    fun deleteTodo(id: String) { viewModelScope.launch { repository.deleteTodo(id) } }
    fun addHabit(name: String) { viewModelScope.launch { repository.addHabit(name) } }
    fun checkInHabit(habit: HabitRecord) { viewModelScope.launch { repository.checkInHabit(habit).onSuccess { _toastMessage.value = "Checked in: ${habit.name}!" } } }
    fun deleteHabit(id: String) { viewModelScope.launch { repository.deleteHabit(id) } }
    fun submitFeedback(category: String, message: String) {
        viewModelScope.launch {
            repository.submitFeedback(category, message).onSuccess { _toastMessage.value = "Thanks! Feedback saved." }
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
                    MainViewModel(repository, userId, displayName, email, photoUrl, initialDisabledToolIds, onPersistDisabledToolIds)
                }
            }
    }
}
