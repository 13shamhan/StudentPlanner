package ru.university.studentplanner

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.LocalTime
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

class StudyTaskRepositoryTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val created = Instant.parse("2026-12-01T09:00:00Z")
    private val finished = Instant.parse("2026-12-13T10:30:00Z")

    private class MemoryStorage(var json: String? = null) : StudyTaskStorage, LessonStorage {
        var writes = 0
        var fail = false
        var throwOnWrite = false
        override fun read() = json
        override fun write(json: String): Boolean {
            writes++
            if (throwOnWrite) error("Нет доступа к файлу")
            if (fail) return false
            this.json = json
            return true
        }
    }

    private fun task(
        id: String = "a", due: LocalDate = today, priority: TaskPriority = TaskPriority.MEDIUM
    ) = StudyTask(id, "Решить задачи", "Математика", due, created, priority = priority)

    @Test fun createAndRestoreWithDefaults() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        assertEquals(StudyTaskResult.Success, repository.save(task()))
        val restored = StudyTaskRepository(storage).tasks.single()
        assertEquals(task(), restored)
        assertFalse(restored.completed)
        assertNull(restored.completedAt)
        assertEquals(TaskPriority.MEDIUM, restored.priority)
    }

    @Test fun editAndRepeatedSaveDoNotDuplicate() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        repository.save(task())
        val edited = task().copy(title = "Другое задание", subject = "Физика",
            dueDate = today.minusDays(2), priority = TaskPriority.HIGH, description = "Вариант 2")
        repeat(3) { assertEquals(StudyTaskResult.Success, repository.save(edited)) }
        assertEquals(listOf(edited), repository.tasks)
        assertEquals(listOf(edited), StudyTaskRepository(storage).tasks)
    }

    @Test fun editPreservesOriginalHistoryAndCompletion() {
        val repository = StudyTaskRepository(MemoryStorage())
        repository.save(task())
        repository.setCompleted("a", true, finished)
        repository.save(task().copy(title = "Новая формулировка", createdAt = finished.plusSeconds(10)))
        val edited = repository.tasks.single()
        assertEquals(created, edited.createdAt)
        assertTrue(edited.completed)
        assertEquals(finished, edited.completedAt)
        assertEquals("Новая формулировка", edited.title)
    }

    @Test fun editActiveTaskCannotChangeStatusThroughForm() {
        val repository = StudyTaskRepository(MemoryStorage())
        repository.save(task())
        repository.save(task().copy(completed = true, completedAt = finished))
        assertFalse(repository.tasks.single().completed)
        assertNull(repository.tasks.single().completedAt)
    }

    @Test fun deletePersistsAndLeavesOtherTasks() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        repository.save(task())
        repository.save(task("b"))
        assertEquals(StudyTaskResult.Success, repository.delete("a"))
        assertEquals(listOf(task("b")), StudyTaskRepository(storage).tasks)
    }

    @Test fun completionAndUndoAreSaved() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        repository.save(task(due = today.minusDays(1)))
        assertEquals(StudyTaskResult.Success, repository.setCompleted("a", true, finished))
        val done = StudyTaskRepository(storage).tasks.single()
        assertTrue(done.completed)
        assertEquals(finished, done.completedAt)
        assertFalse(done.isOverdue(today))
        assertEquals(StudyTaskResult.Success, repository.setCompleted("a", false, finished.plusSeconds(1)))
        val undone = StudyTaskRepository(storage).tasks.single()
        assertFalse(undone.completed)
        assertNull(undone.completedAt)
        assertTrue(undone.isOverdue(today))
    }

    @Test fun repeatedCompletionKeepsFirstDate() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        repository.save(task())
        repository.setCompleted("a", true, finished)
        val writesBefore = storage.writes
        assertEquals(StudyTaskResult.Success, repository.setCompleted("a", true, finished.plusSeconds(60)))
        assertEquals(finished, repository.tasks.single().completedAt)
        assertEquals(writesBefore, storage.writes)
    }

    @Test fun completionOfMissingIdIsAnError() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        assertTrue(repository.setCompleted("missing", true, finished) is StudyTaskResult.Error)
        assertEquals(0, storage.writes)
    }

    @Test fun requiredFieldsAreValidated() {
        assertNotNull(validateTaskFields(" \t ", "Предмет", today))
        assertNotNull(validateTaskFields("Название", "\n ", today))
        assertNotNull(validateTaskFields("Название", "Предмет", null))
        assertNull(validateTaskFields("Название", "Предмет", today))
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        assertTrue(repository.save(task().copy(title = "  ")) is StudyTaskResult.Error)
        assertTrue(repository.save(task().copy(subject = "\t")) is StudyTaskResult.Error)
        assertTrue(repository.save(task().copy(id = "")) is StudyTaskResult.Error)
        assertEquals(0, storage.writes)
    }
    @Test fun inconsistentCompletionIsRejected() {
        val repository = StudyTaskRepository(MemoryStorage())
        assertTrue(repository.save(task().copy(completed = true)) is StudyTaskResult.Error)
        assertTrue(repository.save(task().copy(completedAt = finished)) is StudyTaskResult.Error)
        assertTrue(repository.tasks.isEmpty())
    }

    @Test fun whitespaceIsNormalizedAndDescriptionKeepsParagraphs() {
        val repository = StudyTaskRepository(MemoryStorage())
        repository.save(task().copy(title = "  Решить   задачи  ", subject = " Высшая\t математика ",
            description = "  Первый   пункт\nВторой  пункт  "))
        val saved = repository.tasks.single()
        assertEquals("Решить задачи", saved.title)
        assertEquals("Высшая математика", saved.subject)
        assertEquals("Первый пункт\nВторой пункт", saved.description)
    }
    @Test fun yesterdayIsOverdueTodayAndTomorrowAreNot() {
        assertTrue(task(due = today.minusDays(1)).isOverdue(today))
        assertFalse(task().isOverdue(today))
        assertFalse(task(due = today.plusDays(1)).isOverdue(today))
        assertFalse(task(due = today.minusDays(10)).copy(completed = true, completedAt = finished).isOverdue(today))
    }

    @Test fun pastDueDateCanBeSaved() {
        val repository = StudyTaskRepository(MemoryStorage())
        assertEquals(StudyTaskResult.Success, repository.save(task(due = today.minusDays(100))))
        assertTrue(repository.tasks.single().isOverdue(today))
    }

    @Test fun dateChangeRecalculatesOverdueAndSummaryWithoutDataChanges() {
        val tasks = listOf(task())
        assertFalse(tasks.single().isOverdue(today))
        assertTrue(tasks.single().isOverdue(today.plusDays(1)))
        assertEquals(0, tasks.taskSummary(today).overdueTasks)
        assertEquals(1, tasks.taskSummary(today.plusDays(1)).overdueTasks)
        assertTrue(tasks.filteredTasks(TaskFilter.OVERDUE, today).isEmpty())
        assertEquals(1, tasks.filteredTasks(TaskFilter.OVERDUE, today.plusDays(1)).size)
    }

    @Test fun filtersIncludeOverdueInActiveAndSeparateCompleted() {
        val active = task("active", today.plusDays(1))
        val overdue = task("late", today.minusDays(1))
        val done = task("done", today.minusDays(5)).copy(completed = true, completedAt = finished)
        val tasks = listOf(done, active, overdue)
        assertEquals(listOf(overdue, active, done), tasks.filteredTasks(TaskFilter.ALL, today))
        assertEquals(listOf(overdue, active), tasks.filteredTasks(TaskFilter.ACTIVE, today))
        assertEquals(listOf(done), tasks.filteredTasks(TaskFilter.COMPLETED, today))
        assertEquals(listOf(overdue), tasks.filteredTasks(TaskFilter.OVERDUE, today))
    }

    @Test fun activeSortsByDateBeforePriorityAndUsesDescendingPriorityForSameDate() {
        val tasks = listOf(
            task("low", priority = TaskPriority.LOW),
            task("tomorrow", today.plusDays(1), TaskPriority.HIGH),
            task("high", priority = TaskPriority.HIGH),
            task("yesterday", today.minusDays(1), TaskPriority.LOW),
            task("medium", priority = TaskPriority.MEDIUM)
        )
        assertEquals(listOf("yesterday", "high", "medium", "low", "tomorrow"),
            tasks.filteredTasks(TaskFilter.ACTIVE, today).map { it.id })
    }

    @Test fun completedSortsByMostRecentCompletion() {
        val older = task("older").copy(completed = true, completedAt = finished.minusSeconds(1))
        val newer = task("newer", today.minusDays(5)).copy(completed = true, completedAt = finished)
        assertEquals(listOf(newer, older), listOf(older, newer).filteredTasks(TaskFilter.COMPLETED, today))
    }

    @Test fun upcomingTakesThreeActiveWithOverdueFirst() {
        val overdue = task("late", today.minusDays(5))
        val dueNowHigh = task("now-high", priority = TaskPriority.HIGH)
        val dueNowLow = task("now-low", priority = TaskPriority.LOW)
        val future = task("future", today.plusDays(1))
        val done = task("done", today.minusDays(10)).copy(completed = true, completedAt = finished)
        val tasks = listOf(future, dueNowLow, done, dueNowHigh, overdue)
        assertEquals(listOf(overdue, dueNowHigh, dueNowLow), tasks.upcomingTasks(today))
        assertEquals(listOf(overdue), listOf(overdue, done).upcomingTasks(today))
    }

    @Test fun summaryCountsAndProgressUseActualTasks() {
        val tasks = listOf(task("late", today.minusDays(1)), task("active"),
            task("done").copy(completed = true, completedAt = finished),
            task("done2", today.minusDays(10)).copy(completed = true, completedAt = finished))
        val summary = tasks.taskSummary(today, lessonsToday = 3)
        assertEquals(3, summary.lessonsToday)
        assertEquals(4, summary.totalTasks)
        assertEquals(2, summary.completedTasks)
        assertEquals(2, summary.activeTasks)
        assertEquals(1, summary.overdueTasks)
        assertEquals(0.5f, summary.completionProgress, 0f)
    }

    @Test fun emptyListsHaveNoResultsAndZeroProgress() {
        val tasks = emptyList<StudyTask>()
        TaskFilter.entries.forEach { assertTrue(tasks.filteredTasks(it, today).isEmpty()) }
        assertTrue(tasks.upcomingTasks(today).isEmpty())
        val summary = tasks.taskSummary(today)
        assertEquals(PlannerSummary(), summary)
        assertEquals(0f, summary.completionProgress, 0f)
    }

    @Test fun allCompletedHasFullProgressAndNoOverdue() {
        val tasks = listOf(task(due = today.minusDays(1)).copy(completed = true, completedAt = finished))
        assertEquals(1f, tasks.taskSummary(today).completionProgress, 0f)
        assertEquals(0, tasks.taskSummary(today).overdueTasks)
        assertEquals(0, tasks.taskSummary(today).activeTasks)
    }

    @Test fun jsonRoundTripForAllPrioritiesAndOptionalDescription() {
        TaskPriority.entries.forEach { priority ->
            val source = listOf(task("active", priority = priority),
                task("done", priority = priority).copy(description = "Текст \"с кавычками\"\nСтрока 2",
                    completed = true, completedAt = finished))
            assertEquals(source, StudyTaskJson.decode(StudyTaskJson.encode(source)))
        }
    }
    @Test fun overdueIsNotStoredAsFlag() {
        val json = StudyTaskJson.encode(listOf(task(due = today.minusDays(1))))
        assertFalse(json.contains("overdue", ignoreCase = true))
        assertTrue(StudyTaskJson.decode(json).single().isOverdue(today))
    }

    @Test fun missingOptionalDescriptionCanBeRestored() {
        val objectJson = JSONArray(StudyTaskJson.encode(listOf(task()))).getJSONObject(0)
        objectJson.remove("description")
        objectJson.remove("completedAt")
        assertEquals(listOf(task()), StudyTaskJson.decode(JSONArray().put(objectJson).toString()))
    }

    @Test fun absentStorageAndEmptyArrayAreValid() {
        listOf(null, "[]", "  [] \n").forEach {
            val repository = StudyTaskRepository(MemoryStorage(it))
            assertNull(repository.storageError)
            assertTrue(repository.tasks.isEmpty())
        }
    }
    @Test fun damagedJsonIsProtectedFromAllMutations() {
        listOf("", "null", "{}", "[{}]", "{broken", "[]garbage", "[1]").forEach { invalid ->
            val storage = MemoryStorage(invalid)
            val repository = StudyTaskRepository(storage)
            assertNotNull(repository.storageError)
            assertTrue(repository.save(task()) is StudyTaskResult.Error)
            assertTrue(repository.delete("a") is StudyTaskResult.Error)
            assertTrue(repository.setCompleted("a", true, finished) is StudyTaskResult.Error)
            assertEquals(0, storage.writes)
            assertEquals(invalid, storage.json)
        }
    }

    @Test fun invalidFieldsAndDuplicateIdsProtectOriginalJson() {
        val original = JSONArray(StudyTaskJson.encode(listOf(task()))).getJSONObject(0)
        val invalidObjects = listOf(
            JSONObject(original.toString()).put("title", " "),
            JSONObject(original.toString()).put("subject", ""),
            JSONObject(original.toString()).put("dueDate", "2026-02-30"),
            JSONObject(original.toString()).put("dueDate", JSONObject.NULL),
            JSONObject(original.toString()).put("priority", "UNKNOWN"),
            JSONObject(original.toString()).put("completed", "true"),
            JSONObject(original.toString()).put("completed", true),
            JSONObject(original.toString()).put("completedAt", finished.toString()),
            JSONObject(original.toString()).put("createdAt", "yesterday")
        )
        val invalidJson = invalidObjects.map { JSONArray().put(it).toString() } +
            StudyTaskJson.encode(listOf(task(), task()))
        invalidJson.forEach { json ->
            val storage = MemoryStorage(json)
            val repository = StudyTaskRepository(storage)
            assertNotNull(repository.storageError)
            assertTrue(repository.save(task()) is StudyTaskResult.Error)
            assertEquals(json, storage.json)
            assertEquals(0, storage.writes)
        }
    }

    @Test fun readFailureBlocksWritesWithoutCrashing() {
        var writes = 0
        val repository = StudyTaskRepository(object : StudyTaskStorage {
            override fun read(): String? = error("Недоступно")
            override fun write(json: String): Boolean { writes++; return true }
        })
        assertNotNull(repository.storageError)
        assertTrue(repository.save(task()) is StudyTaskResult.Error)
        assertEquals(0, writes)
    }

    @Test fun failedCreateDoesNotPublishUnsavedTask() {
        val storage = MemoryStorage().apply { fail = true }
        val repository = StudyTaskRepository(storage)
        assertTrue(repository.save(task()) is StudyTaskResult.Error)
        assertTrue(repository.tasks.isEmpty())
        assertNull(storage.json)
    }

    @Test fun failedEditCompletionAndDeleteKeepPreviousState() {
        val storage = MemoryStorage()
        val repository = StudyTaskRepository(storage)
        repository.save(task())
        val savedJson = storage.json
        storage.fail = true
        assertTrue(repository.save(task().copy(title = "Изменение")) is StudyTaskResult.Error)
        assertEquals(listOf(task()), repository.tasks)
        assertTrue(repository.setCompleted("a", true, finished) is StudyTaskResult.Error)
        assertFalse(repository.tasks.single().completed)
        assertNull(repository.tasks.single().completedAt)
        assertTrue(repository.delete("a") is StudyTaskResult.Error)
        assertEquals(listOf(task()), repository.tasks)
        assertEquals(savedJson, storage.json)
        assertEquals(0, repository.tasks.taskSummary(today).completedTasks)
    }

    @Test fun writeExceptionDoesNotPublishSuccessAndRetryWorks() {
        val storage = MemoryStorage().apply { throwOnWrite = true }
        val repository = StudyTaskRepository(storage)
        assertTrue(repository.save(task()) is StudyTaskResult.Error)
        assertTrue(repository.tasks.isEmpty())
        storage.throwOnWrite = false
        assertEquals(StudyTaskResult.Success, repository.save(task()))
        assertEquals(listOf(task()), repository.tasks)
    }

    @Test fun damagedTasksDoNotBlockLessons() {
        val taskStorage = MemoryStorage("broken")
        val lessonStorage = MemoryStorage()
        val tasks = StudyTaskRepository(taskStorage)
        val lessons = LessonRepository(lessonStorage)
        val lesson = Lesson("one", "Математика", DayOfWeek.MONDAY,
            LocalTime.of(9, 0), LocalTime.of(10, 0), LessonType.LECTURE)
        assertNotNull(tasks.storageError)
        assertEquals(LessonResult.Success, lessons.save(lesson))
        assertEquals(listOf(lesson), LessonRepository(lessonStorage).lessons)
        assertEquals("broken", taskStorage.json)
    }

    @Test fun damagedLessonsDoNotBlockTasks() {
        val lessonStorage = MemoryStorage("broken")
        val taskStorage = MemoryStorage()
        assertNotNull(LessonRepository(lessonStorage).storageError)
        val tasks = StudyTaskRepository(taskStorage)
        assertEquals(StudyTaskResult.Success, tasks.save(task()))
        assertEquals(listOf(task()), StudyTaskRepository(taskStorage).tasks)
        assertEquals("broken", lessonStorage.json)
    }

    @Test fun changingAndDeletingLessonDoesNotAffectTaskSubject() {
        val lessonStorage = MemoryStorage()
        val tasks = StudyTaskRepository(MemoryStorage())
        val lessons = LessonRepository(lessonStorage)
        val lesson = Lesson("one", "Математика", DayOfWeek.MONDAY,
            LocalTime.of(9, 0), LocalTime.of(10, 0), LessonType.LECTURE)
        lessons.save(lesson)
        tasks.save(task())
        lessons.save(lesson.copy(subject = "Физика"))
        lessons.delete("one")
        assertEquals("Математика", tasks.tasks.single().subject)
    }
}

