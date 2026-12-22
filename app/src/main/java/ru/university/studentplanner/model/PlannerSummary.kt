package ru.university.studentplanner.model

// Числовая сводка; значения по умолчанию соответствуют пустому планировщику.
data class PlannerSummary(
    val lessonsToday: Int = 0,
    val totalTasks: Int = 0,
    val completedTasks: Int = 0,
    val overdueTasks: Int = 0
) {
    val activeTasks: Int get() = totalTasks - completedTasks
    val completionProgress: Float
        get() = if (totalTasks == 0) 0f else completedTasks.toFloat() / totalTasks
}

