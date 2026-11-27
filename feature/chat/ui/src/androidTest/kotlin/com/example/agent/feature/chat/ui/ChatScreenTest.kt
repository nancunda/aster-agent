package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.PendingToolCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sendButtonIsDisabledWhenInputIsEmpty() {
        setChatContent(state = ChatUiState())

        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsNotEnabled()
    }

    @Test
    fun sendButtonReportsInputAndClearsTheField() {
        var sent: String? = null
        setChatContent(state = ChatUiState(), onSend = { sent = it })

        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Hello agent")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals("Hello agent", sent) }
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsNotEnabled()
    }

    @Test
    fun streamingStateShowsStopAndReportsCancel() {
        var cancelled = false
        setChatContent(state = ChatUiState(isStreaming = true), onCancel = { cancelled = true })

        composeRule.onNodeWithTag(ChatScreenTestTags.STREAMING).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.STOP).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertTrue(cancelled) }
    }

    @Test
    fun pendingToolCallShowsApprovalAndReportsBothActions() {
        var approvals = 0
        var denials = 0
        setChatContent(
            state = ChatUiState(pendingToolCall = pendingToolCall()),
            onApproveToolCall = { approvals++ },
            onDenyToolCall = { denials++ },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.APPROVAL).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).assertIsEnabled().performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.DENY).assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals(1, approvals)
            assertEquals(1, denials)
        }
    }

    @Test
    fun runningToolShowsProgressAndDisablesDecisionButtons() {
        setChatContent(
            state =
                ChatUiState(
                    pendingToolCall = pendingToolCall(),
                    isToolRunning = true,
                ),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.TOOL_RUNNING).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).assertIsNotEnabled()
        composeRule.onNodeWithTag(ChatScreenTestTags.DENY).assertIsNotEnabled()
    }

    @Test
    fun emptyStateSuggestionSendsItsPrompt() {
        var sent: String? = null
        setChatContent(state = ChatUiState(), onSend = { sent = it })

        composeRule.onNodeWithText("Plan my day").assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertEquals("Plan my day", sent) }
    }

    private fun setChatContent(
        state: ChatUiState,
        onSend: (String) -> Unit = {},
        onCancel: () -> Unit = {},
        onApproveToolCall: () -> Unit = {},
        onDenyToolCall: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                ChatScreen(
                    state = state,
                    onSend = onSend,
                    onCancel = onCancel,
                    onApproveToolCall = onApproveToolCall,
                    onDenyToolCall = onDenyToolCall,
                )
            }
        }
    }

    private fun pendingToolCall() =
        PendingToolCall(
            id = "call-1",
            name = "get_current_time",
            argumentsJson = """{"timezone":"Asia/Tokyo"}""",
        )
}
