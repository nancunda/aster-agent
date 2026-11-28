package com.example.agent.feature.chat.impl

import com.example.agent.application.ConversationRepository
import com.example.agent.application.ConversationTitle
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.SendMessageCommand
import com.example.agent.application.SendMessageEvent
import com.example.agent.application.SendMessageUseCase
import com.example.agent.application.TimeProvider
import com.example.agent.application.ToolResult
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.PendingToolCall
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

public class ChatController(
    private val sendMessage: SendMessageUseCase,
    private val executeTool: ExecuteToolUseCase,
    private val conversations: ConversationRepository,
    private val scope: CoroutineScope,
    private val telemetry: TelemetryPort,
    private val time: TimeProvider,
    private val conversationId: ConversationId = ConversationId("default"),
) : ChatFeature {
    internal val featureNameResId: Int = R.string.chat_feature_name

    private val mutableState = MutableStateFlow(ChatUiState())
    override val state: StateFlow<ChatUiState> = mutableState.asStateFlow()

    private var job: Job? = null
    private var toolSteps: Int = 0
    private var assistantSeq: Int = 0
    private var isSettlingTools: Boolean = false
    private val pendingCalls: ArrayDeque<PendingToolCall> = ArrayDeque()

    init {
        scope.launch {
            hydrateConversation()
        }
    }

    private suspend fun hydrateConversation() {
        val conversation = conversations.load(conversationId)
        val loadedMessages = conversation.messages.mapNotNull(Message::toChatMessage)
        val storedTitle = conversation.title?.takeIf(String::isNotBlank)
        val inferredTitle =
            storedTitle
                ?: conversation.messages
                    .firstOrNull { it.role == MessageRole.USER }
                    ?.content
                    ?.let(ConversationTitle::from)
        if (storedTitle == null && inferredTitle != null) {
            conversations.ensureTitle(conversationId, inferredTitle)
        }
        mutableState.update { current ->
            current.copy(
                conversationTitle = current.conversationTitle.ifBlank { inferredTitle.orEmpty() },
                messages =
                    if (current.messages.isEmpty()) {
                        loadedMessages
                    } else {
                        current.messages
                    },
            )
        }

        val resolvedCallIds =
            conversation.messages
                .filter { it.role == MessageRole.TOOL }
                .mapNotNull(Message::toolCallId)
                .toSet()
        val unresolvedCalls =
            conversation.messages
                .filter { it.role == MessageRole.ASSISTANT }
                .flatMap(Message::toolCalls)
                .filter { call -> call.id.value !in resolvedCallIds }

        unresolvedCalls.forEach { call ->
            val result = executeTool.deny(conversationId, call, "Interrupted before approval")
            appendToolMessage(result, showError = false)
        }
        if (unresolvedCalls.isNotEmpty()) {
            mutableState.update { it.copy(error = "A previous tool call was interrupted") }
        }
    }

    override fun send(text: String) {
        if (text.isBlank() ||
            job?.isActive == true ||
            mutableState.value.pendingToolCall != null ||
            pendingCalls.isNotEmpty() ||
            isSettlingTools
        ) {
            return
        }

        toolSteps = 0
        val timestamp = time.nowMillis()
        val userMessage =
            ChatMessage(
                id = "user-$timestamp",
                role = MessageRole.USER,
                content = text,
                timestampMillis = timestamp,
            )

        mutableState.update {
            it.copy(
                conversationTitle = it.conversationTitle.ifBlank { ConversationTitle.from(text) },
                messages = it.messages + userMessage,
                isStreaming = true,
                error = null,
            )
        }

        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.send",
                timestampMillis = timestamp,
                attributes = mapOf("length" to text.length.toString()),
            ),
        )

        startStreaming(sendMessage(SendMessageCommand(conversationId, text)))
    }

    override fun retryLastMessage() {
        val current = mutableState.value
        if (job?.isActive == true ||
            current.isStreaming ||
            current.pendingToolCall != null ||
            current.isToolRunning ||
            pendingCalls.isNotEmpty() ||
            isSettlingTools ||
            current.messages.none { it.role == MessageRole.USER }
        ) {
            return
        }

        toolSteps = 0
        mutableState.update { it.copy(error = null) }

        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.retry",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
            ),
        )

        // continueConversation rebuilds history from storage, so the user message is not duplicated.
        startStreaming(sendMessage.continueConversation(conversationId))
    }

    override fun approveToolCall() {
        resolvePendingTool(approve = true)
    }

    override fun denyToolCall() {
        resolvePendingTool(approve = false)
    }

    private fun resolvePendingTool(approve: Boolean) {
        val pending = mutableState.value.pendingToolCall ?: return
        if (mutableState.value.isToolRunning) return

        mutableState.update { it.copy(pendingToolCall = null, isToolRunning = true, error = null) }

        job =
            scope.launch {
                try {
                    val call = pending.toToolCall()
                    val result =
                        if (approve) {
                            executeTool.execute(conversationId, call)
                        } else {
                            executeTool.deny(conversationId, call)
                        }
                    appendToolMessage(result, showError = approve)
                    onToolResolved()
                } catch (error: Exception) {
                    mutableState.update {
                        it.copy(
                            isToolRunning = false,
                            pendingToolCall = pending,
                            error = "Tool execution failed: ${error.javaClass.simpleName}",
                        )
                    }
                }
            }
    }

    private suspend fun onToolResolved() {
        pendingCalls.removeFirstOrNull()
        val next = pendingCalls.firstOrNull()
        if (next != null) {
            mutableState.update { it.copy(isToolRunning = false, pendingToolCall = next) }
        } else {
            mutableState.update { it.copy(isToolRunning = false, pendingToolCall = null) }
            startStreaming(sendMessage.continueConversation(conversationId))
        }
    }

    override fun cancel() {
        if (mutableState.value.isToolRunning) return

        job?.cancel()
        job = null
        toolSteps = 0

        val abandoned = pendingCalls.toList()
        pendingCalls.clear()
        mutableState.update {
            it.copy(
                isStreaming = false,
                pendingToolCall = null,
                isToolRunning = abandoned.isNotEmpty(),
            )
        }

        if (abandoned.isNotEmpty()) {
            isSettlingTools = true
            scope.launch {
                try {
                    abandoned.forEach { pending ->
                        val result =
                            executeTool.deny(
                                conversationId,
                                pending.toToolCall(),
                                "Cancelled by user",
                            )
                        appendToolMessage(result, showError = false)
                    }
                } finally {
                    isSettlingTools = false
                    mutableState.update { it.copy(isToolRunning = false) }
                }
            }
        }

        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.cancel",
                timestampMillis = time.nowMillis(),
            ),
        )
    }

    override fun clearConversation() {
        if (mutableState.value.isToolRunning || isSettlingTools) return

        job?.cancel()
        job = null
        toolSteps = 0
        pendingCalls.clear()
        mutableState.value = ChatUiState()

        scope.launch {
            conversations.clear(conversationId)
        }

        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.clear_conversation",
                timestampMillis = time.nowMillis(),
            ),
        )
    }

    override fun discard() {
        job?.cancel()
        job = null
        toolSteps = 0
        isSettlingTools = false
        pendingCalls.clear()
        mutableState.value = ChatUiState()
    }

    private fun startStreaming(events: Flow<SendMessageEvent>) {
        pendingCalls.clear()
        val assistantId = "assistant-${time.nowMillis()}-${++assistantSeq}"
        mutableState.update { it.copy(isStreaming = true, error = null) }

        job =
            scope.launch {
                var assistant = ""
                events.collect { event ->
                    when (event) {
                        is SendMessageEvent.Delta -> {
                            assistant += event.text
                            mutableState.update { current ->
                                current.copy(
                                    messages = current.messages.upsertAssistant(assistantId, assistant),
                                )
                            }
                        }

                        is SendMessageEvent.ToolCallRequested -> {
                            toolSteps += 1
                            mutableState.update { current ->
                                current.copy(
                                    messages =
                                        if (assistant.isBlank()) {
                                            current.messages
                                        } else {
                                            current.messages.upsertAssistant(assistantId, assistant)
                                        },
                                    isStreaming = false,
                                )
                            }

                            val pending =
                                PendingToolCall(
                                    id = event.call.id.value,
                                    name = event.call.name,
                                    argumentsJson = event.call.argumentsJson,
                                )

                            if (toolSteps > MAX_TOOL_STEPS) {
                                val result =
                                    executeTool.deny(
                                        conversationId,
                                        pending.toToolCall(),
                                        "Tool step limit reached",
                                    )
                                appendToolMessage(result, showError = false)
                                mutableState.update {
                                    it.copy(error = "Tool step limit reached ($MAX_TOOL_STEPS)")
                                }
                            } else {
                                pendingCalls.addLast(pending)
                                mutableState.update { it.copy(pendingToolCall = pendingCalls.first()) }
                            }
                        }

                        is SendMessageEvent.Completed -> {
                            mutableState.update { current ->
                                current.copy(
                                    messages = current.messages.upsertAssistant(assistantId, event.message.content),
                                    isStreaming = false,
                                )
                            }
                        }

                        is SendMessageEvent.Failed -> {
                            mutableState.update {
                                it.copy(isStreaming = false, error = event.reason)
                            }
                        }
                    }
                }
            }
    }

    private fun appendToolMessage(
        result: ToolResult,
        showError: Boolean = true,
    ) {
        val timestamp = time.nowMillis()
        mutableState.update { current ->
            current.copy(
                messages =
                    current.messages +
                        ChatMessage(
                            id = "tool-${result.callId}",
                            role = MessageRole.TOOL,
                            content = result.content,
                            timestampMillis = timestamp,
                        ),
                error = if (showError && result.isError) "Tool failed: ${result.content}" else current.error,
            )
        }
    }

    private fun List<ChatMessage>.upsertAssistant(
        id: String,
        content: String,
    ): List<ChatMessage> {
        val index = indexOfFirst { it.id == id }
        val message =
            ChatMessage(
                id = id,
                role = MessageRole.ASSISTANT,
                content = content,
                timestampMillis = time.nowMillis(),
            )
        return if (index >= 0) {
            toMutableList().apply { set(index, message) }
        } else {
            this + message
        }
    }

    private companion object {
        private const val MAX_TOOL_STEPS = 4
    }
}

private fun PendingToolCall.toToolCall(): ToolCall =
    ToolCall(
        id = ToolCallId(id),
        name = name,
        argumentsJson = argumentsJson,
    )

private fun Message.toChatMessage(): ChatMessage? =
    when (role) {
        MessageRole.USER -> ChatMessage(id.value, MessageRole.USER, content)
        MessageRole.ASSISTANT ->
            if (toolCalls.isEmpty()) {
                ChatMessage(id.value, MessageRole.ASSISTANT, content)
            } else {
                null
            }

        MessageRole.TOOL -> ChatMessage(id.value, MessageRole.TOOL, content)
        MessageRole.SYSTEM -> ChatMessage(id.value, MessageRole.SYSTEM, content)
    }
