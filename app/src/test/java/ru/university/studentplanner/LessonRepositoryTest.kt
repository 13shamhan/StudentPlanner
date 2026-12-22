package ru.university.studentplanner

import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import ru.university.studentplanner.data.*
import ru.university.studentplanner.model.*

class LessonRepositoryTest {
    private class MemoryStorage(var json: String? = null) : LessonStorage {
        var writes = 0
        var fail = false
        override fun read() = json
        override fun write(json: String): Boolean {
            writes++
            if (fail) return false
            this.json = json
            return true
        }
    }

    private fun lesson(
        id: String = "one", day: DayOfWeek = DayOfWeek.MONDAY,
        start: String = "09:00", end: String = "10:30"
    ) = Lesson(id, "Математика", day, LocalTime.parse(start), LocalTime.parse(end), LessonType.LECTURE)

    @Test fun addAndRestore() {
        val storage = MemoryStorage()
        val repository = LessonRepository(storage)
        assertEquals(LessonResult.Success, repository.save(lesson()))
        assertEquals(listOf(lesson()), LessonRepository(storage).lessons)
    }

    @Test fun editAndRepeatedSaveKeepOneId() {
        val repository = LessonRepository(MemoryStorage())
        repository.save(lesson())
        val edited = lesson().copy(subject = "Физика", day = DayOfWeek.FRIDAY)
        assertEquals(LessonResult.Success, repository.save(edited))
        assertEquals(LessonResult.Success, repository.save(edited))
        assertEquals(listOf(edited), repository.lessons)
    }

    @Test fun deleteIsPersistent() {
        val storage = MemoryStorage()
        val repository = LessonRepository(storage)
        repository.save(lesson())
        assertEquals(LessonResult.Success, repository.delete("one"))
        assertTrue(LessonRepository(storage).lessons.isEmpty())
    }

    @Test fun filterAndSort() {
        val lessons = listOf(
            lesson("late", start = "14:00", end = "15:00"),
            lesson("other", DayOfWeek.TUESDAY),
            lesson("early", start = "08:00", end = "09:00")
        )
        assertEquals(listOf("early", "late"), lessons.forDay(DayOfWeek.MONDAY).map { it.id })
        assertTrue(lessons.forDay(DayOfWeek.SUNDAY).isEmpty())
    }

    @Test fun countForCurrentCalendarDay() {
        val today = LocalDate.of(2026, 12, 7)
        val lessons = listOf(lesson("a", today.dayOfWeek), lesson("b", today.dayOfWeek),
            lesson("c", today.plusDays(1).dayOfWeek))
        assertEquals(2, lessons.forDay(today.dayOfWeek).size)
        assertEquals(1, lessons.forDay(today.plusDays(1).dayOfWeek).size)
    }

    @Test fun blankSubjectIsRejectedWithoutWriting() {
        val storage = MemoryStorage()
        val repository = LessonRepository(storage)
        assertTrue(repository.save(lesson().copy(subject = "  \t ")) is LessonResult.Error)
        assertEquals(0, storage.writes)
    }

    @Test fun endMustBeStrictlyAfterStart() {
        val repository = LessonRepository(MemoryStorage())
        assertTrue(repository.save(lesson(end = "09:00")) is LessonResult.Error)
        assertTrue(repository.save(lesson(end = "08:59")) is LessonResult.Error)
        assertTrue(repository.lessons.isEmpty())
    }

    @Test fun overlapNeedsExplicitConfirmation() {
        val repository = LessonRepository(MemoryStorage())
        repository.save(lesson())
        val overlapping = lesson("two", start = "10:00", end = "11:00")
        assertEquals(LessonResult.Conflict, repository.save(overlapping))
        assertEquals(1, repository.lessons.size)
        assertEquals(LessonResult.Success, repository.save(overlapping, allowOverlap = true))
        assertEquals(2, repository.lessons.size)
    }

    @Test fun boundariesAndOtherDaysDoNotConflict() {
        assertFalse(lesson().overlaps(lesson("two", start = "10:30", end = "11:00")))
        assertFalse(lesson().overlaps(lesson("two", DayOfWeek.TUESDAY)))
        assertFalse(lesson().overlaps(lesson()))
        assertTrue(lesson().overlaps(lesson("two", start = "09:10", end = "09:20")))
        assertTrue(lesson().overlaps(lesson("two", start = "08:00", end = "12:00")))
    }

    @Test fun editExcludesItselfButChecksOthers() {
        val repository = LessonRepository(MemoryStorage())
        repository.save(lesson())
        repository.save(lesson("two", start = "12:00", end = "13:00"))
        assertEquals(LessonResult.Success, repository.save(lesson().copy(subject = "Алгебра")))
        assertEquals(LessonResult.Conflict, repository.save(lesson(start = "12:30", end = "14:00")))
    }

    @Test fun optionalFieldsAndTypesRoundTrip() {
        LessonType.entries.forEach { type ->
            val source = lesson().copy(type = type, room = "А-101", teacher = "Иванов И. И.")
            assertEquals(listOf(source), LessonJson.decode(LessonJson.encode(listOf(source))))
        }
        assertEquals(listOf(lesson()), LessonJson.decode(LessonJson.encode(listOf(lesson()))))
    }

    @Test fun extraWhitespaceIsRemoved() {
        val repository = LessonRepository(MemoryStorage())
        repository.save(lesson().copy(subject = "  Высшая   математика  ",
            room = "  А  101 ", teacher = " Иванов   Иван "))
        val saved = repository.lessons.single()
        assertEquals("Высшая математика", saved.subject)
        assertEquals("А 101", saved.room)
        assertEquals("Иванов Иван", saved.teacher)
    }

    @Test fun damagedStorageIsNotOverwritten() {
        listOf("", "{broken", "null", "{}", "[{}]").forEach { damaged ->
            val storage = MemoryStorage(damaged)
            val repository = LessonRepository(storage)
            assertNotNull(repository.storageError)
            assertTrue(repository.save(lesson()) is LessonResult.Error)
            assertTrue(repository.delete("one") is LessonResult.Error)
            assertEquals(damaged, storage.json)
            assertEquals(0, storage.writes)
        }
    }

    @Test fun invalidStoredValuesAndDuplicateIdsAreProtected() {
        val encoded = LessonJson.encode(listOf(lesson()))
        val invalidValues = listOf(
            encoded.replace("\"day\":1", "\"day\":99"),
            encoded.replace("09:00", "25:70"),
            encoded.replace("LECTURE", "UNKNOWN"),
            LessonJson.encode(listOf(lesson(), lesson()))
        )
        invalidValues.forEach { data ->
            val storage = MemoryStorage(data)
            val repository = LessonRepository(storage)
            assertNotNull(repository.storageError)
            assertTrue(repository.save(lesson()) is LessonResult.Error)
            assertEquals(data, storage.json)
        }
    }

    @Test fun absentAndEmptyArrayAreValidEmptyStorage() {
        listOf(null, "[]").forEach {
            val repository = LessonRepository(MemoryStorage(it))
            assertNull(repository.storageError)
            assertTrue(repository.lessons.isEmpty())
        }
    }

    @Test fun writeFailureDoesNotPublishChanges() {
        val storage = MemoryStorage()
        val repository = LessonRepository(storage)
        repository.save(lesson())
        val previous = storage.json
        storage.fail = true
        assertTrue(repository.delete("one") is LessonResult.Error)
        assertEquals(listOf(lesson()), repository.lessons)
        assertEquals(previous, storage.json)
    }

    @Test fun missingOptionalFieldsAreSupported() {
        val json = """[{"id":"a","subject":"Физика","day":7,"start":"11:00","end":"12:00","type":"LAB"}]"""
        val saved = LessonJson.decode(json).single()
        assertEquals("", saved.room)
        assertEquals("", saved.teacher)
        assertEquals(DayOfWeek.SUNDAY, saved.day)
    }
}
