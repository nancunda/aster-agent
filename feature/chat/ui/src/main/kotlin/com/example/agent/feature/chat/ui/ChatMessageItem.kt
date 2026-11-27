@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage

@Composable
internal fun ChatMessageItem(
    message: ChatMessage,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == MessageRole.USER
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.message(message.id)),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 320.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        ) {
            Text(
                text = stringResource(roleLabelRes(message.role)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Surface(
                color = bubbleColor(message.role),
                contentColor = bubbleContentColor(message.role),
                shape =
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp,
                    ),
                tonalElevation = 1.dp,
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun bubbleColor(role: MessageRole) =
    when (role) {
        MessageRole.USER -> MaterialTheme.colorScheme.primaryContainer
        MessageRole.ASSISTANT -> MaterialTheme.colorScheme.surfaceVariant
        MessageRole.TOOL -> MaterialTheme.colorScheme.tertiaryContainer
        MessageRole.SYSTEM -> MaterialTheme.colorScheme.secondaryContainer
    }

@Composable
private fun bubbleContentColor(role: MessageRole) =
    when (role) {
        MessageRole.USER -> MaterialTheme.colorScheme.onPrimaryContainer
        MessageRole.ASSISTANT -> MaterialTheme.colorScheme.onSurfaceVariant
        MessageRole.TOOL -> MaterialTheme.colorScheme.onTertiaryContainer
        MessageRole.SYSTEM -> MaterialTheme.colorScheme.onSecondaryContainer
    }

private fun roleLabelRes(role: MessageRole) =
    when (role) {
        MessageRole.USER -> R.string.chat_ui_role_user
        MessageRole.ASSISTANT -> R.string.chat_ui_role_assistant
        MessageRole.TOOL -> R.string.chat_ui_role_tool
        MessageRole.SYSTEM -> R.string.chat_ui_role_system
    }
