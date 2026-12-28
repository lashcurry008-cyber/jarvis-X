package com.example.jarvis.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JarvisDao {
    // Conversation history
    @Query("SELECT * FROM conversation_messages ORDER BY timestamp ASC, id ASC")
    fun observeMessages(): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity): Long

    @Query("UPDATE conversation_messages SET text = :text, actionTag = :actionTag, statusBadge = :statusBadge, isCodeHeavy = :isCodeHeavy WHERE id = :id")
    suspend fun updateMessage(id: Long, text: String, actionTag: String?, statusBadge: String?, isCodeHeavy: Boolean)

    @Query("DELETE FROM conversation_messages")
    suspend fun clearMessages()

    // Personal memory
    @Query("SELECT * FROM memory_entries ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<MemoryEntryEntity>>

    @Query("SELECT * FROM memory_entries WHERE enabled = 1 ORDER BY updatedAt DESC")
    suspend fun getEnabledMemories(): List<MemoryEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(entry: MemoryEntryEntity): Long

    @Update
    suspend fun updateMemory(entry: MemoryEntryEntity)

    @Query("DELETE FROM memory_entries WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memory_entries")
    suspend fun clearMemories()

    // Productivity tasks, notes, reminders, alarms
    @Query("SELECT * FROM task_items ORDER BY isCompleted ASC, createdAt DESC")
    fun observeTasks(): Flow<List<TaskItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(item: TaskItemEntity): Long

    @Update
    suspend fun updateTask(item: TaskItemEntity)

    @Query("DELETE FROM task_items WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    // Custom app aliases
    @Query("SELECT * FROM app_aliases ORDER BY alias ASC")
    fun observeAliases(): Flow<List<AppAliasEntity>>

    @Query("SELECT * FROM app_aliases")
    suspend fun getAllAliases(): List<AppAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlias(alias: AppAliasEntity): Long

    @Query("DELETE FROM app_aliases WHERE id = :id")
    suspend fun deleteAliasById(id: Long)

    // Execution logs
    @Query("SELECT * FROM execution_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeLogs(): Flow<List<ExecutionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ExecutionLogEntity): Long

    @Query("DELETE FROM execution_logs")
    suspend fun clearLogs()
}
