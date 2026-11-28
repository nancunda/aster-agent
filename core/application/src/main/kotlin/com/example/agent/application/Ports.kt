package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import com.example.agent.domain.ToolCall
import kotlinx.coroutines.flow.Flow
import java.io.IOException

public data class LlmMessage(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolCalls: List<LlmToolCall> = emptyList(),
)

public data class LlmTool(
    val name: String,
    val description: String,
    val parametersJson: String,
)

public data class LlmToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

public data class LlmRequest(
    val conversationId: ConversationId,
    val messages: List<LlmMessage>,
    val tools: List<LlmTool> = emptyList(),
)

public data class LlmChunk(
    val text: String = "",
    val toolCalls: List<LlmToolCall> = emptyList(),
)

public interface LlmGateway {
    public fun stream(request: LlmRequest): Flow<LlmChunk>
}

/**
 * Transport-level LLM failure with a safe, user-facing message.
 *
 * [errorBody] is never shown to the user; it exists for diagnostics and must stay out of logs.
 */
public open class LlmRequestException(
    public val statusCode: Int,
    public val errorBody: String? = null,
    message: String,
) : IOException(message)

public interface ConversationRepository {
    public suspend fun load(id: ConversationId): Conversation

    /** Observes every conversation ordered by last activity, newest first. */
    public fun observeSummaries(): Flow<List<ConversationSummary>>

    public suspend fun append(
        id: ConversationId,
        message: Message,
    )

    /**
     * Sets a title only when the conversation does not have one yet.
     *
     * The first user message wins, so later messages never rename an existing conversation.
     */
    public suspend fun ensureTitle(
        id: ConversationId,
        title: String,
    )

    /** Removes every message stored for [id]. */
    public suspend fun clear(id: ConversationId)

    /** Removes every conversation and message. */
    public suspend fun clearAll()
}

public data class ToolSpec(
    val name: String,
    val description: String,
    val parametersJson: String,
)

public data class ToolResult(
    val callId: String,
    val content: String,
    val isError: Boolean = false,
)

public interface ToolRegistryPort {
    public fun tools(): List<ToolSpec>

    public suspend fun execute(call: ToolCall): ToolResult
}

public interface IdGenerator {
    public fun next(): String
}

public interface TimeProvider {
    public fun nowMillis(): Long
}
