package com.example.agent.feature.chat.fake

import com.example.agent.feature.chat.api.ConversationSummaryUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FakeConversationListFeatureTest {
    @Test
    fun `starts loaded with the provided conversations`() {
        val conversations = listOf(summary("one"), summary("two"))

        val feature = FakeConversationListFeature(conversations)

        assertFalse(feature.state.value.isLoading)
        assertEquals(conversations, feature.state.value.conversations)
        assertEquals(emptyList<String>(), feature.deletedIds)
    }

    @Test
    fun `setConversations replaces the list and clears loading`() {
        val feature = FakeConversationListFeature()

        feature.setConversations(listOf(summary("replacement")))

        val state = feature.state.value
        assertFalse(state.isLoading)
        assertEquals(listOf("replacement"), state.conversations.map { it.id })
    }

    @Test
    fun `delete removes the conversation and records its id`() {
        val feature = FakeConversationListFeature(listOf(summary("keep"), summary("remove")))

        feature.delete("remove")

        val state = feature.state.value
        assertEquals(listOf("keep"), state.conversations.map { it.id })
        assertEquals(listOf("remove"), feature.deletedIds)
    }

    @Test
    fun `remove records the id even when the conversation is absent`() {
        val feature = FakeConversationListFeature(listOf(summary("keep")))

        feature.remove("missing")

        val state = feature.state.value
        assertEquals(listOf("keep"), state.conversations.map { it.id })
        assertEquals(listOf("missing"), feature.deletedIds)
    }

    private fun summary(id: String): ConversationSummaryUi =
        ConversationSummaryUi(
            id = id,
            title = "Conversation $id",
            preview = "Preview $id",
            updatedAtMillis = 0L,
        )
}
