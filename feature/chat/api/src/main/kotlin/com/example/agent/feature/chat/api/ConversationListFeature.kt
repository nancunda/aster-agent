package com.example.agent.feature.chat.api

import kotlinx.coroutines.flow.StateFlow

/** Conversation list projection consumed by the home screen. */
public data class ConversationSummaryUi(
    val id: String,
    val title: String?,
    val preview: String?,
    val updatedAtMillis: Long,
)

public data class ConversationListUiState(
    val isLoading: Boolean = true,
    val conversations: List<ConversationSummaryUi> = emptyList(),
    val error: String? = null,
)

public interface ConversationListFeature {
    public val state: StateFlow<ConversationListUiState>

    public fun delete(conversationId: String)
}
