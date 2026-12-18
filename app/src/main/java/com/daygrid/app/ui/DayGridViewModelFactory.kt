package com.daygrid.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.DayGridDatabase
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.ui.calendar.CalendarViewModel
import com.daygrid.app.ui.habits.HabitsViewModel
import com.daygrid.app.ui.home.HomeViewModel
import com.daygrid.app.ui.settings.SettingsViewModel
import com.daygrid.app.ui.statistics.StatisticsViewModel
import com.daygrid.app.ui.tasks.TasksViewModel

/**
 * Manual ViewModel factory (no DI framework — the project constructs
 * repositories by hand). One factory instance can create every screen's
 * ViewModel from the same repository instances.
 */
class DayGridViewModelFactory(context: Context) : ViewModelProvider.Factory {

    private val appContext = context.applicationContext
    private val db by lazy { DayGridDatabase.getDatabase(appContext) }

    private val categoryRepo by lazy { CategoryRepository(db.categoryDao()) }
    private val habitRepo by lazy {
        HabitRepository(db.habitDao(), db.habitCompletionDao(), categoryRepo)
    }
    private val taskRepo by lazy { TaskRepository(db.taskDao(), db.subtaskDao(), db) }
    private val settingsRepo by lazy { SettingsRepository(appContext) }
    private val aiRepo by lazy { com.daygrid.app.data.AiRepository(db.aiMessageDao()) }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        HomeViewModel::class.java -> HomeViewModel(appContext, habitRepo, taskRepo) as T
        HabitsViewModel::class.java -> HabitsViewModel(appContext, habitRepo, categoryRepo) as T
        TasksViewModel::class.java -> TasksViewModel(appContext, taskRepo, categoryRepo) as T
        CalendarViewModel::class.java ->
            CalendarViewModel(appContext, habitRepo, taskRepo, categoryRepo, settingsRepo) as T
        StatisticsViewModel::class.java -> StatisticsViewModel(habitRepo, taskRepo) as T
        SettingsViewModel::class.java ->
            SettingsViewModel(appContext, settingsRepo, categoryRepo, db, aiRepo) as T
        com.daygrid.app.ui.assistant.AssistantViewModel::class.java ->
            com.daygrid.app.ui.assistant.AssistantViewModel(
                androidx.lifecycle.SavedStateHandle(),
                appContext, aiRepo, habitRepo, taskRepo, settingsRepo
            ) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }

    /**
     * Overload used by `viewModel()` inside Navigation Compose: the assistant
     * gets a real SavedStateHandle so unsent drafts survive process death.
     */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
        if (modelClass == com.daygrid.app.ui.assistant.AssistantViewModel::class.java) {
            com.daygrid.app.ui.assistant.AssistantViewModel(
                extras.createSavedStateHandle(),
                appContext, aiRepo, habitRepo, taskRepo, settingsRepo
            ) as T
        } else {
            create(modelClass)
        }
}
