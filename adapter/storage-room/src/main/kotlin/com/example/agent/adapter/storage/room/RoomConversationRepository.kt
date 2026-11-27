package com.example.agent.adapter.storage.room

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole

public class RoomConversationRepository(
    private val dao: ConversationDao,
) : ConversationRepository {
    override suspend fun load(id: ConversationId): Conversation =
        dao.getConversation(id.value)?.toDomain()
            ?: Conversation(id = id, messages = emptyList())

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        dao.appendMessage(
            MessageEntity(
                id = message.id.value,
                conversationId = id.value,
                role = message.role.name,
                content = message.content,
                sequence = 0L,
            ),
        )
    }
}

private fun ConversationWithMessages.toDomain(): Conversation =
    Conversation(
        id = ConversationId(value = conversation.id),
        messages = messages.sortedBy(MessageEntity::sequence).map(MessageEntity::toDomain),
    )

private fun MessageEntity.toDomain(): Message =
    Message(
        id = MessageId(value = id),
        role = MessageRole.valueOf(role),
        content = content,
    )
