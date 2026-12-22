package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

class TaskStatisticsTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val created = Instant.parse("2026-12-01T09:00:00Z")
    private val finished = Instant.parse("2026-12-13T10:00:00Z")

    private fun task(
        id: String, subject: String = "Математика", due: LocalDate = today,
        done: Boolean = false
    ) = StudyTask(id, "Задание $id", subject, due, created,
        completed = done, completedAt = if (done) finished else null)

    @Test fun subjectNormalizationHandlesDifferentWhitespace() {
        assertEquals("Высшая математика", normalizeSubjectName("  Высшая \t\n математика  "))
        assertEquals("Высшая математика", normalizeSubjectName("\u00A0Высшая\u00A0\u2009математика\u00A0"))
        assertEquals("БЖД", normalizeSubjectName(" БЖД "))
    }

    @Test fun caseAndSpacesMergeButDifferentSubjectsStaySeparate() {
        val tasks = listOf(
            task("a", "  Высшая   математика "),
            task("b", "высшая математика"),
            task("c", "ВЫСШАЯ\u00A0МАТЕМАТИКА"),
            task("d", "Физика")
        )
        val groups = tasks.subjectProgress(today)
        assertEquals(2, groups.size)
        assertEquals(listOf(3, 1), groups.map { it.summary.totalTasks })
        assertEquals(4, groups.sumOf { it.summary.totalTasks })
    }

    @Test fun subjectCountsAndProgressReuseSummaryRules() {
        val groups = listOf(
            task("a", done = true),
            task("b", due = today.minusDays(1)),
            task("c"),
            task("d", "Физика", done = true),
            task("e", "физика", done = true)
        ).subjectProgress(today)
        val math = groups.first { it.subject.lowercase().contains("математика") }.summary
        val physics = groups.first { it.subject.lowercase().contains("физика") }.summary
        assertEquals(3, math.totalTasks)
        assertEquals(1, math.completedTasks)
        assertEquals(2, math.activeTasks)
        assertEquals(1, math.overdueTasks)
        assertEquals(1f / 3f, math.completionProgress, 0.0001f)
        assertEquals(2, physics.totalTasks)
        assertEquals(2, physics.completedTasks)
        assertEquals(1f, physics.completionProgress, 0f)
    }

    @Test fun groupNamesAndAlphabeticalOrderAreStableWhenInputOrderChanges() {
        val tasks = listOf(task("a", "физика"), task("b", "Математика"),
            task("c", "Алгебра"), task("d", "ФИЗИКА"))
        val expected = tasks.subjectProgress(today)
        assertEquals(listOf("Алгебра", "Математика", "ФИЗИКА"), expected.map { it.subject })
        assertEquals(expected, tasks.reversed().subjectProgress(today))
        assertEquals("физика", tasks.first().subject) // Исходные записи не переписываются.
    }

    @Test fun emptyListHasNoSubjectsAndNeutralEmptySegments() {
        val tasks = emptyList<StudyTask>()
        assertTrue(tasks.subjectProgress(today).isEmpty())
        val summary = tasks.taskSummary(today)
        assertEquals(TaskSegments(0, 0, 0), summary.taskSegments())
        assertEquals(0, summary.taskSegments().total)
        assertEquals(0f, summary.completionProgress, 0f)
    }

    @Test fun segmentsAreDisjointAndSumToTotalWithoutDoubleCountingOverdue() {
        val tasks = listOf(
            task("done", due = today.minusDays(5), done = true),
            task("today"),
            task("tomorrow", due = today.plusDays(1)),
            task("late", due = today.minusDays(1))
        )
        val summary = tasks.taskSummary(today)
        val segments = summary.taskSegments()
        assertEquals(TaskSegments(1, 2, 1), segments)
        assertEquals(summary.totalTasks, segments.total)
        assertEquals(summary.activeTasks, segments.pending + segments.overdue)
        assertEquals(0.25f, summary.completionProgress, 0f)
    }

    @Test fun allCompletedUseOnlyGreenSegmentIncludingPastDeadlines() {
        val summary = listOf(task("a", done = true),
            task("b", due = today.minusDays(1), done = true)).taskSummary(today)
        assertEquals(TaskSegments(2, 0, 0), summary.taskSegments())
        assertEquals(1f, summary.completionProgress, 0f)
    }

    @Test fun allOverdueUseOnlyRedSegment() {
        val summary = listOf(task("a", due = today.minusDays(1)),
            task("b", due = today.minusDays(10))).taskSummary(today)
        assertEquals(TaskSegments(0, 0, 2), summary.taskSegments())
        assertEquals(0f, summary.completionProgress, 0f)
    }

    @Test fun allPendingUseOnlyOrangeSegment() {
        val summary = listOf(task("a"), task("b", due = today.plusDays(1))).taskSummary(today)
        assertEquals(TaskSegments(0, 2, 0), summary.taskSegments())
        assertEquals(0f, summary.completionProgress, 0f)
    }

    @Test fun calendarDateMovesTaskBetweenSegmentsAndSubjectSummary() {
        val tasks = listOf(task("a"))
        assertEquals(TaskSegments(0, 1, 0), tasks.taskSummary(today).taskSegments())
        assertEquals(TaskSegments(0, 0, 1), tasks.taskSummary(today.plusDays(1)).taskSegments())
        assertEquals(1, tasks.subjectProgress(today.plusDays(1)).single().summary.overdueTasks)
    }

    @Test fun statisticsFollowSavedCreationEditCompletionUndoAndDeletion() {
        val repository = StudyTaskRepository(object : StudyTaskStorage {
            private var json: String? = null
            override fun read() = json
            override fun write(json: String): Boolean { this.json = json; return true }
        })
        repository.save(task("a"))
        repository.save(task("b", "Физика", today.minusDays(1)))
        assertEquals(2, repository.tasks.subjectProgress(today).size)
        assertEquals(TaskSegments(0, 1, 1), repository.tasks.taskSummary(today).taskSegments())

        repository.save(task("b", "математика", today.plusDays(1)))
        val editedGroup = repository.tasks.subjectProgress(today).single()
        assertEquals(2, editedGroup.summary.totalTasks)
        assertEquals(TaskSegments(0, 2, 0), repository.tasks.taskSummary(today).taskSegments())

        repository.setCompleted("a", true, finished)
        assertEquals(TaskSegments(1, 1, 0), repository.tasks.taskSummary(today).taskSegments())
        assertEquals(0.5f, repository.tasks.subjectProgress(today).single().summary.completionProgress, 0f)

        repository.setCompleted("a", false, finished)
        assertEquals(0f, repository.tasks.subjectProgress(today).single().summary.completionProgress, 0f)
        repository.delete("b")
        assertEquals(1, repository.tasks.subjectProgress(today).single().summary.totalTasks)
        repository.delete("a")
        assertTrue(repository.tasks.subjectProgress(today).isEmpty())
        assertEquals(TaskSegments(0, 0, 0), repository.tasks.taskSummary(today).taskSegments())
    }
}
