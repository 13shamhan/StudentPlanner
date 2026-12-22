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
import java.time.DayOfWeek
import java.time.LocalDate
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

data class ScheduleState(
    val lessons: List<Lesson> = emptyList(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val storageError: String? = null,
    val message: String? = null,
    val saveResult: LessonResult? = null,
    val savedDay: Int? = null
)

class PlannerViewModel(application: Application, private val savedStateHandle: SavedStateHandle) :
    AndroidViewModel(application) {
    private lateinit var repository: LessonRepository
    private val mutableSchedule = MutableStateFlow(ScheduleState())
    val schedule = mutableSchedule.asStateFlow()
    val selectedDay = savedStateHandle.getStateFlow("selected_day", LocalDate.now().dayOfWeek.value)

    init {
        viewModelScope.launch {
            repository = withContext(Dispatchers.IO) {
                LessonRepository(PreferencesLessonStorage(application))
            }
            mutableSchedule.value = ScheduleState(
                lessons = repository.lessons, loading = false, storageError = repository.storageError
            )
        }
    }

    suspend fun clearData(): String? {
        if (mutableSchedule.value.loading || mutableSchedule.value.busy) return "Дождитесь завершения текущей операции."
        mutableSchedule.value = mutableSchedule.value.copy(busy = true)
        return try {
            val result = withContext(Dispatchers.IO) { repository.clearData() }
            mutableSchedule.value = mutableSchedule.value.copy(
                lessons = repository.lessons, storageError = repository.storageError,
                saveResult = null, savedDay = null, message = null
            )
            (result as? LessonResult.Error)?.message
        } finally {
            mutableSchedule.value = mutableSchedule.value.copy(busy = false)
        }
    }

    fun selectDay(day: DayOfWeek) { savedStateHandle["selected_day"] = day.value }

    fun clearSaveResult() {
        mutableSchedule.value = mutableSchedule.value.copy(saveResult = null, savedDay = null)
    }

    fun save(lesson: Lesson, allowOverlap: Boolean) {
        val current = mutableSchedule.value
        if (current.loading || current.busy) return
        if (current.savedDay != null) return
        mutableSchedule.value = current.copy(busy = true, saveResult = null, message = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.save(lesson, allowOverlap) }
            if (result == LessonResult.Success) selectDay(lesson.day)
            mutableSchedule.value = mutableSchedule.value.copy(
                lessons = repository.lessons, busy = false, saveResult = result,
                savedDay = if (result == LessonResult.Success) lesson.day.value else null
            )
        }
    }

    fun delete(id: String) {
        val current = mutableSchedule.value
        if (current.loading || current.busy) return
        mutableSchedule.value = current.copy(busy = true, message = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.delete(id) }
            mutableSchedule.value = mutableSchedule.value.copy(
                lessons = repository.lessons, busy = false,
                message = (result as? LessonResult.Error)?.message
            )
        }
    }
}



