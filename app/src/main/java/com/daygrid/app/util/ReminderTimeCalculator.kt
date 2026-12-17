package com.daygrid.app.util

import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task

/**
 * Pure next-trigger math for habit/task reminders. Kept free of Android
 * framework calls so it can be unit-tested deterministically with a fixed
 * [now] timestamp.
 *
 * Honesty note: AlarmManager exact alarms are the most precise mechanism
 * Android offers, but delivery can still be delayed by Doze/battery
 * optimizations — these functions compute the intended trigger time, they
 * do not guarantee on-the-second delivery.
 */
object ReminderTimeCalculator {

    private const val HOUR_MILLIS = 60 * 60 * 1000L
    private const val MINUTE_MILLIS = 60 * 1000L

    /** Parses "HH:mm" (24h) into (hour, minute), or null when invalid. */
    fun parseTime(value: String): Pair<Int, Int>? {
        val parts = value.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    private fun triggerOn(startOfDay: Long, hour: Int, minute: Int): Long =
        startOfDay + hour * HOUR_MILLIS + minute * MINUTE_MILLIS

    /**
     * Next trigger for a habit reminder: the next scheduled day (today
     * included) whose reminder time is still in the future. Scans at most
     * 8 days ahead — every realistic weekly schedule repeats within a week.
     * Returns null for disabled/archived/inactive habits or invalid times.
     */
    fun nextHabitReminder(habit: Habit, now: Long): Long? {
        if (!habit.reminderEnabled || !habit.isActive || habit.isArchived) return null
        val (hour, minute) = parseTime(habit.reminderTime) ?: return null
        val habitStart = DateUtils.getStartOfDay(habit.startDate)
        var day = DateUtils.getStartOfDay(now)
        repeat(8) {
            if (day >= habitStart && habit.isScheduledForDate(day)) {
                val trigger = triggerOn(day, hour, minute)
                if (trigger > now) return trigger
            }
            day = DateUtils.addDays(day, 1)
        }
        return null
    }

    /**
     * Trigger for a one-shot task reminder: due date at the reminder time.
     * Returns null when reminders are off, the task is completed/archived,
     * has no due date, has an invalid time, or the moment has already passed
     * (a past reminder is skipped rather than fired late without context).
     */
    fun taskTrigger(task: Task, now: Long): Long? {
        if (!task.reminderEnabled || task.isCompleted || task.isArchived) return null
        val dueDate = task.dueDate ?: return null
        val (hour, minute) = parseTime(task.reminderTime ?: "09:00") ?: return null
        val trigger = triggerOn(DateUtils.getStartOfDay(dueDate), hour, minute)
        return trigger.takeIf { it > now }
    }
}
