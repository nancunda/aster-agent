@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Circular gradient avatar with a minimal robot face.
 *
 * Drawn with [Canvas] so the module does not depend on image assets. The mark is
 * decorative: adjacent text already names the agent, so no content description is added.
 */
@Composable
internal fun AgentAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier.size(size)) {
        val width = this.size.width
        val height = this.size.height

        drawCircle(
            brush =
                Brush.linearGradient(
                    colors = listOf(colors.primary, colors.tertiary),
                    start = Offset.Zero,
                    end = Offset(width, height),
                ),
        )
        drawCircle(
            color = colors.onPrimary.copy(alpha = 0.18f),
            radius = width / 2f - width * 0.04f,
            style = Stroke(width = width * 0.025f),
        )

        // Antenna.
        drawLine(
            color = colors.onPrimary.copy(alpha = 0.9f),
            start = Offset(width * 0.5f, height * 0.21f),
            end = Offset(width * 0.5f, height * 0.34f),
            strokeWidth = width * 0.035f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = colors.onPrimary,
            radius = width * 0.04f,
            center = Offset(width * 0.5f, height * 0.18f),
        )

        // Head.
        drawRoundRect(
            color = colors.onPrimary.copy(alpha = 0.95f),
            topLeft = Offset(width * 0.27f, height * 0.34f),
            size = Size(width * 0.46f, height * 0.35f),
            cornerRadius = CornerRadius(width * 0.14f),
        )

        // Eyes.
        drawCircle(
            color = colors.primary,
            radius = width * 0.045f,
            center = Offset(width * 0.41f, height * 0.49f),
        )
        drawCircle(
            color = colors.primary,
            radius = width * 0.045f,
            center = Offset(width * 0.59f, height * 0.49f),
        )

        // Smile.
        drawArc(
            color = colors.primary,
            startAngle = 18f,
            sweepAngle = 144f,
            useCenter = false,
            topLeft = Offset(width * 0.40f, height * 0.50f),
            size = Size(width * 0.20f, height * 0.13f),
            style = Stroke(width = width * 0.03f, cap = StrokeCap.Round),
        )
    }
}
