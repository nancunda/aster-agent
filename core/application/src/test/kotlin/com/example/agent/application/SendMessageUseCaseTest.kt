package com.example.agent.application

import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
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
                    tools = FakeToolRegistry(),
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
                    tools = FakeToolRegistry(),
                    telemetry = telemetry,
                    ids = SequentialIdGenerator(),
                    time = FixedTimeProvider(),
                )

            val events = useCase(SendMessageCommand(conversationId, "hi")).toList()

            val failed = events.filterIsInstance<SendMessageEvent.Failed>().single()
            assertEquals("boom", failed.reason)
            assertTrue(telemetry.events.any { it.name == "chat.failed" })
        }

    @Test
    fun `sends system prompt, history and current user message`() =
        runTest {
            val repository = FakeConversationRepository()
            repository.messages +=
                Message(
                    id = MessageId("old-user"),
                    role = MessageRole.USER,
                    content = "old question",
                )
            repository.messages +=
                Message(
                    id = MessageId("old-assistant"),
                    role = MessageRole.ASSISTANT,
                    content = "old answer",
                )

            var captured: LlmRequest? = null
            val useCase =
                SendMessageUseCase(
                    llm =
                        object : LlmGateway {
                            override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                flow {
                                    captured = request
                                    emit(LlmChunk("ok"))
                                }
                        },
                    conversations = repository,
                    tools =
                        object : ToolRegistryPort {
                            override fun tools(): List<ToolSpec> =
                                listOf(
                                    ToolSpec(
                                        name = "get_current_time",
                                        description = "time",
                                        parametersJson = "{}",
                                    ),
                                )

                            override suspend fun execute(call: ToolCall): ToolResult = ToolResult(call.id.value, "")
                        },
                    telemetry = RecordingTelemetry(),
                    ids = SequentialIdGenerator(),
                    time = FixedTimeProvider(),
                )

            useCase(SendMessageCommand(conversationId, "new question")).toList()

            val request = requireNotNull(captured)
            assertEquals(listOf("system", "user", "assistant", "user"), request.messages.map { it.role })
            assertEquals("old question", request.messages[1].content)
            assertEquals("old answer", request.messages[2].content)
            assertEquals("new question", request.messages[3].content)
            assertEquals("get_current_time", request.tools.single().name)
        }

    @Test
    fun `persists assistant tool call and emits tool call request`() =
        runTest {
            val repository = FakeConversationRepository()
            val useCase =
                SendMessageUseCase(
                    llm =
                        object : LlmGateway {
                            override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                flow {
                                    emit(
                                        LlmChunk(
                                            toolCalls =
                                                listOf(
                                                    LlmToolCall(
                                                        id = "call-1",
                                                        name = "get_current_time",
                                                        argumentsJson = "{}",
                                                    ),
                                                ),
                                        ),
                                    )
                                }
                        },
                    conversations = repository,
                    tools = FakeToolRegistry(),
                    telemetry = RecordingTelemetry(),
                    ids = SequentialIdGenerator(),
                    time = FixedTimeProvider(),
                )

            val events = useCase(SendMessageCommand(conversationId, "what time is it?")).toList()

            val toolCall = events.filterIsInstance<SendMessageEvent.ToolCallRequested>().single()
            assertEquals("get_current_time", toolCall.call.name)
            assertTrue(events.none { it is SendMessageEvent.Completed })
            assertEquals(
                listOf(MessageRole.USER, MessageRole.ASSISTANT),
                repository.messages.map { it.role },
            )
            assertEquals(
                "get_current_time",
                repository.messages[1]
                    .toolCalls
                    .single()
                    .name,
            )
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

private class FakeToolRegistry : ToolRegistryPort {
    override fun tools(): List<ToolSpec> = emptyList()

    override suspend fun execute(call: ToolCall): ToolResult = ToolResult(callId = call.id.value, content = "")
}

private class SequentialIdGenerator : IdGenerator {
    private var next = 0

    override fun next(): String = "id-${next++}"
}

private class FixedTimeProvider : TimeProvider {
    override fun nowMillis(): Long = 1_000L
}
