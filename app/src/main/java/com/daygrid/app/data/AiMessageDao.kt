package com.daygrid.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiMessageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: AiMessage): Long

    @Query("SELECT * FROM ai_messages ORDER BY createdAt ASC, id ASC")
    fun getAllMessages(): Flow<List<AiMessage>>

    @Query("DELETE FROM ai_messages")
    suspend fun deleteAll()
}
