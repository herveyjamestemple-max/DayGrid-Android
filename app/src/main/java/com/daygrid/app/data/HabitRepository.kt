package com.daygrid.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Calendar

class HabitRepository(
    private val habitDao: HabitDao,
    private val completionDao: HabitCompletionDao,
    private val categoryRepo: CategoryRepository
) {
    suspend fun insert(habit: Habit): Long = habitDao.insert(habit)

    suspend fun update(habit: Habit): Int = habitDao.update(habit)

    suspend fun delete(habit: Habit): Int = habitDao.delete(habit)

    fun getHabitById(id: Long): Flow<Habit?> = habitDao.getHabitById(id)

    fun getActiveHabits(): Flow<List<Habit>> = habitDao.getActiveHabits()

    fun getArchivedHabits(): Flow<List<Habit>> = habitDao.getArchivedHabits()

    fun getPausedHabits(): Flow<List<Habit>> = habitDao.getPausedHabits()

    fun getAllHabits(): Flow<List<Habit>> = habitDao.getAllHabits()

    fun getHabitsByCategory(categoryId: Long): Flow<List<Habit>> = habitDao.getHabitsByCategory(categoryId)

    fun getActiveHabitsWithCategory(): Flow<List<HabitWithCategory>> = habitDao.getActiveHabitsWithCategory()

    fun getHabitsScheduledForDate(date: Long): Flow<List<Habit>> = habitDao.getHabitsScheduledForDate(date)

    suspend fun setActiveState(id: Long, isActive: Boolean): Int =
        habitDao.setActiveState(id, isActive, System.currentTimeMillis())

    suspend fun setArchivedState(id: Long, isArchived: Boolean): Int =
        habitDao.setArchivedState(id, isArchived, System.currentTimeMillis())

    // Completion operations
    suspend fun toggleCompletion(habitId: Long, date: Long): Boolean {
        val existing = completionDao.getCompletion(habitId, date).first()
        return if (existing != null) {
            completionDao.delete(existing)
            false
        } else {
            val completion = HabitCompletion(habitId = habitId, date = date)
            completionDao.insert(completion)
            true
        }
    }

    suspend fun setCompletion(habitId: Long, date: Long, completed: Boolean): Boolean {
        val existing = completionDao.getCompletion(habitId, date).first()
        if (completed && existing == null) {
            completionDao.insert(HabitCompletion(habitId = habitId, date = date))
            return true
        } else if (!completed && existing != null) {
            completionDao.delete(existing)
            return false
        }
        return completed
    }

    fun getCompletion(habitId: Long, date: Long): Flow<Boolean> =
        completionDao.getCompletion(habitId, date).map { it != null }

    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletion>> =
        completionDao.getCompletionsForHabit(habitId)

    fun getCompletionsForDate(date: Long): Flow<List<HabitCompletion>> =
        completionDao.getCompletionsForDate(date)

    fun getCompletionsForHabitInRange(habitId: Long, startDate: Long, endDate: Long): Flow<List<HabitCompletion>> =
        completionDao.getCompletionsForHabitInRange(habitId, startDate, endDate)

    fun getAllCompletions(): Flow<List<HabitCompletion>> =
        completionDao.getAllCompletions()

    fun getCompletionsInRange(startDate: Long, endDate: Long): Flow<List<HabitCompletion>> =
        completionDao.getCompletionsInRange(startDate, endDate)

    suspend fun getCompletionCount(habitId: Long): Int = completionDao.getCompletionCount(habitId)

    suspend fun getCompletionCountInRange(habitId: Long, startDate: Long, endDate: Long): Int =
        completionDao.getCompletionCountInRange(habitId, startDate, endDate)

    fun getCompletionDates(habitId: Long): Flow<List<Long>> = completionDao.getCompletionDates(habitId)

    suspend fun isCompleted(habitId: Long, date: Long): Boolean =
        completionDao.isCompleted(habitId, date) > 0

    // Streak calculation — pure rules live in StreakCalculator (unit-tested);
    // this repository only loads the habit + its completion dates.
    suspend fun calculateCurrentStreak(habitId: Long, referenceDate: Long = System.currentTimeMillis()): Int {
        val habit = habitDao.getHabitById(habitId).first() ?: return 0
        val completions = completionDao.getCompletionDates(habitId).first()
        if (completions.isEmpty()) return 0
        return com.daygrid.app.util.StreakCalculator.currentStreak(
            completionDates = completions.toSet(),
            isScheduled = habit::isScheduledForDate,
            todayStart = getStartOfDay(referenceDate)
        )
    }

    suspend fun calculateBestStreak(habitId: Long): Int {
        val completions = completionDao.getCompletionDates(habitId).first()
        if (completions.isEmpty()) return 0
        val habit = habitDao.getHabitById(habitId).first() ?: return 0
        return com.daygrid.app.util.StreakCalculator.bestStreak(
            completionDates = completions.toSet(),
            isScheduled = habit::isScheduledForDate
        )
    }

    suspend fun calculateCompletionRate(habitId: Long, startDate: Long, endDate: Long): Double {
        val habit = habitDao.getHabitById(habitId).first() ?: return 0.0
        val scheduledDays = countScheduledDays(habit, startDate, endDate)
        if (scheduledDays == 0) return 0.0

        val completedCount = completionDao.getCompletionCountInRange(habitId, startDate, endDate)
        return completedCount.toDouble() / scheduledDays
    }

    private fun countScheduledDays(habit: Habit, startDate: Long, endDate: Long): Int {
        var count = 0
        var current = getStartOfDay(startDate)
        val end = getStartOfDay(endDate)

        while (current <= end) {
            if (habit.isScheduledForDate(current)) count++
            // Calendar-based step: safe across DST transitions.
            current = com.daygrid.app.util.DateUtils.addDays(current, 1)
        }
        return count
    }

    private fun getStartOfDay(timestamp: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}