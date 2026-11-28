package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModelSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun saveForwardsTrimmedFieldsAndNavigatesBack() {
        var saved: Triple<String, String, String>? = null
        var savedCallback = false
        setScreen(
            onSave = { baseUrl, model, apiKey ->
                saved = Triple(baseUrl, model, apiKey)
                true
            },
            onSaved = { savedCallback = true },
        )

        composeRule.onNodeWithText(string(R.string.chat_ui_model_status_not_configured)).assertExists()
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_CLEAR).assertDoesNotExist()
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_BASE_URL).performTextInput("  https://api.example.com/v1  ")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_NAME).performTextInput("  gpt-test  ")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_API_KEY).performTextInput("  test-api-key-placeholder  ")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_SAVE).performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(
                Triple("https://api.example.com/v1", "gpt-test", "test-api-key-placeholder"),
                saved,
            )
            assertTrue(savedCallback)
        }
    }

    @Test
    fun missingApiKeyShowsAnErrorAndDoesNotSave() {
        var saveCalls = 0
        setScreen(
            onSave = { _, _, _ ->
                saveCalls += 1
                true
            },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_BASE_URL).performTextInput("https://api.example.com/v1")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_NAME).performTextInput("gpt-test")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_SAVE).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.chat_ui_model_error_api_key)).assertExists()
        composeRule.runOnIdle { assertEquals(0, saveCalls) }
    }

    @Test
    fun invalidUrlIsRejected() {
        var saveCalls = 0
        setScreen(
            onSave = { _, _, _ ->
                saveCalls += 1
                true
            },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_BASE_URL).performTextInput("http://api.example.com/v1")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_NAME).performTextInput("gpt-test")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_API_KEY).performTextInput("test-api-key-placeholder")
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_SAVE).performScrollTo().performClick()

        composeRule.onNodeWithText(string(R.string.chat_ui_model_error_url)).assertExists()
        composeRule.runOnIdle { assertEquals(0, saveCalls) }
    }

    @Test
    fun configuredModelAcceptsBlankApiKeyToKeepTheSavedOne() {
        var savedApiKey: String? = null
        setScreen(
            modelConfig = CONFIGURED,
            onSave = { _, _, apiKey ->
                savedApiKey = apiKey
                true
            },
        )

        composeRule.onNodeWithText(string(R.string.chat_ui_model_status_configured)).assertExists()
        composeRule.onNodeWithText(string(R.string.chat_ui_model_api_key_keep)).assertExists()
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_SAVE).performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals("", savedApiKey) }
    }

    @Test
    fun clearIsAvailableForConfiguredModelAndCallsBack() {
        var cleared = false
        setScreen(
            modelConfig = CONFIGURED,
            onClear = { cleared = true },
        )

        composeRule
            .onNodeWithTag(ChatScreenTestTags.MODEL_CLEAR)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle { assertTrue(cleared) }
    }

    @Test
    fun saveAndClearButtonsAreAtLeast48DpTall() {
        setScreen(modelConfig = CONFIGURED)

        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_SAVE).performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.MODEL_CLEAR).performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    private fun setScreen(
        modelConfig: ModelConfigUi = ModelConfigUi(),
        onSave: (String, String, String) -> Boolean = { _, _, _ -> true },
        onClear: () -> Unit = {},
        onSaved: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                ModelSettingsScreen(
                    modelConfig = modelConfig,
                    onSave = onSave,
                    onClear = onClear,
                    onBack = {},
                    onSaved = onSaved,
                )
            }
        }
    }

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *args)

    private companion object {
        private val CONFIGURED =
            ModelConfigUi(
                baseUrl = "https://api.example.com/v1",
                model = "gpt-test",
                hasApiKey = true,
                isConfigured = true,
            )
    }
}
