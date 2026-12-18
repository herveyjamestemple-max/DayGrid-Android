package com.daygrid.app.ui.tasks

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.Subtask
import com.daygrid.app.data.Task
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.notification.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskSortMode { DUE_DATE, PRIORITY, NEWEST }

data class TaskListItem(
    val task: Task,
    val categoryName: String?,
    val subtaskDone: Int = 0,
    val subtaskTotal: Int = 0
)

class TasksViewModel(
    private val appContext: Context,
    private val taskRepo: TaskRepository,
    private val categoryRepo: CategoryRepository
) : ViewModel() {

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded

    private val query = MutableStateFlow("")
    val queryState: StateFlow<String> = query

    private val sortMode = MutableStateFlow(TaskSortMode.DUE_DATE)
    val sortModeState: StateFlow<TaskSortMode> = sortMode

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSortMode(mode: TaskSortMode) {
        sortMode.value = mode
    }

    private fun matchesQuery(task: Task, q: String): Boolean {
        if (q.isBlank()) return true
        val needle = q.trim().lowercase()
        return task.title.lowercase().contains(needle) ||
            task.description.lowercase().contains(needle)
    }

    private val subtaskCounts = taskRepo.getAllSubtasks().map { subs ->
        subs.groupBy { it.taskId }.mapValues { (_, list) ->
            list.count { it.isCompleted } to list.size
        }
    }

    val activeTasks: StateFlow<List<TaskListItem>> = combine(
        combine(taskRepo.getActiveTasks(), categoryRepo.getAllCategories(), subtaskCounts) { tasks, categories, counts ->
            tasks.map { task ->
                val (done, total) = counts[task.id] ?: (0 to 0)
                TaskListItem(task, categories.firstOrNull { it.id == task.categoryId }?.name, done, total)
            }
        },
        query,
        sortMode
    ) { items, q, sort ->
        val filtered = items.filter { matchesQuery(it.task, q) }
        when (sort) {
            TaskSortMode.DUE_DATE -> filtered.sortedWith(
                compareBy<TaskListItem> { it.task.dueDate ?: Long.MAX_VALUE }
                    .thenByDescending { it.task.priority.sortOrder }
            )
            TaskSortMode.PRIORITY -> filtered.sortedWith(
                compareByDescending<TaskListItem> { it.task.priority.sortOrder }
                    .thenBy { it.task.dueDate ?: Long.MAX_VALUE }
            )
            TaskSortMode.NEWEST -> filtered.sortedByDescending { it.task.createdAt }
        }
    }.onEach { _isLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedTasks: StateFlow<List<TaskListItem>> = combine(
        combine(taskRepo.getCompletedTasks(), categoryRepo.getAllCategories(), subtaskCounts) { tasks, categories, counts ->
            tasks.map { task ->
                val (done, total) = counts[task.id] ?: (0 to 0)
                TaskListItem(task, categories.firstOrNull { it.id == task.categoryId }?.name, done, total)
            }
        },
        query
    ) { items, q -> items.filter { matchesQuery(it.task, q) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = categoryRepo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Completion-aware toggle on the full task (recurrence generation on complete). */
    fun toggle(task: Task, completed: Boolean) {
        viewModelScope.launch {
            if (completed) {
                val next = taskRepo.completeWithRecurrence(task)
                ReminderScheduler.scheduleTaskReminder(appContext, task) // cancels stale alarm
                if (next != null) ReminderScheduler.scheduleTaskReminder(appContext, next)
            } else {
                taskRepo.setCompletionState(task.id, false)
                ReminderScheduler.scheduleTaskReminder(appContext, task.copy(isCompleted = false))
            }
        }
    }

    fun archive(taskId: Long) {
        viewModelScope.launch {
            taskRepo.setArchivedState(taskId, true)
            ReminderScheduler.cancelTaskReminder(appContext, taskId)
        }
    }

    fun save(task: Task, subtasks: List<Subtask>) {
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

    suspend fun getSubtasksOnce(taskId: Long): List<Subtask> =
        taskRepo.getSubtasksForTask(taskId).first()
}
