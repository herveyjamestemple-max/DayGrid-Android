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

@Database(
    entities = [
        Category::class,
        Habit::class,
        HabitCompletion::class,
        Task::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class DayGridDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun habitDao(): HabitDao
    abstract fun habitCompletionDao(): HabitCompletionDao
    abstract fun taskDao(): TaskDao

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
                    .addMigrations(MIGRATION_1_2)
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