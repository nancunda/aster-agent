package com.example.agent.feature.chat.api

import com.example.agent.domain.MessageRole
import kotlinx.coroutines.flow.StateFlow

public data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestampMillis: Long = 0L,
)

public data class PendingToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

public data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val conversationTitle: String = "",
    val isStreaming: Boolean = false,
    val isToolRunning: Boolean = false,
    val pendingToolCall: PendingToolCall? = null,
    val error: String? = null,
)

public interface ChatFeature {
    public val state: StateFlow<ChatUiState>

    public fun send(text: String)

    /**
     * Retries the most recent user message without appending it again.
     *
     * Implementations should ignore the call while a reply or tool interaction is still active, and
     * when there is no user message to retry. The default is a no-op so lightweight test doubles
     * remain source-compatible.
     */
    public fun retryLastMessage(): Unit = Unit

    public fun cancel()

    public fun approveToolCall()

    public fun denyToolCall()

    /** Deletes the current conversation from local storage and resets the UI. */
    public fun clearConversation()

    /**
     * Stops all work and drops in-memory state without writing recovery messages.
     *
     * Used when the conversation is being deleted; [clearConversation] and [cancel] may still
     * persist denial/tool messages.
     */
    public fun discard()
}

/**
 * Resolves a chat feature per conversation.
 *
 * Hosts depend on this interface, not on the controller implementation, so navigation and feature
 * implementations can evolve independently.
 */
public interface ChatFeatureProvider {
    public fun get(conversationId: String): ChatFeature

    /** Releases cached state for a deleted conversation. */
    public fun release(conversationId: String)
}
