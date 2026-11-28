package com.example.agent.app

import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.agent.feature.chat.api.ChatFeature
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A configuration change must keep the application-level composition root and every cached chat
 * controller alive, otherwise an in-flight stream or a queued tool approval is lost.
 */
@RunWith(AndroidJUnit4::class)
class AgentViewModelRetentionTest {
    @Test
    fun viewModelAndChatControllerSurviveRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var viewModel: AgentViewModel? = null
            var chatFeature: ChatFeature? = null

            scenario.onActivity { activity ->
                viewModel = ViewModelProvider(activity)[AgentViewModel::class.java]
                chatFeature = viewModel.orFail().chatFeatures.get(RETENTION_CONVERSATION_ID)
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                val recreatedViewModel = ViewModelProvider(activity)[AgentViewModel::class.java]
                assertSame(viewModel, recreatedViewModel)
                assertSame(
                    chatFeature,
                    recreatedViewModel.chatFeatures.get(RETENTION_CONVERSATION_ID),
                )
            }
        }
    }

    private fun AgentViewModel?.orFail(): AgentViewModel =
        requireNotNull(this) { "AgentViewModel was not created by MainActivity" }

    private companion object {
        private const val RETENTION_CONVERSATION_ID = "retention-test"
    }
}
