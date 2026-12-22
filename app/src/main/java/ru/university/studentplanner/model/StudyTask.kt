package ru.university.studentplanner.model

import java.time.Instant
import java.time.LocalDate

enum class TaskPriority(val title: String, val rank: Int) {
    LOW("Низкий", 0), MEDIUM("Средний", 1), HIGH("Высокий", 2)
}

enum class TaskFilter(val title: String) {
    ALL("Все"), ACTIVE("Активные"), COMPLETED("Выполненные"), OVERDUE("Просроченные")
}

fun validateTaskFields(title: String, subject: String, dueDate: LocalDate?): String? = when {
    title.isBlank() -> "Введите название задания."
    subject.isBlank() -> "Введите название предмета."
    dueDate == null -> "Укажите дату сдачи."
    else -> null
}

data class StudyTask(
    val id: String,
    val title: String,
    val subject: String,
    val dueDate: LocalDate,
    val createdAt: Instant,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val completed: Boolean = false,
    val completedAt: Instant? = null
) {
    fun isOverdue(today: LocalDate): Boolean = !completed && dueDate < today

    fun normalized() = copy(
        title = title.trim().replace(Regex("\\s+"), " "),
        subject = subject.trim().replace(Regex("\\s+"), " "),
        description = description.trim().replace(Regex("[ \\t]+"), " ")
    )

    fun validationError(): String? =
        validateTaskFields(title, subject, dueDate) ?: when {
            id.isBlank() -> "Не удалось определить задание."
            completed != (completedAt != null) -> "Статус задания не соответствует дате выполнения."
            else -> null
        }
}

// Одни и те же правила используются экраном заданий, главной и тестами.
private val activeTaskOrder = compareBy<StudyTask> { it.dueDate }
    .thenByDescending { it.priority.rank }.thenBy { it.id }
private val completedTaskOrder = compareByDescending<StudyTask> { it.completedAt }.thenBy { it.id }

fun List<StudyTask>.filteredTasks(filter: TaskFilter, today: LocalDate): List<StudyTask> {
    val active = filterNot { it.completed }.sortedWith(activeTaskOrder)
    val done = filter { it.completed }.sortedWith(completedTaskOrder)
    return when (filter) {
        TaskFilter.ALL -> active + done
        TaskFilter.ACTIVE -> active
        TaskFilter.COMPLETED -> done
        TaskFilter.OVERDUE -> active.filter { it.isOverdue(today) }
    }
}

fun List<StudyTask>.upcomingTasks(today: LocalDate): List<StudyTask> =
    filterNot { it.completed }.sortedWith(
        compareByDescending<StudyTask> { it.isOverdue(today) }
            .then(activeTaskOrder)
    ).take(3)

fun List<StudyTask>.taskSummary(today: LocalDate, lessonsToday: Int = 0) = PlannerSummary(
    lessonsToday = lessonsToday,
    totalTasks = size,
    completedTasks = count { it.completed },
    overdueTasks = count { it.isOverdue(today) }
)
