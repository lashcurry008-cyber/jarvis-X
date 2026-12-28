package com.example.jarvis.data

import kotlinx.coroutines.flow.Flow

class JarvisRepository(private val dao: JarvisDao) {
    val messages: Flow<List<ConversationMessageEntity>> = dao.observeMessages()
    val memories: Flow<List<MemoryEntryEntity>> = dao.observeMemories()
    val tasks: Flow<List<TaskItemEntity>> = dao.observeTasks()
    val aliases: Flow<List<AppAliasEntity>> = dao.observeAliases()
    val logs: Flow<List<ExecutionLogEntity>> = dao.observeLogs()

    suspend fun getRecentMessages(limit: Int = 12): List<ConversationMessageEntity> =
        dao.getRecentMessages(limit).reversed()

    suspend fun addMessage(message: ConversationMessageEntity): Long = dao.insertMessage(message)

    suspend fun updateMessage(
        id: Long,
        text: String,
        actionTag: String? = null,
        statusBadge: String? = null,
        isCodeHeavy: Boolean = false,
    ) = dao.updateMessage(id, text, actionTag, statusBadge, isCodeHeavy)

    suspend fun clearConversationHistory() = dao.clearMessages()

    suspend fun getEnabledMemories(): List<MemoryEntryEntity> = dao.getEnabledMemories()

    suspend fun addMemory(category: String, key: String, value: String): Long =
        dao.insertMemory(MemoryEntryEntity(category = category, key = key, value = value))

    suspend fun updateMemory(entry: MemoryEntryEntity) =
        dao.updateMemory(entry.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

    suspend fun clearMemories() = dao.clearMemories()

    suspend fun addTask(title: String, details: String, type: TaskType, dueAtMillis: Long? = null): Long =
        dao.insertTask(
            TaskItemEntity(
                title = title,
                details = details,
                type = type.name,
                dueAtMillis = dueAtMillis,
            )
        )

    suspend fun toggleTask(item: TaskItemEntity) =
        dao.updateTask(item.copy(isCompleted = !item.isCompleted))

    suspend fun deleteTask(id: Long) = dao.deleteTaskById(id)

    suspend fun getAllAliases(): List<AppAliasEntity> = dao.getAllAliases()

    suspend fun addAlias(alias: String, packageName: String, urlOrUri: String): Long =
        dao.insertAlias(
            AppAliasEntity(
                alias = alias.trim(),
                packageName = packageName.trim(),
                urlOrUri = urlOrUri.trim(),
                isCustom = true,
            )
        )

    suspend fun deleteAlias(id: Long) = dao.deleteAliasById(id)

    suspend fun logExecution(
        command: String,
        intent: String,
        toolName: String,
        argumentsJson: String,
        status: ExecutionStatus,
        detail: String,
    ): Long = dao.insertLog(
        ExecutionLogEntity(
            command = command,
            intent = intent,
            toolName = toolName,
            argumentsJson = argumentsJson,
            resultStatus = status.name,
            detail = detail,
        )
    )

    suspend fun clearLogs() = dao.clearLogs()
}
