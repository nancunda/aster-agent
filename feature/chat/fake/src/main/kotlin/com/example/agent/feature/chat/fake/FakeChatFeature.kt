package com.example.agent.feature.chat.fake

import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.PendingToolCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Deterministic [ChatFeature] used by app-level tests.
 *
 * Sending appends a user message immediately instead of calling a model, while the counters and
 * [sentTexts] record every host intent so tests can assert the contract without touching adapters.
 */
public class FakeChatFeature(
    initialState: ChatUiState = ChatUiState(),
) : ChatFeature {
    private val mutableState = MutableStateFlow(initialState)
    private val recordedSentTexts = mutableListOf<String>()
    private var userSequence: Int = 0
    private var assistantSequence: Int = 0

    override val state: StateFlow<ChatUiState> = mutableState.asStateFlow()

    /** Text passed to [send], in call order. */
    public val sentTexts: List<String>
        get() = recordedSentTexts.toList()

    public var approveCount: Int = 0
        private set

    public var denyCount: Int = 0
        private set

    public var clearCount: Int = 0
        private set

    public var discardCount: Int = 0
        private set

    override fun send(text: String) {
        recordedSentTexts += text
        userSequence += 1
        val message =
            ChatMessage(
                id = "fake-user-$userSequence",
                role = MessageRole.USER,
                content = text,
                timestampMillis = userSequence.toLong(),
            )
        mutableState.update { current -> current.copy(messages = current.messages + message) }
    }

    override fun cancel() {
        mutableState.update { current ->
            current.copy(
                isStreaming = false,
                isToolRunning = false,
            )
        }
    }

    override fun approveToolCall() {
        approveCount += 1
        mutableState.update { current -> current.copy(pendingToolCall = null) }
    }

    override fun denyToolCall() {
        denyCount += 1
        mutableState.update { current -> current.copy(pendingToolCall = null) }
    }

    override fun clearConversation() {
        clearCount += 1
        mutableState.value = ChatUiState()
    }

    override fun discard() {
        discardCount += 1
        mutableState.value = ChatUiState()
    }

    /** Appends an assistant message, mirroring a completed streamed reply. */
    public fun emitAssistant(content: String) {
        assistantSequence += 1
        val message =
            ChatMessage(
                id = "fake-assistant-$assistantSequence",
                role = MessageRole.ASSISTANT,
                content = content,
                timestampMillis = assistantSequence.toLong(),
            )
        mutableState.update { current -> current.copy(messages = current.messages + message) }
    }

    /** Publishes a pending tool call so the approval card can be exercised. */
    public fun emitToolCall(pendingToolCall: PendingToolCall) {
        mutableState.update { current -> current.copy(pendingToolCall = pendingToolCall) }
    }

    /** Replaces the whole state, for tests that need streaming/error/approval combinations. */
    public fun setState(state: ChatUiState) {
        mutableState.value = state
    }
}
