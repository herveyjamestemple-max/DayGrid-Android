package com.daygrid.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String = "category",
    val colorHex: String = "#157347",
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            Category(name = "Personal", iconName = "person", colorHex = "#157347", isDefault = true, sortOrder = 1),
            Category(name = "Health", iconName = "favorite", colorHex = "#E53935", isDefault = true, sortOrder = 2),
            Category(name = "Learning", iconName = "school", colorHex = "#1E88E5", isDefault = true, sortOrder = 3),
            Category(name = "Work", iconName = "work", colorHex = "#43A047", isDefault = true, sortOrder = 4),
            Category(name = "Fitness", iconName = "fitness_center", colorHex = "#FB8C00", isDefault = true, sortOrder = 5),
            Category(name = "Finance", iconName = "account_balance", colorHex = "#8E24AA", isDefault = true, sortOrder = 6),
            Category(name = "Creativity", iconName = "palette", colorHex = "#D81B60", isDefault = true, sortOrder = 7),
            Category(name = "Other", iconName = "more_horiz", colorHex = "#757575", isDefault = true, sortOrder = 8)
        )
    }
}