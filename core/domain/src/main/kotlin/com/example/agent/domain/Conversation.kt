package com.example.agent.domain

public data class ConversationId(
    val value: String,
)

public data class MessageId(
    val value: String,
)

public enum class MessageRole {
    USER,
    ASSISTANT,
    TOOL,
    SYSTEM,
}

public data class Message(
    val id: MessageId,
    val role: MessageRole,
    val content: String,
    val toolCallId: String? = null,
    val toolCalls: List<ToolCall> = emptyList(),
)

public data class Conversation(
    val id: ConversationId,
    val messages: List<Message>,
    val title: String? = null,
)

/** Lightweight projection used by the conversation list. */
public data class ConversationSummary(
    val id: ConversationId,
    val title: String?,
    val preview: String?,
    val updatedAtMillis: Long,
)

public data class AgentTask(
    val conversationId: ConversationId,
    val input: String,
)

public data class ToolCallId(
    val value: String,
)

public data class ToolCall(
    val id: ToolCallId,
    val name: String,
    val argumentsJson: String,
)

public sealed interface AgentRunState {
    public data object Idle : AgentRunState

    public data object Planning : AgentRunState

    public data object Streaming : AgentRunState

    public data class AwaitingApproval(
        val approvalId: String,
    ) : AgentRunState

    public data object ExecutingTool : AgentRunState

    public data object Completed : AgentRunState

    public data class Failed(
        val reason: String,
    ) : AgentRunState

    public data object Cancelled : AgentRunState
}
