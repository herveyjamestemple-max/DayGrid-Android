package com.daygrid.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class AiRole {
    USER, ASSISTANT, SYSTEM
}

/**
 * One message in the DayGrid Assistant conversation (DB v4).
 * History is stored locally only; nothing is sent anywhere unless the
 * user sends a message to a configured provider (see AI-PROVIDERS.md).
 */
@Serializable
@Entity(
    tableName = "ai_messages",
    indices = [Index("createdAt")]
)
data class AiMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: AiRole,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)
