package com.daygrid.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies MIGRATION_1_2 upgrades a real v1 database to v2 without losing
 * user rows. Requires the exported schema JSON files under
 * androidTest/assets/schemas/com.daygrid.app.data.DayGridDatabase/.
 * Runs on device/emulator only (connectedAndroidTest).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDbName = "migration-test.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        DayGridDatabase::class.java
    )

    @Test
    fun migrate1To2_preservesHabitsAndCategories() {
        var db: SupportSQLiteDatabase = helper.createDatabase(testDbName, 1)
        db.execSQL(
            "INSERT INTO categories (name, iconName, colorHex, isDefault, sortOrder, createdAt, updatedAt) " +
                "VALUES ('Personal', 'person', '#157347', 1, 1, 100, 100)"
        )
        db.execSQL(
            "INSERT INTO habits (name, description, categoryId, iconName, colorHex, scheduleType, " +
                "customScheduleDays, startDate, reminderEnabled, reminderTime, targetCount, isActive, " +
                "isArchived, createdAt, updatedAt) VALUES ('Read', '', 1, 'check_circle', '#157347', " +
                "'DAILY', '', 1000, 0, '09:00', 1, 1, 0, 100, 100)"
        )
        db.execSQL(
            "INSERT INTO habit_completions (habitId, date, completedAt, count) VALUES (1, 2000, 2000, 1)"
        )
        db.close()

        db = helper.runMigrationsAndValidate(testDbName, 2, true, MIGRATION_1_2)

        val habitCursor = db.query("SELECT name, scheduleType FROM habits")
        assertTrue(habitCursor.moveToFirst())
        assertEquals("Read", habitCursor.getString(0))
        assertEquals("DAILY", habitCursor.getString(1))
        habitCursor.close()

        val completionCursor = db.query("SELECT COUNT(*) FROM habit_completions")
        assertTrue(completionCursor.moveToFirst())
        assertEquals(1, completionCursor.getInt(0))
        completionCursor.close()

        // The v2 indexes added by the migration must exist.
        val indexCursor = db.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND name='index_habit_completions_habitId'"
        )
        assertTrue(indexCursor.moveToFirst())
        indexCursor.close()

        db.close()
    }

    @Test
    fun migrate2To3_preservesTasksAndAddsSubtasks() {
        var db: SupportSQLiteDatabase = helper.createDatabase(testDbName, 2)
        db.execSQL(
            "INSERT INTO tasks (id, title, description, categoryId, dueDate, dueTime, priority, " +
                "reminderEnabled, reminderTime, isCompleted, completedAt, isArchived, createdAt, updatedAt) " +
                "VALUES (1, 'Legacy', '', NULL, NULL, NULL, 1, 0, NULL, 0, NULL, 0, 0, 0)"
        )
        db.close()

        db = helper.runMigrationsAndValidate(testDbName, 3, true, MIGRATION_2_3)

        // Recurrence defaults applied to the pre-existing row.
        val cursor = db.query("SELECT title, recurrenceType, recurrenceInterval FROM tasks")
        assertTrue(cursor.moveToFirst())
        assertEquals("Legacy", cursor.getString(0))
        assertEquals("NONE", cursor.getString(1))
        assertEquals(1, cursor.getInt(2))
        cursor.close()

        // Subtasks table exists and FK cascade works. Room's runtime open
        // helper enables foreign-key enforcement; the raw helper database
        // does not, so mirror the runtime configuration explicitly here.
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL(
            "INSERT INTO subtasks (taskId, title, isCompleted, sortOrder, createdAt, updatedAt) " +
                "VALUES (1, 'part', 0, 0, 0, 0)"
        )
        db.execSQL("DELETE FROM tasks WHERE id = 1")
        val subCursor = db.query("SELECT COUNT(*) FROM subtasks")
        assertTrue(subCursor.moveToFirst())
        assertEquals(0, subCursor.getInt(0))
        subCursor.close()

        db.close()
    }

    @Test
    fun migrate1To3_chainPreservesData() {
        var db: SupportSQLiteDatabase = helper.createDatabase(testDbName, 1)
        db.execSQL(
            "INSERT INTO habits (name, description, iconName, colorHex, scheduleType, " +
                "customScheduleDays, startDate, reminderEnabled, reminderTime, targetCount, isActive, " +
                "isArchived, createdAt, updatedAt) VALUES ('Read', '', 'check_circle', '#157347', " +
                "'DAILY', '', 1000, 0, '09:00', 1, 1, 0, 100, 100)"
        )
        db.close()

        db = helper.runMigrationsAndValidate(testDbName, 3, true, MIGRATION_1_2, MIGRATION_2_3)

        val cursor = db.query("SELECT name, weeklyGoal FROM habits")
        assertTrue(cursor.moveToFirst())
        assertEquals("Read", cursor.getString(0))
        assertEquals(0, cursor.getInt(1)) // weeklyGoal default after 2->3
        cursor.close()
        db.close()
    }

    @Test
    fun migrate3To4_preservesTasksAndAddsAiTable() {
        var db: SupportSQLiteDatabase = helper.createDatabase(testDbName, 3)
        db.execSQL(
            "INSERT INTO tasks (id, title, description, priority, recurrenceType, recurrenceInterval, " +
                "reminderEnabled, isCompleted, isArchived, createdAt, updatedAt) " +
                "VALUES (1, 'Legacy', '', 1, 'WEEKLY', 2, 0, 0, 0, 0, 0)"
        )
        db.close()

        db = helper.runMigrationsAndValidate(testDbName, 4, true, MIGRATION_3_4)

        val cursor = db.query("SELECT title, recurrenceType, recurrenceInterval FROM tasks")
        assertTrue(cursor.moveToFirst())
        assertEquals("Legacy", cursor.getString(0))
        assertEquals("WEEKLY", cursor.getString(1))
        assertEquals(2, cursor.getInt(2))
        cursor.close()

        db.execSQL("INSERT INTO ai_messages (role, content, createdAt) VALUES ('USER', 'hello', 123)")
        val msgCursor = db.query("SELECT content FROM ai_messages")
        assertTrue(msgCursor.moveToFirst())
        assertEquals("hello", msgCursor.getString(0))
        msgCursor.close()

        val indexCursor = db.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND name='index_ai_messages_createdAt'"
        )
        assertTrue(indexCursor.moveToFirst())
        indexCursor.close()

        db.close()
    }

    @Test
    fun migrate1To4_fullChainPreservesData() {
        var db: SupportSQLiteDatabase = helper.createDatabase(testDbName, 1)
        db.execSQL(
            "INSERT INTO habits (name, description, iconName, colorHex, scheduleType, " +
                "customScheduleDays, startDate, reminderEnabled, reminderTime, targetCount, isActive, " +
                "isArchived, createdAt, updatedAt) VALUES ('Read', '', 'check_circle', '#157347', " +
                "'DAILY', '', 1000, 0, '09:00', 1, 1, 0, 100, 100)"
        )
        db.close()

        db = helper.runMigrationsAndValidate(
            testDbName, 4, true, MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4
        )

        val cursor = db.query("SELECT name, weeklyGoal FROM habits")
        assertTrue(cursor.moveToFirst())
        assertEquals("Read", cursor.getString(0))
        assertEquals(0, cursor.getInt(1))
        cursor.close()
        db.close()
    }
}
