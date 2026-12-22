package ru.university.studentplanner.ui.screens


import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.StudyTasksState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyTaskFormScreen(
    initial: StudyTask?, editing: Boolean, subjects: List<String>, state: StudyTasksState,
    onSave: (StudyTask) -> Unit, onCancel: () -> Unit
) {
    if (state.loading) {
        ScreenContent { CircularProgressIndicator() }
        return
    }
    if (editing && initial == null) {
        ScreenContent { InfoCard("Задание не найдено", "Возможно, оно уже удалено.") }
        return
    }
    val id = rememberSaveable { initial?.id ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable { initial?.createdAt?.toString() ?: Instant.now().toString() }
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var subject by rememberSaveable { mutableStateOf(initial?.subject.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(initial?.description.orEmpty()) }
    var dueEpoch by rememberSaveable { mutableStateOf(initial?.dueDate?.toEpochDay()) }
    var priority by rememberSaveable { mutableStateOf((initial?.priority ?: TaskPriority.MEDIUM).name) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var dateDialog by rememberSaveable { mutableStateOf(false) }
    var subjectMenu by rememberSaveable { mutableStateOf(false) }
    val dueDate = dueEpoch?.let { LocalDate.ofEpochDay(it) }
    val enabled = !state.busy && !state.saved && state.storageError == null
    BackHandler(enabled = state.busy) { }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenContent {
            state.storageError?.let { InfoCard("Запись недоступна", it) }
            OutlinedTextField(title, { title = it }, label = { Text("Название задания *") },
                isError = error != null && title.isBlank(), enabled = enabled, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(subject, { subject = it }, label = { Text("Предмет *") },
                isError = error != null && subject.isBlank(), enabled = enabled, modifier = Modifier.fillMaxWidth())
            if (subjects.isNotEmpty()) {
                Box {
                    OutlinedButton(onClick = { subjectMenu = true }, enabled = enabled) { Text("Выбрать из расписания") }
                    DropdownMenu(expanded = subjectMenu, onDismissRequest = { subjectMenu = false }) {
                        subjects.forEach { name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { subject = name; subjectMenu = false })
                        }
                    }
                }
            }
            OutlinedTextField(description, { description = it },
                label = { Text("Описание (необязательно)") }, minLines = 3,
                enabled = enabled, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { dateDialog = true }, enabled = enabled) {
                Text(dueDate?.let { "Сдать до: ${it.taskDateTitle()}" } ?: "Указать дату сдачи *")
            }
            SectionTitle("Приоритет")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { item ->
                    FilterChip(selected = priority == item.name, onClick = { priority = item.name },
                        enabled = enabled, label = { Text(item.title) })
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(enabled = enabled, onClick = {
                    error = validateTaskFields(title, subject, dueDate)
                    if (error == null && dueDate != null) {
                        onSave(StudyTask(
                            id, title, subject, dueDate, Instant.parse(createdAt),
                            description, TaskPriority.valueOf(priority),
                            initial?.completed ?: false, initial?.completedAt
                        ))
                    }
                }) { Text(if (state.busy) "Сохранение…" else "Сохранить") }
                TextButton(onClick = onCancel, enabled = !state.busy) { Text("Отмена") }
            }
        }
    }
    if (dateDialog) {
        val windowSize = LocalWindowInfo.current.containerSize
        val density = LocalDensity.current
        val compact = windowSize.width > windowSize.height ||
            with(density) { windowSize.width.toDp() } < 360.dp || density.fontScale > 1.3f
        // DatePicker хранит дату в UTC; перевод через системный часовой пояс сдвигал бы её.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = dueDate?.takeIf { it.year in 1900..2100 }
                ?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
            initialDisplayMode = if (compact) DisplayMode.Input else DisplayMode.Picker
        )
        DatePickerDialog(
            onDismissRequest = { dateDialog = false },
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    dueEpoch = picker.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    dateDialog = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { dateDialog = false }) { Text("Отмена") } }
        ) {
            DatePicker(picker, modifier = Modifier.verticalScroll(rememberScrollState()), showModeToggle = true)
        }
    }
}


