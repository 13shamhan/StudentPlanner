package ru.university.studentplanner.ui.screens

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.university.studentplanner.R
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.ScheduleState
import ru.university.studentplanner.viewmodel.StudyTasksState

@Composable
fun HomeScreen(
    summary: PlannerSummary, state: ScheduleState, tasks: StudyTasksState,
    today: LocalDate, onAllTasks: () -> Unit, onTodaySchedule: () -> Unit
) {
    val lessons = state.lessons.forDay(today.dayOfWeek)
    val upcoming = tasks.tasks.upcomingTasks(today)
    val lessonsAvailable = !state.loading && state.storageError == null
    val tasksAvailable = !tasks.loading && tasks.storageError == null
    ScreenContent {
        Text(today.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))),
            style = MaterialTheme.typography.headlineSmall)
        Text(today.dayOfWeek.fullTitle().replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        MetricGrid(listOf(
            MetricItem(stringResource(R.string.lessons_today),
                if (lessonsAvailable) summary.lessonsToday else null,
                R.drawable.ic_calendar, MaterialTheme.colorScheme.primary,
                if (state.loading) "Загрузка…" else if (!lessonsAvailable) "Недоступно" else null),
            MetricItem(stringResource(R.string.active_tasks),
                if (tasksAvailable) summary.activeTasks else null,
                R.drawable.ic_tasks, MaterialTheme.colorScheme.primary,
                if (tasks.loading) "Загрузка…" else if (!tasksAvailable) "Недоступно" else null)
        ))
        if (tasksAvailable) TaskProgressCard(summary)
        SectionTitle(stringResource(R.string.schedule_today))
        when {
            state.loading -> CircularProgressIndicator()
            state.storageError != null -> InfoCard("Ошибка чтения расписания", state.storageError)
            lessons.isEmpty() -> InfoCard(stringResource(R.string.no_lessons_today), "Расписание свободно. Можно посмотреть занятия на другие дни.")
            else -> lessons.forEach { LessonCard(it) }
        }
        TextButton(onClick = onTodaySchedule) { Text("Полное расписание") }
        SectionTitle(stringResource(R.string.upcoming_tasks))
        when {
            tasks.loading -> CircularProgressIndicator()
            tasks.storageError != null -> InfoCard("Ошибка чтения заданий", tasks.storageError)
            upcoming.isEmpty() -> InfoCard("Нет ближайших заданий", "Все задания выполнены или пока не добавлены.")
            else -> upcoming.forEach { UpcomingTaskCard(it, today) }
        }
        TextButton(onClick = onAllTasks) { Text("Все задания") }
    }
}
