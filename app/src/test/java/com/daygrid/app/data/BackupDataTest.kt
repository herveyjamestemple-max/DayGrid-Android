package com.daygrid.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Backup wire-format tests (pure JVM — no database involved).
 * The transactional restore itself is covered by instrumented tests.
 */
class BackupDataTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun sample() = BackupData(
        version = BackupData.CURRENT_VERSION,
        exportedAt = 1_700_000_000_000L,
        categories = listOf(
            Category(id = 1, name = "Personal", iconName = "person", colorHex = "#157347", isDefault = true, sortOrder = 1, createdAt = 100L, updatedAt = 100L),
            Category(id = 9, name = "Gym buddies", iconName = "fitness_center", colorHex = "#FB8C00", isDefault = false, sortOrder = 9, createdAt = 200L, updatedAt = 200L)
        ),
        habits = listOf(
            Habit(id = 3, name = "Read", description = "20 pages", categoryId = 9, colorHex = "#157347", scheduleType = Habit.ScheduleType.WEEKDAYS, customScheduleDays = "", startDate = 1000L, reminderEnabled = true, reminderTime = "21:30", targetCount = 1, isActive = true, isArchived = false, createdAt = 1000L, updatedAt = 1000L)
        ),
        completions = listOf(
            HabitCompletion(habitId = 3, date = 2000L, completedAt = 2000L, count = 1)
        ),
        tasks = listOf(
            Task(id = 5, title = "Ship it", description = "", categoryId = 1, dueDate = 3000L, dueTime = null, priority = Task.Priority.HIGH, reminderEnabled = false, reminderTime = null, isCompleted = true, completedAt = 2500L, isArchived = false, createdAt = 1000L, updatedAt = 2500L)
        )
    )

    @Test
    fun roundTrip_preservesEverything() {
        val original = sample()
        val encoded = json.encodeToString(BackupData.serializer(), original)
        val decoded = json.decodeFromString(BackupData.serializer(), encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun unknownFields_areTolerated() {
        val encoded = json.encodeToString(BackupData.serializer(), sample())
        val withExtra = encoded.replaceFirst("{", "{\"futureField\":123,")
        val decoded = json.decodeFromString(BackupData.serializer(), withExtra)
        assertEquals(sample(), decoded)
    }

    @Test
    fun emptyObject_decodesToDefaults() {
        val decoded = json.decodeFromString(BackupData.serializer(), "{}")
        assertEquals(BackupData.CURRENT_VERSION, decoded.version)
        assertEquals(emptyList<Category>(), decoded.categories)
        assertEquals(emptyList<Habit>(), decoded.habits)
        assertEquals(emptyList<Task>(), decoded.tasks)
    }

    @Test
    fun malformedJson_throws() {
        assertThrows(Exception::class.java) {
            json.decodeFromString(BackupData.serializer(), "{not json")
        }
        assertThrows(Exception::class.java) {
            json.decodeFromString(BackupData.serializer(), "[1,2,3]")
        }
    }

    @Test
    fun wrongTypes_throws() {
        assertThrows(Exception::class.java) {
            json.decodeFromString(BackupData.serializer(), "{\"version\":\"banana\"}")
        }
    }
}
