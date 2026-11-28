package com.example.agent.adapter.storage.memory

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import com.example.agent.domain.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

public class InMemoryConversationRepository(
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ConversationRepository {
    private val conversations = ConcurrentHashMap<ConversationId, Conversation>()
    private val updatedAt = ConcurrentHashMap<ConversationId, Long>()
    private val summaries = MutableStateFlow<List<ConversationSummary>>(emptyList())

    override suspend fun load(id: ConversationId): Conversation = conversations[id] ?: emptyConversation(id)

    override fun observeSummaries(): Flow<List<ConversationSummary>> = summaries.asStateFlow()

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        synchronized(this) {
            val conversation = conversations[id] ?: emptyConversation(id)
            conversations[id] = conversation.copy(messages = conversation.messages + message)
            updatedAt[id] = nowMillis()
            publishSummaries()
        }
    }

    override suspend fun ensureTitle(
        id: ConversationId,
        title: String,
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        synchronized(this) {
            val conversation = conversations[id]
            if (conversation != null && conversation.title.isNullOrBlank()) {
                conversations[id] = conversation.copy(title = trimmed)
                publishSummaries()
            }
        }
    }

    override suspend fun clear(id: ConversationId) {
        synchronized(this) {
            conversations.remove(id)
            updatedAt.remove(id)
            publishSummaries()
        }
    }

    override suspend fun clearAll() {
        synchronized(this) {
            conversations.clear()
            updatedAt.clear()
            publishSummaries()
        }
    }

    private fun publishSummaries() {
        summaries.value =
            conversations.values
                .filter { conversation ->
                    !conversation.title.isNullOrBlank() ||
                        conversation.messages.any(::isPreviewable)
                }.map { conversation ->
                    ConversationSummary(
                        id = conversation.id,
                        title = conversation.title,
                        preview = conversation.messages.lastOrNull(::isPreviewable)?.let(::previewOf),
                        updatedAtMillis = updatedAt[conversation.id] ?: 0L,
                    )
                }.sortedByDescending(ConversationSummary::updatedAtMillis)
    }

    private fun isPreviewable(message: Message): Boolean {
        val role = message.role
        return role == MessageRole.USER || role == MessageRole.ASSISTANT
    }

    private fun previewOf(message: Message): String? =
        message.content
            .trim()
            .replace(WHITESPACE, " ")
            .take(MAX_PREVIEW_LENGTH)
            .ifBlank { null }

    private fun emptyConversation(id: ConversationId): Conversation = Conversation(id, emptyList())

    private companion object {
        private val WHITESPACE = Regex("\\s+")
        private const val MAX_PREVIEW_LENGTH = 96
    }
}
