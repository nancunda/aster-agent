package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

public data class SendMessageCommand(
    val conversationId: ConversationId,
    val text: String,
)

public sealed interface SendMessageEvent {
    public data class Delta(
        val text: String,
    ) : SendMessageEvent

    public data class ToolCallRequested(
        val call: ToolCall,
    ) : SendMessageEvent

    public data class Completed(
        val message: Message,
    ) : SendMessageEvent

    public data class Failed(
        val reason: String,
    ) : SendMessageEvent
}

public class SendMessageUseCase(
    private val llm: LlmGateway,
    private val conversations: ConversationRepository,
    private val tools: ToolRegistryPort,
    private val telemetry: TelemetryPort,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    public operator fun invoke(command: SendMessageCommand): Flow<SendMessageEvent> =
        flow {
            require(command.text.isNotBlank()) { "message must not be blank" }

            val conversation = conversations.load(command.conversationId)
            val userMessage =
                Message(
                    id = MessageId(ids.next()),
                    role = MessageRole.USER,
                    content = command.text,
                )
            conversations.append(command.conversationId, userMessage)
            recordUserMessage(command.conversationId, conversation)

            emitAll(
                streamResponse(
                    conversationId = command.conversationId,
                    messages = buildMessages(conversation, command.text),
                ),
            )
        }.catch { error ->
            recordFailure(command.conversationId, error)
            emit(SendMessageEvent.Failed(error.message ?: "unknown"))
        }

    public fun continueConversation(conversationId: ConversationId): Flow<SendMessageEvent> =
        flow {
            val conversation = conversations.load(conversationId)
            emitAll(
                streamResponse(
                    conversationId = conversationId,
                    messages = buildMessages(conversation, currentUserMessage = null),
                ),
            )
        }.catch { error ->
            recordFailure(conversationId, error)
            emit(SendMessageEvent.Failed(error.message ?: "unknown"))
        }

    private fun streamResponse(
        conversationId: ConversationId,
        messages: List<LlmMessage>,
    ): Flow<SendMessageEvent> =
        flow {
            val response = StringBuilder()
            var toolCalls = emptyList<LlmToolCall>()

            llm.stream(buildRequest(conversationId, messages)).collect { chunk ->
                if (chunk.text.isNotEmpty()) {
                    response.append(chunk.text)
                    emit(SendMessageEvent.Delta(chunk.text))
                }
                if (chunk.toolCalls.isNotEmpty()) {
                    toolCalls = chunk.toolCalls
                }
            }

            if (toolCalls.isNotEmpty()) {
                persistAssistantToolCall(conversationId, response.toString(), toolCalls)
                emitToolCallRequests(conversationId, toolCalls)
                return@flow
            }

            persistAssistant(conversationId, response.toString())
        }

    private fun buildMessages(
        conversation: Conversation,
        currentUserMessage: String?,
    ): List<LlmMessage> =
        buildList {
            add(LlmMessage("system", SYSTEM_PROMPT))
            addAll(conversation.messages.mapNotNull(Message::toLlmMessage))
            currentUserMessage?.let { add(LlmMessage("user", it)) }
        }

    private fun buildRequest(
        conversationId: ConversationId,
        messages: List<LlmMessage>,
    ): LlmRequest =
        LlmRequest(
            conversationId = conversationId,
            messages = messages,
            tools =
                tools.tools().map { tool ->
                    LlmTool(
                        name = tool.name,
                        description = tool.description,
                        parametersJson = tool.parametersJson,
                    )
                },
        )

    private suspend fun persistAssistantToolCall(
        conversationId: ConversationId,
        content: String,
        toolCalls: List<LlmToolCall>,
    ) {
        conversations.append(
            conversationId,
            Message(
                id = MessageId(ids.next()),
                role = MessageRole.ASSISTANT,
                content = content,
                toolCalls =
                    toolCalls.map { call ->
                        ToolCall(
                            id = ToolCallId(call.id),
                            name = call.name,
                            argumentsJson = call.argumentsJson,
                        )
                    },
            ),
        )
    }

    private suspend fun FlowCollector<SendMessageEvent>.emitToolCallRequests(
        conversationId: ConversationId,
        toolCalls: List<LlmToolCall>,
    ) {
        toolCalls.forEach { call ->
            telemetry.record(
                TelemetryEvent(
                    name = "chat.tool_call_requested",
                    timestampMillis = time.nowMillis(),
                    traceId = conversationId.value,
                    attributes = mapOf("tool.name" to call.name),
                ),
            )
            emit(
                SendMessageEvent.ToolCallRequested(
                    ToolCall(
                        id = ToolCallId(call.id),
                        name = call.name,
                        argumentsJson = call.argumentsJson,
                    ),
                ),
            )
        }
    }

    private suspend fun FlowCollector<SendMessageEvent>.persistAssistant(
        conversationId: ConversationId,
        content: String,
    ) {
        val assistantMessage =
            Message(
                id = MessageId(ids.next()),
                role = MessageRole.ASSISTANT,
                content = content,
            )
        conversations.append(conversationId, assistantMessage)

        telemetry.record(
            TelemetryEvent(
                name = "chat.assistant_message",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes = mapOf("response.length" to content.length.toString()),
            ),
        )

        emit(SendMessageEvent.Completed(assistantMessage))
    }

    private fun recordUserMessage(
        conversationId: ConversationId,
        conversation: Conversation,
    ) {
        telemetry.record(
            TelemetryEvent(
                name = "chat.user_message",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes = mapOf("conversation.size" to conversation.messages.size.toString()),
            ),
        )
    }

    private fun recordFailure(
        conversationId: ConversationId,
        error: Throwable,
    ) {
        telemetry.record(
            TelemetryEvent(
                name = "chat.failed",
                timestampMillis = time.nowMillis(),
                traceId = conversationId.value,
                attributes = mapOf("error" to (error.message ?: "unknown")),
            ),
        )
    }

    private companion object {
        private const val SYSTEM_PROMPT =
            "You are a concise Android AI agent. Use tools when they are needed."
    }
}

private fun Message.toLlmMessage(): LlmMessage? =
    when (role) {
        MessageRole.USER -> LlmMessage("user", content)
        MessageRole.ASSISTANT ->
            LlmMessage(
                role = "assistant",
                content = content,
                toolCalls =
                    toolCalls.map { call ->
                        LlmToolCall(
                            id = call.id.value,
                            name = call.name,
                            argumentsJson = call.argumentsJson,
                        )
                    },
            )

        MessageRole.TOOL ->
            if (toolCallId == null) {
                LlmMessage("user", "Tool result (${id.value}): $content")
            } else {
                LlmMessage(role = "tool", content = content, toolCallId = toolCallId)
            }

        MessageRole.SYSTEM -> null
    }
