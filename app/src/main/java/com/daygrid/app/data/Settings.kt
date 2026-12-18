package com.daygrid.app.data

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey

object SettingsKeys {
    // Language
    val LANGUAGE = stringPreferencesKey("language")

    // Theme
    val THEME = intPreferencesKey("theme") // 0=system, 1=light, 2=dark

    // Notifications
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")

    // Week start (0=Sunday, 1=Monday)
    val WEEK_START = intPreferencesKey("week_start")

    // Date format (0=MM/dd/yyyy, 1=dd/MM/yyyy, 2=yyyy-MM-dd)
    val DATE_FORMAT = intPreferencesKey("date_format")

    // Time format (0=12h, 1=24h)
    val TIME_FORMAT = intPreferencesKey("time_format")

    // Onboarding completed
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

    // First launch timestamp
    val FIRST_LAUNCH_TIMESTAMP = longPreferencesKey("first_launch_timestamp")

    // Last backup timestamp
    val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")

    // Default reminder time
    val DEFAULT_REMINDER_TIME = stringPreferencesKey("default_reminder_time")

    // Haptic feedback enabled
    val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")

    // Animation enabled
    val ANIMATION_ENABLED = booleanPreferencesKey("animation_enabled")

    // Data sync enabled (future)
    val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")

    // AI: share today's context with the configured provider (opt-in, default off)
    val AI_CONTEXT_ENABLED = booleanPreferencesKey("ai_context_enabled")
}

object DefaultSettings {
    const val LANGUAGE = "en"
    const val THEME = 0 // System
    const val NOTIFICATIONS_ENABLED = true
    const val WEEK_START = 1 // Monday
    const val DATE_FORMAT = 2 // yyyy-MM-dd
    const val TIME_FORMAT = 1 // 24h
    const val ONBOARDING_COMPLETED = false
    const val FIRST_LAUNCH_TIMESTAMP = 0L
    const val LAST_BACKUP_TIMESTAMP = 0L
    const val DEFAULT_REMINDER_TIME = "09:00"
    const val HAPTIC_FEEDBACK = true
    const val ANIMATION_ENABLED = true
    const val SYNC_ENABLED = false
    const val AI_CONTEXT_ENABLED = false
}