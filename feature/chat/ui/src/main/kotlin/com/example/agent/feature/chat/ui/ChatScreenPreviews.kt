@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
import com.example.agent.feature.chat.api.PendingToolCall

private const val PREVIEW_TIMESTAMP = 1_763_000_000_000L

private val previewConversation =
    listOf(
        ChatMessage(
            id = "preview-user-1",
            role = MessageRole.USER,
            content = "What time is it in Tokyo right now?",
            timestampMillis = PREVIEW_TIMESTAMP,
        ),
        ChatMessage(
            id = "preview-assistant-1",
            role = MessageRole.ASSISTANT,
            content = "Let me check the current time for you.",
            timestampMillis = PREVIEW_TIMESTAMP + 20_000L,
        ),
        ChatMessage(
            id = "preview-tool-1",
            role = MessageRole.TOOL,
            content = "{\"timezone\":\"Asia/Tokyo\",\"localTime\":\"2026-11-28T19:42:00+09:00\"}",
            timestampMillis = PREVIEW_TIMESTAMP + 35_000L,
        ),
        ChatMessage(
            id = "preview-assistant-2",
            role = MessageRole.ASSISTANT,
            content = "It is 7:42 PM in Tokyo. Anything else I can look up?",
            timestampMillis = PREVIEW_TIMESTAMP + 60_000L,
        ),
    )

@Preview(name = "Chat - empty", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatEmptyPreview() {
    PreviewTheme {
        ChatScreen(
            state = ChatUiState(),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Preview(name = "Chat - conversation", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatConversationPreview() {
    PreviewTheme {
        ChatScreen(
            state = ChatUiState(messages = previewConversation),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Preview(name = "Chat - streaming", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatStreamingPreview() {
    PreviewTheme {
        ChatScreen(
            state =
                ChatUiState(
                    messages =
                        previewConversation.dropLast(1) +
                            ChatMessage(
                                id = "preview-assistant-streaming",
                                role = MessageRole.ASSISTANT,
                                content = "Let me double-check the latest forecast for you",
                                timestampMillis = PREVIEW_TIMESTAMP + 120_000L,
                            ),
                    isStreaming = true,
                ),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Preview(name = "Chat - tool approval", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatToolApprovalPreview() {
    PreviewTheme {
        ChatScreen(
            state =
                ChatUiState(
                    messages =
                        previewConversation.take(2) +
                            ChatMessage(
                                id = "preview-user-approval",
                                role = MessageRole.USER,
                                content = "Block focus time tomorrow morning.",
                                timestampMillis = PREVIEW_TIMESTAMP + 90_000L,
                            ),
                    pendingToolCall =
                        PendingToolCall(
                            id = "preview-call-1",
                            name = "calendar.create_event",
                            argumentsJson =
                                """
                                {
                                  "title": "Focus time",
                                  "start": "2026-11-29T09:00:00+09:00",
                                  "durationMinutes": 90
                                }
                                """.trimIndent(),
                        ),
                ),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Preview(name = "Chat - tool running", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatToolRunningPreview() {
    PreviewTheme {
        ChatScreen(
            state =
                ChatUiState(
                    messages = previewConversation.take(2),
                    isToolRunning = true,
                ),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Preview(name = "Chat - dark", group = "Chat", showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ChatDarkPreview() {
    PreviewTheme(darkTheme = true) {
        ChatScreen(
            state =
                ChatUiState(
                    messages = previewConversation,
                    pendingToolCall =
                        PendingToolCall(
                            id = "preview-call-dark",
                            name = "calendar.create_event",
                            argumentsJson = "{\"title\":\"Focus time\"}",
                        ),
                ),
            onSend = {},
            onCancel = {},
            onApproveToolCall = {},
            onDenyToolCall = {},
        )
    }
}

@Composable
private fun PreviewTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    AgentTheme(darkTheme = darkTheme, content = content)
}
