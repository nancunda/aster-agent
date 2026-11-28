package com.example.agent.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.ConversationWithMessages
import com.example.agent.feature.chat.ui.ChatScreenTestTags
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RealChatInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun requireRealLlmOptIn() {
        assumeTrue(
            "Set -Pandroid.testInstrumentationRunnerArguments.realLlm=true to run the real API test.",
            InstrumentationRegistry.getArguments().getString("realLlm") == "true",
        )
    }

    @Test
    fun sendsMessageToRealApiAndFinishesStreaming() {
        acceptConsentIfNeeded()
        startNewConversation()
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Say hello in one short sentence.")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Say hello", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.waitUntil(timeoutMillis = 180_000) {
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.STREAMING)
                .fetchSemanticsNodes()
                .isEmpty()
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        assertAssistantMessagePersisted()
    }

    @Test
    fun approvesTimeToolCallAndPersistsResult() {
        acceptConsentIfNeeded()
        startNewConversation()
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput(
            "What time is it? Use the get_current_time tool.",
        )
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()

        composeRule.waitUntil(timeoutMillis = 180_000) {
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.APPROVAL)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).performClick()

        composeRule.waitUntil(timeoutMillis = 60_000) {
            composeRule.onAllNodesWithTag(ChatScreenTestTags.APPROVAL).fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag(ChatScreenTestTags.TOOL_RUNNING).fetchSemanticsNodes().isEmpty()
        }

        // Tool result is now sent back to the model; wait for the continuation response.
        composeRule.waitUntil(timeoutMillis = 180_000) {
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.STREAMING)
                .fetchSemanticsNodes()
                .isEmpty()
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()
        assertToolMessagePersisted()
    }

    private fun acceptConsentIfNeeded() {
        val consentNodes =
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.CONSENT_ACCEPT)
                .fetchSemanticsNodes()
        if (consentNodes.isNotEmpty()) {
            composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT_ACCEPT).performClick()
        }
    }

    private fun startNewConversation() {
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
    }

    private fun assertAssistantMessagePersisted() {
        val conversation = loadConversation()
        assertNotNull(conversation)
        assertTrue(
            conversation!!
                .messages
                .any { it.role == "ASSISTANT" && it.content.isNotBlank() },
        )
    }

    private fun assertToolMessagePersisted() {
        val conversation = loadConversation()
        assertNotNull(conversation)
        assertTrue(
            conversation!!
                .messages
                .any { it.role == "TOOL" && it.content.isNotBlank() },
        )
    }

    private fun loadConversation(): ConversationWithMessages? {
        val database = AgentDatabase.create(InstrumentationRegistry.getInstrumentation().targetContext)
        return try {
            runBlocking {
                database.conversationDao().getLatestConversation()
            }
        } finally {
            database.close()
        }
    }
}
