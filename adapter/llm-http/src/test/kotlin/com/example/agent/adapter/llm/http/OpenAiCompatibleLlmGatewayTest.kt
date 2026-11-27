package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmRequest
import com.example.agent.domain.ConversationId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class OpenAiCompatibleLlmGatewayTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `sends chat completions request and streams deltas until done`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"role":"assistant"}}]}""",
                        """{"choices":[{"delta":{"content":"Hel"}}]}""",
                        """{"choices":[{"delta":{"content":""}}]}""",
                        """{"choices":[]}""",
                        """{"choices":[{"delta":{"content":"lo"}}]}""",
                        "[DONE]",
                    ),
                ),
            )

            val flow = gateway().stream(request())
            assertEquals("flow must be cold", 0, server.requestCount)

            val chunks = flow.toList()

            assertEquals(listOf("Hel", "lo"), chunks.map(LlmChunk::text))
            val recorded = server.takeRequest(5, TimeUnit.SECONDS)
            assertNotNull(recorded)
            assertEquals("POST", recorded!!.method)
            assertEquals("/v1/chat/completions", recorded.target)
            assertEquals("Bearer test-api-key", recorded.headers["Authorization"])

            val payload = Json.parseToJsonElement(recorded.body!!.utf8()).jsonObject
            assertEquals("test-model", payload["model"]!!.jsonPrimitive.content)
            assertTrue(payload["stream"]!!.jsonPrimitive.boolean)

            val messages = payload["messages"]!!.jsonArray
            assertEquals(1, messages.size)
            val message = messages.single().jsonObject
            assertEquals("user", message["role"]!!.jsonPrimitive.content)
            assertEquals("hello", message["content"]!!.jsonPrimitive.content)
        }

    @Test
    fun `non-success status fails the flow with status and body`() =
        runTest {
            server.enqueue(
                MockResponse(
                    code = 429,
                    headers = headersOf("Content-Type", "application/json"),
                    body = """{"error":"rate limited"}""",
                ),
            )

            val error =
                try {
                    gateway().stream(request()).toList()
                    null
                } catch (e: OpenAiHttpException) {
                    e
                }

            val failure = requireNotNull(error) { "expected OpenAiHttpException" }
            assertEquals(429, failure.statusCode)
            assertEquals("""{"error":"rate limited"}""", failure.errorBody)
            assertTrue(failure.message!!.contains("rate limited"))
        }

    @Test
    fun `malformed SSE payload fails the flow instead of being ignored`() =
        runTest {
            server.enqueue(sseResponse(sseBody("not-json")))

            val error =
                try {
                    gateway().stream(request()).toList()
                    null
                } catch (e: IOException) {
                    e
                }

            assertNotNull(error)
            assertTrue(error is IOException)
        }

    @Test
    fun `cancelling collection stops the stream without crashing`() =
        runTest {
            server.enqueue(
                sseResponse(
                    buildString {
                        repeat(32) {
                            append("""data: {"choices":[{"delta":{"content":"$it"}}]}""")
                            append("\n\n")
                        }
                        append("data: [DONE]\n\n")
                    },
                ),
            )

            val firstChunk = CompletableDeferred<Unit>()
            val received = mutableListOf<String>()
            val job =
                launch {
                    gateway().stream(request()).collect { chunk ->
                        received += chunk.text
                        firstChunk.complete(Unit)
                        awaitCancellation()
                    }
                }

            firstChunk.await()
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            job.cancel()
            job.join()

            assertTrue(job.isCancelled)
            assertEquals(1, received.size)
        }

    private fun gateway(): OpenAiCompatibleLlmGateway =
        OpenAiCompatibleLlmGateway(
            baseUrl = server.url("/v1/").toString(),
            apiKey = "test-api-key",
            model = "test-model",
        )

    private fun request(): LlmRequest =
        LlmRequest(
            conversationId = ConversationId("conversation-1"),
            prompt = "hello",
        )

    private fun sseResponse(body: String): MockResponse =
        MockResponse(
            code = 200,
            headers = headersOf("Content-Type", "text/event-stream"),
            body = body,
        )

    private fun sseBody(vararg events: String): String = events.joinToString("") { "data: $it\n\n" }
}
