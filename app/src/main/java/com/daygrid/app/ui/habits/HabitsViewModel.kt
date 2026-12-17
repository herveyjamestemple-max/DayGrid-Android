package com.daygrid.app.ui.habits

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.Habit
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.notification.ReminderScheduler
import com.daygrid.app.util.DateUtils
import com.daygrid.app.util.StreakCalculator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitListItem(
    val habit: Habit,
    val categoryName: String?,
    val completedToday: Boolean,
    val currentStreak: Int,
    val bestStreak: Int
)

class HabitsViewModel(
    private val appContext: Context,
    private val habitRepo: HabitRepository,
    private val categoryRepo: CategoryRepository
) : ViewModel() {

    val habits: StateFlow<List<HabitListItem>> = combine(
        habitRepo.getActiveHabits(),
        habitRepo.getAllCompletions(),
        categoryRepo.getAllCategories()
    ) { habits, completions, categories ->
        val today = DateUtils.getStartOfDay(System.currentTimeMillis())
        val datesByHabit = completions.groupBy(
            keySelector = { it.habitId },
            valueTransform = { DateUtils.getStartOfDay(it.date) }
        )
        habits.map { habit ->
            val dates = datesByHabit[habit.id]?.toSet() ?: emptySet()
            HabitListItem(
                habit = habit,
                categoryName = categories.firstOrNull { it.id == habit.categoryId }?.name,
                completedToday = today in dates,
                currentStreak = StreakCalculator.currentStreak(dates, habit::isScheduledForDate, today),
                bestStreak = StreakCalculator.bestStreak(dates, habit::isScheduledForDate)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = categoryRepo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleToday(habitId: Long, completed: Boolean) {
        viewModelScope.launch {
            habitRepo.setCompletion(
                habitId,
                DateUtils.getStartOfDay(System.currentTimeMillis()),
                completed
            )
        }
    }

    fun archive(habitId: Long) {
        viewModelScope.launch {
            habitRepo.setArchivedState(habitId, true)
            ReminderScheduler.cancelHabitReminder(appContext, habitId)
        }
    }

    fun save(habit: Habit) {
        viewModelScope.launch {
            val saved = if (habit.id == 0L) {
                val newId = habitRepo.insert(habit)
                habit.copy(id = newId)
            } else {
                habitRepo.update(habit)
                habit
            }
            ReminderScheduler.scheduleHabitReminder(appContext, saved)
        }
    }
}
