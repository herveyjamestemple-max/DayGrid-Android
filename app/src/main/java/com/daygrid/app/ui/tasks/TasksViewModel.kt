package com.daygrid.app.ui.tasks

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.data.CategoryRepository
import com.daygrid.app.data.Task
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.notification.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskListItem(
    val task: Task,
    val categoryName: String?
)

class TasksViewModel(
    private val appContext: Context,
    private val taskRepo: TaskRepository,
    private val categoryRepo: CategoryRepository
) : ViewModel() {

    val activeTasks: StateFlow<List<TaskListItem>> = taskRepo.getActiveTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        .let { flow ->
            combine(flow, categoryRepo.getAllCategories()) { tasks, categories ->
                tasks.map { task ->
                    TaskListItem(task, categories.firstOrNull { it.id == task.categoryId }?.name)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        }

    val completedTasks: StateFlow<List<TaskListItem>> =
        combine(taskRepo.getCompletedTasks(), categoryRepo.getAllCategories()) { tasks, categories ->
            tasks.map { task ->
                TaskListItem(task, categories.firstOrNull { it.id == task.categoryId }?.name)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = categoryRepo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggle(taskId: Long, completed: Boolean) {
        viewModelScope.launch { taskRepo.setCompletionState(taskId, completed) }
    }

    fun archive(taskId: Long) {
        viewModelScope.launch {
            taskRepo.setArchivedState(taskId, true)
            ReminderScheduler.cancelTaskReminder(appContext, taskId)
        }
    }

    fun save(task: Task) {
        viewModelScope.launch {
            val saved = if (task.id == 0L) {
                val newId = taskRepo.insert(task)
                task.copy(id = newId)
            } else {
                taskRepo.update(task)
                task
            }
            ReminderScheduler.scheduleTaskReminder(appContext, saved)
        }
    }
}
