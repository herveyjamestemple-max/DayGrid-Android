package com.daygrid.app.data

import kotlinx.coroutines.flow.Flow

/**
 * Local conversation storage for the DayGrid Assistant.
 * History lives only in this database; clearing it is one explicit action.
 */
class AiRepository(private val dao: AiMessageDao) {

    fun getMessages(): Flow<List<AiMessage>> = dao.getAllMessages()

    suspend fun append(role: AiRole, content: String): Long =
        dao.insert(AiMessage(role = role, content = content))

    suspend fun clearHistory() {
        dao.deleteAll()
    }

    /** Replaces nothing; helper for tests/imports: appends a whole thread. */
    suspend fun appendAll(messages: List<AiMessage>) {
        messages.forEach { dao.insert(it) }
    }
}
