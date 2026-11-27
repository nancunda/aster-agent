package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmMessage
import com.example.agent.application.LlmRequest
import com.example.agent.application.LlmTool
import com.example.agent.domain.ConversationId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `sends multi-turn history and streams text deltas until done`() =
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

            val messages =
                listOf(
                    LlmMessage(role = "system", content = "You are a helpful agent."),
                    LlmMessage(role = "user", content = "hello"),
                    LlmMessage(role = "assistant", content = "hi"),
                )
            val flow = gateway().stream(request(messages = messages))
            assertEquals("flow must be cold", 0, server.requestCount)

            val chunks = flow.toList()

            assertEquals(listOf("Hel", "lo"), chunks.map(LlmChunk::text))
            assertTrue(chunks.all { it.toolCalls.isEmpty() })

            val recorded = server.takeRequest(5, TimeUnit.SECONDS)
            assertNotNull(recorded)
            assertEquals("POST", recorded!!.method)
            assertEquals("/v1/chat/completions", recorded.target)
            assertEquals("Bearer test-api-key", recorded.headers["Authorization"])

            val payload = Json.parseToJsonElement(recorded.body!!.utf8()).jsonObject
            assertEquals("test-model", payload["model"]!!.jsonPrimitive.content)
            assertTrue(payload["stream"]!!.jsonPrimitive.boolean)

            val sentMessages = payload["messages"]!!.jsonArray.map { it.jsonObject }
            assertEquals(
                listOf("system", "user", "assistant"),
                sentMessages.map { it["role"]!!.jsonPrimitive.content },
            )
            assertEquals(
                listOf("You are a helpful agent.", "hello", "hi"),
                sentMessages.map { it["content"]!!.jsonPrimitive.content },
            )
            assertFalse("tools must be omitted when empty", payload.containsKey("tools"))
            assertFalse("tool_choice must be omitted when empty", payload.containsKey("tool_choice"))
        }

    @Test
    fun `sends tool definitions with parsed parameters and auto choice`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"content":"ok"}}]}""",
                        "[DONE]",
                    ),
                ),
            )

            val chunks = gateway().stream(request(tools = listOf(weatherTool))).toList()

            assertEquals(listOf("ok"), chunks.map(LlmChunk::text))

            val payload = recordedPayload()
            val tools = payload["tools"]!!.jsonArray
            assertEquals(1, tools.size)

            val tool = tools.single().jsonObject
            assertEquals("function", tool["type"]!!.jsonPrimitive.content)
            val function = tool["function"]!!.jsonObject
            assertEquals("get_weather", function["name"]!!.jsonPrimitive.content)
            assertEquals("Look up the weather for a city", function["description"]!!.jsonPrimitive.content)

            val parameters = function["parameters"]!!.jsonObject
            assertEquals("object", parameters["type"]!!.jsonPrimitive.content)
            val city = parameters["properties"]!!.jsonObject["city"]!!.jsonObject
            assertEquals("string", city["type"]!!.jsonPrimitive.content)

            assertEquals("auto", payload["tool_choice"]!!.jsonPrimitive.content)
        }

    @Test
    fun `aggregates streaming tool call fragments and emits once on finish`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"role":"assistant","tool_calls":[
                            {"index":0,"id":"call_1","type":"function",
                             "function":{"name":"get_weather","arguments":""}}]},"finish_reason":null}]}""",
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"function":{"arguments":"{\"city\":"}}]}}]}""",
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"function":{"arguments":"\"Paris\"}"}}]},"finish_reason":"tool_calls"}]}""",
                        "[DONE]",
                    ),
                ),
            )

            val chunks = gateway().stream(request()).toList()

            assertEquals("tool calls must be emitted exactly once", 1, chunks.size)
            val chunk = chunks.single()
            assertEquals("", chunk.text)
            val call = chunk.toolCalls.single()
            assertEquals("call_1", call.id)
            assertEquals("get_weather", call.name)
            assertEquals("""{"city":"Paris"}""", call.argumentsJson)
        }

    @Test
    fun `emits aggregated tool calls on done when finish reason is missing`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"id":"call_2","type":"function",
                             "function":{"name":"search","arguments":"{\"q\":"}}]}}]}""",
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"function":{"arguments":"\"kotlin\"}"}}]}}]}""",
                        "[DONE]",
                    ),
                ),
            )

            val chunks = gateway().stream(request()).toList()

            assertEquals(1, chunks.size)
            val call = chunks.single().toolCalls.single()
            assertEquals("call_2", call.id)
            assertEquals("search", call.name)
            assertEquals("""{"q":"kotlin"}""", call.argumentsJson)
        }

    @Test
    fun `emits aggregated tool calls when stream closes without done`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"id":"call_3","type":"function",
                             "function":{"name":"search","arguments":"{\"q\":"}}]}}]}""",
                        """{"choices":[{"delta":{"tool_calls":[
                            {"index":0,"function":{"arguments":"\"close\"}"}}]}}]}""",
                    ),
                ),
            )

            val chunks = gateway().stream(request()).toList()

            assertEquals(1, chunks.size)
            val call = chunks.single().toolCalls.single()
            assertEquals("call_3", call.id)
            assertEquals("search", call.name)
            assertEquals("""{"q":"close"}""", call.argumentsJson)
        }

    @Test
    fun `emits text and aggregated tool calls when they coexist`() =
        runTest {
            server.enqueue(
                sseResponse(
                    sseBody(
                        """{"choices":[{"delta":{"content":"Checking.","tool_calls":[
                            {"index":0,"id":"call_4","type":"function",
                             "function":{"name":"get_weather","arguments":"{\"city\":\"Paris\"}"}}]}}]}""",
                        """{"choices":[{"delta":{},"finish_reason":"tool_calls"}]}""",
                        "[DONE]",
                    ),
                ),
            )

            val chunks = gateway().stream(request()).toList()

            assertEquals(2, chunks.size)
            assertEquals("Checking.", chunks[0].text)
            assertTrue(chunks[0].toolCalls.isEmpty())
            val call = chunks[1].toolCalls.single()
            assertEquals("call_4", call.id)
            assertEquals("""{"city":"Paris"}""", call.argumentsJson)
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

    private fun request(
        messages: List<LlmMessage> = listOf(LlmMessage(role = "user", content = "hello")),
        tools: List<LlmTool> = emptyList(),
    ): LlmRequest =
        LlmRequest(
            conversationId = ConversationId("conversation-1"),
            messages = messages,
            tools = tools,
        )

    private fun recordedPayload(): JsonObject {
        val recorded = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(recorded)
        return Json.parseToJsonElement(recorded!!.body!!.utf8()).jsonObject
    }

    private fun sseResponse(body: String): MockResponse =
        MockResponse(
            code = 200,
            headers = headersOf("Content-Type", "text/event-stream"),
            body = body,
        )

    private fun sseBody(vararg events: String): String =
        events.joinToString("") { event ->
            event.trimIndent().lines().joinToString("") { line -> "data: $line\n" } + "\n"
        }

    private companion object {
        private val weatherTool =
            LlmTool(
                name = "get_weather",
                description = "Look up the weather for a city",
                parametersJson =
                    """{"type":"object","properties":{"city":{"type":"string"}},"required":["city"]}""",
            )
    }
}
