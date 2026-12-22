package ru.university.studentplanner.data

import android.content.Context

class PreferencesLessonStorage(context: Context) : LessonStorage {
    private val preferences = context.getSharedPreferences("student_schedule", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString("lessons", null)

    // commit сообщает об ошибке записи; вызывается во ViewModel на Dispatchers.IO.
    override fun write(json: String): Boolean =
        preferences.edit().putString("lessons", json).commit()
}
