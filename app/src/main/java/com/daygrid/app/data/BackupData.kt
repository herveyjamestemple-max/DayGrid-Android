package com.daygrid.app.data

import kotlinx.serialization.Serializable

/**
 * Versioned JSON backup of the entire local database.
 *
 * Format is intentionally plain and forward-compatible:
 * - [version] gates import: older/equal versions import; newer versions are
 *   rejected with an error instead of being silently misread.
 * - Unknown fields are ignored on import (Json ignoreUnknownKeys), so files
 *   written by a newer minor version with additive fields still load.
 * - Row ids are preserved on restore so completion history reattaches to the
 *   right habits/categories.
 */
@Serializable
data class BackupData(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val categories: List<Category> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val completions: List<HabitCompletion> = emptyList(),
    val tasks: List<Task> = emptyList(),
    // v2 (1.1.0): subtasks. v1 files decode with empty default.
    val subtasks: List<Subtask> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

class BackupException(message: String) : Exception(message)
