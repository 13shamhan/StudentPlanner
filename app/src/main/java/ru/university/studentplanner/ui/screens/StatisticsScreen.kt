package ru.university.studentplanner.ui.screens

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import ru.university.studentplanner.R
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.ui.theme.statusColors
import ru.university.studentplanner.viewmodel.StudyTasksState

@Composable
fun StatisticsScreen(summary: PlannerSummary, state: StudyTasksState, today: LocalDate) {
    ScreenContent {
        if (state.loading) {
            CircularProgressIndicator()
            return@ScreenContent
        }
        state.storageError?.let {
            InfoCard("Статистика недоступна", it)
            return@ScreenContent
        }
        val colors = statusColors()
        MetricGrid(listOf(
            MetricItem(stringResource(R.string.total_tasks), summary.totalTasks,
                R.drawable.ic_tasks, MaterialTheme.colorScheme.primary),
            MetricItem(stringResource(R.string.completed_tasks), summary.completedTasks,
                R.drawable.ic_done, colors.completed),
            MetricItem(stringResource(R.string.incomplete_tasks), summary.activeTasks,
                R.drawable.ic_pending, colors.pending),
            MetricItem(stringResource(R.string.overdue_tasks), summary.overdueTasks,
                R.drawable.ic_overdue, colors.overdue)
        ))
        TaskDistributionCard(summary)
        SectionTitle("Задания по предметам")
        val subjects = state.tasks.subjectProgress(today)
        if (subjects.isEmpty()) {
            InfoCard("Пока нет предметов с заданиями", "Добавьте учебное задание, чтобы увидеть прогресс по предмету.")
        } else {
            subjects.forEach { SubjectProgressCard(it) }
        }
    }
}
