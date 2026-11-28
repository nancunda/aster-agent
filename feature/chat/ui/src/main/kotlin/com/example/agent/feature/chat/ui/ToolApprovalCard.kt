@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.agent.feature.chat.api.PendingToolCall

/**
 * Prominent approval surface rendered above the composer when the agent pauses
 * for a tool decision. Arguments are scrollable so large JSON payloads stay readable.
 */
@Composable
internal fun ToolApprovalCard(
    pendingToolCall: PendingToolCall,
    isToolRunning: Boolean,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.APPROVAL),
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.tertiary.copy(alpha = 0.4f)),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .background(color = colors.tertiary, shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = colors.onTertiary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chat_ui_approval_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.chat_ui_approval_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surface,
                contentColor = colors.onSurface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = stringResource(R.string.chat_ui_approval_tool_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.tertiary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pendingToolCall.name,
                        style =
                            MaterialTheme.typography.titleSmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToolRiskBadge(toolName = pendingToolCall.name)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.chat_ui_approval_arguments_label),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onTertiaryContainer.copy(alpha = 0.75f),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceContainerLow,
                contentColor = colors.onSurfaceVariant,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 112.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = pendingToolCall.argumentsJson.ifBlank { "{}" },
                        style =
                            MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                    )
                }
            }

            if (isToolRunning) {
                Spacer(modifier = Modifier.height(12.dp))
                RunningToolStatus(
                    labelColor = colors.onTertiaryContainer,
                    indicatorColor = colors.tertiary,
                    trackColor = colors.tertiary.copy(alpha = 0.22f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onDeny,
                    enabled = !isToolRunning,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(ChatScreenTestTags.DENY),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colors.onTertiaryContainer.copy(alpha = 0.35f)),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.onTertiaryContainer,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(R.string.chat_ui_deny))
                }
                Spacer(modifier = Modifier.size(8.dp))
                Button(
                    onClick = onApprove,
                    enabled = !isToolRunning,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(ChatScreenTestTags.APPROVE),
                    shape = CircleShape,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.tertiary,
                            contentColor = colors.onTertiary,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(R.string.chat_ui_approve))
                }
            }
        }
    }
}

@Composable
private fun ToolRiskBadge(toolName: String) {
    val colors = MaterialTheme.colorScheme
    val dangerous = toolName == "run_command"
    val container = if (dangerous) colors.errorContainer else colors.surfaceContainerHigh
    val content = if (dangerous) colors.onErrorContainer else colors.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 0.dp,
    ) {
        Text(
            text = stringResource(toolRiskLabelRes(toolName)),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

private fun toolRiskLabelRes(toolName: String): Int =
    when (toolName) {
        "search_web", "fetch_url" -> R.string.chat_ui_tool_risk_network
        "list_files", "read_file" -> R.string.chat_ui_tool_risk_read
        "write_file", "edit_file" -> R.string.chat_ui_tool_risk_write
        "run_command" -> R.string.chat_ui_tool_risk_command
        else -> R.string.chat_ui_tool_risk_default
    }

/** Standalone progress surface used when a tool runs without a pending approval card. */
@Composable
internal fun ToolRunningCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .background(color = colors.primaryContainer, shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.onPrimaryContainer,
                    )
                }
                RunningToolStatus(
                    modifier = Modifier.weight(1f),
                    labelColor = colors.onSurface,
                    indicatorColor = colors.primary,
                    trackColor = colors.primary.copy(alpha = 0.18f),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.chat_ui_running_tool_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RunningToolStatus(
    modifier: Modifier = Modifier,
    labelColor: Color,
    indicatorColor: Color,
    trackColor: Color,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ChatScreenTestTags.TOOL_RUNNING),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = indicatorColor,
                strokeWidth = 2.dp,
            )
            Text(
                text = stringResource(R.string.chat_ui_running_tool),
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(4.dp),
            color = indicatorColor,
            trackColor = trackColor,
        )
    }
}
