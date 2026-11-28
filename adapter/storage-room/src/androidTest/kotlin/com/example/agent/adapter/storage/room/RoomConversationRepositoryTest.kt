package com.example.agent.adapter.storage.room

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.agent.domain.Conversation
import com.example.agent.domain.ConversationId
import com.example.agent.domain.ConversationSummary
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomConversationRepositoryTest {
    private lateinit var database: AgentDatabase
    private lateinit var repository: RoomConversationRepository
    private lateinit var dao: ConversationDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, AgentDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dao = database.conversationDao()
        repository = RoomConversationRepository(dao)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun loadReturnsEmptyConversationWhenMissing() =
        runBlocking {
            val conversationId = ConversationId("missing")

            assertEquals(
                Conversation(id = conversationId, messages = emptyList()),
                repository.load(conversationId),
            )
            assertNull(dao.getConversation(conversationId.value))
        }

    @Test
    fun appendPreservesOrderAndAssignsSequentialSequence() =
        runBlocking {
            val conversationId = ConversationId("conversation-1")
            val messages =
                listOf(
                    message(id = "message-1", role = MessageRole.USER, content = "hello"),
                    message(id = "message-2", role = MessageRole.ASSISTANT, content = "hi"),
                    message(id = "message-3", role = MessageRole.TOOL, content = "tool result"),
                )

            messages.forEach { repository.append(conversationId, it) }

            val loaded = repository.load(conversationId)
            assertEquals(conversationId, loaded.id)
            assertEquals(messages, loaded.messages)
            assertEquals(2L, dao.maxSequence(conversationId.value))
            assertEquals(1, dao.conversationCount())
            assertEquals(3, dao.messageCount())
        }

    @Test
    fun appendDoesNotDuplicateConversationRow() =
        runBlocking {
            val conversationId = ConversationId("conversation-2")

            repository.append(conversationId, message(id = "message-4", role = MessageRole.USER, content = "a"))
            repository.append(conversationId, message(id = "message-5", role = MessageRole.ASSISTANT, content = "b"))

            assertEquals(1, dao.conversationCount())
            assertEquals(2, dao.messageCount())
        }

    @Test
    fun conversationsAreIsolated() =
        runBlocking {
            val first = ConversationId("conversation-a")
            val second = ConversationId("conversation-b")
            val firstMessages =
                listOf(
                    message(id = "a-1", role = MessageRole.USER, content = "first"),
                    message(id = "a-2", role = MessageRole.SYSTEM, content = "system"),
                )
            val secondMessage = message(id = "b-1", role = MessageRole.ASSISTANT, content = "second")

            firstMessages.forEach { repository.append(first, it) }
            repository.append(second, secondMessage)

            assertEquals(firstMessages, repository.load(first).messages)
            assertEquals(listOf(secondMessage), repository.load(second).messages)
            assertEquals(2, dao.conversationCount())
        }

    @Test
    fun appendPersistsToolCallMetadata() =
        runBlocking {
            val conversationId = ConversationId("conversation-tools")
            val call =
                ToolCall(
                    id = ToolCallId("call-1"),
                    name = "get_current_time",
                    argumentsJson = "{}",
                )
            val assistant =
                Message(
                    id = MessageId("assistant-1"),
                    role = MessageRole.ASSISTANT,
                    content = "",
                    toolCalls = listOf(call),
                )
            val toolResult =
                Message(
                    id = MessageId("tool-1"),
                    role = MessageRole.TOOL,
                    content = "12:00",
                    toolCallId = "call-1",
                )

            repository.append(conversationId, assistant)
            repository.append(conversationId, toolResult)

            val loaded = repository.load(conversationId)
            assertEquals(listOf(assistant, toolResult), loaded.messages)
            assertEquals("call-1", loaded.messages[1].toolCallId)
            assertEquals(
                "get_current_time",
                loaded.messages[0]
                    .toolCalls
                    .single()
                    .name,
            )
        }

    @Test
    fun clearAllRemovesConversationsAndMessages() =
        runBlocking {
            repository.append(
                ConversationId("conversation-3"),
                message(id = "message-6", role = MessageRole.USER, content = "hello"),
            )

            repository.clearAll()

            assertEquals(0, dao.conversationCount())
            assertEquals(0, dao.messageCount())
            assertEquals(emptyList<Message>(), repository.load(ConversationId("conversation-3")).messages)
        }

    @Test
    fun summariesAreOrderedByActivityAndExposeTitleAndPreview() =
        runBlocking {
            var clock = 100L
            val timed = RoomConversationRepository(dao, nowMillis = { clock })
            val first = ConversationId("summary-first")
            val second = ConversationId("summary-second")

            timed.append(first, message(id = "s-1", role = MessageRole.USER, content = "First question"))
            timed.ensureTitle(first, "First title")
            clock = 200L
            timed.append(second, message(id = "s-2", role = MessageRole.USER, content = "Second question"))

            val summaries = timed.observeSummaries().first()

            assertEquals(listOf(second, first), summaries.map { it.id })
            assertEquals("First title", summaries[1].title)
            assertEquals("First question", summaries[1].preview)
            assertEquals(100L, summaries[1].updatedAtMillis)
            assertEquals(200L, summaries[0].updatedAtMillis)
        }

    @Test
    fun ensureTitleKeepsTheFirstTitle() =
        runBlocking {
            val conversationId = ConversationId("summary-title")
            repository.append(
                conversationId,
                message(id = "t-1", role = MessageRole.USER, content = "Tell me about Rome"),
            )
            repository.ensureTitle(conversationId, "Tell me about Rome")
            repository.ensureTitle(conversationId, "A different title")

            assertEquals("Tell me about Rome", repository.load(conversationId).title)
        }

    @Test
    fun conversationsWithoutVisibleMessagesAreHiddenFromTheList() =
        runBlocking {
            repository.append(
                ConversationId("empty-summary"),
                message(id = "t-2", role = MessageRole.TOOL, content = "orphan tool result"),
            )

            assertEquals(emptyList<ConversationSummary>(), repository.observeSummaries().first())
        }

    private fun message(
        id: String,
        role: MessageRole,
        content: String,
    ): Message =
        Message(
            id = MessageId(id),
            role = role,
            content = content,
        )
}
