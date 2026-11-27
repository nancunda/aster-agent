package com.example.agent.adapter.llm.http

import java.io.IOException

/**
 * Raised when the Chat Completions endpoint responds with a non-2xx status.
 *
 * [errorBody] contains at most the first 4 KiB of the response body after trimming.
 */
public class OpenAiHttpException(
    public val statusCode: Int,
    public val errorBody: String?,
    message: String,
) : IOException(message)
