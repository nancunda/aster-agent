package com.example.agent.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.RoomConversationRepository
import com.example.agent.domain.ConversationId
import com.example.agent.domain.Message
import com.example.agent.domain.MessageId
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.ui.ChatScreenTestTags
import com.example.agent.feature.chat.ui.R
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AppNavigationInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var database: AgentDatabase
    private lateinit var conversations: RoomConversationRepository

    @Before
    fun setUp() {
        database = AgentDatabase.create(targetContext)
        conversations = RoomConversationRepository(database.conversationDao())
        runBlocking { conversations.clearAll() }
        waitForTag(ChatScreenTestTags.HOME_NEW)
        acceptConsentIfNeeded()
    }

    @After
    fun tearDown() {
        // This is the test-owned connection; the connection used by MainActivity stays open.
        if (::database.isInitialized) {
            database.close()
        }
    }

    @Test
    fun homeShowsPrimaryActionsAfterConsent() {
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).assertExists()
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).assertExists()
    }

    @Test
    fun navigatesSettingsPrivacyAndAbout() {
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()
        waitForTag(ChatScreenTestTags.SETTINGS_PRIVACY)

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_PRIVACY).performClick()
        waitForTag(ChatScreenTestTags.PRIVACY_OPEN_HOSTED)
        clickHostedPolicyWhileStayingInApp()

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        waitForTag(ChatScreenTestTags.SETTINGS_ABOUT)

        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_ABOUT).performScrollTo().performClick()
        val versionText = string(R.string.chat_ui_about_version, BuildConfig.VERSION_NAME)
        waitForText(versionText)
        composeRule.onNodeWithText(versionText).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_settings_model)).assertExists()
        composeRule.onNodeWithText(BuildConfig.LLM_MODEL).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        waitForTag(ChatScreenTestTags.SETTINGS_ABOUT)

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        waitForTag(ChatScreenTestTags.HOME_NEW)
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).assertExists()
    }

    @Test
    fun newConversationOpensChatAndBackReturnsHome() {
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_NEW).performClick()
        waitForTag(ChatScreenTestTags.INPUT)

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        waitForTag(ChatScreenTestTags.HOME_NEW)
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).assertExists()
    }

    @Test
    fun deletesConversationFromHome() {
        val conversationId = UUID.randomUUID().toString()
        seedConversation(conversationId, "Navigation delete test", "Delete this conversation")
        reloadActivityForSeededData()
        waitForTag(ChatScreenTestTags.conversation(conversationId))

        composeRule.onNodeWithTag(ChatScreenTestTags.conversationMenu(conversationId)).performClick()
        waitForText(string(R.string.chat_ui_delete_conversation))
        composeRule.onNodeWithText(string(R.string.chat_ui_delete_conversation)).performClick()
        waitForTag(ChatScreenTestTags.HOME_DELETE_CONFIRM)

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_DELETE_CONFIRM).performClick()
        waitForTagGone(ChatScreenTestTags.conversation(conversationId))
    }

    @Test
    fun clearAllRemovesEveryConversation() {
        val firstId = UUID.randomUUID().toString()
        val secondId = UUID.randomUUID().toString()
        seedConversation(firstId, "Navigation clear test one", "First seeded conversation")
        seedConversation(secondId, "Navigation clear test two", "Second seeded conversation")
        reloadActivityForSeededData()
        waitForTag(ChatScreenTestTags.conversation(firstId))
        waitForTag(ChatScreenTestTags.conversation(secondId))

        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_SETTINGS).performClick()
        waitForTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL)
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL).performScrollTo().performClick()
        waitForTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL_CONFIRM)
        composeRule.onNodeWithTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL_CONFIRM).performClick()

        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()
        waitForTag(ChatScreenTestTags.HOME_NEW)
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule
                .onAllNodesWithTag(ChatScreenTestTags.HOME_EMPTY_START)
                .fetchSemanticsNodes()
                .isNotEmpty() ||
                composeRule
                    .onAllNodesWithTag(ChatScreenTestTags.HOME_LIST)
                    .fetchSemanticsNodes()
                    .isEmpty()
        }
        composeRule.onNodeWithTag(ChatScreenTestTags.HOME_EMPTY_START).assertExists()
    }

    private fun seedConversation(
        id: String,
        title: String,
        message: String,
    ) {
        runBlocking {
            val conversationId = ConversationId(id)
            conversations.append(
                id = conversationId,
                message =
                    Message(
                        id = MessageId("$id-message"),
                        role = MessageRole.USER,
                        content = message,
                    ),
            )
            conversations.ensureTitle(conversationId, title)
        }
    }

    /**
     * The app and this test use separate Room connections, so a write from the test does not
     * invalidate the list flow owned by the running activity. ViewModel retention deliberately
     * keeps that flow alive across activity recreation, so clear the store first to simulate a
     * process-level reload and make the new activity re-read the seeded rows.
     */
    private fun reloadActivityForSeededData() {
        composeRule.activity.runOnUiThread {
            composeRule.activity.viewModelStore.clear()
        }
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        waitForTag(ChatScreenTestTags.HOME_NEW)
        acceptConsentIfNeeded()
    }

    private fun clickHostedPolicyWhileStayingInApp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Intercept the browser launch so the test can continue on the privacy screen. The
        // callback still runs, so this exercises the button without leaving the app.
        val monitor =
            object : Instrumentation.ActivityMonitor() {
                override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? =
                    if (intent.action == Intent.ACTION_VIEW) {
                        Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                    } else {
                        null
                    }
            }
        instrumentation.addMonitor(monitor)
        try {
            composeRule
                .onNodeWithTag(ChatScreenTestTags.PRIVACY_OPEN_HOSTED)
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
        } finally {
            instrumentation.removeMonitor(monitor)
        }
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

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTagGone(tag: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = targetContext.getString(resId, *args)

    private val targetContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS = 10_000L
    }
}
