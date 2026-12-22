package ru.university.studentplanner.data

import java.time.Instant
import ru.university.studentplanner.model.StudyTask

interface StudyTaskStorage {
    fun read(): String?
    fun write(json: String): Boolean
}

sealed interface StudyTaskResult {
    data object Success : StudyTaskResult
    data class Error(val message: String) : StudyTaskResult
}

class StudyTaskRepository(private val storage: StudyTaskStorage) {
    var tasks: List<StudyTask> = emptyList()
        private set
    var storageError: String? = null
        private set

    init {
        try {
            val json = storage.read()
            tasks = if (json == null) emptyList() else StudyTaskJson.decode(json)
        } catch (_: Exception) {
            storageError = "Не удалось прочитать задания. Исходные данные не изменены. Запись заблокирована для их защиты."
        }
    }

    fun save(task: StudyTask): StudyTaskResult {
        storageError?.let { return StudyTaskResult.Error(it) }
        val previous = tasks.firstOrNull { it.id == task.id }
        // Редактирование формы не меняет историю и статус выполнения.
        val normalized = task.normalized().let {
            if (previous == null) it else it.copy(
                createdAt = previous.createdAt,
                completed = previous.completed,
                completedAt = previous.completedAt
            )
        }
        normalized.validationError()?.let { return StudyTaskResult.Error(it) }
        return persist(tasks.filterNot { it.id == normalized.id } + normalized)
    }

    fun setCompleted(id: String, completed: Boolean, at: Instant = Instant.now()): StudyTaskResult {
        storageError?.let { return StudyTaskResult.Error(it) }
        val task = tasks.firstOrNull { it.id == id }
            ?: return StudyTaskResult.Error("Задание не найдено.")
        if (task.completed == completed) return StudyTaskResult.Success
        val updated = task.copy(completed = completed, completedAt = if (completed) at else null)
        return persist(tasks.map { if (it.id == id) updated else it })
    }

    fun delete(id: String): StudyTaskResult {
        storageError?.let { return StudyTaskResult.Error(it) }
        return persist(tasks.filterNot { it.id == id })
    }

    fun clearData(): StudyTaskResult {
        val result = persist(emptyList())
        if (result == StudyTaskResult.Success) storageError = null
        return result
    }

    private fun persist(updated: List<StudyTask>): StudyTaskResult = try {
        if (storage.write(StudyTaskJson.encode(updated))) {
            tasks = updated
            StudyTaskResult.Success
        } else StudyTaskResult.Error("Не удалось сохранить задания. Изменения не применены. Повторите попытку.")
    } catch (_: Exception) {
        StudyTaskResult.Error("Ошибка записи заданий. Изменения не применены.")
    }
}

