package com.example.agent.application

import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow

public data class SendMessageCommand(
    val conversationId: ConversationId,
    val text: String,
)

public sealed interface SendMessageEvent {
    public data class Delta(
        val text: String,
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

            telemetry.record(
                TelemetryEvent(
                    name = "chat.user_message",
                    timestampMillis = time.nowMillis(),
                    traceId = command.conversationId.value,
                    attributes = mapOf("conversation.size" to conversation.messages.size.toString()),
                ),
            )

            val response = StringBuilder()
            llm.stream(LlmRequest(command.conversationId, command.text)).collect { chunk ->
                response.append(chunk.text)
                emit(SendMessageEvent.Delta(chunk.text))
            }

            val assistantMessage =
                Message(
                    id = MessageId(ids.next()),
                    role = MessageRole.ASSISTANT,
                    content = response.toString(),
                )
            conversations.append(command.conversationId, assistantMessage)

            telemetry.record(
                TelemetryEvent(
                    name = "chat.assistant_message",
                    timestampMillis = time.nowMillis(),
                    traceId = command.conversationId.value,
                    attributes = mapOf("response.length" to response.length.toString()),
                ),
            )

            emit(SendMessageEvent.Completed(assistantMessage))
        }.catch { error ->
            telemetry.record(
                TelemetryEvent(
                    name = "chat.failed",
                    timestampMillis = time.nowMillis(),
                    traceId = command.conversationId.value,
                    attributes = mapOf("error" to (error.message ?: "unknown")),
                ),
            )
            emit(SendMessageEvent.Failed(error.message ?: "unknown"))
        }
}
