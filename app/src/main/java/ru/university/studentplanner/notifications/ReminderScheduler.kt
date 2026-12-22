package ru.university.studentplanner.notifications

import android.content.Context
import android.util.Log
import androidx.work.*
import java.time.ZonedDateTime
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

object ReminderScheduler {
    private const val NAME = "student_planner_daily_reminder"
    const val REVISION = "revision"
    private const val ZONE = "zone"
    // Один процесс: сохранение настроек и фоновая проверка не выполняются одновременно.
    val lock = Any()

    fun refresh(context: Context, replace: Boolean = false): String? = synchronized(lock) {
        try {
            PlannerNotifications.createChannel(context)
            val repository = AppSettingsRepository(PreferencesAppSettingsStorage(context))
            val manager = WorkManager.getInstance(context)
            val settings = repository.settings
            if (repository.storageError != null || !settings.remindersEnabled || !PlannerNotifications.allowed(context)) {
                manager.cancelUniqueWork(NAME).result.get()
            } else {
                val existing = manager.getWorkInfosForUniqueWork(NAME).get().filterNot { it.state.isFinished }
                val tag = revisionTag(settings)
                val matching = existing.any { tag in it.tags && ZonedDateTime.now().zone.id in it.tags }
                val policy = if (replace || !matching) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
                manager.enqueueUniqueWork(NAME, policy, request(settings)).result.get()
            }
            null
        } catch (error: Exception) {
            Log.e("StudentPlanner", "Не удалось изменить расписание напоминаний", error)
            "Настройки сохранены, но не удалось обновить фоновую задачу. Повторите попытку, открыв приложение."
        }
    }

    fun execute(context: Context, revision: String?, stopped: () -> Boolean) = synchronized(lock) {
        if (stopped()) return@synchronized
        val storage = PreferencesAppSettingsStorage(context)
        val settingsRepository = AppSettingsRepository(storage)
        val settings = settingsRepository.settings
        if (settingsRepository.storageError != null || !settings.remindersEnabled) return@synchronized
        try {
            PlannerNotifications.createChannel(context)
            val now = ZonedDateTime.now()
            if (settings.reminderRevision == revision && now.toLocalTime() >= settings.reminderTime &&
                PlannerNotifications.allowed(context)) {
                // Всегда читаем свежий JSON; в WorkRequest нет копий учебных заданий.
                val tasks = StudyTaskRepository(PreferencesStudyTaskStorage(context))
                if (tasks.storageError != null) {
                    Log.w("StudentPlanner", tasks.storageError.orEmpty())
                } else {
                    val delivery = DailyReminderDelivery(storage).run(
                        tasks.tasks, settings, now.toLocalDate(), allowed = true
                    ) { selected ->
                        !stopped() && PlannerNotifications.automatic(context, selected.size, settings.warningDays)
                    }
                    if (delivery == ReminderDelivery.FAILED) Log.w("StudentPlanner", "Не удалось отправить напоминание")
                }
            }
        } catch (error: Exception) {
            Log.e("StudentPlanner", "Ошибка фоновой проверки", error)
        } finally {
            // Следующий локальный день вычисляется заново, а не как фиксированные 24 часа.
            // APPEND_OR_REPLACE добавляет только последовательного преемника текущего Worker.
            if (!stopped() && PlannerNotifications.allowed(context)) {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request(settings)
                ).result.get()
            }
        }
    }

    private fun revisionTag(settings: AppSettings) = "settings:" + settings.reminderRevision

    private fun request(settings: AppSettings): OneTimeWorkRequest {
        val now = ZonedDateTime.now()
        return OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(reminderDelay(now, settings.reminderTime))
            .setInputData(workDataOf(REVISION to settings.reminderRevision, ZONE to now.zone.id))
            .addTag(revisionTag(settings)).addTag(now.zone.id)
            .build()
    }
}

