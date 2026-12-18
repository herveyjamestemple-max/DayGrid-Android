package com.daygrid.app.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.Habit
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.util.DateUtils
import com.daygrid.app.util.StreakCalculator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

data class HabitStat(
    val habit: Habit,
    val currentStreak: Int,
    val bestStreak: Int,
    val rateLast30Days: Double?
)

data class StatsUiState(
    val todayRate: Double? = null,
    val weekRate: Double? = null,
    val monthRate: Double? = null,
    val perHabit: List<HabitStat> = emptyList(),
    val last7Days: List<Pair<Long, Int>> = emptyList(),
    val activeTaskCount: Int = 0,
    val completedTaskCount: Int = 0,
    val totalCompletions: Int = 0,
    val monthHabitCompletions: Int = 0,
    val monthTasksCompleted: Int = 0
)

class StatisticsViewModel(
    habitRepo: HabitRepository,
    taskRepo: TaskRepository
) : ViewModel() {

    private val _isLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isLoaded: kotlinx.coroutines.flow.StateFlow<Boolean> = _isLoaded

    val stats: StateFlow<StatsUiState> = combine(
        habitRepo.getActiveHabits(),
        habitRepo.getAllCompletions(),
        taskRepo.observeActiveTaskCount(),
        taskRepo.getCompletedTasks()
    ) { habits, completions, activeTasks, completedTaskList ->
        val today = DateUtils.getStartOfDay(System.currentTimeMillis())
        val activeIds = habits.map { it.id }.toSet()
        val datesByHabit = completions.groupBy(
            keySelector = { it.habitId },
            valueTransform = { DateUtils.getStartOfDay(it.date) }
        )

        fun scheduledCount(habit: Habit, start: Long, end: Long): Int {
            var count = 0
            var day = start
            while (day <= end) {
                if (habit.isScheduledForDate(day)) count++
                day = DateUtils.addDays(day, 1)
            }
            return count
        }

        fun overallRate(start: Long, end: Long): Double? {
            var scheduled = 0
            habits.forEach { habit ->
                val habitStart = maxOf(start, DateUtils.getStartOfDay(habit.startDate))
                if (habitStart <= end) scheduled += scheduledCount(habit, habitStart, end)
            }
            if (scheduled == 0) return null
            val done = completions.count {
                it.habitId in activeIds &&
                    DateUtils.getStartOfDay(it.date) in start..end
            }
            return done.toDouble() / scheduled.toDouble()
        }

        val monthStart30 = DateUtils.addDays(today, -29)
        val perHabit = habits.map { habit ->
            val dates = datesByHabit[habit.id]?.toSet() ?: emptySet()
            val habitStart30 = maxOf(monthStart30, DateUtils.getStartOfDay(habit.startDate))
            val scheduled30 = if (habitStart30 <= today)
                scheduledCount(habit, habitStart30, today) else 0
            val done30 = dates.count { it in monthStart30..today }
            HabitStat(
                habit = habit,
                currentStreak = StreakCalculator.currentStreak(dates, habit::isScheduledForDate, today),
                bestStreak = StreakCalculator.bestStreak(dates, habit::isScheduledForDate),
                rateLast30Days = if (scheduled30 == 0) null else done30.toDouble() / scheduled30.toDouble()
            )
        }

        val last7 = (6 downTo 0).map { offset ->
            val day = DateUtils.addDays(today, -offset)
            day to completions.count {
                it.habitId in activeIds && DateUtils.getStartOfDay(it.date) == day
            }
        }

        StatsUiState(
            todayRate = overallRate(today, today),
            weekRate = overallRate(DateUtils.addDays(today, -6), today),
            monthRate = overallRate(monthStart30, today),
            perHabit = perHabit,
            last7Days = last7,
            activeTaskCount = activeTasks,
            completedTaskCount = completedTaskList.size,
            totalCompletions = completions.count { it.habitId in activeIds },
            monthHabitCompletions = completions.count {
                it.habitId in activeIds &&
                    DateUtils.getStartOfDay(it.date) >= DateUtils.getMonthStart(today)
            },
            monthTasksCompleted = completedTaskList.count { task ->
                val at = task.completedAt ?: 0L
                at in DateUtils.getMonthStart(today)..today + 24 * 60 * 60 * 1000L
            }
        )
    }.onEach { _isLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}
