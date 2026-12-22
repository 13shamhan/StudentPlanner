package ru.university.studentplanner.data

import android.content.Context
import java.time.LocalDate
import ru.university.studentplanner.model.ReminderHistory

class PreferencesAppSettingsStorage(private val context: Context) : AppSettingsStorage, ReminderHistory {
    private val preferences
        get() = context.getSharedPreferences("student_settings", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString("settings", null)
    override fun write(json: String): Boolean =
        preferences.edit().putString("settings", json).commit()

    // История хранится отдельным ключом: изменение темы не перезаписывает её.
    override fun readDay(): LocalDate? =
        preferences.getString("last_automatic_day", null)?.let(LocalDate::parse)

    override fun writeDay(day: LocalDate): Boolean =
        preferences.edit().putString("last_automatic_day", day.toString()).commit()
}
