package com.example.agent.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.ConversationSummaryUi
import com.example.agent.feature.chat.fake.FakeChatFeature
import com.example.agent.feature.chat.fake.FakeChatFeatureProvider
import com.example.agent.feature.chat.fake.FakeConversationListFeature
import com.example.agent.feature.chat.ui.AgentTheme
import com.example.agent.feature.chat.ui.ChatScreenTestTags
import com.example.agent.feature.chat.ui.ContentReportReason
import com.example.agent.feature.chat.ui.ContentReportUi
import com.example.agent.feature.chat.ui.ModelConfigUi
import com.example.agent.feature.chat.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end composition tests for [AgentApp] driven only by `feature:chat:fake`.
 *
 * The app is rendered directly with Compose; no Activity, Room database, or network gateway is
 * started. Every collaborator is an in-memory fake behind the `feature:chat:api` contracts.
 */
@RunWith(AndroidJUnit4::class)
class AgentAppFakeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeOpensFakeConversationAndBackReturnsHome() {
        val fakeChat =
            FakeChatFeature(
                initialState =
                    ChatUiState(
                        messages =
                            listOf(
                                ChatMessage(
                                    id = "assistant-1",
                                    role = MessageRole.ASSISTANT,
                                    content = "Fake assistant greeting",
                                ),
                            ),
                        conversationTitle = "Fake conversation",
                    ),
            )
        val provider = FakeChatFeatureProvider { fakeChat }
        val conversation =
            ConversationSummaryUi(
                id = "fake-1",
                title = "Fake conversation",
                preview = "Fake assistant greeting",
                updatedAtMillis = 0L,
            )
        setAppContent(
            conversations = FakeConversationListFeature(listOf(conversation)),
            provider = provider,
        )

        composeRule.onNodeWithText(string(R.string.chat_ui_home_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("fake-1")).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).assertIsDisplayed()
        composeRule.onNodeWithText("Fake assistant greeting").assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.message("assistant-1")).assertExists()
        composeRule.runOnIdle { assertEquals(listOf("fake-1"), provider.createdIds) }

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("fake-1")).assertIsDisplayed()
    }

    @Test
    fun newConversationUsesProviderAndSendsThroughFake() {
        val provider = FakeChatFeatureProvider()
        setAppContent(
            provider = provider,
            newConversationId = { "fake-new" },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf("fake-new"), provider.createdIds) }
        val fakeChat = provider.feature("fake-new") as? FakeChatFeature
        assertNotNull(fakeChat)

        composeRule.onNodeWithTag(ChatScreenTestTags.INPUT).performTextInput("Hello fake")
        composeRule.onNodeWithTag(ChatScreenTestTags.SEND).performClick()

        composeRule.runOnIdle {
            assertEquals(listOf("Hello fake"), fakeChat?.sentTexts)
            val sentState = fakeChat?.state?.value
            val lastMessage = sentState?.messages?.lastOrNull()
            assertEquals("Hello fake", lastMessage?.content)
        }
        composeRule.onNodeWithTag(ChatScreenTestTags.message("fake-user-1")).assertExists()
    }

    @Test
    fun settingsPrivacyAndAboutNavigateWithBack() {
        setAppContent()

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_PRIVACY).performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_privacy_title)).assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_ABOUT).performScrollTo().performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_about_title)).assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_ABOUT).assertExists()
        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).assertIsDisplayed()
    }

    @Test
    fun settingsReportsShowsFakeReportSnapshot() {
        val report =
            ContentReportUi(
                reason = ContentReportReason.HARMFUL,
                reportedAtMillis = 0L,
                excerpt = "Fake report excerpt",
            )
        setAppContent(onLoadReports = { listOf(report) })

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_REPORTS).performScrollTo().performClick()

        composeRule.onNodeWithTag(ChatScreenTestTags.REPORTS_LIST).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_reports_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_report_reason_harmful)).assertIsDisplayed()
        composeRule.onNodeWithText("Fake report excerpt").assertIsDisplayed()
    }

    @Test
    fun clearAllConversationsReportsCallbackAndClearsFakeList() {
        val conversations =
            FakeConversationListFeature(
                listOf(
                    ConversationSummaryUi(
                        id = "clear-me",
                        title = "Clear me",
                        preview = "Fake preview",
                        updatedAtMillis = 0L,
                    ),
                ),
            )
        var clearCalls = 0
        setAppContent(
            conversations = conversations,
            onClearAllConversations = {
                clearCalls += 1
                conversations.setConversations(emptyList())
            },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL).performScrollTo().performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL_CONFIRM).performClick()

        composeRule.runOnIdle {
            assertEquals(1, clearCalls)
            val listState = conversations.state.value
            assertTrue(listState.conversations.isEmpty())
        }
        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_EMPTY_START).assertExists()
    }

    @Test
    fun consentDialogIsRenderedAndAcceptIsForwarded() {
        var accepted = false
        setAppContent(
            consentGranted = false,
            onAcceptConsent = { accepted = true },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.CONSENT_ACCEPT).performClick()

        composeRule.runOnIdle { assertTrue(accepted) }
    }

    private fun setAppContent(
        conversations: FakeConversationListFeature = FakeConversationListFeature(),
        provider: FakeChatFeatureProvider = FakeChatFeatureProvider(),
        newConversationId: () -> String = { "fake-new" },
        onDeleteConversation: (String) -> Unit = {},
        onClearAllConversations: () -> Unit = {},
        onReportMessage: (ChatMessage, ContentReportReason, String) -> Unit = { _, _, _ -> },
        onLoadReports: () -> List<ContentReportUi> = { emptyList() },
        modelConfig: ModelConfigUi = ModelConfigUi(isConfigured = true, model = "fake-model"),
        consentGranted: Boolean = true,
        onAcceptConsent: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                AgentApp(
                    conversationList = conversations,
                    chatFeatures = provider,
                    newConversationId = newConversationId,
                    onDeleteConversation = onDeleteConversation,
                    onClearAllConversations = onClearAllConversations,
                    onReportMessage = onReportMessage,
                    onLoadReports = onLoadReports,
                    appVersion = "0.0.0-fake",
                    modelName = "fake-model",
                    toolCount = 0,
                    consentGranted = consentGranted,
                    onAcceptConsent = onAcceptConsent,
                    modelConfig = modelConfig,
                )
            }
        }
    }

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = targetContext.getString(resId, *args)

    private val targetContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext
}
