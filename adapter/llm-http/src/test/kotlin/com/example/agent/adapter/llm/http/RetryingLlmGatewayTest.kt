package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import com.example.agent.application.LlmToolCall
import com.example.agent.domain.ConversationId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RetryingLlmGatewayTest {
    @Test
    fun `retries transient failures before the first chunk`() =
        runTest {
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            failing(IOException("first")),
                            failing(IOException("second")),
                            successful(LlmChunk(text = "hello")),
                        ),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

            val chunks = gateway.stream(request()).toList()

            assertEquals(listOf("hello"), chunks.map(LlmChunk::text))
            assertEquals(3, delegate.calls)
            assertEquals(listOf(500L, 1500L), delays)
        }

    @Test
    fun `does not retry after a text chunk was emitted`() =
        runTest {
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            flow {
                                emit(LlmChunk(text = "partial"))
                                throw IOException("stream broke")
                            },
                            successful(LlmChunk(text = "duplicate")),
                        ),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })
            val chunks = mutableListOf<LlmChunk>()

            val error =
                runCatching {
                    gateway.stream(request()).collect { chunks += it }
                }.exceptionOrNull()

            assertEquals(listOf("partial"), chunks.map(LlmChunk::text))
            assertTrue(error is IOException)
            assertEquals(1, delegate.calls)
            assertEquals(emptyList<Long>(), delays)
        }

    @Test
    fun `does not retry after a tool call chunk was emitted`() =
        runTest {
            val call = LlmToolCall(id = "call-1", name = "search", argumentsJson = "{}")
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            flow {
                                emit(LlmChunk(toolCalls = listOf(call)))
                                throw IOException("stream broke")
                            },
                            successful(LlmChunk(text = "duplicate")),
                        ),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })
            val chunks = mutableListOf<LlmChunk>()

            val error =
                runCatching {
                    gateway.stream(request()).collect { chunks += it }
                }.exceptionOrNull()

            assertEquals(listOf(call), chunks.single().toolCalls)
            assertTrue(error is IOException)
            assertEquals(1, delegate.calls)
            assertEquals(emptyList<Long>(), delays)
        }

    @Test
    fun `does not retry non-retryable client errors`() =
        runTest {
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            failing(
                                OpenAiHttpException(
                                    statusCode = 400,
                                    errorBody = "bad request",
                                    message = "LLM request failed with HTTP 400",
                                ),
                            ),
                            successful(LlmChunk(text = "unexpected")),
                        ),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

            val error =
                runCatching {
                    gateway.stream(request()).toList()
                }.exceptionOrNull()

            assertTrue(error is OpenAiHttpException)
            assertEquals(400, (error as OpenAiHttpException).statusCode)
            assertEquals(1, delegate.calls)
            assertEquals(emptyList<Long>(), delays)
        }

    @Test
    fun `retries rate limits and server errors`() =
        runTest {
            listOf(429, 503).forEach { statusCode ->
                val delegate =
                    FakeLlmGateway(
                        responses =
                            listOf(
                                failing(
                                    OpenAiHttpException(
                                        statusCode = statusCode,
                                        errorBody = null,
                                        message = "LLM request failed with HTTP $statusCode",
                                    ),
                                ),
                                successful(LlmChunk(text = "ok")),
                            ),
                    )
                val delays = mutableListOf<Long>()
                val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

                val chunks = gateway.stream(request()).toList()

                assertEquals(listOf("ok"), chunks.map(LlmChunk::text))
                assertEquals(2, delegate.calls)
                assertEquals(listOf(500L), delays)
            }
        }

    @Test
    fun `throws the last failure after exhausting attempts`() =
        runTest {
            val first = IOException("first")
            val second = IOException("second")
            val last = IOException("last")
            val delegate =
                FakeLlmGateway(
                    responses = listOf(failing(first), failing(second), failing(last)),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

            val error =
                runCatching {
                    gateway.stream(request()).toList()
                }.exceptionOrNull()

            assertSame(last, error)
            assertEquals(3, delegate.calls)
            assertEquals(listOf(500L, 1500L), delays)
        }

    @Test
    fun `does not retry serialization failures wrapped as IO errors`() =
        runTest {
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            failing(
                                IOException(
                                    "Malformed SSE payload",
                                    SerializationException("bad json"),
                                ),
                            ),
                            successful(LlmChunk(text = "unexpected")),
                        ),
                )
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

            val error =
                runCatching {
                    gateway.stream(request()).toList()
                }.exceptionOrNull()

            assertTrue(error is IOException)
            assertEquals(1, delegate.calls)
            assertEquals(emptyList<Long>(), delays)
        }

    @Test
    fun `cancellation during backoff stops retrying`() =
        runTest {
            val delegate =
                FakeLlmGateway(
                    responses =
                        listOf(
                            failing(IOException("first")),
                            successful(LlmChunk(text = "unexpected")),
                        ),
                )
            val delayEntered = CompletableDeferred<Unit>()
            val gateway =
                RetryingLlmGateway(
                    delegate = delegate,
                    delay = {
                        delayEntered.complete(Unit)
                        awaitCancellation()
                    },
                )

            val job = launch { gateway.stream(request()).collect() }
            delayEntered.await()
            job.cancelAndJoin()

            assertEquals(1, delegate.calls)
        }

    @Test
    fun `passes through chunks without tool calls`() =
        runTest {
            val expected = listOf(LlmChunk(text = "one"), LlmChunk(text = "two"))
            val delegate = FakeLlmGateway(listOf(successful(*expected.toTypedArray())))
            val delays = mutableListOf<Long>()
            val gateway = RetryingLlmGateway(delegate, delay = { delays += it })

            val chunks = gateway.stream(request()).toList()

            assertEquals(expected, chunks)
            assertTrue(chunks.all { it.toolCalls.isEmpty() })
            assertEquals(1, delegate.calls)
            assertEquals(emptyList<Long>(), delays)
        }

    private fun request(): LlmRequest =
        LlmRequest(
            conversationId = ConversationId("conversation-1"),
            messages = emptyList(),
        )

    private fun successful(vararg chunks: LlmChunk): Flow<LlmChunk> =
        flow {
            chunks.forEach { emit(it) }
        }

    private fun failing(error: Throwable): Flow<LlmChunk> =
        flow {
            throw error
        }

    private class FakeLlmGateway(
        private val responses: List<Flow<LlmChunk>>,
    ) : LlmGateway {
        var calls: Int = 0
            private set

        override fun stream(request: LlmRequest): Flow<LlmChunk> {
            check(calls < responses.size) { "unexpected delegate call ${calls + 1}" }
            return responses[calls++]
        }
    }
}
