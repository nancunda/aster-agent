package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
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
    fun errorBannerShowsRetryAndReportsIt() {
        var retries = 0
        setChatContent(
            state = ChatUiState(error = "The model service is temporarily unavailable."),
            onRetry = { retries++ },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.ERROR).assertIsDisplayed()
        composeRule
            .onNodeWithTag(ChatScreenTestTags.RETRY)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun unconfiguredModelShowsGuidanceAndBlocksSending() {
        var settingsOpened = false
        setChatContent(
            state = ChatUiState(),
            isModelConfigured = false,
            onOpenModelSettings = { settingsOpened = true },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_CONFIGURE_PROMPT).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_CONFIGURE_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Hello agent")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).assertIsNotEnabled()
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_CONFIGURE_ACTION).performClick()

        composeRule.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun retryIsHiddenWithoutAnError() {
        setChatContent(state = ChatUiState())

        composeRule.onNodeWithTag(ChatScreenTestTags.RETRY).assertDoesNotExist()
    }

    @Test
    fun retryIsDisabledWhileStreaming() {
        setChatContent(state = ChatUiState(isStreaming = true, error = "failed"))

        composeRule
            .onNodeWithTag(ChatScreenTestTags.RETRY)
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun retryIsDisabledWhileToolApprovalIsPending() {
        setChatContent(
            state =
                ChatUiState(
                    pendingToolCall = pendingToolCall(),
                    error = "failed",
                ),
        )

        composeRule
            .onNodeWithTag(ChatScreenTestTags.RETRY)
            .assertIsDisplayed()
            .assertIsNotEnabled()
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
        val planSuggestion = string(R.string.chat_ui_suggestion_plan)
        setChatContent(state = ChatUiState(), onSend = { sent = it })

        composeRule.onNodeWithText(planSuggestion).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertEquals(planSuggestion, sent) }
    }

    @Test
    fun consentDialogBlocksTheScreenUntilAccepted() {
        var accepted = false
        composeRule.setContent {
            AgentTheme {
                PrivacyConsentDialog(
                    onOpenPrivacy = {},
                    onAccept = { accepted = true },
                )
            }
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT_ACCEPT).performClick()

        composeRule.runOnIdle { assertTrue(accepted) }
    }

    @Test
    fun overflowMenuClearsConversationAfterConfirmation() {
        var cleared = false
        setChatContent(
            state =
                ChatUiState(
                    messages =
                        listOf(
                            ChatMessage(
                                id = "assistant-1",
                                role = MessageRole.ASSISTANT,
                                content = "Hello",
                            ),
                        ),
                ),
            onClearConversation = { cleared = true },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.OVERFLOW).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.MENU_CLEAR).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.CLEAR_CONFIRM).performClick()

        composeRule.runOnIdle { assertTrue(cleared) }
    }

    @Test
    fun conversationTitleIsShownInHeader() {
        setChatContent(
            state = ChatUiState(),
            conversationTitle = "Launch checklist",
        )

        composeRule.onNodeWithText("Launch checklist").assertIsDisplayed()
    }

    @Test
    fun backButtonReportsBack() {
        var back = false
        setChatContent(state = ChatUiState(), onBack = { back = true })

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()

        composeRule.runOnIdle { assertTrue(back) }
    }

    @Test
    fun assistantMessageCanBeReportedWithAReason() {
        var reportedReason: ContentReportReason? = null
        var reportedNote: String? = null
        setChatContent(
            state =
                ChatUiState(
                    messages =
                        listOf(
                            ChatMessage(
                                id = "assistant-1",
                                role = MessageRole.ASSISTANT,
                                content = "Unsafe answer",
                            ),
                        ),
                ),
            onReportMessage = { _, reason, note ->
                reportedReason = reason
                reportedNote = note
            },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.messageMenu("assistant-1")).performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_report)).performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_report_reason_harmful)).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.REPORT_SUBMIT).performClick()

        composeRule.runOnIdle {
            assertEquals(ContentReportReason.HARMFUL, reportedReason)
            assertEquals("", reportedNote)
        }
    }

    @Test
    fun headerApprovalAndMessageActionsMeetMinimumTouchTargets() {
        setChatContent(
            state =
                ChatUiState(
                    messages =
                        listOf(
                            ChatMessage(
                                id = "assistant-1",
                                role = MessageRole.ASSISTANT,
                                content = "Hello",
                            ),
                        ),
                    pendingToolCall = pendingToolCall(),
                ),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.OVERFLOW).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.APPROVE).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.DENY).assertHeightIsAtLeast(48.dp)
        composeRule
            .onNodeWithTag(ChatScreenTestTags.messageMenu("assistant-1"))
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun runCommandApprovalShowsCommandRiskBadge() {
        setChatContent(
            state =
                ChatUiState(
                    pendingToolCall =
                        PendingToolCall(
                            id = "call-command",
                            name = "run_command",
                            argumentsJson = """{"program":"ls","args":["-la"]}""",
                        ),
                ),
        )

        composeRule.onNodeWithText(string(R.string.chat_ui_tool_risk_command)).assertIsDisplayed()
    }

    @Test
    fun longToolResultIsCollapsedAndTogglesExpansion() {
        setChatContent(
            state =
                ChatUiState(
                    messages = listOf(longToolResultMessage()),
                ),
        )

        composeRule
            .onNodeWithTag(ChatScreenTestTags.TOOL_EXPAND)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText(string(R.string.chat_ui_tool_show_more)).assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.TOOL_EXPAND).performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_tool_show_less)).assertIsDisplayed()

        composeRule
            .onNodeWithTag(ChatScreenTestTags.TOOL_EXPAND)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_tool_show_more)).assertIsDisplayed()
    }

    @Test
    fun toolResultCopyButtonIsAvailableAndDoesNotCrash() {
        setChatContent(
            state =
                ChatUiState(
                    messages = listOf(longToolResultMessage()),
                ),
        )

        composeRule
            .onNodeWithTag(ChatScreenTestTags.TOOL_COPY)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag(ChatScreenTestTags.TOOL_COPY).assertExists()
    }

    @Test
    fun assistantMarkdownIsRenderedWithoutFormattingMarkers() {
        setChatContent(
            state =
                ChatUiState(
                    messages =
                        listOf(
                            ChatMessage(
                                id = "assistant-markdown",
                                role = MessageRole.ASSISTANT,
                                content =
                                    "**Bold** and `code`\n\n" +
                                        "- first item\n" +
                                        "- second item",
                            ),
                        ),
                ),
        )

        composeRule.onNodeWithText("Bold", substring = true).assertExists()
        composeRule.onNodeWithText("code", substring = true).assertExists()
        composeRule.onNodeWithText("• first item", substring = true).assertExists()
        composeRule.onNodeWithText("**", substring = true).assertDoesNotExist()
    }

    private fun string(resId: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)

    private fun longToolResultMessage(): ChatMessage =
        ChatMessage(
            id = "tool-1",
            role = MessageRole.TOOL,
            content =
                (1..12).joinToString(separator = "\n") { index ->
                    "line $index: tool result output payload"
                },
        )

    private fun setChatContent(
        state: ChatUiState,
        onSend: (String) -> Unit = {},
        onCancel: () -> Unit = {},
        onApproveToolCall: () -> Unit = {},
        onDenyToolCall: () -> Unit = {},
        onRetry: () -> Unit = {},
        onClearConversation: () -> Unit = {},
        onReportMessage: (ChatMessage, ContentReportReason, String) -> Unit = { _, _, _ -> },
        onBack: () -> Unit = {},
        conversationTitle: String = "",
        isModelConfigured: Boolean = true,
        onOpenModelSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                ChatScreen(
                    state = state,
                    onSend = onSend,
                    onCancel = onCancel,
                    onApproveToolCall = onApproveToolCall,
                    onDenyToolCall = onDenyToolCall,
                    onRetry = onRetry,
                    onClearConversation = onClearConversation,
                    onReportMessage = onReportMessage,
                    onBack = onBack,
                    conversationTitle = conversationTitle,
                    isModelConfigured = isModelConfigured,
                    onOpenModelSettings = onOpenModelSettings,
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
