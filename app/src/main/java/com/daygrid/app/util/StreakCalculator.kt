package com.daygrid.app.util

/**
 * Pure streak mathematics over start-of-day timestamps.
 *
 * Extracted from HabitRepository so the rules can be unit-tested on the JVM
 * and reused by every screen consistently:
 * - Only scheduled days count; unscheduled days neither extend nor break a streak.
 * - Today counts only once completed; an unfinished today does not break a streak
 *   (the streak ending yesterday stays alive until today is missed).
 * - Day stepping uses [DateUtils.addDays] (Calendar-based), so DST transitions
 *   and timezone offsets cannot shift results the way fixed 24h math can.
 */
object StreakCalculator {

    /**
     * Current streak as of [todayStart] (start of today).
     * Returns 0 if the most recent scheduled day was missed.
     */
    fun currentStreak(
        completionDates: Set<Long>,
        isScheduled: (Long) -> Boolean,
        todayStart: Long
    ): Int {
        val completed = completionDates.mapTo(HashSet()) { DateUtils.getStartOfDay(it) }
        var check = todayStart
        var streak = 0

        // Skip back to the most recent scheduled day (today if scheduled).
        while (!isScheduled(check)) {
            check = DateUtils.addDays(check, -1)
            // Safety bound: never walk back more than ~10 years of days.
            if (DateUtils.getDaysBetween(check, todayStart) > 3660) return 0
        }

        // An unfinished today does not break the streak yet: if today is
        // scheduled but not completed, evaluate the run ending at the
        // previous scheduled day instead.
        if (check == todayStart && check !in completed) {
            check = DateUtils.addDays(check, -1)
            while (!isScheduled(check)) {
                check = DateUtils.addDays(check, -1)
                if (DateUtils.getDaysBetween(check, todayStart) > 3660) return 0
            }
        }

        while (true) {
            if (check in completed) {
                streak++
                check = DateUtils.addDays(check, -1)
                while (!isScheduled(check)) {
                    check = DateUtils.addDays(check, -1)
                }
            } else {
                break
            }
        }
        return streak
    }

    /** Longest run of consecutive scheduled-day completions in history. */
    fun bestStreak(
        completionDates: Set<Long>,
        isScheduled: (Long) -> Boolean
    ): Int {
        val sorted = completionDates
            .map { DateUtils.getStartOfDay(it) }
            .filter { isScheduled(it) }
            .distinct()
            .sortedDescending()
        if (sorted.isEmpty()) return 0

        var best = 1
        var current = 1
        for (i in 1 until sorted.size) {
            // Consecutive scheduled completions: exactly one scheduled step apart.
            // We count scheduled days between the two dates; a gap of exactly
            // one scheduled day (the previous completion) means the run continues.
            val gapDays = DateUtils.getDaysBetween(sorted[i], sorted[i - 1])
            var scheduledBetween = 0
            var d = DateUtils.addDays(sorted[i], 1)
            while (d < sorted[i - 1]) {
                if (isScheduled(d)) scheduledBetween++
                d = DateUtils.addDays(d, 1)
            }
            if (scheduledBetween == 0 && gapDays >= 1) {
                current++
            } else {
                current = 1
            }
            if (current > best) best = current
        }
        return best
    }
}
