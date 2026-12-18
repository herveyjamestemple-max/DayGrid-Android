package com.daygrid.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 -> v2: adds two indexes used by per-habit range queries
 * (habit_completions.habitId) and completed-task ordering
 * (tasks.completedAt). Pure index creation — no table rebuilds, no data loss.
 * Verified against the exported schemas (app/schemas/) and by
 * MigrationTest (instrumented) + an offline SQLite simulation.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_habit_completions_habitId` " +
                "ON `habit_completions` (`habitId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tasks_completedAt` " +
                "ON `tasks` (`completedAt`)"
        )
    }
}

/**
 * v2 -> v3 (1.1.0): task recurrence columns + subtasks table.
 * Existing tasks become one-shot (NONE / interval 1) — no data loss.
 * SQL verified against exported schema 3.json (offline replay + MigrationTest).
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `tasks` ADD COLUMN `recurrenceType` TEXT NOT NULL DEFAULT 'NONE'"
        )
        db.execSQL(
            "ALTER TABLE `tasks` ADD COLUMN `recurrenceInterval` INTEGER NOT NULL DEFAULT 1"
        )
        db.execSQL(
            "ALTER TABLE `habits` ADD COLUMN `weeklyGoal` INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `subtasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`taskId` INTEGER NOT NULL, `title` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_subtasks_taskId` ON `subtasks` (`taskId`)"
        )
    }
}

/**
 * v3 -> v4 (2.0): DayGrid Assistant conversation storage (local only).
 * New table only — no existing data touched.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `ai_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`role` TEXT NOT NULL, `content` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_messages_createdAt` ON `ai_messages` (`createdAt`)"
        )
    }
}

@Database(
    entities = [
        Category::class,
        Habit::class,
        HabitCompletion::class,
        Task::class,
        Subtask::class,
        AiMessage::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class DayGridDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun habitDao(): HabitDao
    abstract fun habitCompletionDao(): HabitCompletionDao
    abstract fun taskDao(): TaskDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun aiMessageDao(): AiMessageDao

    companion object {
        @Volatile private var INSTANCE: DayGridDatabase? = null

        fun getDatabase(context: Context): DayGridDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DayGridDatabase::class.java,
                    "daygrid.db"
                )
                    // No fallbackToDestructiveMigration: schema upgrades go
                    // through explicit migrations above so user data is never
                    // silently wiped. A missing migration now fails loudly
                    // (caught in QA) instead of destroying data.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class DatabaseCallback : RoomDatabase.Callback() {
    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        super.onCreate(db)
        // Insert default categories
        db.execSQL("INSERT OR IGNORE INTO categories (name, iconName, colorHex, isDefault, sortOrder, createdAt, updatedAt) VALUES " +
                "('Personal', 'person', '#157347', 1, 1, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Health', 'favorite', '#E53935', 1, 2, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Learning', 'school', '#1E88E5', 1, 3, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Work', 'work', '#43A047', 1, 4, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Fitness', 'fitness_center', '#FB8C00', 1, 5, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Finance', 'account_balance', '#8E24AA', 1, 6, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Creativity', 'palette', '#D81B60', 1, 7, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})," +
                "('Other', 'more_horiz', '#757575', 1, 8, ${System.currentTimeMillis()}, ${System.currentTimeMillis()})")
    }
}