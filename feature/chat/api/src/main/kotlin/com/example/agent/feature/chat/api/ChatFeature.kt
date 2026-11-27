package com.example.agent.feature.chat.api

import com.example.agent.domain.MessageRole
import kotlinx.coroutines.flow.StateFlow

public data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
)

public data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val error: String? = null,
)

public interface ChatFeature {
    public val state: StateFlow<ChatUiState>

    public fun send(text: String)

    public fun cancel()
}
