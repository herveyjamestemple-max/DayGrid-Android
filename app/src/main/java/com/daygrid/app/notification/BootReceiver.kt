package com.daygrid.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Enqueues the unique periodic reminder work. Safe to call repeatedly:
 * [ExistingPeriodicWorkPolicy.KEEP] makes it a no-op when already scheduled.
 *
 * NOTE: 15 minutes is the shortest interval WorkManager allows for periodic
 * work. Precise reminder times will move to exact alarms in the reminders
 * stage; until then the worker checks reminder times in 15-minute windows.
 */
internal fun scheduleReminderWork(context: Context) {
    val reminderWork = PeriodicWorkRequest.Builder(NotificationWorker::class.java, 15, TimeUnit.MINUTES)
        .setInitialDelay(15, TimeUnit.MINUTES)
        .addTag("daygrid_reminder")
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "daygrid_reminder_work",
        ExistingPeriodicWorkPolicy.KEEP,
        reminderWork
    )
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            scheduleReminderWork(context)
        }
    }
}
