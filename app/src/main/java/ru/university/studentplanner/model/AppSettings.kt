package ru.university.studentplanner.model

import java.time.LocalTime

enum class AppTheme(val title: String) {
    SYSTEM("Системная"), LIGHT("Светлая"), DARK("Тёмная");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

data class AppSettings(
    val theme: AppTheme = AppTheme.SYSTEM,
    val remindersEnabled: Boolean = false,
    val reminderTime: LocalTime = LocalTime.of(9, 0),
    val warningDays: Int = 1,
    val reminderRevision: String = "initial"
) {
    fun validationError(): String? = when {
        warningDays !in listOf(0, 1, 3, 7) -> "Недопустимый период предупреждения."
        reminderTime.second != 0 || reminderTime.nano != 0 -> "Время должно содержать часы и минуты."
        reminderRevision.isBlank() -> "Не удалось определить расписание напоминаний."
        else -> null
    }
}

enum class DataResetTarget(val title: String) {
    LESSONS("Очистить расписание"),
    TASKS("Очистить учебные задания"),
    BOTH("Очистить расписание и задания")
}
