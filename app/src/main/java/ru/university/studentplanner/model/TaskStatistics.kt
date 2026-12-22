package ru.university.studentplanner.model

import java.text.Collator
import java.time.LocalDate
import java.util.Locale

data class TaskSegments(val completed: Int, val pending: Int, val overdue: Int) {
    val total: Int get() = completed + pending + overdue
}

// Просроченные уже входят в activeTasks, поэтому вычитаем их из оранжевой части.
fun PlannerSummary.taskSegments() = TaskSegments(
    completed = completedTasks,
    pending = activeTasks - overdueTasks,
    overdue = overdueTasks
)

data class SubjectProgress(val subject: String, val summary: PlannerSummary)

fun normalizeSubjectName(subject: String): String =
    subject.trim().replace(Regex("[\\s\\p{Z}]+"), " ")

fun List<StudyTask>.subjectProgress(today: LocalDate): List<SubjectProgress> {
    val groups = groupBy { normalizeSubjectName(it.subject).lowercase(Locale.ROOT) }
    val result = groups.values.map { tasks ->
        // Название выбирается одинаково независимо от порядка записей.
        val name = tasks.map { normalizeSubjectName(it.subject) }.minOrNull().orEmpty()
        SubjectProgress(name, tasks.taskSummary(today))
    }
    val collator = Collator.getInstance(Locale.forLanguageTag("ru"))
    return result.sortedWith { left, right ->
        val comparison = collator.compare(left.subject, right.subject)
        if (comparison != 0) comparison else left.subject.compareTo(right.subject)
    }
}
