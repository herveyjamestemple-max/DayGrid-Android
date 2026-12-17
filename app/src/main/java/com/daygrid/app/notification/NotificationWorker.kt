package com.daygrid.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.daygrid.app.DayGridApplication
import com.daygrid.app.R
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.data.Habit
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.data.Task
import com.daygrid.app.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val CHANNEL_ID = "daygrid_reminders"
    private val NOTIFICATION_ID_BASE = 1000

    override suspend fun doWork(): Result {
        return withContext(Dispatchers.IO) {
            val db = DayGridApplication.getDatabase(applicationContext)
            val habitRepo = HabitRepository(db.habitDao(), db.habitCompletionDao(), CategoryRepository(db.categoryDao()))
            val taskRepo = TaskRepository(db.taskDao())
            val settingsRepo = SettingsRepository(applicationContext)

            val notificationsEnabled = settingsRepo.notificationsEnabled.first()
            if (!notificationsEnabled) return@withContext Result.success()

            createNotificationChannel()

            val now = System.currentTimeMillis()
            val todayStart = getStartOfDay(now)

            // Check habits with reminders
            val activeHabits = habitRepo.getActiveHabits().first()
            for (habit in activeHabits) {
                if (habit.reminderEnabled && habit.isScheduledForDate(todayStart)) {
                    val reminderTime = parseTime(habit.reminderTime)
                    val reminderMillis = todayStart + reminderTime
                    val diff = Math.abs(reminderMillis - now)
                    // Notify if within 1 minute of reminder time
                    if (diff < 60_000) {
                        showHabitReminder(habit)
                    }
                }
            }

            // Check tasks with reminders
            val activeTasks = taskRepo.getActiveTasks().first()
            for (task in activeTasks) {
                if (task.reminderEnabled && task.dueDate != null) {
                    val taskDate = task.dueDate!!
                    val reminderTime = parseTime(task.reminderTime ?: "09:00")
                    val reminderMillis = taskDate + reminderTime
                    val diff = Math.abs(reminderMillis - now)
                    if (diff < 60_000) {
                        showTaskReminder(task)
                    }
                }
            }

            Result.success()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "DayGrid Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for habits and tasks"
                enableVibration(true)
            }
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun showHabitReminder(habit: Habit) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Habit Reminder")
            .setContentText("Time for: ${habit.name}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID_BASE + habit.id.toInt(), notification)
    }

    private fun showTaskReminder(task: Task) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Task Reminder")
            .setContentText("Due: ${task.title}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID_BASE + 10000 + task.id.toInt(), notification)
    }

    private fun parseTime(timeStr: String): Long {
        try {
            val parts = timeStr.split(":")
            val hours = parts[0].toLong()
            val minutes = parts[1].toLong()
            return hours * 60 * 60 * 1000 + minutes * 60 * 1000
        } catch (e: Exception) {
            return 9 * 60 * 60 * 1000 // Default 9:00 AM
        }
    }

    private fun getStartOfDay(timestamp: Long): Long {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}