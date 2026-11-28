@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * First-run surface with a drawn robot illustration and three send shortcuts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatEmptyState(
    suggestionsEnabled: Boolean,
    onSend: (String) -> Unit,
    isModelConfigured: Boolean = true,
    onOpenModelSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val timeSuggestion = stringResource(R.string.chat_ui_suggestion_time)
    val summarizeSuggestion = stringResource(R.string.chat_ui_suggestion_summarize)
    val planSuggestion = stringResource(R.string.chat_ui_suggestion_plan)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AgentIllustration(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(188.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.chat_ui_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.chat_ui_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 340.dp),
            )
            Spacer(modifier = Modifier.height(24.dp))
            if (!isModelConfigured) {
                Surface(
                    onClick = onOpenModelSettings,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(ChatScreenTestTags.MODEL_CONFIGURE_EMPTY),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_ui_model_not_configured_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.chat_ui_model_not_configured_body),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.chat_ui_model_configure_action),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SuggestionChip(
                    text = timeSuggestion,
                    accent = colors.primary,
                    enabled = suggestionsEnabled && isModelConfigured,
                    onClick = { onSend(timeSuggestion) },
                )
                SuggestionChip(
                    text = summarizeSuggestion,
                    accent = colors.secondary,
                    enabled = suggestionsEnabled && isModelConfigured,
                    onClick = { onSend(summarizeSuggestion) },
                )
                SuggestionChip(
                    text = planSuggestion,
                    accent = colors.tertiary,
                    enabled = suggestionsEnabled && isModelConfigured,
                    onClick = { onSend(planSuggestion) },
                )
            }
        }
    }
}

@Composable
private fun SuggestionChip(
    text: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = CircleShape,
        color = colors.surface,
        contentColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(6.dp)
                        .background(
                            color = if (enabled) accent else colors.outline,
                            shape = CircleShape,
                        ),
            )
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AgentIllustration(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.chat_ui_empty_illustration)
    Box(
        modifier =
            modifier.semantics {
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val orbitRadius = minOf(size.width, size.height) * 0.44f
            val glowRadius = orbitRadius * 1.55f

            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = 0.22f), colors.primary.copy(alpha = 0f)),
                        center = center,
                        radius = glowRadius,
                    ),
                radius = glowRadius,
                center = center,
            )

            drawCircle(
                color = colors.outlineVariant.copy(alpha = 0.75f),
                radius = orbitRadius,
                center = center,
                style =
                    Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 9.dp.toPx())),
                    ),
            )

            drawSparkle(
                center = Offset(center.x + orbitRadius * 0.92f, center.y - orbitRadius * 0.45f),
                radius = 5.dp.toPx(),
                color = colors.secondary,
            )
            drawSparkle(
                center = Offset(center.x - orbitRadius * 0.85f, center.y + orbitRadius * 0.52f),
                radius = 3.5.dp.toPx(),
                color = colors.tertiary,
            )
            drawCircle(
                color = colors.primary.copy(alpha = 0.55f),
                radius = 2.5.dp.toPx(),
                center = Offset(center.x + orbitRadius * 0.18f, center.y - orbitRadius * 0.98f),
            )

            drawMessageBubble(
                topLeft = Offset(size.width * 0.04f, size.height * 0.18f),
                bubbleSize = Size(76.dp.toPx(), 38.dp.toPx()),
                fill = colors.surface,
                border = colors.outlineVariant.copy(alpha = 0.8f),
                line = colors.secondary,
            )
            drawMessageBubble(
                topLeft = Offset(size.width - 76.dp.toPx() - size.width * 0.04f, size.height * 0.66f),
                bubbleSize = Size(76.dp.toPx(), 38.dp.toPx()),
                fill = colors.surface,
                border = colors.outlineVariant.copy(alpha = 0.8f),
                line = colors.primary,
            )
        }

        Surface(
            shape = CircleShape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
            shadowElevation = 10.dp,
        ) {
            AgentAvatar(
                modifier = Modifier.padding(10.dp),
                size = 76.dp,
            )
        }
    }
}

private fun DrawScope.drawMessageBubble(
    topLeft: Offset,
    bubbleSize: Size,
    fill: Color,
    border: Color,
    line: Color,
) {
    val corner = CornerRadius(13.dp.toPx())
    drawRoundRect(
        color = fill,
        topLeft = topLeft,
        size = bubbleSize,
        cornerRadius = corner,
    )
    drawRoundRect(
        color = border,
        topLeft = topLeft,
        size = bubbleSize,
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx()),
    )
    val inset = 11.dp.toPx()
    val lineWidth = bubbleSize.width * 0.56f
    drawLine(
        color = line,
        start = Offset(topLeft.x + inset, topLeft.y + bubbleSize.height * 0.38f),
        end = Offset(topLeft.x + inset + lineWidth, topLeft.y + bubbleSize.height * 0.38f),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = line.copy(alpha = 0.55f),
        start = Offset(topLeft.x + inset, topLeft.y + bubbleSize.height * 0.64f),
        end = Offset(topLeft.x + inset + lineWidth * 0.62f, topLeft.y + bubbleSize.height * 0.64f),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color,
) {
    drawLine(
        color = color,
        start = Offset(center.x - radius, center.y),
        end = Offset(center.x + radius, center.y),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius),
        end = Offset(center.x, center.y + radius),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
}
