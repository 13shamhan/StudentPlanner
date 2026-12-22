package ru.university.studentplanner.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier


import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import ru.university.studentplanner.R
import ru.university.studentplanner.ui.theme.statusColors
import ru.university.studentplanner.model.*

fun LocalDate.taskDateTitle(): String = format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyTaskCard(
    task: StudyTask, today: LocalDate, enabled: Boolean = true,
    onCompleted: ((Boolean) -> Unit)? = null, onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    val colors = statusColors()
    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> colors.overdue
        TaskPriority.MEDIUM -> colors.pending
        TaskPriority.LOW -> colors.completed
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (onEdit != null && onDelete != null) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }, enabled = enabled) {
                            Icon(painterResource(R.drawable.ic_more), "Действия с заданием «${task.title}»")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Изменить") }, onClick = { menuExpanded = false; onEdit() })
                            DropdownMenuItem(text = { Text("Удалить") }, onClick = { menuExpanded = false; onDelete() })
                        }
                    }
                }
            }
            Text(task.subject, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Сдать до: ${task.dueDate.taskDateTitle()}")
            Surface(color = priorityColor.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small) {
                Text("Приоритет: ${task.priority.title}", Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = priorityColor)
            }
            if (task.isOverdue(today)) {
                Text("Просрочено", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
            if (task.description.isNotBlank()) Text(task.description, style = MaterialTheme.typography.bodyMedium)
            if (onCompleted != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        checked = task.completed, onCheckedChange = onCompleted, enabled = enabled,
                        modifier = Modifier.semantics {
                            contentDescription = if (task.completed) "Отменить выполнение задания «${task.title}»"
                                else "Выполнить задание «${task.title}»"
                        }
                    )
                    Text(if (task.completed) "Выполнено" else "Не выполнено", Modifier.weight(1f))
                }
            }
        }
    }
}


