@file:Suppress("FunctionName")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Widest content column used by list and secondary screens on tablets. */
internal val ContentMaxWidth: Dp = 720.dp

/** Slightly wider column for the chat transcript and composer. */
internal val ChatMaxWidth: Dp = 840.dp

/**
 * Centers [content] in a column that never grows past [maxWidth].
 *
 * Phone layouts are unchanged because the column still fills the available width.
 */
@Composable
internal fun CenteredContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = ContentMaxWidth,
    fillHeight: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier =
                Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier),
            content = content,
        )
    }
}
