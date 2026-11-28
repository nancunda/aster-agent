@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
public fun SettingsScreen(
    appVersion: String,
    modelName: String,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    onClearAllConversations: () -> Unit,
    onOpenReports: () -> Unit = {},
    modelConfig: ModelConfigUi = ModelConfigUi(),
    onOpenModelSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showClearAllConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryHeader(
                title = stringResource(R.string.chat_ui_settings_title),
                onBack = onBack,
            )
            CenteredContent(
                modifier = Modifier.fillMaxSize(),
                fillHeight = true,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    SettingsSection(title = stringResource(R.string.chat_ui_settings_ai)) {
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_model_service),
                            subtitle =
                                stringResource(
                                    if (modelConfig.isConfigured) {
                                        R.string.chat_ui_settings_model_service_subtitle_configured
                                    } else {
                                        R.string.chat_ui_settings_model_service_subtitle_not_configured
                                    },
                                ),
                            icon = Icons.Filled.Settings,
                            onClick = onOpenModelSettings,
                            modifier = Modifier.testTag(ChatScreenTestTags.SETTINGS_MODEL),
                        )
                        SettingsDivider()
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_privacy),
                            subtitle = stringResource(R.string.chat_ui_settings_privacy_subtitle),
                            icon = Icons.Filled.Lock,
                            onClick = onOpenPrivacy,
                            modifier = Modifier.testTag(ChatScreenTestTags.SETTINGS_PRIVACY),
                        )
                        SettingsDivider()
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_reports),
                            subtitle = stringResource(R.string.chat_ui_settings_reports_subtitle),
                            icon = Icons.Filled.Info,
                            onClick = onOpenReports,
                            modifier = Modifier.testTag(ChatScreenTestTags.SETTINGS_REPORTS),
                        )
                    }

                    SettingsSection(title = stringResource(R.string.chat_ui_settings_data)) {
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_clear_all),
                            subtitle = stringResource(R.string.chat_ui_settings_clear_all_subtitle),
                            icon = Icons.Filled.Delete,
                            destructive = true,
                            onClick = { showClearAllConfirm = true },
                            modifier = Modifier.testTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL),
                        )
                    }

                    SettingsSection(title = stringResource(R.string.chat_ui_settings_about_section)) {
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_about),
                            subtitle = stringResource(R.string.chat_ui_settings_about_subtitle),
                            icon = Icons.Filled.Info,
                            onClick = onOpenAbout,
                            modifier = Modifier.testTag(ChatScreenTestTags.SETTINGS_ABOUT),
                        )
                        SettingsDivider()
                        SettingsInfoRow(
                            title = stringResource(R.string.chat_ui_settings_model),
                            subtitle = modelName,
                            icon = Icons.Filled.Lock,
                        )
                    }

                    Text(
                        text =
                            stringResource(
                                R.string.chat_ui_settings_footer,
                                stringResource(R.string.chat_ui_agent_name),
                                appVersion,
                            ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text(stringResource(R.string.chat_ui_settings_clear_all_title)) },
            text = { Text(stringResource(R.string.chat_ui_settings_clear_all_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAllConversations()
                    },
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(ChatScreenTestTags.SETTINGS_CLEAR_ALL_CONFIRM),
                ) {
                    Text(stringResource(R.string.chat_ui_settings_clear_all_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearAllConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_ui_cancel))
                }
            },
        )
    }
}

@Composable
public fun PrivacyScreen(
    onBack: () -> Unit,
    onOpenHostedPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryHeader(
                title = stringResource(R.string.chat_ui_privacy_title),
                onBack = onBack,
            )
            CenteredContent(
                modifier = Modifier.fillMaxSize(),
                fillHeight = true,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.chat_ui_privacy_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrivacySection(
                        title = stringResource(R.string.chat_ui_privacy_section_network),
                        body = stringResource(R.string.chat_ui_privacy_network_body),
                    )
                    PrivacySection(
                        title = stringResource(R.string.chat_ui_privacy_section_local),
                        body = stringResource(R.string.chat_ui_privacy_local_body),
                    )
                    PrivacySection(
                        title = stringResource(R.string.chat_ui_privacy_section_reports),
                        body = stringResource(R.string.chat_ui_privacy_reports_body),
                    )
                    PrivacySection(
                        title = stringResource(R.string.chat_ui_privacy_section_delete),
                        body = stringResource(R.string.chat_ui_privacy_delete_body),
                    )
                    OutlinedButton(
                        onClick = onOpenHostedPolicy,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag(ChatScreenTestTags.PRIVACY_OPEN_HOSTED),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(stringResource(R.string.chat_ui_privacy_open_hosted))
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                }
            }
        }
    }
}

@Composable
public fun AboutScreen(
    appVersion: String,
    modelName: String,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryHeader(
                title = stringResource(R.string.chat_ui_about_title),
                onBack = onBack,
            )
            CenteredContent(
                modifier = Modifier.fillMaxSize(),
                fillHeight = true,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border =
                            BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                            ),
                        tonalElevation = 0.dp,
                    ) {
                        AgentAvatar(
                            modifier = Modifier.padding(18.dp),
                            size = 80.dp,
                        )
                    }
                    Spacer(modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.chat_ui_agent_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.chat_ui_about_version, appVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.chat_ui_about_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 420.dp),
                    )
                    Spacer(modifier = Modifier.size(24.dp))
                    SettingsSection(title = stringResource(R.string.chat_ui_about_details)) {
                        SettingsInfoRow(
                            title = stringResource(R.string.chat_ui_settings_model),
                            subtitle = modelName,
                            icon = Icons.Filled.Lock,
                        )
                        SettingsDivider()
                        SettingsRow(
                            title = stringResource(R.string.chat_ui_settings_privacy),
                            subtitle = stringResource(R.string.chat_ui_settings_privacy_subtitle),
                            icon = Icons.Filled.Lock,
                            onClick = onOpenPrivacy,
                        )
                    }
                    Spacer(modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.chat_ui_about_built_with),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SecondaryHeader(
    title: String,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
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
                        .padding(start = 8.dp, top = 8.dp, end = 20.dp, bottom = 10.dp),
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
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border =
                BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                ),
            tonalElevation = 0.dp,
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIcon(icon = icon, destructive = destructive)
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive) colors.error else colors.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.outline,
        )
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIcon(icon = icon, destructive = false)
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsIcon(
    icon: ImageVector,
    destructive: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .elementBackground(
                    color = if (destructive) colors.errorContainer else colors.surfaceContainerHigh,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (destructive) colors.error else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
private fun PrivacySection(
    title: String,
    body: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border =
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            ),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun Modifier.elementBackground(color: androidx.compose.ui.graphics.Color): Modifier =
    this.then(
        Modifier.background(
            color = color,
            shape = RoundedCornerShape(12.dp),
        ),
    )
