package com.example.agent.feature.chat.fake

import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.PendingToolCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeChatFeatureTest {
    @Test
    fun `send appends a user message and records the text`() {
        val feature = FakeChatFeature()

        feature.send("Hello fake")

        assertEquals(listOf("Hello fake"), feature.sentTexts)
        val state = feature.state.value
        val message = state.messages.single()
        assertEquals("fake-user-1", message.id)
        assertEquals(MessageRole.USER, message.role)
        assertEquals("Hello fake", message.content)
    }

    @Test
    fun `emitAssistant appends an assistant message`() {
        val feature = FakeChatFeature()

        feature.emitAssistant("Fake reply")

        val state = feature.state.value
        val message = state.messages.single()
        assertEquals("fake-assistant-1", message.id)
        assertEquals(MessageRole.ASSISTANT, message.role)
        assertEquals("Fake reply", message.content)
    }

    @Test
    fun `emitToolCall publishes the pending approval`() {
        val feature = FakeChatFeature()
        val pending = PendingToolCall(id = "call-1", name = "clock", argumentsJson = "{}")

        feature.emitToolCall(pending)

        assertEquals(pending, feature.state.value.pendingToolCall)
    }

    @Test
    fun `approve and deny are counted and clear the pending call`() {
        val feature = FakeChatFeature()
        feature.emitToolCall(PendingToolCall(id = "call-1", name = "clock", argumentsJson = "{}"))

        feature.approveToolCall()

        assertEquals(1, feature.approveCount)
        assertNull(feature.state.value.pendingToolCall)

        feature.emitToolCall(PendingToolCall(id = "call-2", name = "clock", argumentsJson = "{}"))
        feature.denyToolCall()

        assertEquals(1, feature.denyCount)
        assertNull(feature.state.value.pendingToolCall)
    }

    @Test
    fun `clear and discard are counted and reset state`() {
        val feature = FakeChatFeature()
        feature.send("Hello")
        feature.emitAssistant("Reply")

        feature.clearConversation()

        assertEquals(1, feature.clearCount)
        val afterClear = feature.state.value
        assertTrue(afterClear.messages.isEmpty())

        feature.send("Hello again")
        feature.discard()

        assertEquals(1, feature.discardCount)
        val afterDiscard = feature.state.value
        assertTrue(afterDiscard.messages.isEmpty())
    }

    @Test
    fun `setState replaces the whole state`() {
        val feature = FakeChatFeature()
        val next = ChatUiState(messages = emptyList(), isStreaming = true, error = "boom")

        feature.setState(next)

        assertEquals(next, feature.state.value)
    }
}
