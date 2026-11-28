@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * Blocking first-run disclosure.
 *
 * The host renders this above every screen and only dismisses it after [onAccept]. The dialog is
 * intentionally non-dismissable so messages are never sent before consent.
 */
@Composable
public fun PrivacyConsentDialog(
    onOpenPrivacy: () -> Unit,
    onAccept: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        modifier = Modifier.testTag(ChatScreenTestTags.CONSENT),
        title = { Text(stringResource(R.string.chat_ui_consent_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.chat_ui_consent_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                    onClick = onOpenPrivacy,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_ui_consent_link))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(ChatScreenTestTags.CONSENT_ACCEPT),
            ) {
                Text(stringResource(R.string.chat_ui_consent_agree))
            }
        },
    )
}
