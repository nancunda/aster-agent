package com.example.agent.feature.chat.impl

import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.SendMessageCommand
import com.example.agent.application.SendMessageEvent
import com.example.agent.application.SendMessageUseCase
import com.example.agent.application.TimeProvider
import com.example.agent.domain.ConversationId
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

public class ChatController(
    private val sendMessage: SendMessageUseCase,
    private val executeTool: ExecuteToolUseCase,
    private val scope: CoroutineScope,
    private val telemetry: TelemetryPort,
    private val time: TimeProvider,
    private val conversationId: ConversationId = ConversationId("default"),
) : ChatFeature {
    internal val featureNameResId: Int = R.string.chat_feature_name

    private val mutableState = MutableStateFlow(ChatUiState())
    override val state: StateFlow<ChatUiState> = mutableState.asStateFlow()

    private var job: Job? = null

    override fun send(text: String) {
        if (text.isBlank() || job?.isActive == true || mutableState.value.pendingToolCall != null) {
            return
        }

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

        job =
            scope.launch {
                var assistant = ""
                sendMessage(SendMessageCommand(conversationId, text)).collect { event ->
                    when (event) {
                        is SendMessageEvent.Delta -> {
                            assistant += event.text
                            mutableState.update { current ->
                                current.copy(
                                    messages =
                                        current.messages.upsertAssistant(
                                            content = assistant,
                                            timestampMillis = time.nowMillis(),
                                        ),
                                )
                            }
                        }

                        is SendMessageEvent.ToolCallRequested -> {
                            mutableState.update { current ->
                                current.copy(
                                    messages =
                                        if (assistant.isBlank()) {
                                            current.messages
                                        } else {
                                            current.messages.upsertAssistant(
                                                content = assistant,
                                                timestampMillis = time.nowMillis(),
                                            )
                                        },
                                    isStreaming = false,
                                    pendingToolCall =
                                        PendingToolCall(
                                            id = event.call.id.value,
                                            name = event.call.name,
                                            argumentsJson = event.call.argumentsJson,
                                        ),
                                )
                            }
                        }

                        is SendMessageEvent.Completed -> {
                            mutableState.update { current ->
                                current.copy(
                                    messages =
                                        current.messages.upsertAssistant(
                                            content = event.message.content,
                                            timestampMillis = time.nowMillis(),
                                        ),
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

    override fun approveToolCall() {
        val pending = mutableState.value.pendingToolCall ?: return
        if (mutableState.value.isToolRunning) return

        mutableState.update { it.copy(pendingToolCall = null, isToolRunning = true, error = null) }

        job =
            scope.launch {
                try {
                    val result =
                        executeTool.execute(
                            conversationId = conversationId,
                            call =
                                ToolCall(
                                    id = ToolCallId(pending.id),
                                    name = pending.name,
                                    argumentsJson = pending.argumentsJson,
                                ),
                        )

                    val timestamp = time.nowMillis()
                    mutableState.update { current ->
                        current.copy(
                            messages =
                                current.messages +
                                    ChatMessage(
                                        id = "tool-$timestamp",
                                        role = MessageRole.TOOL,
                                        content = result.content,
                                        timestampMillis = timestamp,
                                    ),
                            isToolRunning = false,
                            error = if (result.isError) "Tool failed: ${result.content}" else null,
                        )
                    }
                } catch (error: Exception) {
                    mutableState.update {
                        it.copy(
                            isToolRunning = false,
                            error = error.message ?: "Tool execution failed",
                        )
                    }
                }
            }
    }

    override fun denyToolCall() {
        val pending = mutableState.value.pendingToolCall ?: return
        val timestamp = time.nowMillis()
        mutableState.update { current ->
            current.copy(
                pendingToolCall = null,
                messages =
                    current.messages +
                        ChatMessage(
                            id = "tool-denied-$timestamp",
                            role = MessageRole.SYSTEM,
                            content = "Tool call denied: ${pending.name}",
                            timestampMillis = timestamp,
                        ),
                error = null,
            )
        }
    }

    override fun cancel() {
        job?.cancel()
        job = null
        mutableState.update { it.copy(isStreaming = false, isToolRunning = false, pendingToolCall = null) }
        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.cancel",
                timestampMillis = time.nowMillis(),
            ),
        )
    }
}

private fun List<ChatMessage>.upsertAssistant(
    content: String,
    timestampMillis: Long,
): List<ChatMessage> {
    val index = indexOfFirst { it.id == ASSISTANT_ID }
    val message =
        ChatMessage(
            id = ASSISTANT_ID,
            role = MessageRole.ASSISTANT,
            content = content,
            timestampMillis = timestampMillis,
        )
    return if (index >= 0) {
        toMutableList().apply { set(index, message) }
    } else {
        this + message
    }
}

private const val ASSISTANT_ID = "assistant-streaming"
