package com.daygrid.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Export/import of the full local database as a single JSON file.
 *
 * Restore safety rules:
 * - The file is fully parsed and validated BEFORE anything is deleted.
 * - Orphaned category references (habit/task → missing category) are nulled
 *   instead of failing the whole import (FK would otherwise reject rows).
 * - Tables are cleared and re-inserted inside a Room transaction, so a
 *   failure mid-restore rolls back to the pre-import state.
 * - Duplicate primary keys inside the file collapse via REPLACE semantics.
 */
class BackupRepository(private val db: DayGridDatabase) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    suspend fun exportBackup(): BackupData = withContext(Dispatchers.IO) {
        BackupData(
            version = BackupData.CURRENT_VERSION,
            exportedAt = System.currentTimeMillis(),
            categories = db.categoryDao().getAllCategories().first(),
            habits = db.habitDao().getAllHabits().first(),
            completions = db.habitCompletionDao().getAllCompletions().first(),
            tasks = db.taskDao().getAllTasks().first(),
            subtasks = db.subtaskDao().getAllSubtasks().first()
        )
    }

    suspend fun exportJson(): String = json.encodeToString(
        BackupData.serializer(), exportBackup()
    )

    /**
     * Validates and restores [json]. Throws [BackupException] with a
     * user-actionable message on any problem; on success the database holds
     * exactly the backup's contents.
     */
    suspend fun importJson(jsonText: String): BackupData = withContext(Dispatchers.IO) {
        val data = try {
            json.decodeFromString(BackupData.serializer(), jsonText)
        } catch (e: Exception) {
            throw BackupException("Not a valid DayGrid backup file.")
        }
        if (data.version > BackupData.CURRENT_VERSION) {
            throw BackupException(
                "This backup was made by a newer version of DayGrid. Update the app and try again."
            )
        }

        val categoryIds = data.categories.map { it.id }.toSet()
        val cleanHabits = data.habits.map { habit ->
            if (habit.categoryId != null && habit.categoryId !in categoryIds) {
                habit.copy(categoryId = null)
            } else habit
        }
        val cleanTasks = data.tasks.map { task ->
            if (task.categoryId != null && task.categoryId !in categoryIds) {
                task.copy(categoryId = null)
            } else task
        }

        // Delete + insert inside ONE transaction: if any insert fails, the
        // rollback restores the pre-import database untouched. (The previous
        // clearAllTables() approach committed the wipe before inserting, so a
        // mid-restore failure could have left the database empty.)
        val taskIds = cleanTasks.map { it.id }.toSet()
        val cleanSubtasks = data.subtasks.filter { it.taskId in taskIds }

        db.withTransaction {
            db.subtaskDao().deleteAll()
            db.habitCompletionDao().deleteAll()
            db.habitDao().deleteAll()
            db.taskDao().deleteAll()
            db.categoryDao().deleteAll()
            if (data.categories.isNotEmpty()) db.categoryDao().insertAll(data.categories)
            if (cleanHabits.isNotEmpty()) db.habitDao().insertAll(cleanHabits)
            if (data.completions.isNotEmpty()) {
                db.habitCompletionDao().insertAll(data.completions)
            }
            if (cleanTasks.isNotEmpty()) db.taskDao().insertAll(cleanTasks)
            if (cleanSubtasks.isNotEmpty()) db.subtaskDao().insertAll(cleanSubtasks)
        }
        // Edge case: a backup with zero categories (corrupt/truncated file
        // that still parsed) would leave the app category-less. Reseeding
        // keeps first-run invariants; ids of defaults may differ from the
        // backup file's, which is safe because references were nulled above
        // only for missing ids — reseed only fills an empty table.
        if (db.categoryDao().getAllCategories().first().isEmpty()) {
            db.categoryDao().insertAll(Category.DEFAULT_CATEGORIES)
        }
        data
    }
}
