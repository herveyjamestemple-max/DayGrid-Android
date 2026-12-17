package com.daygrid.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task
import com.daygrid.app.util.ReminderTimeCalculator
import kotlinx.coroutines.flow.first

/**
 * Exact-alarm reminder scheduling.
 *
 * Design:
 * - One PendingIntent per habit (requestCode 10_000 + id) and per task
 *   (20_000 + id), FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE, so re-scheduling
 *   replaces the previous alarm and cancellation is exact.
 * - setExactAndAllowWhileIdle when the SCHEDULE_EXACT_ALARM permission is
 *   granted (required on API 31+); otherwise falls back to inexact
 *   setAndAllowWhileIdle — delivery still happens but the system may batch
 *   or delay it. We never silently claim exactness we don't have.
 * - USE_EXACT_ALARM is deliberately NOT requested: it is reserved for
 *   alarm-clock apps and would be misleading to remove.
 *
 * Delivery honesty: even exact alarms can be delayed by Doze quotas and
 * OEM battery optimizers. Triggers are "exact intention", not a guarantee.
 */
object ReminderScheduler {

    const val EXTRA_TYPE = "reminder_type"
    const val EXTRA_ID = "reminder_id"
    const val TYPE_HABIT = "habit"
    const val TYPE_TASK = "task"

    private const val HABIT_REQUEST_BASE = 10_000
    private const val TASK_REQUEST_BASE = 20_000

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return alarmManager?.canScheduleExactAlarms() ?: false
    }

    /** Intent that opens the system exact-alarm setting for this app (API 31+).
     *  Callers only invoke this when exact alarms are unavailable, which on
     *  API < 31 cannot happen (canScheduleExactAlarms() returns true there,
     *  so the Settings button that starts this intent is never shown). */
    @android.annotation.SuppressLint("InlinedApi")
    fun exactAlarmSettingsIntent(context: Context): Intent =
        Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
        }

    private fun habitPendingIntent(context: Context, habitId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TYPE, TYPE_HABIT)
            putExtra(EXTRA_ID, habitId)
        }
        return PendingIntent.getBroadcast(
            context,
            HABIT_REQUEST_BASE + habitId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun taskPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TYPE, TYPE_TASK)
            putExtra(EXTRA_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            TASK_REQUEST_BASE + taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(context: Context, triggerAtMillis: Long, operation: PendingIntent) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, operation
                )
            } else {
                // Inexact fallback: delivered, but may be batched/delayed.
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, operation
                )
            }
        } catch (e: SecurityException) {
            // Permission revoked between check and set — degrade to inexact.
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAtMillis, operation
            )
        }
    }

    /** Schedules (or replaces) the habit's next reminder; cancels if not applicable. */
    fun scheduleHabitReminder(context: Context, habit: Habit) {
        val trigger = ReminderTimeCalculator.nextHabitReminder(
            habit, System.currentTimeMillis()
        )
        if (trigger == null) {
            cancelHabitReminder(context, habit.id)
            return
        }
        setAlarm(context, trigger, habitPendingIntent(context, habit.id))
    }

    /** Schedules (or replaces) the task's one-shot reminder; cancels if not applicable. */
    fun scheduleTaskReminder(context: Context, task: Task) {
        val trigger = ReminderTimeCalculator.taskTrigger(
            task, System.currentTimeMillis()
        )
        if (trigger == null) {
            cancelTaskReminder(context, task.id)
            return
        }
        setAlarm(context, trigger, taskPendingIntent(context, task.id))
    }

    fun cancelHabitReminder(context: Context, habitId: Long) {
        if (habitId <= 0L) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(habitPendingIntent(context, habitId))
    }

    fun cancelTaskReminder(context: Context, taskId: Long) {
        if (taskId <= 0L) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(taskPendingIntent(context, taskId))
    }

    /**
     * Recomputes every reminder from the database. Used after reboot,
     * package replace, timezone changes, app start, and when the global
     * notifications setting is turned back on.
     */
    suspend fun rescheduleAll(context: Context, db: DayGridDatabase) {
        val now = System.currentTimeMillis()
        db.habitDao().getAllHabits().first().forEach { habit ->
            ReminderTimeCalculator.nextHabitReminder(habit, now)?.let { trigger ->
                setAlarm(context, trigger, habitPendingIntent(context, habit.id))
            }
        }
        db.taskDao().getAllTasks().first().forEach { task ->
            ReminderTimeCalculator.taskTrigger(task, now)?.let { trigger ->
                setAlarm(context, trigger, taskPendingIntent(context, task.id))
            }
        }
    }

    /** Cancels every habit/task alarm known to the database (e.g. data wipe). */
    suspend fun cancelAll(context: Context, db: DayGridDatabase) {
        db.habitDao().getAllHabits().first().forEach { habit ->
            if (habit.id > 0) cancelHabitReminder(context, habit.id)
        }
        db.taskDao().getAllTasks().first().forEach { task ->
            if (task.id > 0) cancelTaskReminder(context, task.id)
        }
    }
}
