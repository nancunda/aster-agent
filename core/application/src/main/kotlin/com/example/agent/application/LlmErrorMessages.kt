package com.example.agent.application

import java.io.IOException

/** Maps transport failures to safe text that can be shown in the chat UI. */
internal fun Throwable.toUserMessage(): String =
    when (this) {
        is LlmRequestException ->
            when (statusCode) {
                HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> "Authentication failed. Check the model service configuration."
                HTTP_REQUEST_TIMEOUT -> "The model service timed out. Please try again."
                HTTP_TOO_MANY_REQUESTS -> "Too many requests. Please wait a moment and try again."
                in HTTP_SERVER_ERROR_MIN..HTTP_SERVER_ERROR_MAX ->
                    "The model service is temporarily unavailable. Please try again."
                else -> "The model request failed (HTTP $statusCode). Please try again."
            }

        is IOException -> "Network error. Check your connection and try again."
        else -> "Something went wrong. Please try again."
    }

private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_REQUEST_TIMEOUT = 408
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_SERVER_ERROR_MIN = 500
private const val HTTP_SERVER_ERROR_MAX = 599
