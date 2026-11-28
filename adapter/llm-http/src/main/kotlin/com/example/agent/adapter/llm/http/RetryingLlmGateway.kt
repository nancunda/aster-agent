package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import com.example.agent.application.LlmRequestException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import java.io.IOException

/**
 * Retries transient [LlmGateway] failures that happen before any chunk reaches the collector.
 *
 * A retry after a text or tool-call chunk was emitted would duplicate assistant output, so once a
 * chunk is delivered the failure is propagated unchanged. Network failures and HTTP 408/429/5xx
 * are retried; other 4xx responses, invalid requests and serialization failures are not.
 * Cancellation is propagated immediately and never waits for the backoff delay.
 */
public class RetryingLlmGateway(
    private val delegate: LlmGateway,
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    private val retryDelaysMillis: List<Long> = DEFAULT_RETRY_DELAYS_MILLIS,
    private val delay: suspend (Long) -> Unit = { millis -> kotlinx.coroutines.delay(millis) },
) : LlmGateway {
    init {
        require(maxAttempts >= 1) { "maxAttempts must be at least 1" }
        require(retryDelaysMillis.size >= maxAttempts - 1) {
            "retryDelaysMillis must contain at least ${maxAttempts - 1} entries"
        }
    }

    override fun stream(request: LlmRequest): Flow<LlmChunk> =
        flow {
            var attempt = 0
            var emittedChunk = false
            while (true) {
                attempt++
                try {
                    delegate.stream(request).collect { chunk ->
                        emittedChunk = true
                        emit(chunk)
                    }
                    return@flow
                } catch (failure: IOException) {
                    currentCoroutineContext().ensureActive()
                    if (emittedChunk || attempt >= maxAttempts || !failure.isRetryable()) {
                        throw failure
                    }
                    delay(retryDelaysMillis[attempt - 1])
                    currentCoroutineContext().ensureActive()
                }
            }
        }

    private fun IOException.isRetryable(): Boolean {
        if (hasSerializationCause()) return false
        return if (this is LlmRequestException) {
            statusCode == HTTP_REQUEST_TIMEOUT ||
                statusCode == HTTP_TOO_MANY_REQUESTS ||
                statusCode in HTTP_SERVER_ERROR_RANGE
        } else {
            true
        }
    }

    private fun Throwable.hasSerializationCause(): Boolean {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is SerializationException) return true
            cause = cause.cause
        }
        return false
    }

    private companion object {
        private const val DEFAULT_MAX_ATTEMPTS = 3
        private const val HTTP_REQUEST_TIMEOUT = 408
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private val HTTP_SERVER_ERROR_RANGE = 500..599
        private val DEFAULT_RETRY_DELAYS_MILLIS = listOf(500L, 1500L)
    }
}
