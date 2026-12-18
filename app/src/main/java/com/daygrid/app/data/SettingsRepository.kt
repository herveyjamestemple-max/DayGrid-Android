package com.daygrid.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Single DataStore instance for the whole process (required by DataStore:
// creating a second instance for the same file throws IllegalStateException).
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "daygrid_settings"
)

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    // Language
    val language: Flow<String> = dataStore.data
        .map { it[SettingsKeys.LANGUAGE] ?: DefaultSettings.LANGUAGE }

    suspend fun setLanguage(lang: String) = dataStore.edit { it[SettingsKeys.LANGUAGE] = lang }

    // Theme (0=system, 1=light, 2=dark)
    val theme: Flow<Int> = dataStore.data
        .map { it[SettingsKeys.THEME] ?: DefaultSettings.THEME }

    suspend fun setTheme(themeValue: Int) = dataStore.edit { it[SettingsKeys.THEME] = themeValue }

    // Notifications
    val notificationsEnabled: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.NOTIFICATIONS_ENABLED] ?: DefaultSettings.NOTIFICATIONS_ENABLED }

    suspend fun setNotificationsEnabled(enabled: Boolean) =
        dataStore.edit { it[SettingsKeys.NOTIFICATIONS_ENABLED] = enabled }

    // Week start
    val weekStart: Flow<Int> = dataStore.data
        .map { it[SettingsKeys.WEEK_START] ?: DefaultSettings.WEEK_START }

    suspend fun setWeekStart(day: Int) = dataStore.edit { it[SettingsKeys.WEEK_START] = day }

    // Date format
    val dateFormat: Flow<Int> = dataStore.data
        .map { it[SettingsKeys.DATE_FORMAT] ?: DefaultSettings.DATE_FORMAT }

    suspend fun setDateFormat(format: Int) = dataStore.edit { it[SettingsKeys.DATE_FORMAT] = format }

    // Time format
    val timeFormat: Flow<Int> = dataStore.data
        .map { it[SettingsKeys.TIME_FORMAT] ?: DefaultSettings.TIME_FORMAT }

    suspend fun setTimeFormat(format: Int) = dataStore.edit { it[SettingsKeys.TIME_FORMAT] = format }

    // Onboarding
    val onboardingCompleted: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.ONBOARDING_COMPLETED] ?: DefaultSettings.ONBOARDING_COMPLETED }

    suspend fun setOnboardingCompleted(completed: Boolean) =
        dataStore.edit { it[SettingsKeys.ONBOARDING_COMPLETED] = completed }

    // First launch
    val firstLaunchTimestamp: Flow<Long> = dataStore.data
        .map { it[SettingsKeys.FIRST_LAUNCH_TIMESTAMP] ?: DefaultSettings.FIRST_LAUNCH_TIMESTAMP }

    suspend fun setFirstLaunchTimestamp(timestamp: Long) =
        dataStore.edit { it[SettingsKeys.FIRST_LAUNCH_TIMESTAMP] = timestamp }

    // Last backup
    val lastBackupTimestamp: Flow<Long> = dataStore.data
        .map { it[SettingsKeys.LAST_BACKUP_TIMESTAMP] ?: DefaultSettings.LAST_BACKUP_TIMESTAMP }

    suspend fun setLastBackupTimestamp(timestamp: Long) =
        dataStore.edit { it[SettingsKeys.LAST_BACKUP_TIMESTAMP] = timestamp }

    // Default reminder time
    val defaultReminderTime: Flow<String> = dataStore.data
        .map { it[SettingsKeys.DEFAULT_REMINDER_TIME] ?: DefaultSettings.DEFAULT_REMINDER_TIME }

    suspend fun setDefaultReminderTime(time: String) =
        dataStore.edit { it[SettingsKeys.DEFAULT_REMINDER_TIME] = time }

    // Haptic feedback
    val hapticFeedback: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.HAPTIC_FEEDBACK] ?: DefaultSettings.HAPTIC_FEEDBACK }

    suspend fun setHapticFeedback(enabled: Boolean) =
        dataStore.edit { it[SettingsKeys.HAPTIC_FEEDBACK] = enabled }

    // Animation enabled
    val animationEnabled: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.ANIMATION_ENABLED] ?: DefaultSettings.ANIMATION_ENABLED }

    suspend fun setAnimationEnabled(enabled: Boolean) =
        dataStore.edit { it[SettingsKeys.ANIMATION_ENABLED] = enabled }

    // Sync enabled (future)
    val syncEnabled: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.SYNC_ENABLED] ?: DefaultSettings.SYNC_ENABLED }

    suspend fun setSyncEnabled(enabled: Boolean) =
        dataStore.edit { it[SettingsKeys.SYNC_ENABLED] = enabled }

    // AI context sharing (opt-in; default off)
    val aiContextEnabled: Flow<Boolean> = dataStore.data
        .map { it[SettingsKeys.AI_CONTEXT_ENABLED] ?: DefaultSettings.AI_CONTEXT_ENABLED }

    suspend fun setAiContextEnabled(enabled: Boolean) =
        dataStore.edit { it[SettingsKeys.AI_CONTEXT_ENABLED] = enabled }
}
