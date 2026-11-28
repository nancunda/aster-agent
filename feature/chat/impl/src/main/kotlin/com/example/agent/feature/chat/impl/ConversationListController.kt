package com.example.agent.feature.chat.impl

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.api.ConversationListFeature
import com.example.agent.feature.chat.api.ConversationListUiState
import com.example.agent.feature.chat.api.ConversationSummaryUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

public class ConversationListController(
    private val conversations: ConversationRepository,
    private val scope: CoroutineScope,
) : ConversationListFeature {
    private val mutableState = MutableStateFlow(ConversationListUiState())
    override val state: StateFlow<ConversationListUiState> = mutableState.asStateFlow()

    init {
        scope.launch {
            conversations
                .observeSummaries()
                .catch {
                    mutableState.value =
                        ConversationListUiState(
                            isLoading = false,
                            error = "Unable to load conversations",
                        )
                }.collect { summaries ->
                    mutableState.value =
                        ConversationListUiState(
                            isLoading = false,
                            conversations =
                                summaries.map { summary ->
                                    ConversationSummaryUi(
                                        id = summary.id.value,
                                        title = summary.title,
                                        preview = summary.preview,
                                        updatedAtMillis = summary.updatedAtMillis,
                                    )
                                },
                        )
                }
        }
    }

    override fun delete(conversationId: String) {
        scope.launch {
            conversations.clear(ConversationId(conversationId))
        }
    }
}
