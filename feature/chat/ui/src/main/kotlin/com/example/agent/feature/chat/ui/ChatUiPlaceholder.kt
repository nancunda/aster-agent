package com.example.agent.feature.chat.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

internal object ChatUiPlaceholder {
    val nameResId: Int = R.string.chat_ui_placeholder
}

@Composable
internal fun chatUiPlaceholderContent() {
    Text(text = "Chat")
}
