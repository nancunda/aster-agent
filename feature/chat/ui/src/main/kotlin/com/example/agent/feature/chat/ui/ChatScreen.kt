@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatUiState
import kotlinx.coroutines.launch

private const val AGENT_TOOL_COUNT = 4

/**
 * Stateless agent chat surface.
 *
 * The screen renders [ChatUiState] and forwards every user intent through the
 * callbacks; it never collects a state flow itself. Wrap it in [AgentTheme] to get
 * the brand palette, type ramp, and shape scale used by the previews.
 */
@Composable
public fun ChatScreen(
    state: ChatUiState,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onApproveToolCall: () -> Unit,
    onDenyToolCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }

    val isBusy = state.isStreaming || state.isToolRunning || state.pendingToolCall != null
    val canSend = input.isNotBlank() && !isBusy
    val sendInput = {
        val text = input.trim()
        if (text.isNotEmpty() && !isBusy) {
            onSend(text)
            input = ""
        }
    }

    val lastMessage = state.messages.lastOrNull()
    val lastContentLength = lastMessage?.content?.length ?: 0
    var previousMessageCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.messages.size, lastContentLength) {
        val count = state.messages.size
        if (count == 0) {
            previousMessageCount = 0
            return@LaunchedEffect
        }
        val hasNewMessage = count > previousMessageCount
        previousMessageCount = count
        val shouldFollow = hasNewMessage || !listState.canScrollForward
        if (shouldFollow) {
            if (hasNewMessage) {
                listState.animateScrollToItem(count - 1)
            } else {
                listState.scrollToItem(count - 1)
            }
        }
    }

    val canScrollForward by remember { derivedStateOf { listState.canScrollForward } }
    val showScrollToBottom = state.messages.isNotEmpty() && canScrollForward
    val error = state.error

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .imePadding(),
        ) {
            AgentHeader(state = state)

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                if (state.messages.isEmpty()) {
                    ChatEmptyState(
                        suggestionsEnabled = !isBusy,
                        onSend = onSend,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ChatMessageList(
                        state = state,
                        listState = listState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (showScrollToBottom) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                if (state.messages.isNotEmpty()) {
                                    listState.animateScrollToItem(state.messages.lastIndex)
                                }
                            }
                        },
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .testTag(ChatScreenTestTags.SCROLL_TO_BOTTOM),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.chat_ui_scroll_to_bottom),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = error != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                error?.let {
                    ChatErrorBanner(
                        error = it,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }

            val pendingToolCall = state.pendingToolCall
            AnimatedVisibility(
                visible = pendingToolCall != null || state.isToolRunning,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    if (pendingToolCall != null) {
                        ToolApprovalCard(
                            pendingToolCall = pendingToolCall,
                            isToolRunning = state.isToolRunning,
                            onApprove = onApproveToolCall,
                            onDeny = onDenyToolCall,
                        )
                    } else if (state.isToolRunning) {
                        ToolRunningCard()
                    }
                }
            }

            AnimatedVisibility(
                visible = state.isStreaming,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                ChatStreamingBar(
                    onCancel = onCancel,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            ChatComposer(
                value = input,
                onValueChange = { input = it },
                canSend = canSend,
                onSend = sendInput,
            )
        }
    }
}

@Composable
private fun AgentHeader(
    state: ChatUiState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val status = describeStatus(state = state)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentAvatar(size = 44.dp)
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chat_ui_agent_name),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.size(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_ui_agent_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                        ToolCountChip()
                    }
                }
                Spacer(modifier = Modifier.size(8.dp))
                AgentStatusPill(style = status)
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun ToolCountChip(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant,
        shape = CircleShape,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text =
                    pluralStringResource(
                        R.plurals.chat_ui_tool_count,
                        AGENT_TOOL_COUNT,
                        AGENT_TOOL_COUNT,
                    ),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun AgentStatusPill(
    style: AgentStatusStyle,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor =
        when (style) {
            AgentStatusStyle.ONLINE -> colors.secondaryContainer
            AgentStatusStyle.THINKING -> colors.primaryContainer
            AgentStatusStyle.APPROVAL -> colors.tertiaryContainer
            AgentStatusStyle.RUNNING -> colors.surfaceContainerHigh
        }
    val contentColor =
        when (style) {
            AgentStatusStyle.ONLINE -> colors.onSecondaryContainer
            AgentStatusStyle.THINKING -> colors.onPrimaryContainer
            AgentStatusStyle.APPROVAL -> colors.onTertiaryContainer
            AgentStatusStyle.RUNNING -> colors.onSurface
        }
    val dotColor =
        when (style) {
            AgentStatusStyle.ONLINE -> colors.secondary
            AgentStatusStyle.THINKING -> colors.primary
            AgentStatusStyle.APPROVAL -> colors.tertiary
            AgentStatusStyle.RUNNING -> colors.primary
        }
    val labelRes =
        when (style) {
            AgentStatusStyle.ONLINE -> R.string.chat_ui_status_online
            AgentStatusStyle.THINKING -> R.string.chat_ui_status_thinking
            AgentStatusStyle.APPROVAL -> R.string.chat_ui_status_approval
            AgentStatusStyle.RUNNING -> R.string.chat_ui_status_running
        }

    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(7.dp)
                        .background(color = dotColor, shape = CircleShape),
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ChatMessageList(
    state: ChatUiState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val lastMessage = state.messages.lastOrNull()
    val streamingMessageId =
        if (state.isStreaming && lastMessage != null && lastMessage.role == MessageRole.ASSISTANT) {
            lastMessage.id
        } else {
            null
        }
    val showTypingPlaceholder = state.isStreaming && lastMessage?.role != MessageRole.ASSISTANT

    LazyColumn(
        state = listState,
        modifier =
            modifier
                .fillMaxSize()
                .testTag(ChatScreenTestTags.MESSAGES),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(
            items = state.messages,
            key = { message -> message.id },
        ) { message ->
            ChatMessageItem(
                message = message,
                isStreaming = message.id == streamingMessageId,
                modifier = Modifier.animateItem(),
            )
        }
        if (showTypingPlaceholder) {
            item(key = "chat-typing-placeholder") {
                ChatTypingRow(modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun ChatErrorBanner(
    error: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.ERROR),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.25f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = stringResource(R.string.chat_ui_error_icon),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ChatStreamingBar(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.STREAMING),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.8f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = colors.primary,
                strokeWidth = 2.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chat_ui_streaming_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.chat_ui_streaming_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag(ChatScreenTestTags.STOP),
                shape = CircleShape,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(9.dp)
                            .background(color = colors.primary, shape = RoundedCornerShape(2.dp)),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(R.string.chat_ui_stop))
            }
        }
    }
}

@Composable
private fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag(ChatScreenTestTags.INPUT),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_ui_input_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedContainerColor = colors.surfaceContainerLow,
                            unfocusedContainerColor = colors.surfaceContainerLow,
                            cursorColor = colors.primary,
                        ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    minLines = 1,
                    maxLines = 4,
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier =
                        Modifier
                            .size(52.dp)
                            .testTag(ChatScreenTestTags.SEND),
                    shape = CircleShape,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.38f),
                        ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.chat_ui_send_message),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private enum class AgentStatusStyle {
    ONLINE,
    THINKING,
    APPROVAL,
    RUNNING,
}

private fun describeStatus(state: ChatUiState): AgentStatusStyle =
    when {
        state.isToolRunning -> AgentStatusStyle.RUNNING
        state.pendingToolCall != null -> AgentStatusStyle.APPROVAL
        state.isStreaming -> AgentStatusStyle.THINKING
        else -> AgentStatusStyle.ONLINE
    }
