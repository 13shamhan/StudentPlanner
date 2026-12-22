package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

class AppSettingsTest {
    private class Storage(var json: String? = null) : AppSettingsStorage {
        var fail = false
        var throws = false
        var writes = 0
        override fun read() = json
        override fun write(json: String): Boolean {
            writes++
            if (throws) error("Ошибка")
            if (fail) return false
            this.json = json
            return true
        }
    }

    @Test fun defaultsAreSystemOffNineAndOneDay() {
        val settings = AppSettingsRepository(Storage()).settings
        assertEquals(AppTheme.SYSTEM, settings.theme)
        assertFalse(settings.remindersEnabled)
        assertEquals(LocalTime.of(9, 0), settings.reminderTime)
        assertEquals(1, settings.warningDays)
    }

    @Test fun settingsRoundTripAllThemesAndWarningPeriods() {
        AppTheme.entries.forEach { theme ->
            listOf(0, 1, 3, 7).forEach { days ->
                val storage = Storage()
                val repository = AppSettingsRepository(storage)
                val settings = AppSettings(theme, true, LocalTime.of(18, 45), days, "revision-two")
                assertNull(repository.save(settings))
                assertEquals(settings, AppSettingsRepository(storage).settings)
            }
        }
    }

    @Test fun disablingKeepsTimePeriodAndTheme() {
        val storage = Storage()
        val repository = AppSettingsRepository(storage)
        val settings = AppSettings(AppTheme.DARK, true, LocalTime.of(21, 15), 7)
        repository.save(settings)
        repository.save(repository.settings.copy(remindersEnabled = false))
        assertEquals(settings.copy(remindersEnabled = false), AppSettingsRepository(storage).settings)
    }

    @Test fun themeUsesSystemOnlyForSystemChoice() {
        assertTrue(AppTheme.SYSTEM.isDark(true))
        assertFalse(AppTheme.SYSTEM.isDark(false))
        assertFalse(AppTheme.LIGHT.isDark(true))
        assertFalse(AppTheme.LIGHT.isDark(false))
        assertTrue(AppTheme.DARK.isDark(false))
        assertTrue(AppTheme.DARK.isDark(true))
    }

    @Test fun failedWriteKeepsPublishedSettingsAndStoredJson() {
        val storage = Storage()
        val repository = AppSettingsRepository(storage)
        repository.save(AppSettings(theme = AppTheme.DARK))
        val saved = storage.json
        storage.fail = true
        assertNotNull(repository.save(AppSettings(theme = AppTheme.LIGHT)))
        assertEquals(AppTheme.DARK, repository.settings.theme)
        assertEquals(saved, storage.json)
    }

    @Test fun writeExceptionDoesNotPublishSuccess() {
        val storage = Storage().apply { throws = true }
        val repository = AppSettingsRepository(storage)
        assertNotNull(repository.save(AppSettings(remindersEnabled = true)))
        assertFalse(repository.settings.remindersEnabled)
    }

    @Test fun corruptedSettingsAreNotSilentlyOverwritten() {
        listOf("", "{}", "broken", """{"theme":"UNKNOWN"}""",
            AppSettingsJson.encode(AppSettings()) + "garbage").forEach { json ->
            val storage = Storage(json)
            val repository = AppSettingsRepository(storage)
            assertNotNull(repository.storageError)
            assertNotNull(repository.save(AppSettings()))
            assertEquals(0, storage.writes)
            assertEquals(json, storage.json)
        }
    }

    @Test fun invalidSettingsAreRejectedWithoutWriting() {
        val storage = Storage()
        val repository = AppSettingsRepository(storage)
        assertNotNull(repository.save(AppSettings(warningDays = 2)))
        assertNotNull(repository.save(AppSettings(reminderTime = LocalTime.of(9, 0, 1))))
        assertNotNull(repository.save(AppSettings(reminderRevision = "")))
        assertEquals(0, storage.writes)
    }

    @Test fun readErrorDoesNotCrashOrWriteDefaults() {
        var writes = 0
        val repository = AppSettingsRepository(object : AppSettingsStorage {
            override fun read(): String? = error("Нет доступа")
            override fun write(json: String): Boolean { writes++; return true }
        })
        assertNotNull(repository.storageError)
        assertNotNull(repository.save(AppSettings()))
        assertEquals(0, writes)
    }
}

