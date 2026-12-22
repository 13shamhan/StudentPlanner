package ru.university.studentplanner.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.StudyTasksState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    state: StudyTasksState, filter: TaskFilter, today: LocalDate,
    onFilter: (TaskFilter) -> Unit, onAdd: () -> Unit, onEdit: (String) -> Unit,
    onCompleted: (String, Boolean) -> Unit, onDelete: (String) -> Unit
) {
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = state.tasks.filteredTasks(filter, today)
    val enabled = !state.loading && !state.busy && state.storageError == null
    ScreenContent {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskFilter.entries.forEach { item ->
                FilterChip(selected = filter == item, onClick = { onFilter(item) }, label = { Text(item.title) })
            }
        }
        Button(onClick = onAdd, enabled = enabled) { Text("Добавить задание") }
        when {
            state.loading -> CircularProgressIndicator()
            state.storageError != null -> InfoCard("Ошибка чтения заданий", state.storageError)
            visible.isEmpty() -> {
                val title = if (state.tasks.isEmpty()) "Заданий пока нет" else when (filter) {
                    TaskFilter.ALL -> "Заданий пока нет"
                    TaskFilter.ACTIVE -> "Нет активных заданий"
                    TaskFilter.COMPLETED -> "Нет выполненных заданий"
                    TaskFilter.OVERDUE -> "Нет просроченных заданий"
                }
                InfoCard(title, if (state.tasks.isEmpty()) "Добавьте задание, чтобы следить за сроками сдачи."
                    else "По выбранному фильтру ничего не найдено.")
            }
            else -> {
                if (filter == TaskFilter.ALL) {
                    SectionTitle("Активные")
                    if (visible.none { !it.completed }) Text("Активных заданий нет")
                }
                var completedHeadingShown = false
                visible.forEach { task ->
                    if (filter == TaskFilter.ALL && task.completed && !completedHeadingShown) {
                        SectionTitle("Выполненные")
                        completedHeadingShown = true
                    }
                    key(task.id) {
                        StudyTaskCard(task, today, enabled,
                            onCompleted = { onCompleted(task.id, it) },
                            onEdit = { onEdit(task.id) }, onDelete = { deleteId = task.id })
                    }
                }
                if (filter == TaskFilter.ALL && !completedHeadingShown) {
                    SectionTitle("Выполненные")
                    Text("Выполненных заданий нет")
                }
            }
        }
    }
    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Удалить задание?") },
            text = { Text("Задание будет удалено. Это действие нельзя отменить.") },
            confirmButton = { TextButton(
                onClick = { deleteId = null; onDelete(id) }, enabled = enabled
            ) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Отмена") } }
        )
    }
}
