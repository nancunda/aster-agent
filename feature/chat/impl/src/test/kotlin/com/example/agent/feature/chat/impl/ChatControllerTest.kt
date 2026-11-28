package com.example.agent.feature.chat.impl

import com.example.agent.application.ConversationRepository
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.IdGenerator
import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import com.example.agent.application.LlmRequestException
import com.example.agent.application.LlmToolCall
import com.example.agent.application.SendMessageUseCase
import com.example.agent.application.TimeProvider
import com.example.agent.application.ToolRegistryPort
import com.example.agent.application.ToolResult
import com.example.agent.application.ToolSpec
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatControllerTest {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `send streams assistant message and clears streaming flag`() =
        runTest {
            val repository = InMemoryRepository()
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            emit(LlmChunk("Echo: "))
                                            emit(LlmChunk(request.messages.last().content))
                                        }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("hello")
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.isStreaming)
            assertEquals("hello", state.conversationTitle)
            assertEquals(2, state.messages.size)
            assertEquals("hello", state.messages[0].content)
            assertEquals("Echo: hello", state.messages[1].content)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `retry after failure continues without duplicating the user message`() =
        runTest {
            val repository = InMemoryRepository()
            val telemetry = RecordingTelemetry()
            var attempts = 0
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            attempts += 1
                                            if (attempts == 1) {
                                                throw LlmRequestException(
                                                    statusCode = 503,
                                                    errorBody = "unavailable",
                                                    message = "Service unavailable",
                                                )
                                            }
                                            emit(LlmChunk("Recovered reply"))
                                        }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = telemetry,
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = telemetry,
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = telemetry,
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("hello")
            advanceUntilIdle()

            val failedState = controller.state.value
            assertNotNull(failedState.error)
            assertEquals(1, failedState.messages.count { it.role == MessageRole.USER })

            controller.retryLastMessage()
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.error)
            assertEquals(1, state.messages.count { it.role == MessageRole.USER })
            assertTrue(
                state.messages.any {
                    it.role == MessageRole.ASSISTANT && it.content == "Recovered reply"
                },
            )
            val persistedMessages = repository.load(ConversationId("test")).messages
            assertEquals(1, persistedMessages.count { it.role == MessageRole.USER })
            assertEquals(2, attempts)
            assertTrue(telemetry.events.any { it.name == "chat.ui.retry" })
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `retry while streaming does not start a second request`() =
        runTest {
            val repository = InMemoryRepository()
            val gate = CompletableDeferred<Unit>()
            var attempts = 0
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            attempts += 1
                                            emit(LlmChunk("partial"))
                                            gate.await()
                                        }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("hello")
            runCurrent()

            assertTrue(controller.state.value.isStreaming)

            controller.retryLastMessage()
            runCurrent()

            assertEquals(1, attempts)

            gate.complete(Unit)
            advanceUntilIdle()
            assertFalse(controller.state.value.isStreaming)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `retry while a tool call awaits approval does not start a second request`() =
        runTest {
            val repository = InMemoryRepository()
            var attempts = 0
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            attempts += 1
                                            emit(
                                                LlmChunk(
                                                    toolCalls =
                                                        listOf(
                                                            LlmToolCall("call-1", "get_current_time", "{}"),
                                                        ),
                                                ),
                                            )
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("what time is it?")
            advanceUntilIdle()

            assertNotNull(controller.state.value.pendingToolCall)
            assertEquals(1, attempts)

            controller.retryLastMessage()
            advanceUntilIdle()

            assertEquals(1, attempts)
            assertNotNull(controller.state.value.pendingToolCall)
            assertFalse(controller.state.value.isStreaming)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `hydrates persisted conversation history`() =
        runTest {
            val repository = InMemoryRepository()
            repository.append(
                ConversationId("test"),
                Message(
                    id = MessageId("persisted-1"),
                    role = MessageRole.USER,
                    content = "persisted hello",
                ),
            )
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow { emit(LlmChunk("unused")) }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(1, state.messages.size)
            assertEquals("persisted hello", state.messages.single().content)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `hydrates persisted conversation title`() =
        runTest {
            val repository = InMemoryRepository()
            repository.append(
                ConversationId("test"),
                Message(
                    id = MessageId("persisted-1"),
                    role = MessageRole.USER,
                    content = "Plan a trip to Rome",
                ),
            )
            repository.ensureTitle(ConversationId("test"), "Trip to Rome")
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow { emit(LlmChunk("unused")) }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            advanceUntilIdle()

            assertEquals("Trip to Rome", controller.state.value.conversationTitle)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `tool call waits for approval and executes on approve`() =
        runTest {
            val repository = InMemoryRepository()
            var callCount = 0
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            callCount += 1
                                            if (callCount == 1) {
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
                                            } else {
                                                emit(LlmChunk("It is 12:00"))
                                            }
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("what time is it?")
            advanceUntilIdle()

            assertNotNull(controller.state.value.pendingToolCall)
            assertFalse(controller.state.value.isStreaming)

            controller.approveToolCall()
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.pendingToolCall)
            assertFalse(state.isToolRunning)
            assertTrue(
                state.messages.any {
                    it.role == MessageRole.TOOL && it.content == "12:00"
                },
            )
            assertTrue(
                state.messages.any {
                    it.role == MessageRole.ASSISTANT && it.content == "It is 12:00"
                },
            )
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `multiple tool calls are approved one by one before continuing`() =
        runTest {
            val repository = InMemoryRepository()
            var callCount = 0
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            callCount += 1
                                            if (callCount == 1) {
                                                emit(
                                                    LlmChunk(
                                                        toolCalls =
                                                            listOf(
                                                                LlmToolCall("call-1", "get_current_time", "{}"),
                                                                LlmToolCall("call-2", "get_current_time", "{}"),
                                                            ),
                                                    ),
                                                )
                                            } else {
                                                emit(LlmChunk("Both tools finished"))
                                            }
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("run two tools")
            advanceUntilIdle()

            assertEquals(
                "call-1",
                controller.state.value.pendingToolCall
                    ?.id,
            )
            controller.approveToolCall()
            advanceUntilIdle()

            assertEquals(
                "call-2",
                controller.state.value.pendingToolCall
                    ?.id,
            )
            assertEquals(1, callCount)
            controller.approveToolCall()
            advanceUntilIdle()

            assertEquals(2, callCount)
            val tools =
                controller.state.value.messages
                    .filter { it.role == MessageRole.TOOL }
            assertEquals(listOf("tool-call-1", "tool-call-2"), tools.map { it.id })
            assertTrue(
                controller.state.value.messages.any {
                    it.role == MessageRole.ASSISTANT && it.content == "Both tools finished"
                },
            )
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `cancel during approval records tool denial`() =
        runTest {
            val repository = InMemoryRepository()
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            emit(
                                                LlmChunk(
                                                    toolCalls =
                                                        listOf(
                                                            LlmToolCall("call-1", "get_current_time", "{}"),
                                                        ),
                                                ),
                                            )
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("what time is it?")
            advanceUntilIdle()
            assertNotNull(controller.state.value.pendingToolCall)

            controller.cancel()
            advanceUntilIdle()

            assertNull(controller.state.value.pendingToolCall)
            assertFalse(controller.state.value.isToolRunning)
            val persisted = repository.load(ConversationId("test")).messages
            val denial = persisted.single { it.role == MessageRole.TOOL }
            assertEquals("call-1", denial.toolCallId)
            assertTrue(denial.content.contains("Cancelled"))
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `tool step limit records denial for every extra call`() =
        runTest {
            val repository = InMemoryRepository()
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            val index = request.messages.count { it.role == "tool" } + 1
                                            emit(
                                                LlmChunk(
                                                    toolCalls =
                                                        listOf(
                                                            LlmToolCall(
                                                                id = "call-$index",
                                                                name = "get_current_time",
                                                                argumentsJson = "{}",
                                                            ),
                                                        ),
                                                ),
                                            )
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("loop forever")
            advanceUntilIdle()

            repeat(4) {
                controller.approveToolCall()
                advanceUntilIdle()
            }

            assertNull(controller.state.value.pendingToolCall)
            assertTrue(
                controller.state.value.error
                    ?.contains("step limit") == true,
            )
            val tools =
                controller.state.value.messages
                    .filter { it.role == MessageRole.TOOL }
            assertEquals(5, tools.size)
            assertTrue(tools.last().content.contains("step limit"))
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `discard drops pending work without writing recovery messages`() =
        runTest {
            val repository = InMemoryRepository()
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow {
                                            emit(
                                                LlmChunk(
                                                    toolCalls =
                                                        listOf(
                                                            LlmToolCall("call-1", "get_current_time", "{}"),
                                                        ),
                                                ),
                                            )
                                        }
                                },
                            conversations = repository,
                            tools = TimeTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = TimeTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("what time is it?")
            advanceUntilIdle()
            assertNotNull(controller.state.value.pendingToolCall)

            controller.discard()
            advanceUntilIdle()

            assertTrue(
                controller.state.value.messages
                    .isEmpty(),
            )
            val persisted = repository.load(ConversationId("test")).messages
            assertTrue(persisted.none { it.role == MessageRole.TOOL })
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `clear conversation removes messages locally`() =
        runTest {
            val repository = InMemoryRepository()
            val controller =
                ChatController(
                    sendMessage =
                        SendMessageUseCase(
                            llm =
                                object : LlmGateway {
                                    override fun stream(request: LlmRequest): Flow<LlmChunk> =
                                        flow { emit(LlmChunk("answer")) }
                                },
                            conversations = repository,
                            tools = EmptyTools,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    executeTool =
                        ExecuteToolUseCase(
                            tools = EmptyTools,
                            conversations = repository,
                            telemetry = NoopTelemetry(),
                            ids = SequentialIds(),
                            time = FixedTime,
                        ),
                    conversations = repository,
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("hello")
            advanceUntilIdle()
            assertEquals(2, controller.state.value.messages.size)

            controller.clearConversation()
            advanceUntilIdle()

            assertTrue(
                controller.state.value.messages
                    .isEmpty(),
            )
            assertTrue(repository.load(ConversationId("test")).messages.isEmpty())
        }
}

private class InMemoryRepository : ConversationRepository {
    private val messages = mutableListOf<Message>()
    private var title: String? = null
    private var updatedAt: Long = 0L
    private val summaries = MutableStateFlow<List<ConversationSummary>>(emptyList())

    override suspend fun load(id: ConversationId): Conversation = Conversation(id, messages.toList(), title)

    override fun observeSummaries(): Flow<List<ConversationSummary>> = summaries.asStateFlow()

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        messages += message
        updatedAt += 1
        publish()
    }

    override suspend fun ensureTitle(
        id: ConversationId,
        title: String,
    ) {
        if (this.title.isNullOrBlank()) {
            this.title = title
            publish()
        }
    }

    override suspend fun clear(id: ConversationId) {
        messages.clear()
        title = null
        updatedAt = 0
        publish()
    }

    override suspend fun clearAll() {
        clear(ConversationId("unused"))
    }

    private fun publish() {
        summaries.value =
            listOf(
                ConversationSummary(
                    id = ConversationId("test"),
                    title = title,
                    preview = messages.lastOrNull()?.content,
                    updatedAtMillis = updatedAt,
                ),
            )
    }
}

private class NoopTelemetry : TelemetryPort {
    override fun record(event: TelemetryEvent): Unit = Unit
}

private class RecordingTelemetry : TelemetryPort {
    val events: MutableList<TelemetryEvent> = mutableListOf()

    override fun record(event: TelemetryEvent) {
        events += event
    }
}

private class SequentialIds : IdGenerator {
    private var value = 0

    override fun next(): String = "id-${value++}"
}

private object FixedTime : TimeProvider {
    override fun nowMillis(): Long = 1_000L
}

private object EmptyTools : ToolRegistryPort {
    override fun tools(): List<ToolSpec> = emptyList()

    override suspend fun execute(call: ToolCall): ToolResult = ToolResult(call.id.value, "")
}

private object TimeTools : ToolRegistryPort {
    override fun tools(): List<ToolSpec> = listOf(ToolSpec("get_current_time", "time", """{"type":"object"}"""))

    override suspend fun execute(call: ToolCall): ToolResult = ToolResult(call.id.value, "12:00")
}
