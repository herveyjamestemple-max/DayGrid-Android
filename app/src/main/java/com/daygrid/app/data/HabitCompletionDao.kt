package com.daygrid.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Delete
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitCompletionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(completion: HabitCompletion): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(completions: List<HabitCompletion>)

    @Delete
    suspend fun delete(completion: HabitCompletion): Int

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId AND date = :date")
    fun getCompletion(habitId: Long, date: Long): Flow<HabitCompletion?>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId ORDER BY date DESC")
    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletion>>

    @Query("SELECT * FROM habit_completions WHERE date = :date")
    fun getCompletionsForDate(date: Long): Flow<List<HabitCompletion>>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId AND date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getCompletionsForHabitInRange(habitId: Long, startDate: Long, endDate: Long): Flow<List<HabitCompletion>>

    @Query("SELECT COUNT(*) FROM habit_completions WHERE habitId = :habitId")
    suspend fun getCompletionCount(habitId: Long): Int

    @Query("SELECT COUNT(*) FROM habit_completions WHERE habitId = :habitId AND date >= :startDate AND date <= :endDate")
    suspend fun getCompletionCountInRange(habitId: Long, startDate: Long, endDate: Long): Int

    @Query("SELECT date FROM habit_completions WHERE habitId = :habitId ORDER BY date DESC")
    fun getCompletionDates(habitId: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM habit_completions WHERE habitId = :habitId AND date = :date")
    suspend fun isCompleted(habitId: Long, date: Long): Int

    @Query("SELECT * FROM habit_completions ORDER BY date ASC")
    fun getAllCompletions(): Flow<List<HabitCompletion>>

    @Query("SELECT * FROM habit_completions WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getCompletionsInRange(startDate: Long, endDate: Long): Flow<List<HabitCompletion>>

    @Query("DELETE FROM habit_completions")
    suspend fun deleteAll()
}