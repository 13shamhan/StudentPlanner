package ru.university.studentplanner.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import ru.university.studentplanner.model.StudyTask
import ru.university.studentplanner.model.TaskPriority

object StudyTaskJson {
    fun encode(tasks: List<StudyTask>): String = JSONArray().apply {
        tasks.forEach { task ->
            put(JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("subject", task.subject)
                put("description", task.description)
                put("dueDate", task.dueDate.toString())
                put("priority", task.priority.name)
                put("completed", task.completed)
                put("createdAt", task.createdAt.toString())
                put("completedAt", task.completedAt?.toString() ?: JSONObject.NULL)
            })
        }
    }.toString()

    fun decode(json: String): List<StudyTask> {
        // JSONTokener также позволяет отвергнуть мусор после корректного массива.
        val parser = org.json.JSONTokener(json)
        val array = parser.nextValue() as? JSONArray ?: error("Ожидался список заданий")
        require(parser.nextClean() == 0.toChar()) { "Лишние данные после списка" }
        val tasks = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            fun text(key: String): String = (item.get(key) as? String)
                ?: error("Некорректное текстовое поле: $key")
            StudyTask(
                id = text("id"), title = text("title"), subject = text("subject"),
                description = if (item.has("description")) text("description") else "",
                dueDate = LocalDate.parse(text("dueDate")),
                createdAt = Instant.parse(text("createdAt")),
                priority = TaskPriority.valueOf(text("priority")),
                completed = item.get("completed") as? Boolean ?: error("Некорректный статус"),
                completedAt = if (!item.has("completedAt") || item.isNull("completedAt")) null
                    else Instant.parse(text("completedAt"))
            ).normalized().also { require(it.validationError() == null) }
        }
        require(tasks.map { it.id }.distinct().size == tasks.size) { "Повторяющиеся идентификаторы" }
        return tasks
    }
}
