package com.daygrid.app.util

import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class ReminderTimeCalculatorTest {

    // 2026-12-17 is a Thursday.
    private fun at(day: Int, hour: Int, minute: Int = 0): Long {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun habit(
        schedule: Habit.ScheduleType = Habit.ScheduleType.DAILY,
        customDays: String = "",
        reminderTime: String = "09:00",
        reminderEnabled: Boolean = true
    ) = Habit(
        id = 1,
        name = "Test habit",
        scheduleType = schedule,
        customScheduleDays = customDays,
        startDate = at(1, 0),
        reminderTime = reminderTime,
        reminderEnabled = reminderEnabled
    )

    private fun task(
        dueDay: Int?,
        reminderTime: String? = "09:00",
        reminderEnabled: Boolean = true,
        completed: Boolean = false
    ) = Task(
        id = 1,
        title = "Test task",
        dueDate = dueDay?.let { at(it, 0) },
        reminderTime = reminderTime,
        reminderEnabled = reminderEnabled,
        isCompleted = completed
    )

    // ---- Habit reminders ----

    @Test
    fun habit_todayFutureTime() {
        val now = at(17, 8, 0)
        assertEquals(at(17, 9, 0), ReminderTimeCalculator.nextHabitReminder(habit(), now))
    }

    @Test
    fun habit_todayTimePassed_rollsToTomorrow() {
        val now = at(17, 9, 30)
        assertEquals(at(18, 9, 0), ReminderTimeCalculator.nextHabitReminder(habit(), now))
    }

    @Test
    fun habit_weekdays_fridayEvening_rollsToMonday() {
        // Fri 2026-12-18 10:00, reminder 09:00 -> next is Mon 21st 09:00.
        val now = at(18, 10, 0)
        val result = ReminderTimeCalculator.nextHabitReminder(
            habit(schedule = Habit.ScheduleType.WEEKDAYS), now
        )
        assertEquals(at(21, 9, 0), result)
    }

    @Test
    fun habit_customDays_onlyOnSelectedDay() {
        // Custom: Sundays only (index 0). Now Thu 17 08:00 -> Sun 20 09:00.
        val now = at(17, 8, 0)
        val result = ReminderTimeCalculator.nextHabitReminder(
            habit(schedule = Habit.ScheduleType.CUSTOM, customDays = "[0]"), now
        )
        assertEquals(at(20, 9, 0), result)
    }

    @Test
    fun habit_disabledOrInvalidTime_returnsNull() {
        val now = at(17, 8, 0)
        assertNull(ReminderTimeCalculator.nextHabitReminder(habit(reminderEnabled = false), now))
        assertNull(ReminderTimeCalculator.nextHabitReminder(habit(reminderTime = "9am"), now))
        assertNull(ReminderTimeCalculator.nextHabitReminder(habit(reminderTime = "25:00"), now))
    }

    @Test
    fun habit_archivedOrInactive_returnsNull() {
        val now = at(17, 8, 0)
        assertNull(
            ReminderTimeCalculator.nextHabitReminder(habit().copy(isArchived = true), now)
        )
        assertNull(
            ReminderTimeCalculator.nextHabitReminder(habit().copy(isActive = false), now)
        )
    }

    // ---- Task reminders ----

    @Test
    fun task_futureDueDate_firesOnDueDateAtTime() {
        val now = at(17, 8, 0)
        assertEquals(at(20, 9, 0), ReminderTimeCalculator.taskTrigger(task(20), now))
    }

    @Test
    fun task_todayLaterTime_firesToday() {
        val now = at(17, 8, 0)
        assertEquals(at(17, 9, 0), ReminderTimeCalculator.taskTrigger(task(17), now))
    }

    @Test
    fun task_pastMoment_skipped() {
        val now = at(17, 10, 0)
        assertNull(ReminderTimeCalculator.taskTrigger(task(17), now))
        assertNull(ReminderTimeCalculator.taskTrigger(task(16), now))
    }

    @Test
    fun task_disabledNoDateOrCompleted_returnsNull() {
        val now = at(17, 8, 0)
        assertNull(ReminderTimeCalculator.taskTrigger(task(20, reminderEnabled = false), now))
        assertNull(ReminderTimeCalculator.taskTrigger(task(null), now))
        assertNull(ReminderTimeCalculator.taskTrigger(task(20, completed = true), now))
        assertNull(ReminderTimeCalculator.taskTrigger(task(20, reminderTime = "bad"), now))
    }

    @Test
    fun task_defaultTimeWhenNull() {
        val now = at(17, 8, 0)
        assertEquals(
            at(20, 9, 0),
            ReminderTimeCalculator.taskTrigger(task(20, reminderTime = null), now)
        )
    }
}
