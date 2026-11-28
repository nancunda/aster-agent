package com.example.agent.adapter.storage.memory

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import java.util.concurrent.ConcurrentHashMap

public class InMemoryConversationRepository : ConversationRepository {
    private val conversations = ConcurrentHashMap<ConversationId, Conversation>()

    override suspend fun load(id: ConversationId): Conversation = conversations[id] ?: emptyConversation(id)

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        conversations.compute(id) { _, existing ->
            val conversation = existing ?: emptyConversation(id)
            conversation.copy(messages = conversation.messages + message)
        }
    }

    override suspend fun clear(id: ConversationId) {
        conversations.remove(id)
    }

    private fun emptyConversation(id: ConversationId): Conversation = Conversation(id, emptyList())
}
