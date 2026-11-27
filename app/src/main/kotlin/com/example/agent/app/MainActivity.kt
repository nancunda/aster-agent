package com.example.agent.app

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.example.agent.adapter.llm.FakeLlmGateway
import com.example.agent.adapter.storage.InMemoryConversationRepository
import com.example.agent.application.SendMessageUseCase
import com.example.agent.domain.ConversationId
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.impl.ChatController
import com.example.agent.feature.tools.impl.EmptyToolRegistry
import com.example.agent.observability.noop.NoopTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val telemetry = NoopTelemetry()
    private val time = SystemTimeProvider()
    private val chat =
        ChatController(
            sendMessage =
                SendMessageUseCase(
                    llm = FakeLlmGateway(),
                    conversations = InMemoryConversationRepository(),
                    telemetry = telemetry,
                    ids = UuidIdGenerator(),
                    time = time,
                ),
            scope = scope,
            telemetry = telemetry,
            time = time,
            conversationId = ConversationId("default"),
        )

    private lateinit var messagesView: TextView
    private lateinit var statusView: TextView
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val toolCount = EmptyToolRegistry().availableTools().size
        messagesView =
            TextView(this).apply {
                textSize = 16f
                setPadding(24, 24, 24, 24)
            }
        statusView =
            TextView(this).apply {
                text = "tools=$toolCount"
                setPadding(24, 0, 24, 8)
            }
        input =
            EditText(this).apply {
                hint = "Ask the agent..."
            }
        val send =
            Button(this).apply {
                text = "Send"
                setOnClickListener {
                    chat.send(input.text.toString())
                    input.setText("")
                }
            }
        val cancel =
            Button(this).apply {
                text = "Cancel"
                setOnClickListener { chat.cancel() }
            }

        val buttons =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                addView(send)
                addView(cancel)
            }

        val root =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(statusView)
                addView(
                    messagesView,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1f,
                    ),
                )
                addView(input)
                addView(buttons)
            }

        setContentView(root)

        scope.launch {
            chat.state.collect(::render)
        }
    }

    private fun render(state: ChatUiState) {
        messagesView.text =
            state.messages.joinToString("\n\n") { message ->
                "${message.role}: ${message.content}"
            }
        statusView.text =
            buildString {
                append("tools=")
                append(EmptyToolRegistry().availableTools().size)
                if (state.isStreaming) {
                    append(" | streaming")
                }
                state.error?.let {
                    append(" | error=")
                    append(it)
                }
            }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
