package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
 * Each collection issues a new POST to `{baseUrl}/chat/completions` with `stream = true` and emits
 * the assistant text deltas as [LlmChunk] values. The flow completes when the server sends
 * `data: [DONE]` or closes the SSE stream.
 */
public class OpenAiCompatibleLlmGateway(
    baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient = OkHttpClient(),
) : LlmGateway {
    private val endpoint: String = "${baseUrl.trimEnd('/')}/chat/completions"
    private val json: Json = Json { ignoreUnknownKeys = true }

    override fun stream(request: LlmRequest): Flow<LlmChunk> =
        callbackFlow {
            val payload =
                json.encodeToString(
                    ChatCompletionRequest(
                        model = model,
                        stream = true,
                        messages = listOf(ChatMessage(role = "user", content = request.prompt)),
                    ),
                )

            val httpRequest =
                Request
                    .Builder()
                    .url(endpoint)
                    .header("Authorization", "Bearer $apiKey")
                    .header("Content-Type", JSON_CONTENT_TYPE)
                    .header("Accept", SSE_CONTENT_TYPE)
                    .post(payload.toRequestBody(JSON_CONTENT_TYPE.toMediaType()))
                    .build()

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
                            trimmed == DONE_EVENT -> close()
                            else -> emitChunk(data)
                        }
                    }

                    private fun emitChunk(data: String) {
                        val chunk =
                            try {
                                json.decodeFromString<ChatCompletionChunk>(data)
                            } catch (e: SerializationException) {
                                close(IOException("Malformed SSE payload: $data", e))
                                null
                            }

                        val text =
                            chunk
                                ?.choices
                                ?.firstOrNull()
                                ?.delta
                                ?.content
                        if (!text.isNullOrEmpty()) {
                            trySend(LlmChunk(text))
                        }
                    }
                }

            val eventSource = EventSources.createFactory(client).newEventSource(httpRequest, listener)
            awaitClose { eventSource.cancel() }
        }.buffer(Channel.UNLIMITED)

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
        private const val MAX_ERROR_BODY_BYTES = 4096L
        private const val MAX_ERROR_BODY_CHARS = 4096
    }
}

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val stream: Boolean,
    val messages: List<ChatMessage>,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class ChatCompletionChunk(
    val choices: List<ChatChoice> = emptyList(),
)

@Serializable
private data class ChatChoice(
    val delta: ChatDelta? = null,
)

@Serializable
private data class ChatDelta(
    val content: String? = null,
)
