package com.daygrid.app.util

import android.content.Context
import com.daygrid.app.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DateUtils {
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    fun getStartOfDay(timestamp: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun getEndOfDay(timestamp: Long): Long {
        return getStartOfDay(timestamp) + DAY_MILLIS - 1
    }

    fun addDays(timestamp: Long, days: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.add(Calendar.DAY_OF_MONTH, days)
        return cal.timeInMillis
    }

    fun addMonths(timestamp: Long, months: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.add(Calendar.MONTH, months)
        return cal.timeInMillis
    }

    fun addYears(timestamp: Long, years: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.add(Calendar.YEAR, years)
        return cal.timeInMillis
    }

    fun isSameDay(date1: Long, date2: Long): Boolean {
        return getStartOfDay(date1) == getStartOfDay(date2)
    }

    fun isToday(timestamp: Long): Boolean {
        return isSameDay(timestamp, System.currentTimeMillis())
    }

    fun isFuture(timestamp: Long): Boolean {
        return getStartOfDay(timestamp) > getStartOfDay(System.currentTimeMillis())
    }

    fun isPast(timestamp: Long): Boolean {
        return getStartOfDay(timestamp) < getStartOfDay(System.currentTimeMillis())
    }

    fun getDayOfWeek(timestamp: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        return cal.get(Calendar.DAY_OF_WEEK) // 1=Sunday, 7=Saturday
    }

    fun getWeekStart(timestamp: Long, weekStartDay: Int = Calendar.MONDAY): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        val currentDay = cal.get(Calendar.DAY_OF_WEEK)
        val diff = (currentDay - weekStartDay + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -diff)
        return getStartOfDay(cal.timeInMillis)
    }

    fun getMonthStart(timestamp: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return getStartOfDay(cal.timeInMillis)
    }

    fun getMonthEnd(timestamp: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        return getEndOfDay(cal.timeInMillis)
    }

    fun formatDate(timestamp: Long, format: Int, locale: Locale = Locale.getDefault()): String {
        val pattern = when (format) {
            0 -> "MM/dd/yyyy"
            1 -> "dd/MM/yyyy"
            2 -> "yyyy-MM-dd"
            else -> "yyyy-MM-dd"
        }
        return SimpleDateFormat(pattern, locale).format(timestamp)
    }

    fun formatTime(timestamp: Long, format24h: Boolean, locale: Locale = Locale.getDefault()): String {
        val pattern = if (format24h) "HH:mm" else "hh:mm a"
        return SimpleDateFormat(pattern, locale).format(timestamp)
    }

    fun formatDateTime(timestamp: Long, dateFormat: Int, timeFormat24h: Boolean, locale: Locale = Locale.getDefault()): String {
        return "${formatDate(timestamp, dateFormat, locale)} ${formatTime(timestamp, timeFormat24h, locale)}"
    }

    fun formatRelative(timestamp: Long, context: Context): String {
        val now = System.currentTimeMillis()
        val diff = timestamp - now
        val absDiff = Math.abs(diff)

        if (absDiff < 60_000) return context.getString(R.string.just_now)
        if (absDiff < 3_600_000) {
            val minutes = absDiff / 60_000
            return if (diff > 0)
                context.getString(R.string.in_minutes, minutes)
            else
                context.getString(R.string.minutes_ago, minutes)
        }
        if (absDiff < DAY_MILLIS) {
            val hours = absDiff / 3_600_000
            return if (diff > 0)
                context.getString(R.string.in_hours, hours)
            else
                context.getString(R.string.hours_ago, hours)
        }
        if (absDiff < 7 * DAY_MILLIS) {
            val days = absDiff / DAY_MILLIS
            return if (diff > 0)
                context.getString(R.string.in_days, days)
            else
                context.getString(R.string.days_ago, days)
        }
        return formatDate(timestamp, 2) // Default to ISO format
    }

    fun getDaysBetween(start: Long, end: Long): Int {
        val startDay = getStartOfDay(start)
        val endDay = getStartOfDay(end)
        return ((endDay - startDay) / DAY_MILLIS).toInt()
    }

    fun getDayName(dayOfWeek: Int, locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, dayOfWeek)
        return SimpleDateFormat("EEEE", locale).format(cal.time)
    }

    fun getShortDayName(dayOfWeek: Int, locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, dayOfWeek)
        return SimpleDateFormat("E", locale).format(cal.time)
    }

    fun getMonthName(month: Int, locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.MONTH, month)
        return SimpleDateFormat("MMMM", locale).format(cal.time)
    }

    fun getYear(timestamp: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        return cal.get(Calendar.YEAR)
    }

    fun getMonth(timestamp: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        return cal.get(Calendar.MONTH)
    }

    fun getDayOfMonth(timestamp: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        return cal.get(Calendar.DAY_OF_MONTH)
    }
}