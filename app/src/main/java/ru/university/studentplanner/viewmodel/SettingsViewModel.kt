package ru.university.studentplanner.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*
import ru.university.studentplanner.notifications.*

data class SettingsState(
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val storageError: String? = null,
    val message: String? = null,
    val notificationAllowed: Boolean = false,
    val permissionProblem: Boolean = false,
    val schedulingError: String? = null,
    val resetResult: String? = null,
    val version: String = ""
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(SettingsState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val (repository, version) = withContext(Dispatchers.IO) {
                AppSettingsRepository(PreferencesAppSettingsStorage(application)) to
                    application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()
            }
            mutableState.value = mutableState.value.copy(
                settings = repository.settings, loading = false,
                storageError = repository.storageError, version = version
            )
            refreshSystemState()
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val current = mutableState.value
        if (current.loading || current.busy || current.storageError != null) return
        mutableState.value = current.copy(busy = true, message = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                synchronized(ReminderScheduler.lock) {
                    val repository = AppSettingsRepository(PreferencesAppSettingsStorage(getApplication()))
                    val before = repository.settings
                    var updated = transform(before)
                    val notificationsChanged = before.remindersEnabled != updated.remindersEnabled ||
                        before.reminderTime != updated.reminderTime || before.warningDays != updated.warningDays
                    if (notificationsChanged) updated = updated.copy(reminderRevision = UUID.randomUUID().toString())
                    val error = repository.save(updated)
                    val scheduling = if (error == null) ReminderScheduler.refresh(
                        getApplication(), replace = notificationsChanged
                    ) else null
                    Triple(repository, error, scheduling)
                }
            }
            mutableState.value = mutableState.value.copy(
                settings = if (result.second == null) result.first.settings else mutableState.value.settings,
                busy = false, storageError = result.first.storageError,
                message = result.second, permissionProblem = false, schedulingError = result.third
            )
        }
    }

    fun refreshSystemState() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                PlannerNotifications.createChannel(getApplication())
                PlannerNotifications.allowed(getApplication()) to ReminderScheduler.refresh(getApplication())
            }
            mutableState.value = mutableState.value.copy(
                notificationAllowed = result.first, schedulingError = result.second,
                message = if (result.first && mutableState.value.permissionProblem) null else mutableState.value.message,
                permissionProblem = !result.first && mutableState.value.permissionProblem
            )
        }
    }

    fun permissionDenied() {
        mutableState.value = mutableState.value.copy(
            notificationAllowed = false, permissionProblem = true,
            message = "Разрешение не получено. Уведомления не работают. Их можно разрешить в системных настройках."
        )
    }

    fun blockedBySystem() {
        mutableState.value = mutableState.value.copy(permissionProblem = true,
            message = "Уведомления заблокированы Android или отключён канал. Откройте системные настройки уведомлений."
        )
    }

    fun testNotification() {
        viewModelScope.launch {
            val sent = withContext(Dispatchers.IO) {
                runCatching { PlannerNotifications.test(getApplication()) }.getOrDefault(false)
            }
            mutableState.value = mutableState.value.copy(
                notificationAllowed = PlannerNotifications.allowed(getApplication()), permissionProblem = false,
                message = if (sent) "Тестовое уведомление передано Android. Проверьте панель уведомлений."
                    else "Уведомление не отправлено. Проверьте системное разрешение и канал уведомлений."
            )
        }
    }

    fun clearData(
        target: DataResetTarget,
        clearLessons: suspend () -> String?, clearTasks: suspend () -> String?
    ) {
        if (mutableState.value.busy) return
        mutableState.value = mutableState.value.copy(busy = true, resetResult = null)
        viewModelScope.launch {
            try {
                val result = clearPlannerData(target, clearLessons, clearTasks)
                mutableState.value = mutableState.value.copy(resetResult = result)
            } finally {
                mutableState.value = mutableState.value.copy(busy = false)
            }
        }
    }
}


