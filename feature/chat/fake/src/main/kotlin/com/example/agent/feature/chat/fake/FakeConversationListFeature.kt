package com.example.agent.feature.chat.fake

import com.example.agent.feature.chat.api.ConversationListFeature
import com.example.agent.feature.chat.api.ConversationListUiState
import com.example.agent.feature.chat.api.ConversationSummaryUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory [ConversationListFeature] for app-level tests.
 *
 * The flow is already in the loaded state so hosts do not need to wait for the fake to finish
 * loading. Deletions are mirrored into [deletedIds] to make host side effects observable.
 */
public class FakeConversationListFeature(
    initial: List<ConversationSummaryUi> = emptyList(),
) : ConversationListFeature {
    private val mutableState =
        MutableStateFlow(
            ConversationListUiState(
                isLoading = false,
                conversations = initial,
            ),
        )
    private val recordedDeletedIds = mutableListOf<String>()

    override val state: StateFlow<ConversationListUiState> = mutableState.asStateFlow()

    /** Conversation ids passed to [delete] or [remove], in call order. */
    public val deletedIds: List<String>
        get() = recordedDeletedIds.toList()

    /** Replaces the whole conversation list and leaves the fake in the loaded state. */
    public fun setConversations(conversations: List<ConversationSummaryUi>) {
        mutableState.update { current ->
            current.copy(
                isLoading = false,
                conversations = conversations,
                error = null,
            )
        }
    }

    /** Removes one conversation and records the id even when it was not present. */
    public fun remove(conversationId: String) {
        recordedDeletedIds += conversationId
        mutableState.update { current ->
            current.copy(conversations = current.conversations.filterNot { it.id == conversationId })
        }
    }

    override fun delete(conversationId: String) {
        remove(conversationId)
    }
}
