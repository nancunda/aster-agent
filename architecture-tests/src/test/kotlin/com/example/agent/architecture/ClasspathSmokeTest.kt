package com.example.agent.architecture

import com.example.agent.adapter.llm.fake.FakeLlmGateway
import com.example.agent.adapter.storage.memory.InMemoryConversationRepository
import com.example.agent.application.SendMessageUseCase
import com.example.agent.contract.SendMessageRequest
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.api.ChatFeature
import com.example.agent.feature.tools.api.ToolRegistry
import com.example.agent.observability.TelemetryPort
import com.example.agent.observability.noop.NoopTelemetry
import org.junit.Assert.assertNotNull
import org.junit.Test

class ClasspathSmokeTest {
    @Test
    fun `architecture test classpath contains production modules`() {
        assertNotNull(Conversation(ConversationId("c"), emptyList()))
        assertNotNull(SendMessageRequest("c", "hello"))
        assertNotNull(ChatFeature::class)
        assertNotNull(ToolRegistry::class)
        assertNotNull(SendMessageUseCase::class)
        assertNotNull(FakeLlmGateway())
        assertNotNull(InMemoryConversationRepository())
        assertNotNull(TelemetryPort::class)
        assertNotNull(NoopTelemetry())
    }
}
