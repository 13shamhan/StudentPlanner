package ru.university.studentplanner.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import ru.university.studentplanner.model.*

private val russian = Locale.forLanguageTag("ru")
fun DayOfWeek.fullTitle(): String = getDisplayName(TextStyle.FULL, russian)
private val shortDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaySelector(day: Int, enabled: Boolean = true, onSelect: (DayOfWeek) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DayOfWeek.entries.forEach {
            FilterChip(
                selected = day == it.value, enabled = enabled,
                onClick = { onSelect(it) },
                label = { Text(shortDays[it.ordinal]) }
            )
        }
    }
}

@Composable
fun LessonCard(lesson: Lesson, onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val tint = when (lesson.type) {
        LessonType.LECTURE -> MaterialTheme.colorScheme.primary
        LessonType.PRACTICE -> MaterialTheme.colorScheme.tertiary
        LessonType.LAB -> MaterialTheme.colorScheme.secondary
        LessonType.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${lesson.start.format(formatter)} – ${lesson.end.format(formatter)}",
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Text(lesson.subject, style = MaterialTheme.typography.titleLarge)
            Surface(color = tint.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small) {
                Text(lesson.type.title, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = tint)
            }
            if (lesson.room.isNotBlank()) Text("Аудитория: ${lesson.room}")
            if (lesson.teacher.isNotBlank()) Text("Преподаватель: ${lesson.teacher}")
            if (onEdit != null && onDelete != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onEdit) { Text("Изменить") }
                    TextButton(onClick = onDelete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
