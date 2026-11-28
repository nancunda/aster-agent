package com.example.agent.app

import com.example.agent.application.IdGenerator
import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import com.example.agent.application.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID

class UuidIdGenerator : IdGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}

class SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

class UnconfiguredLlmGateway : LlmGateway {
    override fun stream(request: LlmRequest): Flow<LlmChunk> =
        flow {
            throw IllegalStateException(
                "LLM is not configured. Set a release proxy URL or a debug API key.",
            )
        }
}
