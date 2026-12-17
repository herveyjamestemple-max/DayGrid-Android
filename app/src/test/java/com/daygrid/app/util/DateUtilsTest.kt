package com.daygrid.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DateUtilsTest {

    private fun time(day: Int, hour: Int = 15, minute: Int = 30): Long {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun startOf(day: Int): Long = DateUtils.getStartOfDay(time(day))

    @Test
    fun startOfDay_stripsTime() {
        assertEquals(startOf(17), DateUtils.getStartOfDay(time(17, 23, 59)))
        assertEquals(startOf(17), DateUtils.getStartOfDay(time(17, 0, 0)))
    }

    @Test
    fun addDays_crossesMonthBoundary() {
        val dec31 = startOf(31)
        val jan1 = DateUtils.addDays(dec31, 1)
        assertEquals(2027, DateUtils.getYear(jan1))
        assertEquals(Calendar.JANUARY, DateUtils.getMonth(jan1))
        assertEquals(1, DateUtils.getDayOfMonth(jan1))
    }

    @Test
    fun getWeekStart_mondayForWednesday() {
        // 2026-12-16 is a Wednesday; its week (Mon-start) begins 2026-12-14.
        val wednesday = time(16)
        assertEquals(Calendar.WEDNESDAY, DateUtils.getDayOfWeek(wednesday))
        assertEquals(startOf(14), DateUtils.getWeekStart(wednesday, Calendar.MONDAY))
    }

    @Test
    fun getWeekStart_sundayForWednesday() {
        // Sunday-start week containing Wed 2026-12-16 begins 2026-12-13.
        assertEquals(startOf(13), DateUtils.getWeekStart(time(16), Calendar.SUNDAY))
    }

    @Test
    fun getDaysBetween_countsDays() {
        assertEquals(7, DateUtils.getDaysBetween(time(10), time(17)))
        assertEquals(0, DateUtils.getDaysBetween(time(17, 1), time(17, 23)))
        assertEquals(-3, DateUtils.getDaysBetween(time(17), time(14)))
    }

    @Test
    fun isSameDay_andIsToday() {
        assertTrue(DateUtils.isSameDay(time(17, 0, 1), time(17, 23, 59)))
        assertFalse(DateUtils.isSameDay(time(17), time(16)))
        // isToday relative to the real clock (test runs "today"):
        val now = System.currentTimeMillis()
        assertTrue(DateUtils.isToday(now))
        assertFalse(DateUtils.isToday(DateUtils.addDays(now, 1)))
    }

    @Test
    fun monthStartAndEnd() {
        assertEquals(startOf(1), DateUtils.getMonthStart(time(17)))
        val end = DateUtils.getMonthEnd(time(17))
        assertEquals(31, DateUtils.getDayOfMonth(end)) // December has 31 days
    }
}
