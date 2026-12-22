package ru.university.studentplanner.ui.screens

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import ru.university.studentplanner.R
import java.time.DayOfWeek
import ru.university.studentplanner.model.forDay
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.ScheduleState

@Composable
fun ScheduleScreen(
    selectedDay: Int, state: ScheduleState,
    onDaySelected: (DayOfWeek) -> Unit, onAdd: () -> Unit,
    onEdit: (String) -> Unit, onDelete: (String) -> Unit
) {
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val lessons = state.lessons.forDay(DayOfWeek.of(selectedDay))
    ScreenContent {
        SectionTitle(stringResource(R.string.choose_day))
        DaySelector(selectedDay, onSelect = onDaySelected)
        SectionTitle(DayOfWeek.of(selectedDay).fullTitle().replaceFirstChar { it.uppercase() })
        Text("Занятий: ${lessons.size}")
        state.storageError?.let { InfoCard("Ошибка чтения расписания", it) }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = onAdd, enabled = !state.loading && !state.busy && state.storageError == null) {
            Text("Добавить занятие")
        }
        when {
            state.loading -> CircularProgressIndicator()
            state.storageError != null -> Unit
            lessons.isEmpty() -> InfoCard(stringResource(R.string.no_lessons), "Добавьте первое занятие в расписание.")
            else -> lessons.forEach { lesson ->
                LessonCard(lesson,
                    onEdit = { if (!state.busy) onEdit(lesson.id) },
                    onDelete = { if (!state.busy) deleteId = lesson.id })
            }
        }
    }
    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Удалить занятие?") },
            text = { Text("Занятие будет удалено из еженедельного расписания.") },
            confirmButton = { TextButton(onClick = { deleteId = null; onDelete(id) }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Отмена") } }
        )
    }
}
