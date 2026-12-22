package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
import java.time.*
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

class DataResetTest {
    private class Storage(var json: String? = null) : LessonStorage, StudyTaskStorage, AppSettingsStorage {
        var fail = false
        override fun read() = json
        override fun write(json: String): Boolean {
            if (fail) return false
            this.json = json
            return true
        }
    }
    private val lesson = Lesson("one", "Физика", DayOfWeek.MONDAY,
        LocalTime.of(9, 0), LocalTime.of(10, 0), LessonType.LECTURE)
    private val task = StudyTask("one", "Реферат", "Физика", LocalDate.of(2026, 12, 13), Instant.EPOCH)

    @Test fun clearingLessonsKeepsTasksAndSettings() {
        val lessonsStorage = Storage()
        val tasksStorage = Storage()
        val settingsStorage = Storage()
        val lessons = LessonRepository(lessonsStorage)
        val tasks = StudyTaskRepository(tasksStorage)
        val settings = AppSettingsRepository(settingsStorage)
        lessons.save(lesson); tasks.save(task)
        settings.save(AppSettings(theme = AppTheme.DARK, remindersEnabled = true))
        val savedSettings = settingsStorage.json
        assertEquals(LessonResult.Success, lessons.clearData())
        assertTrue(LessonRepository(lessonsStorage).lessons.isEmpty())
        assertEquals(listOf(task), StudyTaskRepository(tasksStorage).tasks)
        assertEquals(savedSettings, settingsStorage.json)
    }

    @Test fun clearingTasksKeepsLessons() {
        val lessonsStorage = Storage()
        val tasksStorage = Storage()
        val lessons = LessonRepository(lessonsStorage)
        val tasks = StudyTaskRepository(tasksStorage)
        lessons.save(lesson); tasks.save(task)
        assertEquals(StudyTaskResult.Success, tasks.clearData())
        assertTrue(StudyTaskRepository(tasksStorage).tasks.isEmpty())
        assertEquals(listOf(lesson), LessonRepository(lessonsStorage).lessons)
    }

    @Test fun explicitClearResetsCorruptedRepositoriesAndAllowsFurtherWrites() {
        val lessonsStorage = Storage("broken")
        val tasksStorage = Storage("broken")
        val lessons = LessonRepository(lessonsStorage)
        val tasks = StudyTaskRepository(tasksStorage)
        assertNotNull(lessons.storageError); assertNotNull(tasks.storageError)
        assertEquals(LessonResult.Success, lessons.clearData())
        assertEquals(StudyTaskResult.Success, tasks.clearData())
        assertNull(lessons.storageError); assertNull(tasks.storageError)
        assertEquals("[]", lessonsStorage.json); assertEquals("[]", tasksStorage.json)
        assertEquals(LessonResult.Success, lessons.save(lesson))
        assertEquals(StudyTaskResult.Success, tasks.save(task))
    }

    @Test fun failedClearKeepsDataAndDamageProtection() {
        val storage = Storage("broken").apply { fail = true }
        val repository = StudyTaskRepository(storage)
        assertTrue(repository.clearData() is StudyTaskResult.Error)
        assertEquals("broken", storage.json)
        assertNotNull(repository.storageError)
        val normalStorage = Storage()
        val lessons = LessonRepository(normalStorage)
        lessons.save(lesson)
        normalStorage.fail = true
        assertTrue(lessons.clearData() is LessonResult.Error)
        assertEquals(listOf(lesson), lessons.lessons)
    }

    @Test fun selectedScopeCallsOnlyItsStorage() = runBlocking {
        var lessons = 0; var tasks = 0
        clearPlannerData(DataResetTarget.LESSONS, { lessons++; null }, { tasks++; null })
        assertEquals(1, lessons); assertEquals(0, tasks)
        clearPlannerData(DataResetTarget.TASKS, { lessons++; null }, { tasks++; null })
        assertEquals(1, lessons); assertEquals(1, tasks)
    }

    @Test fun bothReportsActualPartialSuccess() = runBlocking {
        val result = clearPlannerData(DataResetTarget.BOTH, { null }, { "Ошибка диска" })
        assertTrue(result.contains("Расписание: очищено."))
        assertTrue(result.contains("Учебные задания: не очищены. Ошибка диска"))
    }

    @Test fun exceptionInFirstClearStillAttemptsSecondAndDoesNotClaimSuccess() = runBlocking {
        var tasksCleared = false
        val result = clearPlannerData(DataResetTarget.BOTH, { error("Ошибка") }, { tasksCleared = true; null })
        assertTrue(result.contains("Расписание: не очищено."))
        assertTrue(result.contains("Учебные задания: очищены."))
        assertTrue(tasksCleared)
    }
}
