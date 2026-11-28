package com.example.agent.adapter.storage.room

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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
                toolCallId = message.toolCallId,
                toolCallsJson =
                    message.toolCalls
                        .takeIf { it.isNotEmpty() }
                        ?.let { calls ->
                            json.encodeToString(
                                calls.map { call ->
                                    StoredToolCall(
                                        id = call.id.value,
                                        name = call.name,
                                        argumentsJson = call.argumentsJson,
                                    )
                                },
                            )
                        },
            ),
        )
    }

    override suspend fun clear(id: ConversationId) {
        dao.deleteConversation(id.value)
    }
}

private val json: Json = Json { ignoreUnknownKeys = true }

@Serializable
private data class StoredToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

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
        toolCallId = toolCallId,
        toolCalls =
            toolCallsJson
                ?.let { payload -> json.decodeFromString<List<StoredToolCall>>(payload) }
                ?.map { call ->
                    ToolCall(
                        id = ToolCallId(call.id),
                        name = call.name,
                        argumentsJson = call.argumentsJson,
                    )
                }.orEmpty(),
    )
