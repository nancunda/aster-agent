package com.example.agent.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.adapter.storage.room.AgentDatabase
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
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Hello")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()

        composeRule.onNodeWithText("Hello", substring = true).assertExists()

        composeRule.waitUntil(timeoutMillis = 180_000) {
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.STREAMING)
                .fetchSemanticsNodes()
                .isEmpty()
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertDoesNotExist()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = AgentDatabase.create(context)
        try {
            val conversation =
                runBlocking {
                    database.conversationDao().getConversation("default")
                }
            assertNotNull(conversation)
            assertTrue(
                conversation!!
                    .messages
                    .any { it.role == "ASSISTANT" && it.content.isNotBlank() },
            )
        } finally {
            database.close()
        }
    }
}
