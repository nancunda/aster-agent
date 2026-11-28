package com.example.agent.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.agent.adapter.llm.fake.FakeLlmGateway
import com.example.agent.adapter.llm.http.OpenAiCompatibleLlmGateway
import com.example.agent.adapter.llm.http.RetryingLlmGateway
import com.example.agent.adapter.storage.room.AgentDatabase
import com.example.agent.adapter.storage.room.RoomConversationRepository
import com.example.agent.application.ExecuteToolUseCase
import com.example.agent.application.LlmGateway
import com.example.agent.application.SendMessageUseCase
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.api.ConversationListFeature
import com.example.agent.feature.chat.impl.ChatController
import com.example.agent.feature.chat.impl.ConversationListController
import com.example.agent.feature.tools.impl.DefaultToolRegistry
import com.example.agent.observability.noop.NoopTelemetry
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Application-level composition root owned by the activity's [androidx.lifecycle.ViewModelStore].
 *
 * Controllers and use cases live here so an activity recreation (for example a rotation) keeps
 * streaming responses, running tools and queued tool approvals alive. The activity only observes
 * the exposed features and handles window-level concerns.
 */
class AgentViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val database = AgentDatabase.create(application)
    private val conversations = RoomConversationRepository(database.conversationDao())
    private val tools =
        DefaultToolRegistry(
            File(application.filesDir, WORKSPACE_DIRECTORY).apply { mkdirs() },
        )
    private val telemetry = NoopTelemetry()
    private val time = SystemTimeProvider()
    private val ids = UuidIdGenerator()
    private val llm: LlmGateway = createLlmGateway()

    private val sendMessage =
        SendMessageUseCase(
            llm = llm,
            conversations = conversations,
            tools = tools,
            telemetry = telemetry,
            ids = ids,
            time = time,
        )

    private val executeTool =
        ExecuteToolUseCase(
            tools = tools,
            conversations = conversations,
            telemetry = telemetry,
            ids = ids,
            time = time,
        )

    val conversationList: ConversationListFeature =
        ConversationListController(conversations, viewModelScope)

    val chatFeatures: ControllerChatFeatureProvider =
        ControllerChatFeatureProvider { conversationId ->
            ChatController(
                sendMessage = sendMessage,
                executeTool = executeTool,
                conversations = conversations,
                scope = viewModelScope,
                telemetry = telemetry,
                time = time,
                conversationId = ConversationId(conversationId),
            )
        }

    val toolCount: Int = tools.tools().size

    fun newConversationId(): String = ids.next()

    fun onDeleteConversation(conversationId: String) {
        conversationList.delete(conversationId)
        chatFeatures.release(conversationId)
    }

    fun onClearAllConversations() {
        viewModelScope.launch {
            chatFeatures.clear()
            conversations.clearAll()
        }
    }

    override fun onCleared() {
        database.close()
        super.onCleared()
    }

    private fun createLlmGateway(): LlmGateway =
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

    class Factory(
        private val application: Application,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(AgentViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            @Suppress("UNCHECKED_CAST")
            return AgentViewModel(application) as T
        }
    }

    private companion object {
        private const val WORKSPACE_DIRECTORY = "agent-workspace"
    }
}
