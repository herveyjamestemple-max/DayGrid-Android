package com.daygrid.app.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class StreakCalculatorTest {

    // Fixed calendar: 2026-12-17 is a Thursday.
    private fun day(dayOfMonth: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, dayOfMonth, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private val everyDay: (Long) -> Boolean = { true }
    private val weekdays: (Long) -> Boolean = { ts ->
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        cal.get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY
    }

    @Test
    fun currentStreak_dailyIncludingToday() {
        val completions = setOf(day(14), day(15), day(16), day(17))
        assertEquals(4, StreakCalculator.currentStreak(completions, everyDay, day(17)))
    }

    @Test
    fun currentStreak_unfinishedTodayDoesNotBreak() {
        val completions = setOf(day(14), day(15), day(16))
        assertEquals(3, StreakCalculator.currentStreak(completions, everyDay, day(17)))
    }

    @Test
    fun currentStreak_missedYesterdayIsZero() {
        val completions = setOf(day(14), day(15))
        assertEquals(0, StreakCalculator.currentStreak(completions, everyDay, day(17)))
    }

    @Test
    fun currentStreak_weekdayHabitSkipsWeekend() {
        // Today = Mon 2026-12-21 (not yet completed); last scheduled = Fri 18.
        val completions = setOf(day(16), day(17), day(18))
        assertEquals(3, StreakCalculator.currentStreak(completions, weekdays, day(21)))
    }

    @Test
    fun currentStreak_todayNotScheduledFallsBack() {
        // Today = Sat 2026-12-19, weekday habit; Fri 18 completed -> streak alive.
        val completions = setOf(day(17), day(18))
        assertEquals(2, StreakCalculator.currentStreak(completions, weekdays, day(19)))
    }

    @Test
    fun bestStreak_gapResetsRun() {
        val completions = setOf(day(1), day(2), day(3), day(7), day(8))
        assertEquals(3, StreakCalculator.bestStreak(completions, everyDay))
    }

    @Test
    fun bestStreak_weekdayAcrossWeekend() {
        // Thu 17, Fri 18, Mon 21 are consecutive scheduled days for a weekday habit.
        val completions = setOf(day(17), day(18), day(21))
        assertEquals(3, StreakCalculator.bestStreak(completions, weekdays))
    }

    @Test
    fun bestStreak_weekdayWithMissedMonday() {
        // Fri 18 then Wed 23: Mon 21 + Tue 22 scheduled but missed -> runs split.
        val completions = setOf(day(17), day(18), day(23))
        assertEquals(2, StreakCalculator.bestStreak(completions, weekdays))
    }

    @Test
    fun emptyCompletions_zeroStreaks() {
        assertEquals(0, StreakCalculator.currentStreak(emptySet(), everyDay, day(17)))
        assertEquals(0, StreakCalculator.bestStreak(emptySet(), everyDay))
    }
}
