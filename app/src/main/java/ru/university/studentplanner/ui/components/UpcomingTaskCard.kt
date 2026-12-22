package ru.university.studentplanner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import ru.university.studentplanner.R
import ru.university.studentplanner.model.StudyTask
import ru.university.studentplanner.ui.theme.statusColors

@Composable
fun UpcomingTaskCard(task: StudyTask, today: LocalDate) {
    val overdue = task.isOverdue(today)
    val accent = if (overdue) statusColors().overdue else MaterialTheme.colorScheme.primary
    Card(
        Modifier.fillMaxWidth(),
        border = if (overdue) BorderStroke(1.dp, accent) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (overdue) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (overdue) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            Text(task.subject, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(if (overdue) R.drawable.ic_overdue else R.drawable.ic_calendar),
                    contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text("Сдать до: ${task.dueDate.taskDateTitle()}", style = MaterialTheme.typography.bodyMedium)
            }
            if (overdue) Text("Просрочено", color = accent, style = MaterialTheme.typography.labelLarge)
        }
    }
}
