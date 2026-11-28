package com.example.agent.app

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import kotlinx.coroutines.flow.Flow

/**
 * Routes new LLM requests to the latest delegate without disturbing streams that are already open.
 *
 * [stream] reads the volatile delegate exactly once and returns that gateway's flow. Calling
 * [update] while a response is streaming only affects requests started afterwards.
 */
class SwitchableLlmGateway(
    initialGateway: LlmGateway,
) : LlmGateway {
    @Volatile
    private var delegate: LlmGateway = initialGateway

    fun update(gateway: LlmGateway) {
        delegate = gateway
    }

    override fun stream(request: LlmRequest): Flow<LlmChunk> = delegate.stream(request)
}
