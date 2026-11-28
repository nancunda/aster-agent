package com.example.agent.app

import com.example.agent.application.LlmChunk
import com.example.agent.application.LlmGateway
import com.example.agent.application.LlmMessage
import com.example.agent.application.LlmRequest
import com.example.agent.domain.ConversationId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SwitchableLlmGatewayTest {
    @Test
    fun updateRoutesNewRequestsToTheNewDelegate() =
        runBlocking {
            val first = RecordingGateway("first")
            val second = RecordingGateway("second")
            val switchable = SwitchableLlmGateway(first)

            assertEquals(listOf("first:before"), texts(switchable, "before"))

            switchable.update(second)

            assertEquals(listOf("second:after"), texts(switchable, "after"))
        }

    @Test
    fun inFlightStreamKeepsTheOriginalDelegate() =
        runBlocking {
            val first = RecordingGateway("first")
            val second = RecordingGateway("second")
            val switchable = SwitchableLlmGateway(first)

            // The delegate is chosen when stream() is called, before the flow is collected.
            val inFlight = switchable.stream(request("during-update"))
            switchable.update(second)

            assertEquals(listOf("first:during-update"), inFlight.toList().map(LlmChunk::text))
            assertEquals(listOf("second:after-update"), texts(switchable, "after-update"))
        }

    private suspend fun texts(
        gateway: LlmGateway,
        message: String,
    ): List<String> = gateway.stream(request(message)).toList().map(LlmChunk::text)

    private fun request(message: String): LlmRequest =
        LlmRequest(
            conversationId = ConversationId("switchable-test"),
            messages = listOf(LlmMessage(role = "user", content = message)),
        )

    private class RecordingGateway(
        private val label: String,
    ) : LlmGateway {
        override fun stream(request: LlmRequest): Flow<LlmChunk> =
            flow {
                emit(LlmChunk(text = "$label:${request.messages.single().content}"))
            }
    }
}
