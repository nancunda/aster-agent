package com.example.agent.feature.chat.impl

import com.example.agent.application.ConversationRepository
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.IdGenerator
import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import com.example.agent.application.SendMessageUseCase
import com.example.agent.application.TimeProvider
import com.example.agent.application.ToolRegistryPort
import com.example.agent.application.ToolResult
import com.example.agent.application.ToolSpec
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.ToolCall
import com.example.agent.observability.TelemetryEvent
import com.example.agent.observability.TelemetryPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
                    scope = this,
                    telemetry = NoopTelemetry(),
                    time = FixedTime,
                    conversationId = ConversationId("test"),
                )

            controller.send("hello")
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.isStreaming)
            assertEquals(2, state.messages.size)
            assertEquals("hello", state.messages[0].content)
            assertEquals("Echo: hello", state.messages[1].content)
        }
}

private class InMemoryRepository : ConversationRepository {
    private val messages = mutableListOf<Message>()

    override suspend fun load(id: ConversationId): Conversation = Conversation(id, messages.toList())

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ) {
        messages += message
    }
}

private class NoopTelemetry : TelemetryPort {
    override fun record(event: TelemetryEvent): Unit = Unit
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
