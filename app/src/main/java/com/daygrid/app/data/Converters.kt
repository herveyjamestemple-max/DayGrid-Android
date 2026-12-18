package com.daygrid.app.data

import androidx.room.TypeConverter
import java.util.Calendar

class Converters {
    @TypeConverter
    fun fromScheduleType(value: Habit.ScheduleType?): String {
        return value?.name ?: Habit.ScheduleType.DAILY.name
    }

    @TypeConverter
    fun toScheduleType(value: String): Habit.ScheduleType {
        return Habit.ScheduleType.valueOf(value)
    }

    @TypeConverter
    fun fromRecurrenceType(value: Task.RecurrenceType?): String {
        return value?.name ?: Task.RecurrenceType.NONE.name
    }

    @TypeConverter
    fun toRecurrenceType(value: String): Task.RecurrenceType {
        return try {
            Task.RecurrenceType.valueOf(value)
        } catch (e: IllegalArgumentException) {
            Task.RecurrenceType.NONE
        }
    }

    @TypeConverter
    fun fromPriority(value: Task.Priority?): Int {
        return value?.sortOrder ?: Task.Priority.NORMAL.sortOrder
    }

    @TypeConverter
    fun toPriority(value: Int): Task.Priority {
        return Task.Priority.values().firstOrNull { it.sortOrder == value } ?: Task.Priority.NORMAL
    }

    @TypeConverter
    fun fromAiRole(value: AiRole?): String {
        return value?.name ?: AiRole.USER.name
    }

    @TypeConverter
    fun toAiRole(value: String): AiRole {
        return try {
            AiRole.valueOf(value)
        } catch (e: IllegalArgumentException) {
            AiRole.USER
        }
    }

    @TypeConverter
    fun fromCalendar(value: Calendar?): Long {
        return value?.timeInMillis ?: 0L
    }

    @TypeConverter
    fun toCalendar(value: Long): Calendar? {
        return if (value > 0) {
            Calendar.getInstance().apply { timeInMillis = value }
        } else null
    }
}