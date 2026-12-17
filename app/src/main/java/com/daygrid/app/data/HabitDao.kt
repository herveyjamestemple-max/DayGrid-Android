package com.daygrid.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Update
import androidx.room.Delete
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface HabitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: Habit): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(habits: List<Habit>)

    @Update
    suspend fun update(habit: Habit): Int

    @Delete
    suspend fun delete(habit: Habit): Int

    @Query("SELECT * FROM habits WHERE id = :id")
    fun getHabitById(id: Long): Flow<Habit?>

    @Query("SELECT * FROM habits WHERE isActive = 1 AND isArchived = 0 ORDER BY name ASC")
    fun getActiveHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun getArchivedHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE isActive = 0 AND isArchived = 0 ORDER BY updatedAt DESC")
    fun getPausedHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY createdAt DESC")
    fun getAllHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE categoryId = :categoryId AND isActive = 1 AND isArchived = 0")
    fun getHabitsByCategory(categoryId: Long): Flow<List<Habit>>

    @Transaction
    @Query("SELECT * FROM habits WHERE isActive = 1 AND isArchived = 0 ORDER BY name ASC")
    fun getActiveHabitsWithCategory(): Flow<List<HabitWithCategory>>

    @Query("SELECT * FROM habits WHERE isActive = 1 AND isArchived = 0 AND startDate <= :date ORDER BY name ASC")
    fun getHabitsScheduledForDate(date: Long): Flow<List<Habit>>

    @Query("UPDATE habits SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setActiveState(id: Long, isActive: Boolean, updatedAt: Long): Int

    @Query("UPDATE habits SET isArchived = :isArchived, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchivedState(id: Long, isArchived: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

class HabitWithCategory(
    @Embedded val habit: Habit,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id",
        entity = Category::class
    ) val category: Category?
)