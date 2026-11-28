package com.example.agent.adapter.storage.room

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

public class RoomConversationRepository(
    private val dao: ConversationDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ConversationRepository {
    override suspend fun load(id: ConversationId): Conversation =
        dao.getConversation(id.value)?.toDomain()
            ?: Conversation(id = id, messages = emptyList())

    override fun observeSummaries(): Flow<List<ConversationSummary>> =
        dao.observeConversations().map { entities ->
            entities.map { entity ->
                ConversationSummary(
                    id = ConversationId(entity.id),
                    title = entity.title,
                    preview = entity.preview,
                    updatedAtMillis = entity.updatedAt,
                )
            }
        }

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        dao.appendMessage(
            message =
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
            updatedAtMillis = nowMillis(),
            preview = message.previewText(),
        )
    }

    override suspend fun ensureTitle(
        id: ConversationId,
        title: String,
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        dao.setTitleIfBlank(id.value, trimmed)
    }

    override suspend fun clear(id: ConversationId) {
        dao.deleteConversation(id.value)
    }

    override suspend fun clearAll() {
        dao.clearAll()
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
        title = conversation.title,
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

private fun Message.previewText(): String? =
    when (role) {
        MessageRole.USER,
        MessageRole.ASSISTANT,
        ->
            content
                .trim()
                .replace(WHITESPACE, " ")
                .take(MAX_PREVIEW_LENGTH)
                .ifBlank { null }

        MessageRole.TOOL,
        MessageRole.SYSTEM,
        -> null
    }

private val WHITESPACE = Regex("\\s+")
private const val MAX_PREVIEW_LENGTH = 96
