package com.daygrid.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "habits",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId"), Index("isActive"), Index("isArchived")]
)
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val categoryId: Long? = null,
    val iconName: String = "check_circle",
    val colorHex: String = "#157347",
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val customScheduleDays: String = "", // JSON array of day indices (0=Sunday, 6=Saturday)
    val startDate: Long = System.currentTimeMillis(),
    val reminderEnabled: Boolean = false,
    val reminderTime: String = "09:00", // HH:mm format
    val targetCount: Int = 1, // For habits that need multiple completions per day
    val weeklyGoal: Int = 0, // 1.1.0 flexible goal: distinct completion days per week (0 = off)
    val isActive: Boolean = true,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    enum class ScheduleType {
        DAILY,
        WEEKDAYS,
        CUSTOM
    }

    fun isScheduledForDate(date: Long): Boolean {
        return when (scheduleType) {
            ScheduleType.DAILY -> true
            ScheduleType.WEEKDAYS -> {
                val calendar = java.util.Calendar.getInstance()
                calendar.timeInMillis = date
                val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
                dayOfWeek in 2..6 // Monday=2 to Friday=6
            }
            ScheduleType.CUSTOM -> {
                try {
                    val days = kotlinx.serialization.json.Json.decodeFromString<List<Int>>(customScheduleDays)
                    val calendar = java.util.Calendar.getInstance()
                    calendar.timeInMillis = date
                    val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1 // 0=Sunday
                    dayOfWeek in days
                } catch (e: Exception) {
                    false
                }
            }
        }
    }
}