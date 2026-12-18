package com.daygrid.app.ai

import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task

/**
 * Builds the compact, privacy-minimized context block optionally sent with
 * AI requests (only when the user enables "Share today's context").
 * Deliberately excludes: notes/descriptions bodies, history beyond today,
 * categories, and any completed-task archives. Pure + unit-tested.
 */
object AiContextSummary {

    fun build(
        todayTasks: List<Task>,
        overdueTasks: List<Task>,
        todayHabits: List<Pair<Habit, Boolean>>
    ): String {
        val lines = mutableListOf<String>()
        if (todayTasks.isNotEmpty()) {
            lines += "Today's tasks:"
            todayTasks.take(20).forEach { task ->
                val due = task.dueDate?.let { " (due today)" } ?: ""
                lines += "- [${if (task.isCompleted) "x" else " "}] ${task.title}$due [${task.priority.name}]"
            }
        }
        if (overdueTasks.isNotEmpty()) {
            lines += "Overdue tasks (${overdueTasks.size}): " +
                overdueTasks.take(10).joinToString(", ") { it.title }
        }
        if (todayHabits.isNotEmpty()) {
            lines += "Today's habits:"
            todayHabits.take(20).forEach { (habit, done) ->
                lines += "- [${if (done) "x" else " "}] ${habit.name}"
            }
        }
        return if (lines.isEmpty()) {
            "The user has no tasks due today and no habits scheduled today."
        } else {
            lines.joinToString("\n")
        }
    }
}
