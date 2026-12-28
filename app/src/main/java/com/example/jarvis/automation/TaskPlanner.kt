package com.example.jarvis.automation

import com.example.jarvis.ai.PlannedToolCall
import com.example.jarvis.data.ExecutionStatus

data class ExecutionStepState(
    val index: Int,
    val toolCall: PlannedToolCall,
    val status: StepRunStatus = StepRunStatus.PENDING,
    val resultDetail: String = "",
)

enum class StepRunStatus {
    PENDING,
    RUNNING,
    AWAITING_CONFIRM,
    VERIFIED,
    FAILED,
    CANCELLED,
    AMBIGUOUS,
    UNSUPPORTED,
}

data class ActivePlanState(
    val command: String,
    val intent: String,
    val steps: List<ExecutionStepState>,
    val isFinished: Boolean = false,
)

fun StepRunStatus.toExecutionStatus(): ExecutionStatus = when (this) {
    StepRunStatus.VERIFIED -> ExecutionStatus.SUCCESS
    StepRunStatus.FAILED -> ExecutionStatus.FAILED
    StepRunStatus.CANCELLED -> ExecutionStatus.CANCELLED
    StepRunStatus.AMBIGUOUS -> ExecutionStatus.AMBIGUOUS
    StepRunStatus.UNSUPPORTED -> ExecutionStatus.UNSUPPORTED
    else -> ExecutionStatus.INFO
}
