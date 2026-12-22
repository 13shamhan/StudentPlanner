package ru.university.studentplanner.data

import kotlinx.coroutines.CancellationException
import ru.university.studentplanner.model.DataResetTarget

suspend fun clearPlannerData(
    target: DataResetTarget, clearLessons: suspend () -> String?, clearTasks: suspend () -> String?
): String {
    suspend fun attempt(clear: suspend () -> String?): String? = try {
        clear()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        "Ошибка очистки. Успешное удаление не подтверждено."
    }
    val results = mutableListOf<String>()
    if (target != DataResetTarget.TASKS) {
        val error = attempt(clearLessons)
        results += if (error == null) "Расписание: очищено." else "Расписание: не очищено. $error"
    }
    if (target != DataResetTarget.LESSONS) {
        val error = attempt(clearTasks)
        results += if (error == null) "Учебные задания: очищены." else "Учебные задания: не очищены. $error"
    }
    return results.joinToString("\n")
}
