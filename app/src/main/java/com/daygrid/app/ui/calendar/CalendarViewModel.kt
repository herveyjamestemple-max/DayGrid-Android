package com.daygrid.app.ui.calendar

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.Habit
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.data.Task
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.notification.ReminderScheduler
import com.daygrid.app.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class CalendarDayUi(
    val date: Long,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val completions: Int,
    val scheduled: Int,
    val dueTasks: Int
)

data class HabitDayItem(
    val habit: Habit,
    val scheduled: Boolean,
    val completed: Boolean
)

data class DayDetail(
    val date: Long,
    val habits: List<HabitDayItem>,
    val tasks: List<Task>
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val appContext: Context,
    private val habitRepo: HabitRepository,
    private val taskRepo: TaskRepository,
    private val categoryRepo: CategoryRepository,
    settingsRepo: SettingsRepository
) : ViewModel() {

    private val monthStart = MutableStateFlow(
        DateUtils.getMonthStart(System.currentTimeMillis())
    )
    private val selectedDate = MutableStateFlow(
        DateUtils.getStartOfDay(System.currentTimeMillis())
    )

    val displayedMonth: StateFlow<Long> = monthStart
    val selected: StateFlow<Long> = selectedDate

    /** 0 = Sunday, 1 = Monday (SettingsKeys.WEEK_START convention). */
    val weekStart: StateFlow<Int> = settingsRepo.weekStart
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded

    val cells: StateFlow<List<CalendarDayUi>> = combine(
        monthStart.flatMapLatest { start ->
            val end = DateUtils.getMonthEnd(start)
            combine(
                habitRepo.getActiveHabits(),
                habitRepo.getCompletionsInRange(start, end),
                taskRepo.getTasksDueInRange(start, end)
            ) { habits, completions, tasks -> Triple(habits, completions, tasks) }
        },
        selectedDate,
        weekStart
    ) { monthData, selected, weekStartSetting ->
        val (habits, completions, tasks) = monthData
        val start = monthStart.value
        val weekStartDay = if (weekStartSetting == 0) Calendar.SUNDAY else Calendar.MONDAY
        val gridStart = DateUtils.getWeekStart(start, weekStartDay)
        val today = DateUtils.getStartOfDay(System.currentTimeMillis())
        val month = DateUtils.getMonth(start)
        val completionsByDate = completions.groupingBy { DateUtils.getStartOfDay(it.date) }.eachCount()
        val dueByDate = tasks.groupingBy { DateUtils.getStartOfDay(it.dueDate!!) }.eachCount()

        (0 until 42).map { offset ->
            val date = DateUtils.addDays(gridStart, offset)
            val scheduled = habits.count {
                it.isScheduledForDate(date) && date >= DateUtils.getStartOfDay(it.startDate)
            }
            CalendarDayUi(
                date = date,
                dayOfMonth = DateUtils.getDayOfMonth(date),
                inCurrentMonth = DateUtils.getMonth(date) == month,
                isToday = date == today,
                isSelected = date == selected,
                completions = completionsByDate[date] ?: 0,
                scheduled = scheduled,
                dueTasks = dueByDate[date] ?: 0
            )
        }
    }.onEach { _isLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val detail: StateFlow<DayDetail> = selectedDate.flatMapLatest { date ->
        combine(
            habitRepo.getActiveHabits(),
            habitRepo.getCompletionsForDate(date),
            taskRepo.getTasksDueOnDate(date)
        ) { habits, completions, tasks ->
            val completedIds = completions.map { it.habitId }.toSet()
            DayDetail(
                date = date,
                habits = habits
                    .filter { it.isScheduledForDate(date) && date >= DateUtils.getStartOfDay(it.startDate) }
                    .map { HabitDayItem(it, scheduled = true, completed = it.id in completedIds) },
                tasks = tasks
            )
        }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        DayDetail(DateUtils.getStartOfDay(System.currentTimeMillis()), emptyList(), emptyList())
    )

    fun previousMonth() {
        monthStart.value = DateUtils.addMonths(monthStart.value, -1)
    }

    fun nextMonth() {
        monthStart.value = DateUtils.addMonths(monthStart.value, 1)
    }

    fun goToToday() {
        val now = System.currentTimeMillis()
        monthStart.value = DateUtils.getMonthStart(now)
        selectedDate.value = DateUtils.getStartOfDay(now)
    }

    fun select(date: Long) {
        selectedDate.value = DateUtils.getStartOfDay(date)
    }

    fun toggleHabitOnDate(habitId: Long, date: Long, completed: Boolean) {
        viewModelScope.launch { habitRepo.setCompletion(habitId, date, completed) }
    }

    fun toggleTask(task: com.daygrid.app.data.Task, completed: Boolean) {
        viewModelScope.launch {
            if (completed) {
                val next = taskRepo.completeWithRecurrence(task)
                ReminderScheduler.scheduleTaskReminder(appContext, task)
                if (next != null) ReminderScheduler.scheduleTaskReminder(appContext, next)
            } else {
                taskRepo.setCompletionState(task.id, false)
                ReminderScheduler.scheduleTaskReminder(appContext, task.copy(isCompleted = false))
            }
        }
    }

    val categories = categoryRepo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveTask(task: Task, subtasks: List<com.daygrid.app.data.Subtask>) {
        viewModelScope.launch {
            val saved = if (task.id == 0L) {
                task.copy(id = taskRepo.insert(task))
            } else {
                taskRepo.update(task)
                task
            }
            taskRepo.syncSubtasks(saved.id, subtasks)
            ReminderScheduler.scheduleTaskReminder(appContext, saved)
        }
    }

    suspend fun getSubtasksOnce(taskId: Long): List<com.daygrid.app.data.Subtask> =
        taskRepo.getSubtasksForTask(taskId).first()

    fun saveHabit(habit: Habit) {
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
}
