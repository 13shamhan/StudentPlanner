package ru.university.studentplanner.data

import org.json.JSONObject
import java.time.LocalTime
import ru.university.studentplanner.model.*

interface AppSettingsStorage {
    fun read(): String?
    fun write(json: String): Boolean
}

object AppSettingsJson {
    fun encode(settings: AppSettings): String = JSONObject().apply {
        put("theme", settings.theme.name)
        put("enabled", settings.remindersEnabled)
        put("time", settings.reminderTime.toString())
        put("days", settings.warningDays)
        put("revision", settings.reminderRevision)
    }.toString()

    fun decode(json: String): AppSettings {
        val parser = org.json.JSONTokener(json)
        val item = parser.nextValue() as? JSONObject ?: error("Ожидались настройки")
        require(parser.nextClean() == 0.toChar())
        listOf("theme", "time", "revision").forEach { require(item.get(it) is String) }
        require(item.get("enabled") is Boolean)
        require(item.get("days") is Int)
        return AppSettings(
            theme = AppTheme.valueOf(item.getString("theme")),
            remindersEnabled = item.getBoolean("enabled"),
            reminderTime = LocalTime.parse(item.getString("time")),
            warningDays = item.getInt("days"),
            reminderRevision = item.getString("revision")
        ).also { require(it.validationError() == null) }
    }
}

class AppSettingsRepository(private val storage: AppSettingsStorage) {
    var settings = AppSettings()
        private set
    var storageError: String? = null
        private set

    init {
        try {
            settings = storage.read()?.let(AppSettingsJson::decode) ?: AppSettings()
        } catch (_: Exception) {
            storageError = "Не удалось прочитать настройки. Исходные данные не изменены; сохранение настроек заблокировано."
        }
    }

    fun save(updated: AppSettings): String? {
        storageError?.let { return it }
        updated.validationError()?.let { return it }
        return try {
            if (storage.write(AppSettingsJson.encode(updated))) {
                settings = updated
                null
            } else "Не удалось сохранить настройки. Изменения не применены."
        } catch (_: Exception) {
            "Ошибка записи настроек. Изменения не применены."
        }
    }
}

