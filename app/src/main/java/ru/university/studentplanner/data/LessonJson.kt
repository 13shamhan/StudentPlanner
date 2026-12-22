package ru.university.studentplanner.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime
import ru.university.studentplanner.model.Lesson
import ru.university.studentplanner.model.LessonType

object LessonJson {
    fun encode(lessons: List<Lesson>): String = JSONArray().apply {
        lessons.forEach { lesson ->
            put(JSONObject().apply {
                put("id", lesson.id)
                put("subject", lesson.subject)
                put("day", lesson.day.value)
                put("start", lesson.start.toString())
                put("end", lesson.end.toString())
                put("type", lesson.type.name)
                put("room", lesson.room)
                put("teacher", lesson.teacher)
            })
        }
    }.toString()

    fun decode(json: String): List<Lesson> {
        val array = JSONArray(json)
        val lessons = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Lesson(
                id = item.getString("id"),
                subject = item.getString("subject"),
                day = DayOfWeek.of(item.getInt("day")),
                start = LocalTime.parse(item.getString("start")),
                end = LocalTime.parse(item.getString("end")),
                type = LessonType.valueOf(item.getString("type")),
                room = if (item.has("room")) item.getString("room") else "",
                teacher = if (item.has("teacher")) item.getString("teacher") else ""
            ).normalized().also { require(it.validationError() == null) }
        }
        require(lessons.map { it.id }.distinct().size == lessons.size) { "Повторяющиеся идентификаторы" }
        return lessons
    }
}
