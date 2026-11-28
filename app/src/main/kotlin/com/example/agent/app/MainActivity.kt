package com.example.agent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.agent.adapter.llm.fake.FakeLlmGateway
import com.example.agent.adapter.llm.http.OpenAiCompatibleLlmGateway
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.RoomConversationRepository
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.LlmGateway
import com.example.agent.application.SendMessageUseCase
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.impl.ChatController
import com.example.agent.feature.chat.ui.AgentTheme
import com.example.agent.feature.chat.ui.ChatScreen
import com.example.agent.feature.tools.impl.DefaultToolRegistry
import com.example.agent.observability.noop.NoopTelemetry
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val telemetry = NoopTelemetry()
    private val time = SystemTimeProvider()

    private val database by lazy {
        AgentDatabase.create(applicationContext)
    }

    private val conversations by lazy {
        RoomConversationRepository(database.conversationDao())
    }

    private val tools = DefaultToolRegistry()
    private val ids = UuidIdGenerator()

    private val llm: LlmGateway by lazy {
        if (BuildConfig.LLM_BASE_URL.isBlank()) {
            if (BuildConfig.DEBUG) {
                FakeLlmGateway()
            } else {
                UnconfiguredLlmGateway()
            }
        } else {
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
            )
        }
    }

    private val chat by lazy {
        ChatController(
            sendMessage =
                SendMessageUseCase(
                    llm = llm,
                    conversations = conversations,
                    tools = tools,
                    telemetry = telemetry,
                    ids = ids,
                    time = time,
                ),
            executeTool =
                ExecuteToolUseCase(
                    tools = tools,
                    conversations = conversations,
                    telemetry = telemetry,
                    ids = ids,
                    time = time,
                ),
            conversations = conversations,
            scope = lifecycleScope,
            telemetry = telemetry,
            time = time,
            conversationId = ConversationId("default"),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            AgentTheme {
                val state by chat.state.collectAsStateWithLifecycle()
                ChatScreen(
                    state = state,
                    onSend = chat::send,
                    onCancel = chat::cancel,
                    onApproveToolCall = chat::approveToolCall,
                    onDenyToolCall = chat::denyToolCall,
                )
            }
        }
    }
}
