package ru.university.studentplanner.data

import ru.university.studentplanner.model.Lesson

// Интерфейс позволяет проверить ту же логику хранения без Android-устройства.
interface LessonStorage {
    fun read(): String?
    fun write(json: String): Boolean
}

sealed interface LessonResult {
    data object Success : LessonResult
    data object Conflict : LessonResult
    data class Error(val message: String) : LessonResult
}

class LessonRepository(private val storage: LessonStorage) {
    var lessons: List<Lesson> = emptyList()
        private set
    var storageError: String? = null
        private set

    init {
        try {
            val json = storage.read()
            lessons = if (json == null) emptyList() else LessonJson.decode(json)
        } catch (_: Exception) {
            storageError = "Не удалось прочитать расписание. Данные сохранены без изменений. Запись заблокирована, чтобы не потерять их."
        }
    }

    fun save(lesson: Lesson, allowOverlap: Boolean = false): LessonResult {
        storageError?.let { return LessonResult.Error(it) }
        val normalized = lesson.normalized()
        normalized.validationError()?.let { return LessonResult.Error(it) }
        if (!allowOverlap && lessons.any { normalized.overlaps(it) }) return LessonResult.Conflict
        return persist(lessons.filterNot { it.id == normalized.id } + normalized)
    }

    fun delete(id: String): LessonResult {
        storageError?.let { return LessonResult.Error(it) }
        return persist(lessons.filterNot { it.id == id })
    }

    // Вызывается только после явного подтверждения очистки, в том числе повреждённых данных.
    fun clearData(): LessonResult {
        val result = persist(emptyList())
        if (result == LessonResult.Success) storageError = null
        return result
    }

    private fun persist(updated: List<Lesson>): LessonResult {
        return try {
            if (storage.write(LessonJson.encode(updated))) {
                lessons = updated
                LessonResult.Success
            } else {
                LessonResult.Error("Не удалось сохранить расписание. Повторите попытку.")
            }
        } catch (_: Exception) {
            LessonResult.Error("Ошибка записи расписания. Изменения не применены.")
        }
    }
}

