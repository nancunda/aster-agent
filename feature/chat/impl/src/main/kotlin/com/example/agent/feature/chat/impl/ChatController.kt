package com.example.agent.feature.chat.impl

import com.example.agent.application.SendMessageCommand
import com.example.agent.application.SendMessageEvent
import com.example.agent.application.SendMessageUseCase
import com.example.agent.application.TimeProvider
import com.example.agent.domain.ConversationId
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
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
        if (text.isBlank() || job?.isActive == true) return

        val userMessage =
            ChatMessage(
                id = "user-${time.nowMillis()}",
                role = MessageRole.USER,
                content = text,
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
                timestampMillis = time.nowMillis(),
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
                                    messages = current.messages.upsertAssistant(assistant),
                                )
                            }
                        }

                        is SendMessageEvent.Completed -> {
                            mutableState.update { current ->
                                current.copy(
                                    messages = current.messages.upsertAssistant(event.message.content),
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

    override fun cancel() {
        job?.cancel()
        job = null
        mutableState.update { it.copy(isStreaming = false) }
        telemetry.record(
            TelemetryEvent(
                name = "chat.ui.cancel",
                timestampMillis = time.nowMillis(),
            ),
        )
    }
}

private fun List<ChatMessage>.upsertAssistant(content: String): List<ChatMessage> {
    val index = indexOfFirst { it.id == ASSISTANT_ID }
    val message =
        ChatMessage(
            id = ASSISTANT_ID,
            role = MessageRole.ASSISTANT,
            content = content,
        )
    return if (index >= 0) {
        toMutableList().apply { set(index, message) }
    } else {
        this + message
    }
}

private const val ASSISTANT_ID = "assistant-streaming"
