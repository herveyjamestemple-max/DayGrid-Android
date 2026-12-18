package com.daygrid.app.data

import androidx.room.withTransaction
import com.daygrid.app.util.RecurrenceCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class TaskRepository(
    private val dao: TaskDao,
    private val subtaskDao: SubtaskDao,
    private val db: DayGridDatabase
) {
    suspend fun insert(task: Task): Long = dao.insert(task)

    suspend fun update(task: Task): Int = dao.update(task)

    suspend fun delete(task: Task): Int = dao.delete(task)

    fun getTaskById(id: Long): Flow<Task?> = dao.getTaskById(id)

    fun getActiveTasks(): Flow<List<Task>> = dao.getActiveTasks()

    fun getCompletedTasks(): Flow<List<Task>> = dao.getCompletedTasks()

    fun getArchivedTasks(): Flow<List<Task>> = dao.getArchivedTasks()

    fun getAllTasks(): Flow<List<Task>> = dao.getAllTasks()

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

    // ---- Subtasks (1.1.0) ----

    fun getSubtasksForTask(taskId: Long): Flow<List<Subtask>> =
        subtaskDao.getSubtasksForTask(taskId)

    suspend fun addSubtask(taskId: Long, title: String): Long {
        val existing = subtaskDao.getSubtasksForTask(taskId).first()
        val now = System.currentTimeMillis()
        return subtaskDao.insert(
            Subtask(
                taskId = taskId,
                title = title.trim(),
                sortOrder = existing.size,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateSubtask(subtask: Subtask): Int = subtaskDao.update(subtask)

    suspend fun deleteSubtask(subtask: Subtask): Int = subtaskDao.delete(subtask)

    suspend fun setSubtaskCompleted(id: Long, completed: Boolean): Int =
        subtaskDao.setCompleted(id, completed, System.currentTimeMillis())

    fun getAllSubtasks(): Flow<List<Subtask>> = subtaskDao.getAllSubtasks()

    /**
     * Reconciles the task's subtasks with the editor's draft list in one
     * transaction: kept rows updated (order normalized), removed rows
     * deleted, new rows (id=0) inserted.
     */
    suspend fun syncSubtasks(taskId: Long, drafts: List<Subtask>) = db.withTransaction {
        val now = System.currentTimeMillis()
        val existing = subtaskDao.getSubtasksForTask(taskId).first()
        val keepIds = drafts.map { it.id }.filter { it > 0L }.toSet()
        existing.filter { it.id !in keepIds }.forEach { subtaskDao.delete(it) }
        drafts.forEachIndexed { index, draft ->
            if (draft.id > 0L) {
                subtaskDao.update(
                    draft.copy(taskId = taskId, sortOrder = index, updatedAt = now)
                )
            } else {
                subtaskDao.insert(
                    draft.copy(taskId = taskId, sortOrder = index, createdAt = now, updatedAt = now)
                )
            }
        }
    }

    // ---- Recurring completion (1.1.0) ----

    /**
     * Marks [task] complete and, for recurring tasks with a due date,
     * creates the next occurrence (subtasks copied unchecked) in the same
     * transaction. Exactly-once: if the task is already completed this is a
     * no-op returning null, so rapid double-taps cannot spawn duplicates.
     * Returns the newly created next occurrence (for reminder scheduling),
     * or null when no occurrence was generated. Un-completing a task never
     * deletes an already-generated next occurrence (delete/archive it
     * explicitly) — the predictable, documented rule.
     */
    suspend fun completeWithRecurrence(task: Task): Task? = db.withTransaction {
        val current = dao.getTaskById(task.id).first() ?: return@withTransaction null
        if (current.isCompleted) return@withTransaction null

        val now = System.currentTimeMillis()
        dao.setCompletionState(task.id, true, now, now)

        val dueDate = current.dueDate ?: return@withTransaction null
        val nextDue = RecurrenceCalculator.nextDueDate(
            dueDate, current.recurrenceType, current.recurrenceInterval
        ) ?: return@withTransaction null

        val next = current.copy(
            id = 0,
            dueDate = nextDue,
            isCompleted = false,
            completedAt = null,
            createdAt = now,
            updatedAt = now
        )
        val newId = dao.insert(next)

        subtaskDao.getSubtasksForTask(current.id).first().forEach { sub ->
            subtaskDao.insert(
                sub.copy(
                    id = 0,
                    taskId = newId,
                    isCompleted = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        next.copy(id = newId)
    }
}
