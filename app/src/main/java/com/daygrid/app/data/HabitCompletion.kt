package com.daygrid.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "habit_completions",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    // v2: habitId index added (per-habit range queries); see MIGRATION_1_2.
    indices = [Index("date"), Index("habitId")]
)
data class HabitCompletion(
    val habitId: Long,
    val date: Long, // Date at midnight (start of day)
    val completedAt: Long = System.currentTimeMillis(),
    val count: Int = 1
)