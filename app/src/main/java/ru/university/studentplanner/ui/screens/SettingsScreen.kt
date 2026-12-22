package ru.university.studentplanner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.DrawableRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import ru.university.studentplanner.R
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.components.*
import ru.university.studentplanner.viewmodel.SettingsState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsState, canClear: Boolean, onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onEnable: () -> Unit, onTest: () -> Unit, onSystemSettings: () -> Unit,
    onClear: (DataResetTarget) -> Unit
) {
    var showTime by rememberSaveable { mutableStateOf(false) }
    var resetName by rememberSaveable { mutableStateOf<String?>(null) }
    val enabled = !state.busy && state.storageError == null
    BackHandler(enabled = state.busy) { }
    ScreenContent {
        if (state.loading) {
            CircularProgressIndicator()
            return@ScreenContent
        }
        state.storageError?.let { InfoCard("Ошибка чтения настроек", it) }
        state.message?.let { InfoCard("Сообщение", it) }
        SettingsSection(stringResource(R.string.appearance), R.drawable.ic_theme) {
            AppTheme.entries.forEach { theme ->
                Row(
                    Modifier.fillMaxWidth().selectable(
                        selected = state.settings.theme == theme, enabled = enabled, role = Role.RadioButton,
                        onClick = { onUpdate { it.copy(theme = theme) } }
                    ).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = state.settings.theme == theme, onClick = null, enabled = enabled)
                    Text(theme.title, Modifier.padding(start = 12.dp))
                }
            }
        }
        SettingsSection(stringResource(R.string.notifications), R.drawable.ic_notification) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Ежедневные напоминания", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = state.settings.remindersEnabled, enabled = enabled, onCheckedChange = {
                    if (it) onEnable() else onUpdate { settings -> settings.copy(remindersEnabled = false) }
                })
            }
            Text(
                when {
                    !state.notificationAllowed -> "Уведомления заблокированы Android. Автоматические напоминания не работают."
                    state.schedulingError != null -> "Фоновая задача недоступна. Напоминания пока не работают."
                    state.settings.remindersEnabled -> "Напоминания включены. Проверка выполняется ежедневно."
                    else -> "Напоминания выключены."
                },
                color = if (!state.notificationAllowed || state.schedulingError != null)
                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.schedulingError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedButton(onClick = { showTime = true }, enabled = enabled) {
                Text("Время: " + state.settings.reminderTime.format(DateTimeFormatter.ofPattern("HH:mm")))
            }
            Text("Предупреждать о сроках", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 3, 7).forEach { days ->
                    val label = when (days) { 0 -> "В день сдачи"; 1 -> "За 1 день"; 3 -> "За 3 дня"; else -> "За 7 дней" }
                    FilterChip(
                        selected = state.settings.warningDays == days, enabled = enabled,
                        onClick = { onUpdate { it.copy(warningDays = days) } }, label = { Text(label) }
                    )
                }
            }
            Text("Android может доставить напоминание немного позже выбранного времени.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onTest, enabled = !state.busy) { Text("Проверить уведомление") }
            TextButton(onClick = onSystemSettings) { Text("Системные настройки уведомлений") }
        }
        SettingsSection("Данные", R.drawable.ic_delete) {
            Text("Очистка затрагивает только выбранные учебные данные. Настройки оформления и уведомлений сохраняются.")
            DataResetTarget.entries.forEach { target ->
                OutlinedButton(onClick = { resetName = target.name }, enabled = canClear && !state.busy) {
                    Text(target.title)
                }
            }
            state.resetResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        SettingsSection("О приложении", R.drawable.ic_info) {
            Text("Student Planner", style = MaterialTheme.typography.titleLarge)
            Text("Версия: " + state.version.ifBlank { "Недоступна" })
            Text("Персональный помощник студента для организации расписания и учебных заданий")
            Text("Данные хранятся локально на устройстве. Приложение работает без интернета.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (showTime) {
        val picker = rememberTimePickerState(
            state.settings.reminderTime.hour, state.settings.reminderTime.minute, is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Время ежедневного напоминания") },
            text = { TimeInput(picker) },
            confirmButton = { TextButton(onClick = {
                showTime = false
                onUpdate { it.copy(reminderTime = LocalTime.of(picker.hour, picker.minute)) }
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Отмена") } }
        )
    }
    resetName?.let { name ->
        val target = DataResetTarget.valueOf(name)
        AlertDialog(
            onDismissRequest = { resetName = null },
            title = { Text(target.title + "?") },
            text = { Text("Выбранные данные, включая повреждённое хранилище, будут удалены. Восстановление невозможно. Настройки темы и уведомлений сохранятся.") },
            confirmButton = { TextButton(onClick = { resetName = null; onClear(target) }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { resetName = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, @DrawableRes icon: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}


