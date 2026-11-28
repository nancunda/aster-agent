package com.example.agent.feature.chat.impl

import com.example.agent.application.ConversationRepository
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationListControllerTest {
    @Test
    fun `maps summaries and clears the loading flag`() =
        runTest {
            val repository = FakeRepository()
            repository.summaries.value =
                listOf(
                    ConversationSummary(
                        id = ConversationId("b"),
                        title = "Second",
                        preview = "Later",
                        updatedAtMillis = 200L,
                    ),
                    ConversationSummary(
                        id = ConversationId("a"),
                        title = "First",
                        preview = "Earlier",
                        updatedAtMillis = 100L,
                    ),
                )
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))

            try {
                val controller = ConversationListController(repository, scope)

                val state = controller.state.value
                assertFalse(state.isLoading)
                assertEquals(listOf("b", "a"), state.conversations.map { it.id })
                assertEquals("Second", state.conversations.first().title)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `delete clears the conversation through the repository`() =
        runTest {
            val repository = FakeRepository()
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))

            try {
                val controller = ConversationListController(repository, scope)

                controller.delete("conversation-1")

                assertEquals(listOf("conversation-1"), repository.cleared)
            } finally {
                scope.cancel()
            }
        }
}

private class FakeRepository : ConversationRepository {
    val summaries = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val cleared = mutableListOf<String>()

    override suspend fun load(id: ConversationId): Conversation = Conversation(id, emptyList())

    override fun observeSummaries(): Flow<List<ConversationSummary>> = summaries

    override suspend fun append(
        id: ConversationId,
        message: Message,
    ): Unit = error("not used")

    override suspend fun ensureTitle(
        id: ConversationId,
        title: String,
    ): Unit = error("not used")

    override suspend fun clear(id: ConversationId) {
        cleared += id.value
    }

    override suspend fun clearAll(): Unit = error("not used")
}
