package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import kotlinx.coroutines.flow.Flow

public data class LlmRequest(
    val conversationId: ConversationId,
    val prompt: String,
)

public data class LlmChunk(
    val text: String,
)

public interface LlmGateway {
    public fun stream(request: LlmRequest): Flow<LlmChunk>
}

public interface ConversationRepository {
    public suspend fun load(id: ConversationId): Conversation

    public suspend fun append(
        id: ConversationId,
        message: Message,
    )
}

public interface IdGenerator {
    public fun next(): String
}

public interface TimeProvider {
    public fun nowMillis(): Long
}
