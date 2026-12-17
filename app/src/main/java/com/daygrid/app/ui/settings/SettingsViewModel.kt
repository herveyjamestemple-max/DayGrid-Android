package com.daygrid.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val settingsRepo: SettingsRepository,
    private val categoryRepo: CategoryRepository,
    private val db: DayGridDatabase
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

    fun setTheme(value: Int) {
        viewModelScope.launch { settingsRepo.setTheme(value) }
    }

    fun setLanguage(tag: String) {
        viewModelScope.launch { settingsRepo.setLanguage(tag) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setNotificationsEnabled(enabled) }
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
