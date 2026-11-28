package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsExposePrivacyAndAboutCallbacks() {
        var privacyOpened = false
        var aboutOpened = false
        setSettingsContent(
            onOpenPrivacy = { privacyOpened = true },
            onOpenAbout = { aboutOpened = true },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_PRIVACY).performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(privacyOpened) }

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_ABOUT).performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(aboutOpened) }
    }

    @Test
    fun settingsOpensReportHistory() {
        var reportsOpened = false
        setSettingsContent(onOpenReports = { reportsOpened = true })

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_REPORTS).performScrollTo().performClick()

        composeRule.runOnIdle { assertTrue(reportsOpened) }
    }

    @Test
    fun settingsShowVersionAndModelAndClearAllRequiresConfirmation() {
        var cleared = false
        setSettingsContent(onClearAllConversations = { cleared = true })

        composeRule.onNodeWithText(APP_VERSION, substring = true).assertExists()
        composeRule.onNodeWithText(MODEL_NAME).assertExists()

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL).performScrollTo().performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL_CONFIRM).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertTrue(cleared) }
    }

    @Test
    fun settingsShowsModelConfigurationAndOpensEditor() {
        var opened = false
        setSettingsContent(
            modelConfig =
                ModelConfigUi(
                    baseUrl = "https://api.example.com/v1",
                    model = "gpt-test",
                    hasApiKey = true,
                    isConfigured = true,
                ),
            onOpenModelSettings = { opened = true },
        )

        composeRule
            .onNodeWithText(string(R.string.chat_ui_settings_model_service_subtitle_configured))
            .assertExists()
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_MODEL).performScrollTo().performClick()

        composeRule.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun privacyScreenOpensHostedPolicy() {
        var hostedOpened = false
        composeRule.setContent {
            AgentTheme {
                PrivacyScreen(
                    onBack = {},
                    onOpenHostedPolicy = { hostedOpened = true },
                )
            }
        }

        composeRule.onNodeWithTag(ChatScreenTestTags.PRIVACY_OPEN_HOSTED).performScrollTo().performClick()

        composeRule.runOnIdle { assertTrue(hostedOpened) }
    }

    @Test
    fun aboutScreenShowsBuildDetailsAndOpensPrivacy() {
        var privacyOpened = false
        composeRule.setContent {
            AgentTheme {
                AboutScreen(
                    appVersion = APP_VERSION,
                    modelName = MODEL_NAME,
                    onBack = {},
                    onOpenPrivacy = { privacyOpened = true },
                )
            }
        }

        composeRule.onNodeWithText(string(R.string.chat_ui_agent_name)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_about_version, APP_VERSION)).assertExists()
        composeRule.onNodeWithText(MODEL_NAME).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText(string(R.string.chat_ui_settings_privacy)).performScrollTo().performClick()

        composeRule.runOnIdle { assertTrue(privacyOpened) }
    }

    companion object {
        private const val APP_VERSION = "1.2.3-test"
        private const val MODEL_NAME = "test-model-7b"
    }

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *args)

    private fun setSettingsContent(
        onOpenPrivacy: () -> Unit = {},
        onOpenAbout: () -> Unit = {},
        onClearAllConversations: () -> Unit = {},
        onOpenReports: () -> Unit = {},
        modelConfig: ModelConfigUi = ModelConfigUi(),
        onOpenModelSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                SettingsScreen(
                    appVersion = APP_VERSION,
                    modelName = MODEL_NAME,
                    onBack = {},
                    onOpenPrivacy = onOpenPrivacy,
                    onOpenAbout = onOpenAbout,
                    onClearAllConversations = onClearAllConversations,
                    onOpenReports = onOpenReports,
                    modelConfig = modelConfig,
                    onOpenModelSettings = onOpenModelSettings,
                )
            }
        }
    }
}
