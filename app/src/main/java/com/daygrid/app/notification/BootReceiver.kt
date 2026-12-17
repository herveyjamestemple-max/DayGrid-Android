package com.daygrid.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daygrid.app.DayGridApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recovery point for exact alarms, which do not survive reboot, app update,
 * or timezone changes. Recomputes every reminder from the database.
 */
class BootReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED
        ) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                ReminderScheduler.rescheduleAll(
                    appContext,
                    DayGridApplication.getDatabase(appContext)
                )
            } catch (e: Exception) {
                // Scheduling is retried on next app start (Application.onCreate).
            } finally {
                pendingResult.finish()
            }
        }
    }
}
