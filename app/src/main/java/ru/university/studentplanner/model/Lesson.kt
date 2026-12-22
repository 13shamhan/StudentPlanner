package ru.university.studentplanner.model

import java.time.DayOfWeek
import java.time.LocalTime

enum class LessonType(val title: String) {
    LECTURE("Лекция"), PRACTICE("Практика"), LAB("Лабораторная"), OTHER("Другое")
}

data class Lesson(
    val id: String,
    val subject: String,
    val day: DayOfWeek,
    val start: LocalTime,
    val end: LocalTime,
    val type: LessonType,
    val room: String = "",
    val teacher: String = ""
) {
    fun normalized() = copy(
        subject = subject.trim().replace(Regex("\\s+"), " "),
        room = room.trim().replace(Regex("\\s+"), " "),
        teacher = teacher.trim().replace(Regex("\\s+"), " ")
    )

    fun validationError(): String? = when {
        id.isBlank() -> "Не удалось определить занятие."
        subject.isBlank() -> "Введите название предмета."
        end <= start -> "Время окончания должно быть позже времени начала."
        else -> null
    }

    fun overlaps(other: Lesson): Boolean =
        id != other.id && day == other.day && start < other.end && other.start < end
}

fun List<Lesson>.forDay(day: DayOfWeek): List<Lesson> =
    filter { it.day == day }.sortedWith(compareBy<Lesson> { it.start }.thenBy { it.subject }.thenBy { it.id })
