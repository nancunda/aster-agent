package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.feature.chat.api.ConversationListUiState
import com.example.agent.feature.chat.api.ConversationSummaryUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ConversationListScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateShowsBothEntryPointsAndStartsConversation() {
        var newConversations = 0
        setListContent(
            state = ConversationListUiState(isLoading = false),
            onNewConversation = { newConversations++ },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_EMPTY_START).assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_EMPTY_START).performClick()
        composeRule.runOnIdle { assertEquals(1, newConversations) }

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
        composeRule.runOnIdle { assertEquals(2, newConversations) }
    }

    @Test
    fun conversationCardsShowSummaryAndOpenTheSelectedConversation() {
        var openedId: String? = null
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
            onOpenConversation = { openedId = it },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertIsDisplayed()
        composeRule.onNodeWithText("Trip planning").assertIsDisplayed()
        composeRule.onNodeWithText("Pack for the weekend").assertIsDisplayed()
        composeRule.onNodeWithText("Groceries").assertIsDisplayed()
        composeRule.onNodeWithText("Milk and eggs").assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).performClick()

        composeRule.runOnIdle { assertEquals("c2", openedId) }
    }

    @Test
    fun deletingAConversationRequiresConfirmation() {
        var deletedId: String? = null
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
            onDeleteConversation = { deletedId = it },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.conversationMenu("c1")).performClick()
        composeRule.onNodeWithText(string(R.string.chat_ui_delete_conversation)).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_DELETE_CONFIRM).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertEquals("c1", deletedId) }
    }

    @Test
    fun settingsActionOpensSettings() {
        var settingsOpened = false
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
            onOpenSettings = { settingsOpened = true },
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()

        composeRule.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun searchFiltersByTitleAndPreviewIgnoringCase() {
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).performTextInput("TRIP")

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertDoesNotExist()

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_CLEAR).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).performTextInput("milk")

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertDoesNotExist()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertIsDisplayed()
    }

    @Test
    fun clearingSearchRestoresFullListAndSearchCanBeClosed() {
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).performTextInput("trip")
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertDoesNotExist()

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_CLEAR).performClick()

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).performClick()

        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertIsDisplayed()
    }

    @Test
    fun searchShowsEmptyStateWhenNothingMatches() {
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).performTextInput("zzz")

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_search_empty, "zzz")).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c1")).assertDoesNotExist()
        composeRule.onNodeWithTag(ChatScreenTestTags.conversation("c2")).assertDoesNotExist()
    }

    @Test
    fun homeActionsMeetMinimumTouchTargets() {
        setListContent(
            state = ConversationListUiState(isLoading = false, conversations = conversations()),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).assertHeightIsAtLeast(48.dp)
        composeRule
            .onNodeWithTag(ChatScreenTestTags.conversationMenu("c1"))
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH).performClick()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_INPUT).performTextInput("x")
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SEARCH_CLEAR).assertHeightIsAtLeast(48.dp)
    }

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *args)

    private fun conversations(): List<ConversationSummaryUi> =
        listOf(
            ConversationSummaryUi(
                id = "c1",
                title = "Trip planning",
                preview = "Pack for the weekend",
                updatedAtMillis = 0L,
            ),
            ConversationSummaryUi(
                id = "c2",
                title = "Groceries",
                preview = "Milk and eggs",
                updatedAtMillis = 0L,
            ),
        )

    private fun setListContent(
        state: ConversationListUiState,
        onNewConversation: () -> Unit = {},
        onOpenConversation: (String) -> Unit = {},
        onDeleteConversation: (String) -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                ConversationListScreen(
                    state = state,
                    onNewConversation = onNewConversation,
                    onOpenConversation = onOpenConversation,
                    onDeleteConversation = onDeleteConversation,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }
}
