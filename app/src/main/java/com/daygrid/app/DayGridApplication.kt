package com.daygrid.app

import android.app.Application
import android.content.Context
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.notification.scheduleReminderWork

class DayGridApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Idempotent (KEEP policy): ensures reminder work exists without a reboot.
        scheduleReminderWork(this)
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
