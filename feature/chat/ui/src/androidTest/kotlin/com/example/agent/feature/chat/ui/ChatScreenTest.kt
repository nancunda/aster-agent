package com.example.agent.feature.chat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.agent.feature.chat.api.ChatUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sendButtonIsDisabledWhenInputIsEmpty() {
        composeRule.setContent {
            MaterialTheme {
                ChatScreen(
                    state = ChatUiState(),
                    onSend = {},
                    onCancel = {},
                )
            }
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsNotEnabled()
    }

    @Test
    fun sendButtonReportsInputAndClearsTheField() {
        var sent: String? = null
        composeRule.setContent {
            MaterialTheme {
                ChatScreen(
                    state = ChatUiState(),
                    onSend = { sent = it },
                    onCancel = {},
                )
            }
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Hello agent")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals("Hello agent", sent) }
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsNotEnabled()
    }

    @Test
    fun streamingStateShowsStopAndReportsCancel() {
        var cancelled = false
        composeRule.setContent {
            MaterialTheme {
                ChatScreen(
                    state = ChatUiState(isStreaming = true),
                    onSend = {},
                    onCancel = { cancelled = true },
                )
            }
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.STREAMING).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.STOP).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertTrue(cancelled) }
    }
}
