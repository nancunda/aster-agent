@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.net.URI

/**
 * Display-only snapshot of the active model configuration.
 *
 * The API key is represented by [hasApiKey]; the key itself never enters the UI state.
 */
public data class ModelConfigUi(
    val baseUrl: String = "",
    val model: String = "",
    val hasApiKey: Boolean = false,
    val isConfigured: Boolean = false,
)

/**
 * Lets the user point the app at an OpenAI-compatible endpoint and store its API key.
 *
 * A blank API key means "keep the saved key" when a configuration already exists. The key is only
 * handed to [onSave]; this screen never reads it back from storage.
 */
@Composable
public fun ModelSettingsScreen(
    modelConfig: ModelConfigUi,
    onSave: (baseUrl: String, model: String, apiKey: String) -> Boolean,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var baseUrl by remember(modelConfig.baseUrl) { mutableStateOf(modelConfig.baseUrl) }
    var model by remember(modelConfig.model) { mutableStateOf(modelConfig.model) }
    var apiKey by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var baseUrlError by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf(false) }
    var apiKeyError by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryHeader(
                title = stringResource(R.string.chat_ui_model_settings_title),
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
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ModelStatusChip(isConfigured = modelConfig.isConfigured)

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = {
                            baseUrl = it
                            baseUrlError = false
                            saveError = false
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(ChatScreenTestTags.MODEL_BASE_URL),
                        label = { Text(stringResource(R.string.chat_ui_model_base_url)) },
                        placeholder = { Text(stringResource(R.string.chat_ui_model_base_url_hint)) },
                        singleLine = true,
                        isError = baseUrlError,
                        supportingText =
                            if (baseUrlError) {
                                { Text(stringResource(R.string.chat_ui_model_error_url)) }
                            } else {
                                null
                            },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                            ),
                    )

                    OutlinedTextField(
                        value = model,
                        onValueChange = {
                            model = it
                            modelError = false
                            saveError = false
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(ChatScreenTestTags.MODEL_NAME),
                        label = { Text(stringResource(R.string.chat_ui_model_name_label)) },
                        placeholder = { Text(stringResource(R.string.chat_ui_model_name_hint)) },
                        singleLine = true,
                        isError = modelError,
                        supportingText =
                            if (modelError) {
                                { Text(stringResource(R.string.chat_ui_model_error_model)) }
                            } else {
                                null
                            },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            apiKeyError = false
                            saveError = false
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(ChatScreenTestTags.MODEL_API_KEY),
                        label = { Text(stringResource(R.string.chat_ui_model_api_key)) },
                        placeholder = { Text(stringResource(R.string.chat_ui_model_api_key_hint)) },
                        singleLine = true,
                        isError = apiKeyError,
                        visualTransformation =
                            if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                        trailingIcon = {
                            TextButton(
                                onClick = { showApiKey = !showApiKey },
                                modifier =
                                    Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag(ChatScreenTestTags.MODEL_SHOW_KEY),
                            ) {
                                Text(
                                    stringResource(
                                        if (showApiKey) {
                                            R.string.chat_ui_model_hide_key
                                        } else {
                                            R.string.chat_ui_model_show_key
                                        },
                                    ),
                                )
                            }
                        },
                        supportingText = {
                            Text(
                                text =
                                    when {
                                        apiKeyError -> stringResource(R.string.chat_ui_model_error_api_key)
                                        modelConfig.hasApiKey ->
                                            stringResource(R.string.chat_ui_model_api_key_keep)
                                        else -> stringResource(R.string.chat_ui_model_api_key_security)
                                    },
                            )
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border =
                            BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.size(10.dp))
                            Text(
                                text = stringResource(R.string.chat_ui_model_security_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (saveError) {
                        Text(
                            text = stringResource(R.string.chat_ui_model_error_save),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag(ChatScreenTestTags.MODEL_ERROR),
                        )
                    }

                    Button(
                        onClick = {
                            val normalizedBaseUrl = baseUrl.trim()
                            val normalizedModel = model.trim()
                            val normalizedApiKey = apiKey.trim()
                            baseUrlError = !isValidModelBaseUrl(normalizedBaseUrl)
                            modelError = normalizedModel.isEmpty()
                            apiKeyError = normalizedApiKey.isEmpty() && !modelConfig.hasApiKey
                            saveError = false
                            if (!baseUrlError && !modelError && !apiKeyError) {
                                if (onSave(normalizedBaseUrl, normalizedModel, normalizedApiKey)) {
                                    onSaved()
                                } else {
                                    saveError = true
                                }
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag(ChatScreenTestTags.MODEL_SAVE),
                    ) {
                        Text(stringResource(R.string.chat_ui_model_save))
                    }

                    if (modelConfig.isConfigured) {
                        OutlinedButton(
                            onClick = {
                                apiKey = ""
                                baseUrlError = false
                                modelError = false
                                apiKeyError = false
                                saveError = false
                                onClear()
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag(ChatScreenTestTags.MODEL_CLEAR),
                        ) {
                            Text(stringResource(R.string.chat_ui_model_clear))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelStatusChip(isConfigured: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.testTag(ChatScreenTestTags.MODEL_STATUS),
        shape = RoundedCornerShape(999.dp),
        color = if (isConfigured) colors.secondaryContainer else colors.surfaceContainerHigh,
        contentColor = if (isConfigured) colors.onSecondaryContainer else colors.onSurfaceVariant,
    ) {
        Text(
            text =
                stringResource(
                    if (isConfigured) {
                        R.string.chat_ui_model_status_configured
                    } else {
                        R.string.chat_ui_model_status_not_configured
                    },
                ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

private fun isValidModelBaseUrl(value: String): Boolean {
    if (!value.startsWith("https://", ignoreCase = true)) return false
    val host =
        runCatching { URI(value).host }
            .getOrNull()
            ?.lowercase()
            ?: return false
    val bareHost = host.removePrefix("[").removeSuffix("]")
    return bareHost.isNotBlank() &&
        bareHost != "localhost" &&
        !bareHost.endsWith(".localhost") &&
        bareHost != "127.0.0.1" &&
        bareHost != "0.0.0.0" &&
        bareHost != "::1"
}
