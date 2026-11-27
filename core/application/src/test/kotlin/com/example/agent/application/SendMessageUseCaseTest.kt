package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageRole
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SendMessageUseCaseTest {
    private val conversationId = ConversationId("conversation-1")

    @Test
    fun `streams deltas and persists user and assistant messages`() =
        runTest {
            val repository = FakeConversationRepository()
            val telemetry = RecordingTelemetry()
            val useCase =
                SendMessageUseCase(
                    llm =
                        object : LlmGateway {
                            override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                flow {
                                    emit(LlmChunk("Hel"))
                                    emit(LlmChunk("lo"))
                                }
                        },
                    conversations = repository,
                    telemetry = telemetry,
                    ids = SequentialIdGenerator(),
                    time = FixedTimeProvider(),
                )

            val events = useCase(SendMessageCommand(conversationId, "hi")).toList()

            assertEquals(2, events.filterIsInstance<SendMessageEvent.Delta>().size)
            val completed = events.filterIsInstance<SendMessageEvent.Completed>().single()
            assertEquals("Hello", completed.message.content)
            assertEquals(MessageRole.ASSISTANT, completed.message.role)

            assertEquals(listOf("hi", "Hello"), repository.messages.map { it.content })
            assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), repository.messages.map { it.role })
            assertTrue(telemetry.events.any { it.name == "chat.user_message" })
            assertTrue(telemetry.events.any { it.name == "chat.assistant_message" })
        }

    @Test
    fun `emits failed and records telemetry when gateway fails`() =
        runTest {
            val telemetry = RecordingTelemetry()
            val useCase =
                SendMessageUseCase(
                    llm =
                        object : LlmGateway {
                            override fun stream(request: LlmRequest): Flow<LlmChunk> = flow { error("boom") }
                        },
                    conversations = FakeConversationRepository(),
                    telemetry = telemetry,
                    ids = SequentialIdGenerator(),
                    time = FixedTimeProvider(),
                )

            val events = useCase(SendMessageCommand(conversationId, "hi")).toList()

            val failed = events.filterIsInstance<SendMessageEvent.Failed>().single()
            assertEquals("boom", failed.reason)
            assertTrue(telemetry.events.any { it.name == "chat.failed" })
        }
}

private class FakeConversationRepository : ConversationRepository {
    val messages = mutableListOf<Message>()

    override suspend fun load(id: ConversationId): Conversation = Conversation(id = id, messages = messages.toList())

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        messages += message
    }
}

private class RecordingTelemetry : TelemetryPort {
    val events = mutableListOf<TelemetryEvent>()

    override fun record(event: TelemetryEvent) {
        events += event
    }
}

private class SequentialIdGenerator : IdGenerator {
    private var next = 0

    override fun next(): String = "id-${next++}"
}

private class FixedTimeProvider : TimeProvider {
    override fun nowMillis(): Long = 1_000L
}
