package ru.university.studentplanner.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

data class StudyTasksState(
    val tasks: List<StudyTask> = emptyList(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val storageError: String? = null,
    val saveError: String? = null,
    val saved: Boolean = false,
    val message: String? = null,
    val messageId: Long = 0
)

class StudyTasksViewModel(application: Application, private val savedStateHandle: SavedStateHandle) :
    AndroidViewModel(application) {
    private lateinit var repository: StudyTaskRepository
    private val mutableState = MutableStateFlow(StudyTasksState())
    val state = mutableState.asStateFlow()
    val filter = savedStateHandle.getStateFlow("task_filter", TaskFilter.ALL.name)

    init {
        viewModelScope.launch {
            repository = withContext(Dispatchers.IO) {
                StudyTaskRepository(PreferencesStudyTaskStorage(application))
            }
            mutableState.value = StudyTasksState(
                tasks = repository.tasks, loading = false, storageError = repository.storageError
            )
        }
    }

    suspend fun clearData(): String? {
        if (mutableState.value.loading || mutableState.value.busy) return "Дождитесь завершения текущей операции."
        mutableState.value = mutableState.value.copy(busy = true)
        return try {
            val result = withContext(Dispatchers.IO) { repository.clearData() }
            mutableState.value = mutableState.value.copy(
                tasks = repository.tasks, storageError = repository.storageError,
                saveError = null, saved = false, message = null
            )
            (result as? StudyTaskResult.Error)?.message
        } finally {
            mutableState.value = mutableState.value.copy(busy = false)
        }
    }

    fun selectFilter(filter: TaskFilter) { savedStateHandle["task_filter"] = filter.name }

    fun clearSaveResult() {
        mutableState.value = mutableState.value.copy(saved = false, saveError = null)
    }

    fun clearMessage(id: Long) {
        if (mutableState.value.messageId == id) {
            mutableState.value = mutableState.value.copy(message = null)
        }
    }

    fun save(task: StudyTask) {
        val current = mutableState.value
        if (current.loading || current.busy || current.saved) return
        mutableState.value = current.copy(busy = true, saveError = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.save(task) }
            mutableState.value = mutableState.value.copy(
                tasks = repository.tasks, busy = false, saved = result == StudyTaskResult.Success,
                saveError = (result as? StudyTaskResult.Error)?.message
            )
        }
    }

    fun setCompleted(id: String, completed: Boolean) = change(
        if (completed) "Задание выполнено" else "Выполнение отменено"
    ) { repository.setCompleted(id, completed) }

    fun delete(id: String) = change("Задание удалено") { repository.delete(id) }

    private fun change(successMessage: String, operation: () -> StudyTaskResult) {
        val current = mutableState.value
        if (current.loading || current.busy) return
        mutableState.value = current.copy(busy = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { operation() }
            val latest = mutableState.value
            mutableState.value = latest.copy(
                tasks = repository.tasks, busy = false,
                message = (result as? StudyTaskResult.Error)?.message ?: successMessage,
                messageId = latest.messageId + 1
            )
        }
    }
}

