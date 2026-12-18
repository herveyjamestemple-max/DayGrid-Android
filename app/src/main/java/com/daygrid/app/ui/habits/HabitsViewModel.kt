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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class HabitListItem(
    val habit: Habit,
    val categoryName: String?,
    val completedToday: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
    /** Distinct completion days in the current Mon-start week (for weeklyGoal). */
    val weeklyDoneDays: Int = 0,
    /** Last-30-day completion rate over scheduled days, null when none scheduled. */
    val rateLast30Days: Double? = null,
    /** All completion dates (start-of-day) for detail grids. */
    val completionDates: Set<Long> = emptySet()
)

class HabitsViewModel(
    private val appContext: Context,
    private val habitRepo: HabitRepository,
    private val categoryRepo: CategoryRepository
) : ViewModel() {

    private val _isLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isLoaded: kotlinx.coroutines.flow.StateFlow<Boolean> = _isLoaded

    val habits: StateFlow<List<HabitListItem>> = combine(
        habitRepo.getActiveHabits(),
        habitRepo.getAllCompletions(),
        categoryRepo.getAllCategories()
    ) { habits, completions, categories ->
        val today = DateUtils.getStartOfDay(System.currentTimeMillis())
        val weekStart = DateUtils.getWeekStart(today, Calendar.MONDAY)
        val weekEnd = DateUtils.addDays(weekStart, 6)
        val last30Start = DateUtils.addDays(today, -29)
        val datesByHabit = completions.groupBy(
            keySelector = { it.habitId },
            valueTransform = { DateUtils.getStartOfDay(it.date) }
        )
        habits.map { habit ->
            val dates = datesByHabit[habit.id]?.toSet() ?: emptySet()
            val weeklyDone = if (habit.weeklyGoal > 0) {
                dates.count { it in weekStart..weekEnd }
            } else 0
            var scheduled30 = 0
            var day = maxOf(last30Start, DateUtils.getStartOfDay(habit.startDate))
            while (day <= today) {
                if (habit.isScheduledForDate(day)) scheduled30++
                day = DateUtils.addDays(day, 1)
            }
            val done30 = dates.count { it in last30Start..today }
            HabitListItem(
                habit = habit,
                categoryName = categories.firstOrNull { it.id == habit.categoryId }?.name,
                completedToday = today in dates,
                currentStreak = StreakCalculator.currentStreak(dates, habit::isScheduledForDate, today),
                bestStreak = StreakCalculator.bestStreak(dates, habit::isScheduledForDate),
                weeklyDoneDays = weeklyDone,
                rateLast30Days = if (scheduled30 == 0) null else done30.toDouble() / scheduled30.toDouble(),
                completionDates = dates
            )
        }
    }.onEach { _isLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val archivedHabits: StateFlow<List<Habit>> = habitRepo.getArchivedHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    fun restore(habit: Habit) {
        viewModelScope.launch {
            habitRepo.setArchivedState(habit.id, false)
            ReminderScheduler.scheduleHabitReminder(
                appContext, habit.copy(isArchived = false)
            )
        }
    }

    fun delete(habit: Habit) {
        viewModelScope.launch {
            habitRepo.delete(habit)
            ReminderScheduler.cancelHabitReminder(appContext, habit.id)
        }
    }

    fun save(habit: Habit) {
        viewModelScope.launch {
            val saved = if (habit.id == 0L) {
                habit.copy(id = habitRepo.insert(habit))
            } else {
                habitRepo.update(habit)
                habit
            }
            ReminderScheduler.scheduleHabitReminder(appContext, saved)
        }
    }

    suspend fun habitById(id: Long): Habit? = habitRepo.getHabitById(id).first()
}
