@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.agent.feature.chat.api.ConversationListUiState
import com.example.agent.feature.chat.api.ConversationSummaryUi

/**
 * Conversation hub: the top level of the app.
 *
 * The screen is stateless; it renders [ConversationListUiState] and forwards intents. Deletion is
 * confirmed locally before [onDeleteConversation] is invoked.
 */
@Composable
public fun ConversationListScreen(
    state: ConversationListUiState,
    onNewConversation: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var deleteTarget by remember { mutableStateOf<ConversationSummaryUi?>(null) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFab by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hideSearchIme = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val trimmedQuery = searchQuery.trim()
    val filteredConversations =
        remember(state.conversations, trimmedQuery) {
            if (trimmedQuery.isEmpty()) {
                state.conversations
            } else {
                state.conversations.filter { conversation ->
                    conversation.title.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                        conversation.preview.orEmpty().contains(trimmedQuery, ignoreCase = true)
                }
            }
        }

    LaunchedEffect(Unit) {
        showFab = true
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                HomeHeader(
                    conversationCount = state.conversations.size,
                    searchActive = searchActive,
                    searchQuery = searchQuery,
                    onOpenSettings = onOpenSettings,
                    onToggleSearch = {
                        if (searchActive) {
                            hideSearchIme()
                            searchActive = false
                            searchQuery = ""
                        } else {
                            searchActive = true
                        }
                    },
                    onSearchQueryChange = { searchQuery = it },
                    onClearSearch = {
                        if (searchQuery.isNotEmpty()) {
                            searchQuery = ""
                        } else {
                            hideSearchIme()
                            searchActive = false
                        }
                    },
                )

                when {
                    state.isLoading -> LoadingState()
                    state.error != null -> ErrorState(message = state.error.orEmpty())
                    trimmedQuery.isNotEmpty() && filteredConversations.isEmpty() ->
                        SearchEmptyState(query = trimmedQuery)
                    state.conversations.isEmpty() ->
                        EmptyHomeState(
                            onNewConversation = {
                                hideSearchIme()
                                onNewConversation()
                            },
                        )

                    else ->
                        ConversationList(
                            conversations = filteredConversations,
                            onOpenConversation = { id ->
                                hideSearchIme()
                                onOpenConversation(id)
                            },
                            onRequestDelete = { deleteTarget = it },
                        )
                }
            }

            AnimatedVisibility(
                visible = showFab,
                modifier = Modifier.align(Alignment.BottomEnd),
                enter =
                    fadeIn(animationSpec = tween(durationMillis = 220)) +
                        slideInVertically(animationSpec = tween(durationMillis = 220)) { height ->
                            height / 2
                        },
                exit =
                    fadeOut(animationSpec = tween(durationMillis = 120)) +
                        slideOutVertically(animationSpec = tween(durationMillis = 120)) { height ->
                            height / 2
                        },
            ) {
                ExtendedFloatingActionButton(
                    onClick = {
                        hideSearchIme()
                        onNewConversation()
                    },
                    modifier =
                        Modifier
                            .navigationBarsPadding()
                            .padding(20.dp)
                            .testTag(ChatScreenTestTags.HOME_NEW),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                        )
                    },
                    text = { Text(stringResource(R.string.chat_ui_new_conversation)) },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        DeleteConversationDialog(
            title = target.title.orEmpty(),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteConversation(target.id)
                deleteTarget = null
            },
        )
    }
}

@Composable
private fun HomeHeader(
    conversationCount: Int,
    searchActive: Boolean,
    searchQuery: String,
    onOpenSettings: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(searchActive) {
        if (searchActive) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                        .padding(start = 20.dp, top = 14.dp, end = 12.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentAvatar(size = 44.dp)
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chat_ui_home_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.size(3.dp))
                    Text(
                        text =
                            if (conversationCount == 0) {
                                stringResource(R.string.chat_ui_home_subtitle_empty)
                            } else {
                                pluralStringResource(
                                    R.plurals.chat_ui_home_count,
                                    conversationCount,
                                    conversationCount,
                                )
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleSearch,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .testTag(ChatScreenTestTags.HOME_SEARCH),
                ) {
                    Icon(
                        imageVector = if (searchActive) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Search,
                        contentDescription =
                            stringResource(
                                if (searchActive) {
                                    R.string.chat_ui_search_close
                                } else {
                                    R.string.chat_ui_search
                                },
                            ),
                        tint = colors.onSurfaceVariant,
                    )
                }
                if (!searchActive) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .testTag(ChatScreenTestTags.HOME_SETTINGS),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.chat_ui_open_settings),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = searchActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier =
                            Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag(ChatScreenTestTags.HOME_SEARCH_INPUT),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.chat_ui_search_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearSearch,
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .testTag(ChatScreenTestTags.HOME_SEARCH_CLEAR),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.chat_ui_search_clear),
                                        modifier = Modifier.size(18.dp),
                                        tint = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.outlineVariant,
                                focusedContainerColor = colors.surfaceContainerLow,
                                unfocusedContainerColor = colors.surfaceContainerLow,
                                cursorColor = colors.primary,
                            ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    )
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
private fun ConversationList(
    conversations: List<ConversationSummaryUi>,
    onOpenConversation: (String) -> Unit,
    onRequestDelete: (ConversationSummaryUi) -> Unit,
) {
    CenteredContent(
        modifier = Modifier.fillMaxSize(),
        fillHeight = true,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag(ChatScreenTestTags.HOME_LIST),
            contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "recent-label") {
                Text(
                    text = stringResource(R.string.chat_ui_home_recent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                )
            }
            items(
                items = conversations,
                key = { it.id },
            ) { conversation ->
                ConversationCard(
                    conversation = conversation,
                    onClick = { onOpenConversation(conversation.id) },
                    onRequestDelete = { onRequestDelete(conversation) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun ConversationCard(
    conversation: ConversationSummaryUi,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    val title =
        conversation.title
            ?.takeIf(String::isNotBlank)
            ?: stringResource(R.string.chat_ui_conversation_untitled)
    val preview =
        conversation.preview
            ?.takeIf(String::isNotBlank)
            ?: stringResource(R.string.chat_ui_conversation_no_preview)
    val timeLabel =
        if (conversation.updatedAtMillis > 0 &&
            System.currentTimeMillis() - conversation.updatedAtMillis < 60_000L
        ) {
            stringResource(R.string.chat_ui_just_now)
        } else {
            relativeTime(conversation.updatedAtMillis)
        }

    Surface(
        onClick = onClick,
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.conversation(conversation.id)),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ConversationMonogram(title = title)
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.size(5.dp))
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier =
                        Modifier
                            .size(48.dp)
                            .testTag(ChatScreenTestTags.conversationMenu(conversation.id)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.chat_ui_more),
                        modifier = Modifier.size(18.dp),
                        tint = colors.outline,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_ui_delete_conversation)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationMonogram(title: String) {
    val colors = MaterialTheme.colorScheme
    val initial = title.trim().firstOrNull()?.uppercaseChar() ?: 'A'
    Box(
        modifier =
            Modifier
                .size(46.dp)
                .background(color = colors.primaryContainer, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
        )
    }
}

@Composable
private fun ErrorState(message: String) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun EmptyHomeState(onNewConversation: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                tonalElevation = 0.dp,
            ) {
                AgentAvatar(
                    modifier = Modifier.padding(18.dp),
                    size = 72.dp,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.chat_ui_home_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.chat_ui_home_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
            TextButton(
                onClick = onNewConversation,
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.HOME_EMPTY_START),
            ) {
                Text(stringResource(R.string.chat_ui_home_empty_action))
            }
        }
    }
}

@Composable
private fun SearchEmptyState(query: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp)
                .testTag(ChatScreenTestTags.HOME_SEARCH_EMPTY),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                tonalElevation = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .padding(18.dp)
                            .size(28.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.chat_ui_search_empty, query),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.chat_ui_search_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DeleteConversationDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val displayTitle =
        title.takeIf(String::isNotBlank)
            ?: stringResource(R.string.chat_ui_conversation_untitled)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_ui_delete_title)) },
        text = { Text(stringResource(R.string.chat_ui_delete_body, displayTitle)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.HOME_DELETE_CONFIRM),
            ) {
                Text(stringResource(R.string.chat_ui_delete_conversation))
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

private fun relativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return DateUtils
        .getRelativeTimeSpanString(
            timestampMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
}
