@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Single chat row. User and assistant messages get asymmetric bubbles, tool messages
 * become a compact result card, and system messages render as a centered note.
 */
@Composable
internal fun ChatMessageItem(
    message: ChatMessage,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
    onReport: (ChatMessage) -> Unit = {},
) {
    when (message.role) {
        MessageRole.USER,
        MessageRole.ASSISTANT,
        ->
            ChatBubbleMessage(
                message = message,
                isStreaming = isStreaming,
                onReport = onReport,
                modifier = modifier,
            )

        MessageRole.TOOL -> ToolResultMessage(message = message, modifier = modifier)
        MessageRole.SYSTEM -> SystemMessage(message = message, modifier = modifier)
    }
}

@Composable
private fun ChatBubbleMessage(
    message: ChatMessage,
    isStreaming: Boolean,
    onReport: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isUser = message.role == MessageRole.USER
    val bubbleColor = if (isUser) colors.primaryContainer else colors.surfaceVariant
    val contentColor = if (isUser) colors.onPrimaryContainer else colors.onSurface
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.message(message.id)),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isUser) {
            AgentAvatar(size = 30.dp)
            Spacer(modifier = Modifier.size(8.dp))
        }
        Column(
            modifier = Modifier.widthIn(max = 336.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        ) {
            MessageMeta(
                role = message.role,
                timestampMillis = message.timestampMillis,
                isUser = isUser,
                trailing = {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .testTag(ChatScreenTestTags.messageMenu(message.id)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.chat_ui_more),
                                modifier = Modifier.size(16.dp),
                                tint = colors.outline,
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_ui_copy)) },
                                onClick = {
                                    copyMessage(context, message.content)
                                    menuExpanded = false
                                },
                            )
                            if (!isUser) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_ui_report)) },
                                    onClick = {
                                        menuExpanded = false
                                        onReport(message)
                                    },
                                )
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.size(4.dp))
            Surface(
                modifier = Modifier.animateContentSize(),
                color = bubbleColor,
                contentColor = contentColor,
                shape = bubbleShape(isUser = isUser),
                border =
                    if (isUser) {
                        null
                    } else {
                        BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
                    },
                tonalElevation = 0.dp,
            ) {
                if (isStreaming) {
                    StreamingMessageBody(content = message.content)
                } else if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                } else {
                    MarkdownText(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageMeta(
    role: MessageRole,
    timestampMillis: Long,
    isUser: Boolean,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val time = formatMessageTime(timestampMillis)
    Row(
        modifier = Modifier.padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(roleLabelRes(role)),
            style = MaterialTheme.typography.labelSmall,
            color = if (isUser) colors.onSurfaceVariant else colors.primary,
        )
        if (time != null) {
            Box(
                modifier =
                    Modifier
                        .size(3.dp)
                        .background(color = colors.outline, shape = CircleShape),
            )
            Text(
                text = time,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        trailing()
    }
}

@Composable
private fun StreamingMessageBody(content: String) {
    val colors = MaterialTheme.colorScheme
    if (content.isBlank()) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            TypingDots()
        }
    } else {
        val transition = rememberInfiniteTransition(label = "streaming-cursor")
        val cursorAlpha by
            transition.animateFloat(
                initialValue = 1f,
                targetValue = 0.15f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 620, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "streaming-cursor-alpha",
            )
        val cursorColor = colors.primary
        Text(
            text =
                buildAnnotatedString {
                    append(content)
                    withStyle(SpanStyle(color = cursorColor.copy(alpha = cursorAlpha))) {
                        append(" ▍")
                    }
                },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TypingDots(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "typing-dots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val alpha by
                transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(index * 130),
                        ),
                    label = "typing-dot-$index",
                )
            Box(
                modifier =
                    Modifier
                        .size(6.dp)
                        .background(color = colors.primary.copy(alpha = alpha), shape = CircleShape),
            )
        }
    }
}

/** Placeholder assistant row shown while the host waits for the first token. */
@Composable
internal fun ChatTypingRow(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        AgentAvatar(size = 30.dp)
        Spacer(modifier = Modifier.size(8.dp))
        Column(modifier = Modifier.widthIn(max = 336.dp)) {
            Text(
                text = stringResource(R.string.chat_ui_role_assistant),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.size(4.dp))
            Surface(
                color = colors.surfaceVariant,
                contentColor = colors.onSurface,
                shape =
                    RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 20.dp,
                    ),
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    TypingDots()
                }
            }
        }
    }
}

@Composable
private fun ToolResultMessage(
    message: ChatMessage,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val time = formatMessageTime(message.timestampMillis)
    val context = LocalContext.current
    val copyLabel = stringResource(R.string.chat_ui_tool_copy_result)
    var expanded by rememberSaveable(message.id) { mutableStateOf(false) }
    val canExpand = remember(message.content) { isLongToolResult(message.content) }
    val showExpanded = expanded && canExpand
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.message(message.id)),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            modifier =
                Modifier
                    .widthIn(max = 360.dp)
                    .animateContentSize(),
            color = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, colors.outlineVariant),
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(22.dp)
                                .background(color = colors.tertiaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = colors.onTertiaryContainer,
                        )
                    }
                    Text(
                        text = stringResource(R.string.chat_ui_tool_result),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (time != null) {
                        Text(
                            text = time,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.size(8.dp))
                Surface(
                    color = colors.surfaceContainerHighest,
                    contentColor = colors.onSurfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = message.content,
                        style =
                            MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        maxLines =
                            if (showExpanded) {
                                Int.MAX_VALUE
                            } else {
                                TOOL_RESULT_PREVIEW_MAX_LINES
                            },
                        overflow = if (showExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.size(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canExpand) {
                        val toggleRes =
                            if (showExpanded) {
                                R.string.chat_ui_tool_show_less
                            } else {
                                R.string.chat_ui_tool_show_more
                            }
                        val toggleLabel = stringResource(toggleRes)
                        TextButton(
                            onClick = { expanded = !expanded },
                            modifier =
                                Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag(ChatScreenTestTags.TOOL_EXPAND)
                                    .semantics { contentDescription = toggleLabel },
                        ) {
                            Text(text = toggleLabel)
                        }
                    }
                    TextButton(
                        onClick = {
                            copyMessage(
                                context = context,
                                text = message.content,
                                toastRes = R.string.chat_ui_tool_copied,
                            )
                        },
                        modifier =
                            Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag(ChatScreenTestTags.TOOL_COPY)
                                .semantics { contentDescription = copyLabel },
                    ) {
                        Text(text = stringResource(R.string.chat_ui_copy))
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemMessage(
    message: ChatMessage,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val time = formatMessageTime(message.timestampMillis)
    val roleLabel = stringResource(R.string.chat_ui_role_system)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.message(message.id)),
        horizontalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 340.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (time != null) "$roleLabel · $time" else roleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.size(4.dp))
            Surface(
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun bubbleShape(isUser: Boolean): RoundedCornerShape =
    if (isUser) {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = 20.dp,
            bottomEnd = 6.dp,
        )
    } else {
        RoundedCornerShape(
            topStart = 6.dp,
            topEnd = 20.dp,
            bottomStart = 20.dp,
            bottomEnd = 20.dp,
        )
    }

private fun roleLabelRes(role: MessageRole) =
    when (role) {
        MessageRole.USER -> R.string.chat_ui_role_user
        MessageRole.ASSISTANT -> R.string.chat_ui_role_assistant
        MessageRole.TOOL -> R.string.chat_ui_role_tool
        MessageRole.SYSTEM -> R.string.chat_ui_role_system
    }

private val messageTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatMessageTime(timestampMillis: Long): String? {
    if (timestampMillis <= 0L) return null
    return runCatching {
        Instant
            .ofEpochMilli(timestampMillis)
            .atZone(ZoneId.systemDefault())
            .format(messageTimeFormatter)
    }.getOrNull()
}

private fun copyMessage(
    context: Context,
    text: String,
    toastRes: Int = R.string.chat_ui_copied,
) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("message", text))
    Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
}

private const val TOOL_RESULT_PREVIEW_MAX_LINES = 8
private const val TOOL_RESULT_EXPAND_CHAR_THRESHOLD = 320
private const val TOOL_RESULT_EXPAND_LINE_THRESHOLD = 6

private fun isLongToolResult(content: String): Boolean =
    content.length > TOOL_RESULT_EXPAND_CHAR_THRESHOLD ||
        content.count { character -> character == '\n' } + 1 > TOOL_RESULT_EXPAND_LINE_THRESHOLD
