package com.daygrid.app.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val dao: TaskDao) {
    suspend fun insert(task: Task): Long = dao.insert(task)

    suspend fun update(task: Task): Int = dao.update(task)

    suspend fun delete(task: Task): Int = dao.delete(task)

    fun getTaskById(id: Long): Flow<Task?> = dao.getTaskById(id)

    fun getActiveTasks(): Flow<List<Task>> = dao.getActiveTasks()

    fun getCompletedTasks(): Flow<List<Task>> = dao.getCompletedTasks()

    fun getArchivedTasks(): Flow<List<Task>> = dao.getArchivedTasks()

    fun getTasksWithDueDate(): Flow<List<Task>> = dao.getTasksWithDueDate()

    fun getTasksByCategory(categoryId: Long): Flow<List<Task>> = dao.getTasksByCategory(categoryId)

    fun getActiveTasksWithCategory(): Flow<List<TaskWithCategory>> = dao.getActiveTasksWithCategory()

    fun getTasksDueOnDate(date: Long): Flow<List<Task>> = dao.getTasksDueOnDate(date)

    fun getTasksDueInRange(startDate: Long, endDate: Long): Flow<List<Task>> =
        dao.getTasksDueInRange(startDate, endDate)

    fun getOverdueTasks(today: Long): Flow<List<Task>> = dao.getOverdueTasks(today)

    suspend fun setCompletionState(id: Long, completed: Boolean): Int {
        val completedAt = if (completed) System.currentTimeMillis() else null
        return dao.setCompletionState(id, completed, completedAt, System.currentTimeMillis())
    }

    suspend fun setArchivedState(id: Long, archived: Boolean): Int =
        dao.setArchivedState(id, archived, System.currentTimeMillis())

    suspend fun getActiveTaskCount(): Int = dao.getActiveTaskCount()

    suspend fun getCompletedTaskCount(): Int = dao.getCompletedTaskCount()

    fun observeActiveTaskCount(): Flow<Int> = dao.getActiveTaskCountFlow()

    fun observeCompletedTaskCount(): Flow<Int> = dao.getCompletedTaskCountFlow()
}