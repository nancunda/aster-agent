@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.agent.domain.MessageRole
import com.example.agent.feature.chat.api.ChatMessage
import com.example.agent.feature.chat.api.ChatUiState
import kotlinx.coroutines.launch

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
    onRetry: () -> Unit = {},
    onClearConversation: () -> Unit = {},
    onReportMessage: (ChatMessage, ContentReportReason, String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit = {},
    conversationTitle: String = "",
    toolCount: Int = 0,
    appVersion: String = "",
    isModelConfigured: Boolean = true,
    onOpenModelSettings: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reportSubmitted by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val privacyPolicyUrl = stringResource(R.string.chat_ui_privacy_policy_url)
    val openPrivacyPolicy = {
        val opened =
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(privacyPolicyUrl),
                    ),
                )
            }.isSuccess
        if (!opened) {
            Toast.makeText(context, R.string.chat_ui_privacy_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    val isBusy = state.isStreaming || state.isToolRunning || state.pendingToolCall != null
    val canSend = input.isNotBlank() && !isBusy && isModelConfigured
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Once the agent starts working, the composer is disabled. Hide the IME so approvals and
    // streamed answers get the full screen instead of competing with the keyboard.
    LaunchedEffect(state.isStreaming, state.pendingToolCall?.id, state.isToolRunning) {
        if (state.isStreaming || state.pendingToolCall != null || state.isToolRunning) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val sendInput = {
        val text = input.trim()
        if (text.isNotEmpty() && !isBusy && isModelConfigured) {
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
    val showScrollToBottom = state.messages.isNotEmpty() && canScrollForward && !isBusy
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
            AgentHeader(
                state = state,
                title = conversationTitle,
                toolCount = toolCount,
                canClear = state.messages.isNotEmpty() && !isBusy,
                onBack = onBack,
                onClear = { showClearConfirm = true },
                onOpenPrivacy = openPrivacyPolicy,
                onShowAbout = { showAbout = true },
            )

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
                        isModelConfigured = isModelConfigured,
                        onOpenModelSettings = onOpenModelSettings,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CenteredContent(
                        modifier = Modifier.fillMaxSize(),
                        maxWidth = ChatMaxWidth,
                        fillHeight = true,
                    ) {
                        ChatMessageList(
                            state = state,
                            listState = listState,
                            onReport = { reportTarget = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
                        onRetry = onRetry,
                        retryEnabled = !isBusy,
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
                isModelConfigured = isModelConfigured,
                onOpenModelSettings = onOpenModelSettings,
            )
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text(stringResource(R.string.chat_ui_clear_title)) },
                text = { Text(stringResource(R.string.chat_ui_clear_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showClearConfirm = false
                            onClearConversation()
                        },
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag(ChatScreenTestTags.CLEAR_CONFIRM),
                    ) {
                        Text(stringResource(R.string.chat_ui_clear_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showClearConfirm = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_ui_cancel))
                    }
                },
            )
        }

        if (showAbout) {
            AlertDialog(
                onDismissRequest = { showAbout = false },
                title = { Text(stringResource(R.string.chat_ui_about_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.chat_ui_about_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (appVersion.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.chat_ui_about_version, appVersion),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                showAbout = false
                                openPrivacyPolicy()
                            },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(stringResource(R.string.chat_ui_menu_privacy))
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { showAbout = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_ui_close))
                    }
                },
            )
        }

        reportTarget?.let { target ->
            ReportDialog(
                onDismiss = { reportTarget = null },
                onSubmit = { reason, details ->
                    onReportMessage(target, reason, details)
                    reportTarget = null
                    reportSubmitted = true
                },
            )
        }

        if (reportSubmitted) {
            AlertDialog(
                onDismissRequest = { reportSubmitted = false },
                title = { Text(stringResource(R.string.chat_ui_report_thanks_title)) },
                text = { Text(stringResource(R.string.chat_ui_report_thanks_body)) },
                confirmButton = {
                    TextButton(
                        onClick = { reportSubmitted = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_ui_report_thanks_ok))
                    }
                },
            )
        }
    }
}

@Composable
private fun AgentHeader(
    state: ChatUiState,
    title: String,
    toolCount: Int,
    canClear: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onShowAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val status = describeStatus(state = state)
    val headerTitle = title.ifBlank { stringResource(R.string.chat_ui_agent_name) }
    var menuExpanded by remember { mutableStateOf(false) }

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
                        .padding(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .testTag(ChatScreenTestTags.BACK),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.chat_ui_back),
                    )
                }
                Spacer(modifier = Modifier.size(2.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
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
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ToolCountChip(toolCount = toolCount)
                    }
                }
                Spacer(modifier = Modifier.size(8.dp))
                AgentStatusPill(style = status)
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier =
                            Modifier
                                .size(48.dp)
                                .testTag(ChatScreenTestTags.OVERFLOW),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.chat_ui_more),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_ui_menu_clear)) },
                            onClick = {
                                menuExpanded = false
                                onClear()
                            },
                            enabled = canClear,
                            modifier = Modifier.testTag(ChatScreenTestTags.MENU_CLEAR),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_ui_menu_privacy)) },
                            onClick = {
                                menuExpanded = false
                                onOpenPrivacy()
                            },
                            modifier = Modifier.testTag(ChatScreenTestTags.MENU_PRIVACY),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_ui_menu_about)) },
                            onClick = {
                                menuExpanded = false
                                onShowAbout()
                            },
                            modifier = Modifier.testTag(ChatScreenTestTags.MENU_ABOUT),
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun ToolCountChip(
    toolCount: Int,
    modifier: Modifier = Modifier,
) {
    if (toolCount <= 0) return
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
                        toolCount,
                        toolCount,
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
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChatMessageList(
    state: ChatUiState,
    listState: LazyListState,
    onReport: (ChatMessage) -> Unit,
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
                onReport = onReport,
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
    onRetry: () -> Unit,
    retryEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val retryDescription = stringResource(R.string.chat_ui_retry_last_reply)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.ERROR)
                .semantics { liveRegion = LiveRegionMode.Assertive },
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.25f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 6.dp, bottom = 4.dp),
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
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
            )
            TextButton(
                onClick = onRetry,
                enabled = retryEnabled,
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.RETRY)
                        .semantics { contentDescription = retryDescription },
            ) {
                Text(stringResource(R.string.chat_ui_retry))
            }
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
                .testTag(ChatScreenTestTags.STREAMING)
                .semantics { liveRegion = LiveRegionMode.Polite },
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
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.STOP),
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
    isModelConfigured: Boolean,
    onOpenModelSettings: () -> Unit,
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
            if (!isModelConfigured) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag(ChatScreenTestTags.MODEL_CONFIGURE_PROMPT),
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.chat_ui_model_not_configured_short),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenModelSettings,
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag(ChatScreenTestTags.MODEL_CONFIGURE_ACTION),
                        ) {
                            Text(stringResource(R.string.chat_ui_model_configure_action))
                        }
                    }
                }
            }
            CenteredContent(
                modifier = Modifier.fillMaxWidth(),
                maxWidth = ChatMaxWidth,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun ReportDialog(
    onDismiss: () -> Unit,
    onSubmit: (ContentReportReason, String) -> Unit,
) {
    var selected by remember { mutableStateOf<ContentReportReason?>(null) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_ui_report_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.chat_ui_report_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.size(6.dp))
                ContentReportReason.entries.forEach { reason ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { selected = reason }
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == reason,
                            onClick = { selected = reason },
                        )
                        Text(
                            text = stringResource(reportReasonLabelRes(reason)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.chat_ui_report_details)) },
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let { reason -> onSubmit(reason, details.trim()) }
                },
                enabled = selected != null,
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.REPORT_SUBMIT),
            ) {
                Text(stringResource(R.string.chat_ui_report_submit))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.chat_ui_cancel))
            }
        },
    )
}

private fun reportReasonLabelRes(reason: ContentReportReason): Int =
    when (reason) {
        ContentReportReason.HARMFUL -> R.string.chat_ui_report_reason_harmful
        ContentReportReason.SEXUAL -> R.string.chat_ui_report_reason_sexual
        ContentReportReason.HATE -> R.string.chat_ui_report_reason_hate
        ContentReportReason.VIOLENCE -> R.string.chat_ui_report_reason_violence
        ContentReportReason.OTHER -> R.string.chat_ui_report_reason_other
    }
