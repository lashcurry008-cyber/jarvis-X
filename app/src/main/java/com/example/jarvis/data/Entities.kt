package com.example.jarvis.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AssistantLanguage(val label: String, val localeTag: String) {
    AUTO("Auto (EN/HI)", "en-IN"),
    ENGLISH("English", "en-US"),
    HINDI("हिन्दी", "hi-IN"),
    HINGLISH("Hinglish", "en-IN"),
}

enum class AssistantPhase(val badge: String) {
    STANDBY("STANDBY"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    EXECUTING("EXECUTING"),
    SPEAKING("SPEAKING"),
    AWAITING_CONFIRM("CONFIRM"),
    ERROR("ALERT"),
}

enum class TaskType(val label: String) {
    NOTE("Note"),
    TODO("To-Do"),
    REMINDER("Reminder"),
    ALARM("Alarm"),
}

enum class ExecutionStatus(val label: String) {
    SUCCESS("VERIFIED"),
    FAILED("FAILED"),
    DENIED("PERMISSION"),
    CANCELLED("CANCELLED"),
    AMBIGUOUS("SELECT APP"),
    UNSUPPORTED("UNSUPPORTED"),
    INFO("INFO"),
}

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "assistant"
    val text: String,
    val language: String = "AUTO",
    val actionTag: String? = null,
    val statusBadge: String? = null,
    val isCodeHeavy: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "memory_entries")
data class MemoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // Preference, Project, Routine, App, Language
    val key: String,
    val value: String,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "task_items")
data class TaskItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val details: String = "",
    val type: String = TaskType.TODO.name,
    val dueAtMillis: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_aliases")
data class AppAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alias: String,
    val packageName: String = "",
    val urlOrUri: String = "",
    val isCustom: Boolean = true,
)

@Entity(tableName = "execution_logs")
data class ExecutionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val intent: String,
    val toolName: String,
    val argumentsJson: String = "{}",
    val resultStatus: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis(),
)
