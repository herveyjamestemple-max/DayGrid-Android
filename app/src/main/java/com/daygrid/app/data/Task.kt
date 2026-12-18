package com.daygrid.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    // v2: completedAt index added (completed-tasks ordering); see MIGRATION_1_2.
    indices = [
        Index("categoryId"), Index("dueDate"), Index("isCompleted"),
        Index("isArchived"), Index("completedAt")
    ]
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val categoryId: Long? = null,
    val dueDate: Long? = null, // Date at midnight
    val dueTime: String? = null, // HH:mm format
    val priority: Priority = Priority.NORMAL,
    // 1.1.0: recurrence. NONE = one-shot. Completing a recurring task
    // schedules the next occurrence (see TaskRepository.completeWithRecurrence).
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceInterval: Int = 1, // e.g. every 2 weeks when WEEKLY
    val reminderEnabled: Boolean = false,
    val reminderTime: String? = null,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    enum class Priority(val sortOrder: Int) {
        LOW(0), NORMAL(1), HIGH(2)
    }

    enum class RecurrenceType {
        NONE, DAILY, WEEKLY, MONTHLY
    }

    fun isOverdue(): Boolean {
        if (isCompleted) return false
        dueDate?.let { due ->
            val now = System.currentTimeMillis()
            val calendar = java.util.Calendar.getInstance()
            calendar.timeInMillis = now
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
            calendar.set(java.util.Calendar.MINUTE, 0)
            calendar.set(java.util.Calendar.SECOND, 0)
            calendar.set(java.util.Calendar.MILLISECOND, 0)
            return due < calendar.timeInMillis
        }
        return false
    }

    fun isDueToday(): Boolean {
        dueDate?.let { due ->
            val calendar = java.util.Calendar.getInstance()
            calendar.timeInMillis = due
            val now = java.util.Calendar.getInstance()
            return calendar.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
                   calendar.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
        }
        return false
    }
}