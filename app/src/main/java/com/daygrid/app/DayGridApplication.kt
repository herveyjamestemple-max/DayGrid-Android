package com.daygrid.app

import android.app.Application
import android.content.Context
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.notification.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DayGridApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Automatic offline mode: start watching validated connectivity.
        com.daygrid.app.network.ConnectivityMonitor.init(this)
        // Recompute exact alarms on every process start. Calendar day
        // boundaries and edits made while the process was dead are healed
        // here even if no broadcast fired. Cheap: a handful of indexed reads.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ReminderScheduler.rescheduleAll(
                    this@DayGridApplication,
                    DayGridDatabase.getDatabase(this@DayGridApplication)
                )
            } catch (e: Exception) {
                // Next launch retries; scheduling must never crash app start.
            }
        }
    }

    companion object {
        /**
         * Single entry point for the database. Delegates to
         * [DayGridDatabase.getDatabase] — the instance built with the
         * category-seeding callback — so the app never opens two Room
         * instances on the same file.
         */
        fun getDatabase(context: Context): DayGridDatabase =
            DayGridDatabase.getDatabase(context)
    }
}
