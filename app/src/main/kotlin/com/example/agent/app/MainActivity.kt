package com.example.agent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.agent.adapter.llm.fake.FakeLlmGateway
import com.example.agent.adapter.llm.http.OpenAiCompatibleLlmGateway
import com.example.agent.adapter.llm.http.RetryingLlmGateway
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.RoomConversationRepository
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.LlmGateway
import com.example.agent.application.SendMessageUseCase
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.impl.ChatController
import com.example.agent.feature.chat.impl.ConversationListController
import com.example.agent.feature.chat.ui.AgentTheme
import com.example.agent.feature.chat.ui.ContentReportReason
import com.example.agent.feature.chat.ui.ContentReportUi
import com.example.agent.feature.tools.impl.DefaultToolRegistry
import com.example.agent.observability.noop.NoopTelemetry
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val telemetry = NoopTelemetry()
    private val time = SystemTimeProvider()
    private val contentReports by lazy { LocalContentReportStore(applicationContext) }
    private val preferences by lazy { getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE) }

    private var consentGranted by mutableStateOf(false)

    private val database by lazy {
        AgentDatabase.create(applicationContext)
    }

    private val conversations by lazy {
        RoomConversationRepository(database.conversationDao())
    }

    private val tools by lazy {
        val workspace = File(applicationContext.filesDir, "agent-workspace")
        workspace.mkdirs()
        DefaultToolRegistry(workspace)
    }
    private val ids = UuidIdGenerator()

    private val llm: LlmGateway by lazy {
        if (BuildConfig.LLM_BASE_URL.isBlank()) {
            if (BuildConfig.DEBUG) {
                FakeLlmGateway()
            } else {
                UnconfiguredLlmGateway()
            }
        } else {
            RetryingLlmGateway(
                OpenAiCompatibleLlmGateway(
                    baseUrl = BuildConfig.LLM_BASE_URL,
                    apiKey = BuildConfig.LLM_API_KEY,
                    model = BuildConfig.LLM_MODEL,
                    client =
                        OkHttpClient
                            .Builder()
                            .connectTimeout(30, TimeUnit.SECONDS)
                            .readTimeout(60, TimeUnit.SECONDS)
                            .callTimeout(5, TimeUnit.MINUTES)
                            .build(),
                ),
            )
        }
    }

    private val sendMessage by lazy {
        SendMessageUseCase(
            llm = llm,
            conversations = conversations,
            tools = tools,
            telemetry = telemetry,
            ids = ids,
            time = time,
        )
    }

    private val executeTool by lazy {
        ExecuteToolUseCase(
            tools = tools,
            conversations = conversations,
            telemetry = telemetry,
            ids = ids,
            time = time,
        )
    }

    private val conversationList by lazy {
        ConversationListController(conversations, lifecycleScope)
    }

    private val chatFeatures by lazy {
        ControllerChatFeatureProvider { conversationId ->
            ChatController(
                sendMessage = sendMessage,
                executeTool = executeTool,
                conversations = conversations,
                scope = lifecycleScope,
                telemetry = telemetry,
                time = time,
                conversationId = ConversationId(conversationId),
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        consentGranted = preferences.getBoolean(KEY_PRIVACY_CONSENT, false)

        setContent {
            AgentTheme {
                AgentApp(
                    conversationList = conversationList,
                    chatFeatures = chatFeatures,
                    newConversationId = ids::next,
                    onDeleteConversation = { id ->
                        conversationList.delete(id)
                        chatFeatures.release(id)
                    },
                    onClearAllConversations = {
                        lifecycleScope.launch {
                            chatFeatures.clear()
                            conversations.clearAll()
                        }
                    },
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
                    modelName = BuildConfig.LLM_MODEL,
                    toolCount = tools.tools().size,
                    consentGranted = consentGranted,
                    onAcceptConsent = {
                        preferences.edit().putBoolean(KEY_PRIVACY_CONSENT, true).apply()
                        consentGranted = true
                    },
                )
            }
        }
    }

    private companion object {
        private const val PREFERENCES_NAME = "agent_preferences"
        private const val KEY_PRIVACY_CONSENT = "privacy_consent_v1"
    }
}
