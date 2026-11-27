@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState

private val previewMessages =
    listOf(
        ChatMessage(
            id = "preview-user-1",
            role = MessageRole.USER,
            content = "What is the weather like in Tokyo today?",
        ),
        ChatMessage(
            id = "preview-assistant-1",
            role = MessageRole.ASSISTANT,
            content = "It is 22°C and partly cloudy. A light jacket should be enough.",
        ),
    )

@Preview(name = "Chat - conversation", showBackground = true, widthDp = 400, heightDp = 720)
@Composable
private fun ChatScreenPreview() {
    PreviewTheme {
        ChatScreen(
            state = ChatUiState(messages = previewMessages),
            onSend = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Chat - streaming", showBackground = true, widthDp = 400, heightDp = 720)
@Composable
private fun ChatScreenStreamingPreview() {
    PreviewTheme {
        ChatScreen(
            state =
                ChatUiState(
                    messages =
                        previewMessages +
                            ChatMessage(
                                id = "preview-assistant-streaming",
                                role = MessageRole.ASSISTANT,
                                content = "Let me check the latest forecast for you",
                            ),
                    isStreaming = true,
                ),
            onSend = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Chat - error", showBackground = true, widthDp = 400, heightDp = 720)
@Composable
private fun ChatScreenErrorPreview() {
    PreviewTheme {
        ChatScreen(
            state =
                ChatUiState(
                    messages = previewMessages,
                    error = "The model request timed out. Please try again.",
                ),
            onSend = {},
            onCancel = {},
        )
    }
}

@Preview(
    name = "Chat - dark",
    showBackground = true,
    widthDp = 400,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChatScreenDarkPreview() {
    PreviewTheme {
        ChatScreen(
            state = ChatUiState(messages = previewMessages),
            onSend = {},
            onCancel = {},
        )
    }
}

@Composable
private fun PreviewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
