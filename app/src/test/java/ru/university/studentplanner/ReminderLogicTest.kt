package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import java.time.*
import ru.university.studentplanner.model.*

class ReminderLogicTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val created = Instant.parse("2026-12-01T09:00:00Z")
    private fun task(id: String, days: Long, done: Boolean = false) =
        StudyTask(id, "Задание", "Математика", today.plusDays(days), created,
            completed = done, completedAt = if (done) created else null)

    private class History(var day: LocalDate? = null) : ReminderHistory {
        var writes = 0
        var fail = false
        var corrupt = false
        override fun readDay(): LocalDate? {
            if (corrupt) error("Повреждённая дата")
            return day
        }
        override fun writeDay(day: LocalDate): Boolean {
            writes++
            if (fail) return false
            this.day = day
            return true
        }
    }

    @Test fun todayModeIncludesOnlyTodaysActiveTasks() {
        val tasks = listOf(task("yesterday", -1), task("today", 0), task("tomorrow", 1), task("done", 0, true))
        assertEquals(listOf("today"), tasks.reminderTasks(today, 0).map { it.id })
    }

    @Test fun warningWindowsIncludeBothBoundariesAndExcludeCompletedAndOverdue() {
        val tasks = (-1L..8L).map { task("day$it", it) } + task("completed", 1, true)
        listOf(1, 3, 7).forEach { days ->
            assertEquals((0..days).map { "day$it" }, tasks.reminderTasks(today, days).map { it.id })
        }
    }

    @Test fun noEligibleTasksAndEmptyListStayEmpty() {
        assertTrue(emptyList<StudyTask>().reminderTasks(today, 7).isEmpty())
        assertTrue(listOf(task("late", -1), task("far", 8), task("done", 0, true)).reminderTasks(today, 7).isEmpty())
    }

    @Test fun nextTimeIsTodayBeforeSelectedTime() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 0), ZoneId.of("Asia/Almaty"))
        assertEquals(now.withHour(9), nextReminderTime(now, LocalTime.of(9, 0)))
        assertEquals(Duration.ofHours(1), reminderDelay(now, LocalTime.of(9, 0)))
    }

    @Test fun equalOrPastSelectedTimeMeansTomorrow() {
        val now = ZonedDateTime.of(today, LocalTime.of(9, 0), ZoneId.of("Asia/Almaty"))
        assertEquals(today.plusDays(1), nextReminderTime(now, LocalTime.of(9, 0)).toLocalDate())
        assertEquals(today.plusDays(1), nextReminderTime(now.plusHours(5), LocalTime.of(9, 0)).toLocalDate())
    }

    @Test fun schedulingUsesCurrentZoneAndDstInsteadOfFixed24Hours() {
        val zone = ZoneId.of("Europe/Berlin")
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 28), LocalTime.of(9, 0), zone)
        val next = nextReminderTime(now, LocalTime.of(9, 0))
        assertEquals(LocalTime.of(9, 0), next.toLocalTime())
        assertEquals(Duration.ofHours(23), reminderDelay(now, LocalTime.of(9, 0)))
        val changedZone = now.withZoneSameInstant(ZoneId.of("Asia/Almaty"))
        assertEquals(changedZone.zone, nextReminderTime(changedZone, LocalTime.of(9, 0)).zone)
    }

    @Test fun nonexistentLocalTimeMovesForwardAcrossDstGap() {
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 29), LocalTime.MIDNIGHT, ZoneId.of("Europe/Berlin"))
        assertEquals(LocalTime.of(3, 30), nextReminderTime(now, LocalTime.of(2, 30)).toLocalTime())
    }

    @Test fun automaticPostsOneAggregateAndDoesNotRepeatSameDay() {
        val history = History()
        val delivery = DailyReminderDelivery(history)
        val settings = AppSettings(remindersEnabled = true)
        var posts = 0
        var count = 0
        val post: (List<StudyTask>) -> Boolean = { posts++; count = it.size; true }
        val tasks = listOf(task("today", 0), task("tomorrow", 1))
        assertEquals(ReminderDelivery.SENT, delivery.run(tasks, settings, today, true, post))
        assertEquals(ReminderDelivery.SKIPPED, delivery.run(tasks, settings, today, true, post))
        assertEquals(1, posts)
        assertEquals(2, count)
        assertEquals(today, history.day)
    }

    @Test fun nextCalendarDayCanSendAgain() {
        val history = History(today)
        val delivery = DailyReminderDelivery(history)
        var posts = 0
        assertEquals(ReminderDelivery.SENT,
            delivery.run(listOf(task("next", 1)), AppSettings(remindersEnabled = true),
                today.plusDays(1), true) { posts++; true })
        assertEquals(1, posts)
        assertEquals(today.plusDays(1), history.day)
    }

    @Test fun movingClockBackDoesNotRepeatPreviouslySentDates() {
        val history = History(today.plusDays(1))
        val delivery = DailyReminderDelivery(history)
        assertEquals(ReminderDelivery.SKIPPED,
            delivery.run(listOf(task("a", 0)), AppSettings(remindersEnabled = true), today, true) { fail(); false })
        assertEquals(today.plusDays(1), history.day)
    }

    @Test fun offDeniedAndNoTasksDoNotPostOrConsumeDailyLimit() {
        val history = History()
        val delivery = DailyReminderDelivery(history)
        val tasks = listOf(task("a", 0))
        assertEquals(ReminderDelivery.SKIPPED, delivery.run(tasks, AppSettings(), today, true) { fail(); false })
        assertEquals(ReminderDelivery.SKIPPED,
            delivery.run(tasks, AppSettings(remindersEnabled = true), today, false) { fail(); false })
        assertEquals(ReminderDelivery.SKIPPED,
            delivery.run(emptyList(), AppSettings(remindersEnabled = true), today, true) { fail(); false })
        assertEquals(0, history.writes)
    }

    @Test fun historyWriteFailurePreventsNotification() {
        val history = History().apply { fail = true }
        assertEquals(ReminderDelivery.FAILED, DailyReminderDelivery(history).run(
            listOf(task("a", 0)), AppSettings(remindersEnabled = true), today, true
        ) { fail(); false })
        assertNull(history.day)
    }

    @Test fun damagedHistoryPreventsNotificationAndOverwrite() {
        val history = History().apply { corrupt = true }
        assertEquals(ReminderDelivery.FAILED, DailyReminderDelivery(history).run(
            listOf(task("a", 0)), AppSettings(remindersEnabled = true), today, true
        ) { fail(); false })
        assertEquals(0, history.writes)
    }

    @Test fun failedPostDoesNotAllowPotentialDuplicateAutomaticPost() {
        val history = History()
        val delivery = DailyReminderDelivery(history)
        val settings = AppSettings(remindersEnabled = true)
        val tasks = listOf(task("a", 0))
        assertEquals(ReminderDelivery.FAILED, delivery.run(tasks, settings, today, true) { false })
        assertEquals(ReminderDelivery.SKIPPED, delivery.run(tasks, settings, today, true) { fail(); false })
    }

    @Test fun eachRunUsesProvidedFreshTasksRatherThanPreviousSelection() {
        val history = History()
        val delivery = DailyReminderDelivery(history)
        val settings = AppSettings(remindersEnabled = true)
        val original = listOf(task("a", 1))
        assertEquals(ReminderDelivery.SKIPPED, delivery.run(original.map {
            it.copy(completed = true, completedAt = created)
        }, settings, today, true) { fail(); false })
        assertEquals(ReminderDelivery.SENT, delivery.run(original, settings, today, true) { true })
    }
}
