package com.daygrid.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.Transaction
import androidx.room.Embedded
import androidx.room.Relation
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<Task>)

    @Update
    suspend fun update(task: Task): Int

    @Delete
    suspend fun delete(task: Task): Int

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun getTaskById(id: Long): Flow<Task?>

    @Query("SELECT * FROM tasks ORDER BY updatedAt DESC")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND isArchived = 0 ORDER BY dueDate ASC, priority DESC")
    fun getActiveTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1 AND isArchived = 0 ORDER BY completedAt DESC")
    fun getCompletedTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun getArchivedTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND isArchived = 0 AND dueDate IS NOT NULL ORDER BY dueDate ASC, priority DESC")
    fun getTasksWithDueDate(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE categoryId = :categoryId AND isCompleted = 0 AND isArchived = 0")
    fun getTasksByCategory(categoryId: Long): Flow<List<Task>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND isArchived = 0 ORDER BY dueDate ASC, priority DESC")
    fun getActiveTasksWithCategory(): Flow<List<TaskWithCategory>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND isArchived = 0 AND dueDate = :date ORDER BY priority DESC")
    fun getTasksDueOnDate(date: Long): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND isArchived = 0 AND dueDate < :today ORDER BY dueDate ASC")
    fun getOverdueTasks(today: Long): Flow<List<Task>>

    @Query("UPDATE tasks SET isCompleted = :completed, completedAt = :completedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setCompletionState(id: Long, completed: Boolean, completedAt: Long?, updatedAt: Long): Int

    @Query("UPDATE tasks SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchivedState(id: Long, archived: Boolean, updatedAt: Long): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0 AND isArchived = 0")
    suspend fun getActiveTaskCount(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1 AND isArchived = 0")
    suspend fun getCompletedTaskCount(): Int

    @Query("SELECT * FROM tasks WHERE isArchived = 0 AND dueDate IS NOT NULL AND dueDate >= :startDate AND dueDate <= :endDate ORDER BY dueDate ASC, priority DESC")
    fun getTasksDueInRange(startDate: Long, endDate: Long): Flow<List<Task>>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0 AND isArchived = 0")
    fun getActiveTaskCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1 AND isArchived = 0")
    fun getCompletedTaskCountFlow(): Flow<Int>

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

class TaskWithCategory(
    @Embedded val task: Task,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id",
        entity = Category::class
    ) val category: Category?
)