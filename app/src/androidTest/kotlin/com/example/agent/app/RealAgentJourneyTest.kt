package com.example.agent.app

import android.util.Log
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.ConversationWithMessages
import com.example.agent.adapter.storage.room.MessageEntity
import com.example.agent.feature.chat.ui.ChatScreenTestTags
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end user journeys against the real LLM and the real tool implementations.
 *
 * Every scenario drives the app through the public UI only: create a conversation, type a
 * prompt, approve or deny tool calls, and wait for the agent to settle. Waits are driven by the
 * persisted Room state, because Compose's semantics tree synchronisation (Espresso idle) cannot
 * make progress while the app shows an indeterminate progress animation. The UI is only touched
 * when an approval card is waiting, which is a static screen.
 *
 * These tests need real network access and a configured API key, so they are skipped unless
 * `-Pandroid.testInstrumentationRunnerArguments.realLlm=true` is passed.
 */
@RunWith(AndroidJUnit4::class)
class RealAgentJourneyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var database: AgentDatabase

    @Before
    fun setUp() {
        assumeTrue(
            "Set -Pandroid.testInstrumentationRunnerArguments.realLlm=true to run the real API tests.",
            InstrumentationRegistry.getArguments().getString("realLlm") == "true",
        )
        database = AgentDatabase.create(targetContext)
        runBlocking { database.conversationDao().clearAll() }
        waitForHome()
    }

    @After
    fun tearDown() {
        // This is the test-owned connection; the connection used by MainActivity stays open.
        if (::database.isInitialized) {
            database.close()
        }
    }

    @Test
    fun searchesWebWithApprovedToolAndPersistsResult() {
        startNewConversation()
        sendPrompt(
            "Use the search_web tool to search for OpenAI's official website. " +
                "Then tell me the first result URL. You must call the tool; do not answer from memory.",
        )

        approveAllPendingToolCalls { firstCall ->
            assertEquals("The first approval should be search_web", "search_web", firstCall.name)
            composeRule
                .onNodeWithTag(ChatScreenTestTags.APPROVAL)
                .assert(hasAnyDescendant(hasText("search_web", substring = true)))
        }
        waitUntilIdle()

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("search_web", conversation)
        val toolContent = toolContent(conversation)
        assertTrue("Expected a tool result with a URL, got: $toolContent", toolContent.contains("URL:"))
        assertTrue("Expected a tool result URL, got: $toolContent", toolContent.contains("https://"))
        assertAssistantReply(conversation)
    }

    @Test
    fun writesAndReadsFileInWorkspace() {
        startNewConversation()
        sendPrompt(
            "Use write_file to create notes/hello.txt with content 'hello agent'. " +
                "Then use read_file to read notes/hello.txt back. Report exactly what you read.",
        )

        approveAllPendingToolCalls()
        waitUntilIdle()

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("write_read_file", conversation)
        val workspaceFile = File(targetContext.filesDir, "agent-workspace/notes/hello.txt")
        assertTrue(
            "Expected ${workspaceFile.absolutePath} to exist. Conversation:\n${conversationDump(conversation)}",
            workspaceFile.isFile,
        )
        val fileContent = workspaceFile.readText()
        assertTrue(
            "Expected the written content, got: $fileContent",
            fileContent.contains("hello agent"),
        )

        val toolContent = toolContent(conversation)
        assertTrue(
            "Expected persisted tool messages. Conversation:\n${conversationDump(conversation)}",
            toolContent.isNotBlank(),
        )
        assertTrue(
            "Expected read_file to return the written content, got: $toolContent",
            toolContent.contains("hello agent"),
        )
        assertAssistantReply(conversation)
    }

    @Test
    fun runsCommandWithApprovedTool() {
        startNewConversation()
        sendPrompt(
            "Use run_command with program 'ls' and args ['-la'] in the workspace. " +
                "Then summarize the exit code.",
        )

        approveAllPendingToolCalls()
        waitUntilIdle()

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("run_command", conversation)
        val toolContent = toolContent(conversation)
        assertTrue(
            "Expected a command result, got: $toolContent\n${conversationDump(conversation)}",
            toolContent.contains("Exit code:"),
        )
        assertFalse("Command tool was not registered: $toolContent", toolContent.contains("Unknown tool"))
        assertFalse("Command tool failed: $toolContent", toolContent.contains("Tool execution failed"))
        assertAssistantReply(conversation)
    }

    @Test
    fun deniesToolCallAndContinuesConversation() {
        startNewConversation()
        sendPrompt("What time is it? Use the get_current_time tool.")

        val call = awaitPendingToolCall()
        composeRule
            .onNodeWithTag(ChatScreenTestTags.APPROVAL)
            .assert(hasAnyDescendant(hasText(call.name, substring = true)))
        composeRule.onNodeWithTag(ChatScreenTestTags.DENY).performClick()
        waitForToolMessage(call.id)
        waitForTerminalReply()
        waitUntilIdle()

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("deny", conversation)
        val toolContent = toolContent(conversation)
        assertTrue(
            "Expected a denial tool message, got: $toolContent\n${conversationDump(conversation)}",
            toolContent.contains("denied") || toolContent.contains("Denied"),
        )
        assertAssistantReply(conversation)
    }

    @Test
    fun chatsInChineseWithoutTools() {
        startNewConversation()
        sendPrompt("请用中文简单介绍一下你自己，不要调用工具。")

        waitForTerminalReplyWithoutTools()
        waitUntilIdle()

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        val conversation = latestConversation()
        logConversation("chinese_chat", conversation)
        val assistant =
            orderedMessages(conversation)
                .lastOrNull { it.role == ROLE_ASSISTANT }
                ?.content
                .orEmpty()
        assertTrue(
            "Expected a non-empty assistant reply. ${conversationDump(conversation)}",
            assistant.isNotBlank(),
        )
        assertTrue("Expected a Chinese assistant reply, got: $assistant", CHINESE.containsMatchIn(assistant))
    }

    @Test
    fun keepsStreamingAcrossActivityRecreation() {
        startNewConversation()
        sendPrompt(
            "Write a detailed 800-word explanation of how photosynthesis works. " +
                "Do not use any tools.",
        )
        waitForPersistedConversation()
        val conversationId = latestConversation().conversation.id
        val viewModel =
            ViewModelProvider(composeRule.activity)[AgentViewModel::class.java]
        val feature = viewModel.chatFeatures.get(conversationId)
        composeRule.waitUntil(timeoutMillis = 30_000) {
            feature.state.value.isStreaming
        }

        composeRule.activityRule.scenario.recreate()

        waitForTerminalReplyWithoutTools()
        waitUntilIdle()
        assertEquals(
            "ViewModel should survive recreation and keep the same controller",
            viewModel,
            ViewModelProvider(composeRule.activity)[AgentViewModel::class.java],
        )
        assertNull("Streaming should finish without an error", feature.state.value.error)
        assertAssistantReply(latestConversation())
    }

    /**
     * Approves every pending tool call until the agent produces its terminal reply, up to the
     * controller's four-step tool budget. The callback runs before the first approval click.
     */
    private fun approveAllPendingToolCalls(onFirstApproval: (PendingToolCall) -> Unit = {}) {
        var approvals = 0
        while (true) {
            waitForNextAgentStep()
            val pending = unresolvedToolCalls(latestConversation())
            if (pending.isEmpty()) return
            if (approvals >= MAX_TOOL_STEPS) {
                fail(
                    "The agent requested more than $MAX_TOOL_STEPS tool calls. " +
                        conversationDump(latestConversationOrNull()),
                )
            }

            val call = pending.first()
            waitForTag(ChatScreenTestTags.APPROVAL)
            if (approvals == 0) onFirstApproval(call)
            composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).performClick()
            waitForToolMessage(call.id)
            approvals++
        }
    }

    private fun awaitPendingToolCall(): PendingToolCall {
        waitForNextAgentStep()
        val pending = unresolvedToolCalls(latestConversation())
        if (pending.isEmpty()) {
            fail("Expected a pending tool call. ${conversationDump(latestConversation())}")
        }
        waitForTag(ChatScreenTestTags.APPROVAL)
        return pending.first()
    }

    /** Waits until the agent either asks for another tool call or produces its final reply. */
    private fun waitForNextAgentStep() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            val conversation = latestConversationOrNull() ?: return@waitUntil false
            unresolvedToolCalls(conversation).isNotEmpty() || isTerminalReply(conversation)
        }
    }

    /** Waits until a tool result (approval or denial) for [callId] has been persisted. */
    private fun waitForToolMessage(callId: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            latestConversationOrNull()
                ?.messages
                ?.any { it.role == ROLE_TOOL && it.toolCallId == callId } == true
        }
    }

    private fun waitForTerminalReply() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            val conversation = latestConversationOrNull() ?: return@waitUntil false
            unresolvedToolCalls(conversation).isEmpty() && isTerminalReply(conversation)
        }
    }

    private fun waitForTerminalReplyWithoutTools() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            val conversation = latestConversationOrNull() ?: return@waitUntil false
            if (unresolvedToolCalls(conversation).isNotEmpty()) {
                fail("The model called a tool despite being asked not to. ${conversationDump(conversation)}")
            }
            isTerminalReply(conversation)
        }
    }

    private fun startNewConversation() {
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
        waitForTag(ChatScreenTestTags.INPUT)
    }

    private fun sendPrompt(prompt: String) {
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput(prompt)
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()
    }

    private fun waitForHome() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            hasTag(ChatScreenTestTags.HOME_NEW) || hasTag(ChatScreenTestTags.CONSENT_ACCEPT)
        }
        acceptConsentIfNeeded()
        waitForTag(ChatScreenTestTags.HOME_NEW)
    }

    private fun acceptConsentIfNeeded() {
        if (hasTag(ChatScreenTestTags.CONSENT_ACCEPT)) {
            composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT_ACCEPT).performClick()
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            hasTag(tag)
        }
    }

    private fun waitUntilIdle() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            !hasTag(ChatScreenTestTags.STREAMING) &&
                !hasTag(ChatScreenTestTags.APPROVAL) &&
                !hasTag(ChatScreenTestTags.TOOL_RUNNING)
        }
    }

    private fun hasTag(tag: String): Boolean = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun latestConversation(): ConversationWithMessages {
        val conversation = latestConversationOrNull()
        assertNotNull("Expected a persisted conversation", conversation)
        return requireNotNull(conversation)
    }

    private fun waitForPersistedConversation() {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            latestConversationOrNull() != null
        }
    }

    private fun latestConversationOrNull(): ConversationWithMessages? =
        runBlocking {
            database.conversationDao().getLatestConversation()
        }

    private fun orderedMessages(conversation: ConversationWithMessages): List<MessageEntity> =
        conversation.messages.sortedBy { it.sequence }

    /** Tool calls persisted with the assistant message but not yet answered by a TOOL message. */
    private fun unresolvedToolCalls(conversation: ConversationWithMessages): List<PendingToolCall> {
        val messages = orderedMessages(conversation)
        val resolvedIds =
            messages
                .filter { it.role == ROLE_TOOL }
                .mapNotNull { it.toolCallId }
                .toSet()
        return messages
            .filter { it.role == ROLE_ASSISTANT }
            .flatMap { parseToolCalls(it.toolCallsJson) }
            .filterNot { it.id in resolvedIds }
    }

    private fun isTerminalReply(conversation: ConversationWithMessages): Boolean {
        val last = orderedMessages(conversation).lastOrNull() ?: return false
        return last.role == ROLE_ASSISTANT && parseToolCalls(last.toolCallsJson).isEmpty()
    }

    private fun parseToolCalls(json: String?): List<PendingToolCall> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val call = array.optJSONObject(index) ?: continue
                    val id = call.optString("id")
                    if (id.isBlank()) continue
                    add(PendingToolCall(id = id, name = call.optString("name")))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun toolContent(conversation: ConversationWithMessages): String =
        orderedMessages(conversation)
            .filter { it.role == ROLE_TOOL }
            .joinToString(separator = "\n") { it.content }

    private fun assertAssistantReply(conversation: ConversationWithMessages) {
        val assistantReplies =
            orderedMessages(conversation).filter { it.role == ROLE_ASSISTANT && it.content.isNotBlank() }
        assertTrue(
            "Expected a non-empty assistant reply. ${conversationDump(conversation)}",
            assistantReplies.isNotEmpty(),
        )
    }

    private fun conversationDump(conversation: ConversationWithMessages?): String =
        conversation
            ?.let { current ->
                orderedMessages(current).joinToString(separator = "\n") { message ->
                    "#${message.sequence} ${message.role} toolCallId=${message.toolCallId} " +
                        "toolCalls=${message.toolCallsJson} content=${message.content.take(500)}"
                }
            }.orEmpty()

    private fun logConversation(
        label: String,
        conversation: ConversationWithMessages,
    ) {
        Log.i(LOG_TAG, "$label conversation:\n${conversationDump(conversation)}")
    }

    private val targetContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private data class PendingToolCall(
        val id: String,
        val name: String,
    )

    private companion object {
        private const val LOG_TAG = "RealAgentJourney"
        private const val WAIT_TIMEOUT_MILLIS = 180_000L
        private const val MAX_TOOL_STEPS = 4
        private const val ROLE_ASSISTANT = "ASSISTANT"
        private const val ROLE_TOOL = "TOOL"
        private val CHINESE = Regex("[\\u4e00-\\u9fff]")
    }
}
