package com.daygrid.app.notification

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.daygrid.app.DayGridApplication
import com.daygrid.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Alarm target for exact reminders (exported=false; only explicit
 * PendingIntents from ReminderScheduler reach it).
 *
 * On each alarm it re-validates from the database — the habit/task may have
 * been edited, archived, completed, or deleted since the alarm was set —
 * posts the notification when still applicable, and schedules the habit's
 * next occurrence. Tasks are one-shot (no reschedule).
 */
class ReminderReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(ReminderScheduler.EXTRA_TYPE) ?: return
        val id = intent.getLongExtra(ReminderScheduler.EXTRA_ID, -1L)
        if (id <= 0L) return

        val pendingResult = goAsync()
        scope.launch {
            try {
                handle(context.applicationContext, type, id)
            } catch (e: Exception) {
                // Never crash from a broadcast receiver; a missed validation
                // simply means this occurrence is skipped.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handle(context: Context, type: String, id: Long) {
        val settingsRepo = SettingsRepository(context)
        if (!settingsRepo.notificationsEnabled.first()) return

        val db = DayGridApplication.getDatabase(context)
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        when (type) {
            ReminderScheduler.TYPE_HABIT -> {
                val habit = db.habitDao().getHabitById(id).first() ?: return
                if (canNotify && habit.reminderEnabled && habit.isActive && !habit.isArchived) {
                    Notifications.notifyHabit(context, habit)
                }
                // Schedule tomorrow's/next occurrence whether or not we posted
                // (e.g. permission denied still keeps the chain alive).
                ReminderScheduler.scheduleHabitReminder(context, habit)
            }
            ReminderScheduler.TYPE_TASK -> {
                val task = db.taskDao().getTaskById(id).first() ?: return
                if (canNotify && task.reminderEnabled && !task.isCompleted && !task.isArchived) {
                    Notifications.notifyTask(context, task)
                }
                // One-shot: no reschedule. scheduleTaskReminder also cleans up
                // any stale alarm for edited/completed/deleted tasks.
                ReminderScheduler.scheduleTaskReminder(context, task)
            }
        }
    }
}
