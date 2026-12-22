package ru.university.studentplanner.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.university.studentplanner.MainActivity
import ru.university.studentplanner.R

object PlannerNotifications {
    const val OPEN_ACTIVE_TASKS = "ru.university.studentplanner.OPEN_ACTIVE_TASKS"
    private const val CHANNEL = "task_deadlines"
    private const val AUTOMATIC_ID = 501
    private const val TEST_ID = 502

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Сроки учебных заданий", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Ежедневные напоминания и проверка уведомлений Student Planner"
            }
        )
    }

    fun allowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun automatic(context: Context, count: Int, days: Int): Boolean {
        val period = if (days == 0) "Срок сдачи сегодня." else "Сроки сдачи: сегодня и ближайшие $days дн."
        return post(context, AUTOMATIC_ID, "Учебные задания: $count",
            "$period Откройте активные задания, чтобы посмотреть подробности.")
    }

    fun test(context: Context): Boolean =
        post(context, TEST_ID, "Student Planner", "Уведомления Student Planner работают")

    private fun post(context: Context, id: Int, title: String, text: String): Boolean {
        createChannel(context)
        if (!allowed(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            action = OPEN_ACTIVE_TASKS
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
