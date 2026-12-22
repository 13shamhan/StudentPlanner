package ru.university.studentplanner.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

fun List<StudyTask>.reminderTasks(today: LocalDate, warningDays: Int): List<StudyTask> {
    require(warningDays in listOf(0, 1, 3, 7))
    val lastDay = today.plusDays(warningDays.toLong())
    return filteredTasks(TaskFilter.ACTIVE, today).filter { it.dueDate >= today && it.dueDate <= lastDay }
}

fun nextReminderTime(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
    val candidate = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (candidate.isAfter(now)) candidate
        else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

fun reminderDelay(now: ZonedDateTime, time: LocalTime): Duration =
    Duration.between(now, nextReminderTime(now, time))

interface ReminderHistory {
    fun readDay(): LocalDate?
    fun writeDay(day: LocalDate): Boolean
}

enum class ReminderDelivery { SENT, SKIPPED, FAILED }

// Android API не нужен: подбор заданий и защита от повтора проверяются JVM-тестами.
class DailyReminderDelivery(private val history: ReminderHistory) {
    fun run(
        tasks: List<StudyTask>, settings: AppSettings, today: LocalDate,
        allowed: Boolean, post: (List<StudyTask>) -> Boolean
    ): ReminderDelivery {
        if (!settings.remindersEnabled || !allowed) return ReminderDelivery.SKIPPED
        val selected = tasks.reminderTasks(today, settings.warningDays)
        if (selected.isEmpty()) return ReminderDelivery.SKIPPED
        return try {
            val lastDay = history.readDay()
            if (lastDay != null && lastDay >= today) return ReminderDelivery.SKIPPED
            // Сначала сохраняем день, иначе сбой после notify мог бы вызвать повтор.
            if (!history.writeDay(today)) return ReminderDelivery.FAILED
            if (post(selected)) ReminderDelivery.SENT else ReminderDelivery.FAILED
        } catch (_: Exception) {
            ReminderDelivery.FAILED
        }
    }
}

