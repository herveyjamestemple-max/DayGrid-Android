package com.daygrid.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.daygrid.app.MainActivity
import com.daygrid.app.R
import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task

/**
 * Notification posting for reminders (extracted from the old WorkManager
 * worker so the alarm receiver and any future scheduler share one path).
 */
object Notifications {

    private const val CHANNEL_ID = "daygrid_reminders"
    private const val HABIT_NOTIFICATION_BASE = 1000
    private const val TASK_NOTIFICATION_BASE = 20_000

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminders_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.reminders_channel_description)
                enableVibration(true)
            }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun openAppIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyHabit(context: Context, habit: Habit) {
        ensureChannel(context)
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_habit_title))
            .setContentText(context.getString(R.string.reminder_habit_body, habit.name))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(
                openAppIntent(context, HABIT_NOTIFICATION_BASE + habit.id.toInt())
            )
            .build()
        manager.notify(HABIT_NOTIFICATION_BASE + habit.id.toInt(), notification)
    }

    fun notifyTask(context: Context, task: Task) {
        ensureChannel(context)
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_task_title))
            .setContentText(context.getString(R.string.reminder_task_body, task.title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(
                openAppIntent(context, TASK_NOTIFICATION_BASE + task.id.toInt())
            )
            .build()
        manager.notify(TASK_NOTIFICATION_BASE + task.id.toInt(), notification)
    }
}
