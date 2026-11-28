package com.example.agent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.agent.feature.chat.ui.AgentTheme
import com.example.agent.feature.chat.ui.ContentReportReason
import com.example.agent.feature.chat.ui.ContentReportUi

class MainActivity : ComponentActivity() {
    private val contentReports by lazy { LocalContentReportStore(applicationContext) }
    private val preferences by lazy { getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE) }

    private var consentGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val viewModel =
            ViewModelProvider(this, AgentViewModel.Factory(application))[AgentViewModel::class.java]
        consentGranted = preferences.getBoolean(KEY_PRIVACY_CONSENT, false)

        setContent {
            val modelConfig by viewModel.modelConfig.collectAsStateWithLifecycle()
            val modelName by viewModel.modelName.collectAsStateWithLifecycle()
            AgentTheme {
                AgentApp(
                    conversationList = viewModel.conversationList,
                    chatFeatures = viewModel.chatFeatures,
                    newConversationId = viewModel::newConversationId,
                    onDeleteConversation = viewModel::onDeleteConversation,
                    onClearAllConversations = viewModel::onClearAllConversations,
                    onReportMessage = { message, reason, note ->
                        contentReports.record(
                            messageId = message.id,
                            content = message.content,
                            reason = reason.name,
                            note = note,
                        )
                    },
                    onLoadReports = {
                        contentReports.read().map { report ->
                            ContentReportUi(
                                reason =
                                    runCatching {
                                        ContentReportReason.valueOf(report.reason)
                                    }.getOrDefault(ContentReportReason.OTHER),
                                reportedAtMillis = report.reportedAtMillis,
                                excerpt = report.excerpt,
                            )
                        }
                    },
                    appVersion = BuildConfig.VERSION_NAME,
                    modelName = modelName,
                    toolCount = viewModel.toolCount,
                    consentGranted = consentGranted,
                    onAcceptConsent = {
                        preferences.edit().putBoolean(KEY_PRIVACY_CONSENT, true).apply()
                        consentGranted = true
                    },
                    modelConfig = modelConfig,
                    onSaveModelConfig = viewModel::saveModelConfig,
                    onClearModelConfig = viewModel::clearModelConfig,
                )
            }
        }
    }

    private companion object {
        private const val PREFERENCES_NAME = "agent_preferences"
        private const val KEY_PRIVACY_CONSENT = "privacy_consent_v1"
    }
}
