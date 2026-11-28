package com.example.agent.adapter.llm.http

import com.example.agent.application.LlmRequestException

/**
 * Raised when the Chat Completions endpoint responds with a non-2xx status.
 *
 * [errorBody] contains at most the first 4 KiB of the response body after trimming.
 */
public class OpenAiHttpException(
    statusCode: Int,
    errorBody: String?,
    message: String,
) : LlmRequestException(
        statusCode = statusCode,
        errorBody = errorBody,
        message = message,
    )
