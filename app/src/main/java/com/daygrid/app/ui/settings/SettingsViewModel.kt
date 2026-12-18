package com.daygrid.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.BackupRepository
import com.daygrid.app.data.Category
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.notification.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val appContext: Context,
    private val settingsRepo: SettingsRepository,
    private val categoryRepo: CategoryRepository,
    private val db: DayGridDatabase,
    private val aiRepo: com.daygrid.app.data.AiRepository
) : ViewModel() {

    val theme: StateFlow<Int> = settingsRepo.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val language: StateFlow<String> = settingsRepo.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "en")
    val notificationsEnabled: StateFlow<Boolean> = settingsRepo.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val weekStart: StateFlow<Int> = settingsRepo.weekStart
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)
    val hapticFeedback: StateFlow<Boolean> = settingsRepo.hapticFeedback
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val animationEnabled: StateFlow<Boolean> = settingsRepo.animationEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val aiContextEnabled: StateFlow<Boolean> = settingsRepo.aiContextEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** True when a provider key was supplied at build time (env). */
    val aiConfigured: Boolean = com.daygrid.app.ai.AiProviderFactory.isConfigured()
    val aiProviderHost: String? = com.daygrid.app.ai.AiProviderFactory.configuredHost()

    fun setAiContextEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAiContextEnabled(enabled) }
    }

    fun clearAiHistory() {
        viewModelScope.launch { aiRepo.clearHistory() }
    }
    val lastBackupTimestamp: StateFlow<Long> = settingsRepo.lastBackupTimestamp
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val categories: StateFlow<List<Category>> = categoryRepo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val backupRepo by lazy { BackupRepository(db) }

    // ---- Category management (defaults cannot be deleted) ----

    fun addCategory(name: String, colorHex: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            categoryRepo.insert(
                Category(
                    name = name,
                    colorHex = colorHex,
                    isDefault = false,
                    sortOrder = categories.value.size + 1,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch { categoryRepo.update(category) }
    }

    fun deleteCategory(category: Category) {
        if (category.isDefault) return
        viewModelScope.launch { categoryRepo.deleteNonDefault(category.id) }
    }

    // ---- Backup & restore ----

    /** Builds the backup JSON and stamps the last-backup time on success. */
    suspend fun exportBackupJson(): String {
        val json = backupRepo.exportJson()
        settingsRepo.setLastBackupTimestamp(System.currentTimeMillis())
        return json
    }

    /**
     * Restores a backup. Returns true on success. On success reminders are
     * recomputed from the restored data (the wipe inside import cancels
     * nothing by itself — alarms for pre-import ids are harmless because
     * the receiver re-validates against the database before notifying).
     */
    suspend fun importBackup(jsonText: String): Boolean = try {
        backupRepo.importJson(jsonText)
        ReminderScheduler.rescheduleAll(appContext, db)
        true
    } catch (e: Exception) {
        false
    }

    /** Replays the welcome onboarding (language choice shows on its last page). */
    fun replayOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(false) }
    }

    fun setTheme(value: Int) {
        viewModelScope.launch { settingsRepo.setTheme(value) }
    }

    fun setLanguage(tag: String) {
        viewModelScope.launch { settingsRepo.setLanguage(tag) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setNotificationsEnabled(enabled)
            if (enabled) {
                ReminderScheduler.rescheduleAll(appContext, db)
            } else {
                ReminderScheduler.cancelAll(appContext, db)
            }
        }
    }

    fun setWeekStart(value: Int) {
        viewModelScope.launch { settingsRepo.setWeekStart(value) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticFeedback(enabled) }
    }

    fun setAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAnimationEnabled(enabled) }
    }

    /**
     * Deletes every habit/task/completion/category row and all preferences,
     * then reseeds default categories and returns to onboarding. DataStore
     * preferences are reset by clearing the onboarding flag last so the
     * onboarding gate re-engages on next composition.
     */
    fun wipeAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.IO) {
                // Cancel alarms first — after clearing, their ids are gone.
                ReminderScheduler.cancelAll(appContext, db)
                db.clearAllTables()
                categoryRepo.insertDefaults()
                settingsRepo.setOnboardingCompleted(false)
                settingsRepo.setTheme(0)
                settingsRepo.setLanguage("en")
                settingsRepo.setNotificationsEnabled(true)
                settingsRepo.setWeekStart(1)
            }
        }
    }
}
