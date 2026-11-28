package com.example.agent.feature.chat.fake

import com.example.agent.feature.chat.api.ChatUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class FakeChatFeatureProviderTest {
    @Test
    fun `get caches features and records creation order`() {
        val provider = FakeChatFeatureProvider()

        val first = provider.get("first")
        val cachedFirst = provider.get("first")
        val second = provider.get("second")

        assertSame(first, cachedFirst)
        assertSame(second, provider.feature("second"))
        assertEquals(listOf("first", "second"), provider.createdIds)
    }

    @Test
    fun `release records the id and drops the cached feature`() {
        val provider = FakeChatFeatureProvider()
        provider.get("conversation")

        provider.release("conversation")

        assertEquals(listOf("conversation"), provider.releasedIds)
        assertNull(provider.feature("conversation"))
    }

    @Test
    fun `a released conversation is created again on the next get`() {
        val provider = FakeChatFeatureProvider()
        provider.get("conversation")
        provider.release("conversation")

        provider.get("conversation")

        assertEquals(listOf("conversation", "conversation"), provider.createdIds)
    }

    @Test
    fun `factory receives the conversation id`() {
        val requestedIds = mutableListOf<String>()
        val provider =
            FakeChatFeatureProvider { conversationId ->
                requestedIds += conversationId
                FakeChatFeature(ChatUiState(conversationTitle = conversationId))
            }

        val feature = provider.get("thread-42") as FakeChatFeature

        assertEquals(listOf("thread-42"), requestedIds)
        assertEquals("thread-42", feature.state.value.conversationTitle)
    }
}
