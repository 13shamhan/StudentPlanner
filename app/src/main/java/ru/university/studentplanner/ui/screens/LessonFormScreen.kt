package ru.university.studentplanner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import ru.university.studentplanner.data.LessonResult
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.ScheduleState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonFormScreen(
    initial: Lesson?, initialDay: Int, editing: Boolean, state: ScheduleState,
    onSave: (Lesson, Boolean) -> Unit, onCancel: () -> Unit, onDismissResult: () -> Unit
) {
    if (state.loading) {
        ScreenContent { CircularProgressIndicator() }
        return
    }
    if (editing && initial == null) {
        ScreenContent { InfoCard("Занятие не найдено", "Возможно, оно уже удалено.") }
        return
    }
    val id = rememberSaveable { initial?.id ?: UUID.randomUUID().toString() }
    var subject by rememberSaveable { mutableStateOf(initial?.subject.orEmpty()) }
    var day by rememberSaveable { mutableIntStateOf(initial?.day?.value ?: initialDay) }
    var startMinute by rememberSaveable { mutableIntStateOf(initial?.start?.let { it.hour * 60 + it.minute } ?: 540) }
    var endMinute by rememberSaveable { mutableIntStateOf(initial?.end?.let { it.hour * 60 + it.minute } ?: 630) }
    var typeName by rememberSaveable { mutableStateOf((initial?.type ?: LessonType.LECTURE).name) }
    var room by rememberSaveable { mutableStateOf(initial?.room.orEmpty()) }
    var teacher by rememberSaveable { mutableStateOf(initial?.teacher.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var timeField by rememberSaveable { mutableStateOf<String?>(null) }
    val enabled = !state.busy && state.storageError == null
    fun draft() = Lesson(id, subject, DayOfWeek.of(day),
        LocalTime.of(startMinute / 60, startMinute % 60),
        LocalTime.of(endMinute / 60, endMinute % 60),
        LessonType.valueOf(typeName), room, teacher)
    fun save(allowOverlap: Boolean) {
        val lesson = draft()
        error = lesson.validationError()
        if (error == null) onSave(lesson, allowOverlap)
    }
    BackHandler(enabled = state.busy) { }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenContent {
            state.storageError?.let { InfoCard("Запись недоступна", it) }
            OutlinedTextField(subject, { subject = it }, label = { Text("Название предмета *") },
                enabled = enabled, isError = error != null && subject.isBlank(), modifier = Modifier.fillMaxWidth())
            SectionTitle("День недели")
            DaySelector(day, enabled) { day = it.value }
            Text(DayOfWeek.of(day).fullTitle())
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { timeField = "start" }, enabled = enabled) {
                    Text("Начало: " + LocalTime.of(startMinute / 60, startMinute % 60).format(formatter))
                }
                OutlinedButton(onClick = { timeField = "end" }, enabled = enabled) {
                    Text("Окончание: " + LocalTime.of(endMinute / 60, endMinute % 60).format(formatter))
                }
            }
            SectionTitle("Тип занятия")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LessonType.entries.forEach { type ->
                    FilterChip(selected = typeName == type.name, onClick = { typeName = type.name },
                        enabled = enabled, label = { Text(type.title) })
                }
            }
            OutlinedTextField(room, { room = it }, label = { Text("Аудитория (необязательно)") },
                enabled = enabled, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(teacher, { teacher = it }, label = { Text("Преподаватель (необязательно)") },
                enabled = enabled, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            (state.saveResult as? LessonResult.Error)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { save(false) }, enabled = enabled) { Text(if (state.busy) "Сохранение…" else "Сохранить") }
                TextButton(onClick = onCancel, enabled = !state.busy) { Text("Отмена") }
            }
        }
    }
    if (state.saveResult == LessonResult.Conflict) {
        AlertDialog(
            onDismissRequest = onDismissResult,
            title = { Text("Занятия пересекаются") },
            text = { Text("В выбранный день уже есть занятие в это время. Сохранить всё равно?") },
            confirmButton = { TextButton(onClick = { save(true) }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = onDismissResult) { Text("Отмена") } }
        )
    }
    timeField?.let { field ->
        key(field) {
            val minute = if (field == "start") startMinute else endMinute
            val picker = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60, is24Hour = true)
            AlertDialog(
                onDismissRequest = { timeField = null },
                title = { Text(if (field == "start") "Время начала" else "Время окончания") },
                text = { TimeInput(state = picker) },
                confirmButton = {
                    TextButton(onClick = {
                        if (field == "start") startMinute = picker.hour * 60 + picker.minute
                        else endMinute = picker.hour * 60 + picker.minute
                        timeField = null
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { timeField = null }) { Text("Отмена") } }
            )
        }
    }
}
