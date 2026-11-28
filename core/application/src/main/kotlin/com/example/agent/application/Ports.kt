package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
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

    public suspend fun append(
        id: ConversationId,
        message: Message,
    )

    /** Removes every message stored for [id]. */
    public suspend fun clear(id: ConversationId)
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
