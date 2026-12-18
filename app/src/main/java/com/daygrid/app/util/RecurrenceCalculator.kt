package com.daygrid.app.util

import com.daygrid.app.data.Task

/**
 * Pure recurrence date math for recurring tasks (1.1.0).
 * Calendar-based arithmetic via [DateUtils] — month addition clamps the
 * day-of-month (e.g. Jan 31 + 1 month = Feb 28), matching user expectation.
 */
object RecurrenceCalculator {

    /**
     * Next due date (start-of-day) for a recurring task after completing
     * an occurrence due on [currentDueStart]. Returns null for NONE.
     * [interval] is clamped to >= 1.
     */
    fun nextDueDate(
        currentDueStart: Long,
        type: Task.RecurrenceType,
        interval: Int
    ): Long? {
        val step = interval.coerceAtLeast(1)
        val start = DateUtils.getStartOfDay(currentDueStart)
        return when (type) {
            Task.RecurrenceType.NONE -> null
            Task.RecurrenceType.DAILY -> DateUtils.addDays(start, step)
            Task.RecurrenceType.WEEKLY -> DateUtils.addDays(start, 7 * step)
            Task.RecurrenceType.MONTHLY -> DateUtils.addMonths(start, step)
        }
    }
}
