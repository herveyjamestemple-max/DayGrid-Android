package com.daygrid.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.Task
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.notification.ReminderScheduler
import com.daygrid.app.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class HomeViewModel(
    private val appContext: Context,
    private val habitRepo: HabitRepository,
    private val taskRepo: TaskRepository
) : ViewModel() {

    /** True after the first real dashboard emission (drives skeleton vs content). */
    private val _isLoaded = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isLoaded: kotlinx.coroutines.flow.StateFlow<Boolean> = _isLoaded

    init {
        viewModelScope.launch {
            runCatching { todayHabits.first() }
            _isLoaded.value = true
        }
    }

    val today = DateUtils.getStartOfDay(System.currentTimeMillis())

    val todayHabits: Flow<List<HabitWithCompletion>> = combine(
        habitRepo.getHabitsScheduledForDate(today),
        habitRepo.getCompletionsForDate(today)
    ) { habits, completions ->
        val completionMap = completions.associateBy { it.habitId }
        habits.map { habit ->
            val completion = completionMap[habit.id]
            HabitWithCompletion(habit, completion != null)
        }
    }

    val todayTasks: Flow<List<Task>> = taskRepo.getTasksDueOnDate(today)

    val overdueTasks: Flow<List<Task>> = taskRepo.getOverdueTasks(today)

    /** Completion counts for the last 7 days (oldest → today) for the weekly strip. */
    val weekCounts: Flow<List<Pair<Long, Int>>> = habitRepo.getAllCompletions().map { completions ->
        val t = DateUtils.getStartOfDay(System.currentTimeMillis())
        (6 downTo 0).map { offset ->
            val day = DateUtils.addDays(t, -offset)
            day to completions.count { DateUtils.getStartOfDay(it.date) == day }
        }
    }

    val activeTaskCount: Flow<Int> = taskRepo.observeActiveTaskCount()

    val completedTaskCount: Flow<Int> = taskRepo.observeCompletedTaskCount()

    val activeHabitCount: Flow<Int> = habitRepo.getActiveHabits().map { it.size }

    fun toggleHabitCompletion(habitId: Long, completed: Boolean) {
        viewModelScope.launch { habitRepo.setCompletion(habitId, today, completed) }
    }

    fun toggleTaskCompletion(taskId: Long, completed: Boolean) {
        viewModelScope.launch {
            val task = taskRepo.getTaskById(taskId).first() ?: return@launch
            if (completed) {
                val next = taskRepo.completeWithRecurrence(task)
                ReminderScheduler.scheduleTaskReminder(appContext, task)
                if (next != null) ReminderScheduler.scheduleTaskReminder(appContext, next)
            } else {
                taskRepo.setCompletionState(taskId, false)
                ReminderScheduler.scheduleTaskReminder(appContext, task.copy(isCompleted = false))
            }
        }
    }

    fun archiveHabit(habitId: Long) {
        viewModelScope.launch {
            habitRepo.setArchivedState(habitId, true)
            ReminderScheduler.cancelHabitReminder(appContext, habitId)
        }
    }

    fun archiveTask(taskId: Long) {
        viewModelScope.launch {
            taskRepo.setArchivedState(taskId, true)
            ReminderScheduler.cancelTaskReminder(appContext, taskId)
        }
    }
}

data class HabitWithCompletion(
    val habit: com.daygrid.app.data.Habit,
    val isCompleted: Boolean
)
