package com.example.agent.feature.chat.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReportsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyReportsShowEmptyStateAndBackReportsBack() {
        var back = false
        setReportsContent(reports = emptyList(), onBack = { back = true })

        composeRule.onNodeWithTag(ChatScreenTestTags.REPORTS_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTestTags.BACK).performClick()

        composeRule.runOnIdle { assertTrue(back) }
    }

    @Test
    fun reportsShowReasonAndExcerptForEveryEntry() {
        setReportsContent(
            reports =
                listOf(
                    ContentReportUi(
                        reason = ContentReportReason.HARMFUL,
                        reportedAtMillis = 0L,
                        excerpt = "First reported excerpt",
                    ),
                    ContentReportUi(
                        reason = ContentReportReason.HATE,
                        reportedAtMillis = 0L,
                        excerpt = "Second reported excerpt",
                    ),
                ),
        )

        composeRule.onNodeWithTag(ChatScreenTestTags.REPORTS_LIST).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_report_reason_harmful)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.chat_ui_report_reason_hate)).assertIsDisplayed()
        composeRule.onNodeWithText("First reported excerpt").assertIsDisplayed()
        composeRule.onNodeWithText("Second reported excerpt").assertIsDisplayed()
    }

    private fun string(resId: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)

    private fun setReportsContent(
        reports: List<ContentReportUi>,
        onBack: () -> Unit = {},
    ) {
        composeRule.setContent {
            AgentTheme {
                ReportsScreen(
                    reports = reports,
                    onBack = onBack,
                )
            }
        }
    }
}
