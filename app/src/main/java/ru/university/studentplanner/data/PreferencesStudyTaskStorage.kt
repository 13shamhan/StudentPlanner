package ru.university.studentplanner.data

import android.content.Context

class PreferencesStudyTaskStorage(private val context: Context) : StudyTaskStorage {
    // Отдельный файл и ключ: повреждение заданий не затрагивает расписание.
    private val preferences
        get() = context.getSharedPreferences("student_tasks", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString("tasks", null)

    // Boolean от commit нужен для обнаружения ошибки записи. Вызов на Dispatchers.IO.
    override fun write(json: String): Boolean =
        preferences.edit().putString("tasks", json).commit()
}
