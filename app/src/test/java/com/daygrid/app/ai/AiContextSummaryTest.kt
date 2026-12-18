package com.daygrid.app.ai

import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiContextSummaryTest {

    @Test
    fun includesTitlesAndStates_butNotDescriptions() {
        val privateNote = "SECRET-NOTE-TEXT"
        val tasks = listOf(
            Task(id = 1, title = "Write report", description = privateNote, isCompleted = false),
            Task(id = 2, title = "Done thing", description = privateNote, isCompleted = true)
        )
        val habits = listOf(
            Habit(id = 1, name = "Read") to true,
            Habit(id = 2, name = "Run") to false
        )
        val summary = AiContextSummary.build(tasks, emptyList(), habits)

        assertTrue(summary.contains("Write report"))
        assertTrue(summary.contains("Read"))
        assertTrue(summary.contains("[x]"))
        // Privacy: free-text descriptions are never included.
        assertFalse(summary.contains(privateNote))
    }

    @Test
    fun emptyDay_saysSo() {
        val summary = AiContextSummary.build(emptyList(), emptyList(), emptyList())
        assertTrue(summary.contains("no tasks due today"))
    }

    @Test
    fun overdueListedSeparately() {
        val overdue = listOf(Task(id = 1, title = "Late invoice"))
        val summary = AiContextSummary.build(emptyList(), overdue, emptyList())
        assertTrue(summary.contains("Overdue tasks (1): Late invoice"))
    }
}
