package com.example.agent.adapter.llm.fake

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

public class FakeLlmGateway : LlmGateway {
    override fun stream(request: LlmRequest): Flow<LlmChunk> =
        flow {
            val prompt =
                request.messages
                    .lastOrNull { it.role == "user" }
                    ?.content
                    .orEmpty()
            emit(LlmChunk("Echo: "))
            emit(LlmChunk(prompt))
        }
}
