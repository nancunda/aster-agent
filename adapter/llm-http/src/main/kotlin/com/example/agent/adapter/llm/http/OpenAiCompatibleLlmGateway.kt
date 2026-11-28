package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmMessage
import com.example.agent.application.LlmRequest
import com.example.agent.application.LlmTool
import com.example.agent.application.LlmToolCall
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException

/**
 * Streaming adapter for OpenAI-compatible Chat Completions APIs.
 *
 * Each collection issues a new POST to `{baseUrl}/chat/completions` with `stream = true`. It emits
 * assistant text deltas and, once the server reports `finish_reason = "tool_calls"`, sends
 * `[DONE]`, or closes the stream, the aggregated tool calls as a single [LlmChunk].
 */
public class OpenAiCompatibleLlmGateway(
    baseUrl: String,
    private val apiKey: String = "",
    private val model: String,
    private val client: OkHttpClient = OkHttpClient(),
) : LlmGateway {
    private val endpoint: String = "${baseUrl.trimEnd('/')}/chat/completions"
    private val json: Json = Json { ignoreUnknownKeys = true }

    override fun stream(request: LlmRequest): Flow<LlmChunk> =
        callbackFlow {
            val payload = json.encodeToString(toChatCompletionRequest(request))

            val httpRequest =
                Request
                    .Builder()
                    .url(endpoint)
                    .header("Content-Type", JSON_CONTENT_TYPE)
                    .header("Accept", SSE_CONTENT_TYPE)
                    .apply {
                        if (apiKey.isNotBlank()) {
                            header("Authorization", "Bearer $apiKey")
                        }
                    }.post(payload.toRequestBody(JSON_CONTENT_TYPE.toMediaType()))
                    .build()

            // Tool call fragments are keyed by the OpenAI `index` field and accumulated until the
            // server finishes the message. `toolCallsEmitted` guarantees a single tool chunk.
            val pendingToolCalls = linkedMapOf<Int, PendingToolCall>()
            var toolCallsEmitted = false

            fun flushToolCalls() {
                if (toolCallsEmitted || pendingToolCalls.isEmpty()) return
                toolCallsEmitted = true
                val calls = pendingToolCalls.toSortedMap().values.map(PendingToolCall::toLlmToolCall)
                trySend(LlmChunk(toolCalls = calls))
            }

            val listener =
                object : EventSourceListener() {
                    override fun onEvent(
                        eventSource: EventSource,
                        id: String?,
                        type: String?,
                        data: String,
                    ) {
                        handleEvent(data)
                    }

                    override fun onClosed(eventSource: EventSource) {
                        // Some gateways close without sending `[DONE]`; still publish accumulated
                        // tool calls before completing the flow.
                        flushToolCalls()
                        close()
                    }

                    override fun onFailure(
                        eventSource: EventSource,
                        t: Throwable?,
                        response: Response?,
                    ) {
                        if (response != null && !response.isSuccessful) {
                            close(httpError(response))
                        } else {
                            close(t ?: IOException("SSE stream failed without a cause"))
                        }
                    }

                    private fun handleEvent(data: String) {
                        val trimmed = data.trim()
                        when {
                            trimmed.isEmpty() -> Unit
                            trimmed == DONE_EVENT -> {
                                flushToolCalls()
                                close()
                            }
                            else -> emitChunk(data)
                        }
                    }

                    private fun emitChunk(data: String) {
                        val chunk =
                            try {
                                json.decodeFromString<ChatCompletionChunk>(data)
                            } catch (e: SerializationException) {
                                close(IOException("Malformed SSE payload: $data", e))
                                return
                            }

                        val choice = chunk.choices.firstOrNull() ?: return
                        val delta = choice.delta

                        val text = delta?.content
                        if (!text.isNullOrEmpty()) {
                            trySend(LlmChunk(text = text))
                        }

                        delta?.toolCalls?.forEach(::accumulateToolCall)

                        if (choice.finishReason == TOOL_CALLS_FINISH_REASON) {
                            flushToolCalls()
                        }
                    }

                    private fun accumulateToolCall(delta: ChatToolCallDelta) {
                        val pending = pendingToolCalls.getOrPut(delta.index) { PendingToolCall() }
                        delta.id
                            ?.takeIf(String::isNotEmpty)
                            ?.let { pending.id = it }
                        delta.function
                            ?.name
                            ?.takeIf(String::isNotEmpty)
                            ?.let { pending.name = it }
                        delta.function?.arguments?.let { pending.arguments.append(it) }
                    }
                }

            val eventSource = EventSources.createFactory(client).newEventSource(httpRequest, listener)
            awaitClose { eventSource.cancel() }
        }.buffer(Channel.UNLIMITED)

    private fun toChatCompletionRequest(request: LlmRequest): ChatCompletionRequest {
        val tools = request.tools.map { it.toChatTool() }
        return ChatCompletionRequest(
            model = model,
            stream = true,
            messages = request.messages.map { it.toChatMessage() },
            tools = tools.takeIf { it.isNotEmpty() },
            toolChoice = if (tools.isEmpty()) null else TOOL_CALLS_CHOICE_AUTO,
        )
    }

    private fun LlmMessage.toChatMessage(): ChatMessage =
        ChatMessage(
            role = role,
            content = content,
            toolCallId = toolCallId,
            toolCalls =
                toolCalls
                    .takeIf { it.isNotEmpty() }
                    ?.map { call ->
                        ChatToolCall(
                            id = call.id,
                            type = FUNCTION_TYPE,
                            function =
                                ChatToolCallFunction(
                                    name = call.name,
                                    arguments = call.argumentsJson,
                                ),
                        )
                    },
        )

    private fun LlmTool.toChatTool(): ChatTool {
        val parameters =
            try {
                json.parseToJsonElement(parametersJson)
            } catch (e: SerializationException) {
                throw IllegalArgumentException("Invalid parametersJson for tool '$name'", e)
            }
        return ChatTool(
            type = FUNCTION_TYPE,
            function =
                ChatToolFunction(
                    name = name,
                    description = description,
                    parameters = parameters,
                ),
        )
    }

    private fun httpError(response: Response): OpenAiHttpException {
        val body =
            runCatching { response.peekBody(MAX_ERROR_BODY_BYTES).string() }
                .getOrNull()
                .orEmpty()
                .trim()
        val detail = body.take(MAX_ERROR_BODY_CHARS)
        val message =
            if (detail.isEmpty()) {
                "LLM request failed with HTTP ${response.code}"
            } else {
                "LLM request failed with HTTP ${response.code}: $detail"
            }
        return OpenAiHttpException(
            statusCode = response.code,
            errorBody = detail.ifEmpty { null },
            message = message,
        )
    }

    private companion object {
        private const val JSON_CONTENT_TYPE = "application/json; charset=utf-8"
        private const val SSE_CONTENT_TYPE = "text/event-stream"
        private const val DONE_EVENT = "[DONE]"
        private const val FUNCTION_TYPE = "function"
        private const val TOOL_CALLS_CHOICE_AUTO = "auto"
        private const val TOOL_CALLS_FINISH_REASON = "tool_calls"
        private const val MAX_ERROR_BODY_BYTES = 4096L
        private const val MAX_ERROR_BODY_CHARS = 4096
    }
}

private class PendingToolCall {
    var id: String = ""
    var name: String = ""
    val arguments: StringBuilder = StringBuilder()

    fun toLlmToolCall(): LlmToolCall =
        LlmToolCall(
            id = id,
            name = name,
            argumentsJson = arguments.toString(),
        )
}

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val stream: Boolean,
    val messages: List<ChatMessage>,
    val tools: List<ChatTool>? = null,
    @SerialName("tool_choice") val toolChoice: String? = null,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
    @SerialName("tool_call_id") val toolCallId: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ChatToolCall>? = null,
)

@Serializable
private data class ChatToolCall(
    val id: String,
    val type: String,
    val function: ChatToolCallFunction,
)

@Serializable
private data class ChatToolCallFunction(
    val name: String,
    val arguments: String,
)

@Serializable
private data class ChatTool(
    val type: String,
    val function: ChatToolFunction,
)

@Serializable
private data class ChatToolFunction(
    val name: String,
    val description: String,
    val parameters: JsonElement,
)

@Serializable
private data class ChatCompletionChunk(
    val choices: List<ChatChoice> = emptyList(),
)

@Serializable
private data class ChatChoice(
    val delta: ChatDelta? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
private data class ChatDelta(
    val content: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ChatToolCallDelta>? = null,
)

@Serializable
private data class ChatToolCallDelta(
    val index: Int = 0,
    val id: String? = null,
    val function: ChatFunctionDelta? = null,
)

@Serializable
private data class ChatFunctionDelta(
    val name: String? = null,
    val arguments: String? = null,
)
