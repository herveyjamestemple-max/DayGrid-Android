package com.daygrid.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented DAO/database tests. These run on a device or emulator
 * (`connectedDebugAndroidTest`) and verify automatic persistence through
 * the real Room stack. They cannot run on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class DayGridDatabaseTest {

    private lateinit var db: DayGridDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addCallback(DatabaseCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun defaultCategories_areSeeded() = runTest {
        val categories = db.categoryDao().getAllCategories().first()
        assertEquals(8, categories.size)
        assertTrue(categories.any { it.name == "Personal" && it.isDefault })
    }

    @Test
    fun habitCompletion_persistsAcrossQueries() = runTest {
        val habitId = db.habitDao().insert(
            Habit(name = "Read", startDate = 1_700_000_000_000L)
        )
        val date = 1_700_000_000_000L
        db.habitCompletionDao().insert(HabitCompletion(habitId = habitId, date = date))

        val completions = db.habitCompletionDao().getCompletionsForHabit(habitId).first()
        assertEquals(1, completions.size)
        assertEquals(date, completions[0].date)
        assertEquals(1, db.habitCompletionDao().isCompleted(habitId, date))
    }

    @Test
    fun deletingHabit_cascadesCompletions() = runTest {
        val habitId = db.habitDao().insert(Habit(name = "Run"))
        db.habitCompletionDao().insert(HabitCompletion(habitId = habitId, date = 1000L))

        val habit = db.habitDao().getHabitById(habitId).first()!!
        db.habitDao().delete(habit)

        assertEquals(0, db.habitCompletionDao().getCompletionCount(habitId))
    }

    @Test
    fun taskCompletionState_updates() = runTest {
        val taskId = db.taskDao().insert(Task(title = "Ship it", dueDate = 2000L))
        db.taskDao().setCompletionState(taskId, true, 3000L, 3000L)

        val task = db.taskDao().getTaskById(taskId).first()!!
        assertTrue(task.isCompleted)
        assertEquals(3000L, task.completedAt)
    }

    @Test
    fun duplicateCompletion_isReplacedNotDuplicated() = runTest {
        val habitId = db.habitDao().insert(Habit(name = "Meditate"))
        val date = 5000L
        db.habitCompletionDao().insert(HabitCompletion(habitId = habitId, date = date))
        db.habitCompletionDao().insert(HabitCompletion(habitId = habitId, date = date))

        assertEquals(1, db.habitCompletionDao().getCompletionCount(habitId))
    }
}
