package com.daygrid.app.util

import com.daygrid.app.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class RecurrenceCalculatorTest {

    private fun day(year: Int, month: Int, dom: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month, dom, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun daily_nextDay() {
        val start = day(2026, Calendar.DECEMBER, 17)
        assertEquals(
            day(2026, Calendar.DECEMBER, 18),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.DAILY, 1)
        )
    }

    @Test
    fun daily_intervalTwo() {
        val start = day(2026, Calendar.DECEMBER, 17)
        assertEquals(
            day(2026, Calendar.DECEMBER, 19),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.DAILY, 2)
        )
    }

    @Test
    fun weekly_nextWeek() {
        val start = day(2026, Calendar.DECEMBER, 17)
        assertEquals(
            day(2026, Calendar.DECEMBER, 24),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.WEEKLY, 1)
        )
        assertEquals(
            day(2026, Calendar.DECEMBER, 31),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.WEEKLY, 2)
        )
    }

    @Test
    fun monthly_clampsMonthEnd() {
        // Jan 31 + 1 month -> Feb 28 (2026 is not a leap year).
        val start = day(2026, Calendar.JANUARY, 31)
        assertEquals(
            day(2026, Calendar.FEBRUARY, 28),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.MONTHLY, 1)
        )
    }

    @Test
    fun monthly_yearRollover() {
        val start = day(2026, Calendar.DECEMBER, 15)
        assertEquals(
            day(2027, Calendar.JANUARY, 15),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.MONTHLY, 1)
        )
    }

    @Test
    fun none_returnsNull() {
        assertNull(
            RecurrenceCalculator.nextDueDate(
                day(2026, Calendar.DECEMBER, 17), Task.RecurrenceType.NONE, 1
            )
        )
    }

    @Test
    fun intervalZero_clampedToOne() {
        val start = day(2026, Calendar.DECEMBER, 17)
        assertEquals(
            day(2026, Calendar.DECEMBER, 18),
            RecurrenceCalculator.nextDueDate(start, Task.RecurrenceType.DAILY, 0)
        )
    }
}
