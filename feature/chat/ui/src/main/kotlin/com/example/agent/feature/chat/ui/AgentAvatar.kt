@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Round brand mark: a friendly robot in an orbital badge.
 *
 * Everything is drawn with [Canvas], so the module needs no image assets. The mark is
 * decorative; adjacent text already names the agent, so no content description is added.
 * Fine detail (orbit, sparkles) is only painted at larger sizes to stay crisp at 24-30dp.
 */
@Composable
internal fun AgentAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier.size(size)) {
        val extent = this.size.minDimension
        val insetX = (this.size.width - extent) / 2f
        val insetY = (this.size.height - extent) / 2f
        translate(left = insetX, top = insetY) {
            drawAgentBadge(extent = extent, colors = colors)
        }
    }
}

private fun DrawScope.drawAgentBadge(
    extent: Float,
    colors: ColorScheme,
) {
    val s = extent
    val radius = s / 2f
    // Light schemes sit on a dark badge, dark schemes on a light one, so detail strokes
    // need the opposite of the badge, not a single fixed neutral.
    val ink = if (colors.primary.luminance() > 0.5f) colors.onPrimary else Color.White
    val showDetail = s >= 36.dp.toPx()
    val showSecondOrbit = s >= 56.dp.toPx()

    drawBadgeBackground(s = s, colors = colors)

    if (showDetail) {
        drawOrbit(
            s = s,
            ink = ink,
            colors = colors,
            showSecondOrbit = showSecondOrbit,
        )
    }

    drawAntenna(s = s, colors = colors)
    drawHelmet(s = s, colors = colors)
    drawVisor(s = s, colors = colors)
    drawFace(s = s, colors = colors, detail = showDetail)

    if (showDetail) {
        drawSparkle(
            center = Offset(s * 0.805f, s * 0.17f),
            radius = s * 0.050f,
            color = ink.copy(alpha = 0.92f),
        )
        drawSparkle(
            center = Offset(s * 0.16f, s * 0.79f),
            radius = s * 0.034f,
            color = ink.copy(alpha = 0.78f),
        )
    }

    drawCircle(
        color = ink.copy(alpha = 0.20f),
        radius = radius - s * 0.018f,
        style = Stroke(width = s * 0.011f),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.48f),
        startAngle = 202f,
        sweepAngle = 62f,
        useCenter = false,
        topLeft = Offset(s * 0.037f, s * 0.037f),
        size = Size(s * 0.926f, s * 0.926f),
        style = Stroke(width = s * 0.013f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawBadgeBackground(
    s: Float,
    colors: ColorScheme,
) {
    drawCircle(
        brush =
            Brush.linearGradient(
                colors = listOf(colors.primary, colors.secondary, colors.tertiary),
                start = Offset(s * 0.10f, s * 0.04f),
                end = Offset(s * 0.92f, s * 1.02f),
            ),
        radius = s / 2f,
    )
    drawCircle(
        brush =
            Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(s * 0.28f, s * 0.16f),
                radius = s * 0.62f,
            ),
        radius = s / 2f,
    )
    drawCircle(
        brush =
            Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(s * 0.80f, s * 0.94f),
                radius = s * 0.56f,
            ),
        radius = s / 2f,
    )
}

private fun DrawScope.drawOrbit(
    s: Float,
    ink: Color,
    colors: ColorScheme,
    showSecondOrbit: Boolean,
) {
    if (showSecondOrbit) {
        rotate(degrees = 34f) {
            drawOval(
                color = ink.copy(alpha = 0.10f),
                topLeft = Offset(s * 0.055f, s * 0.415f),
                size = Size(s * 0.89f, s * 0.17f),
                style = Stroke(width = s * 0.009f),
            )
        }
    }

    rotate(degrees = -18f) {
        drawOval(
            color = ink.copy(alpha = 0.18f),
            topLeft = Offset(s * 0.075f, s * 0.37f),
            size = Size(s * 0.85f, s * 0.26f),
            style = Stroke(width = s * 0.011f),
        )
        drawCircle(
            color = ink.copy(alpha = 0.12f),
            radius = s * 0.050f,
            center = Offset(s * 0.925f, s * 0.50f),
        )
        drawCircle(
            color = colors.onPrimary,
            radius = s * 0.030f,
            center = Offset(s * 0.925f, s * 0.50f),
        )
    }
}

private fun DrawScope.drawAntenna(
    s: Float,
    colors: ColorScheme,
) {
    val bulbCenter = Offset(s * 0.5f, s * 0.212f)
    drawLine(
        color = colors.onPrimary,
        start = Offset(s * 0.5f, s * 0.355f),
        end = Offset(s * 0.5f, s * 0.245f),
        strokeWidth = s * 0.026f,
        cap = StrokeCap.Round,
    )
    drawCircle(
        brush =
            Brush.radialGradient(
                colors =
                    listOf(
                        colors.onPrimary.copy(alpha = 0.26f),
                        colors.onPrimary.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                center = bulbCenter,
                radius = s * 0.085f,
            ),
        radius = s * 0.085f,
        center = bulbCenter,
    )
    drawCircle(
        color = colors.onPrimary,
        radius = s * 0.031f,
        center = bulbCenter,
    )
    drawCircle(
        color = colors.primary.copy(alpha = 0.62f),
        radius = s * 0.010f,
        center = Offset(s * 0.491f, s * 0.205f),
    )
}

private fun DrawScope.drawHelmet(
    s: Float,
    colors: ColorScheme,
) {
    val helmet =
        Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(s * 0.235f, s * 0.335f, s * 0.765f, s * 0.725f),
                    topLeft = CornerRadius(s * 0.165f),
                    topRight = CornerRadius(s * 0.165f),
                    bottomRight = CornerRadius(s * 0.125f),
                    bottomLeft = CornerRadius(s * 0.125f),
                ),
            )
        }
    drawPath(
        path = helmet,
        brush =
            Brush.linearGradient(
                colors =
                    listOf(
                        lerp(colors.onPrimary, colors.primary, 0.05f),
                        colors.onPrimary,
                        lerp(colors.onPrimary, colors.tertiary, 0.08f),
                    ),
                start = Offset(s * 0.30f, s * 0.34f),
                end = Offset(s * 0.68f, s * 0.72f),
            ),
    )
    clipPath(helmet) {
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(s * 0.38f, s * 0.38f),
                    radius = s * 0.30f,
                ),
            radius = s * 0.34f,
            center = Offset(s * 0.38f, s * 0.38f),
        )
    }
    drawPath(
        path = helmet,
        color = colors.primary.copy(alpha = 0.20f),
        style = Stroke(width = s * 0.010f),
    )
}

private fun DrawScope.drawVisor(
    s: Float,
    colors: ColorScheme,
) {
    val visor =
        Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(s * 0.277f, s * 0.402f, s * 0.723f, s * 0.566f),
                    topLeft = CornerRadius(s * 0.078f),
                    topRight = CornerRadius(s * 0.078f),
                    bottomRight = CornerRadius(s * 0.078f),
                    bottomLeft = CornerRadius(s * 0.078f),
                ),
            )
        }
    drawPath(
        path = visor,
        brush =
            Brush.linearGradient(
                colors =
                    listOf(
                        lerp(colors.primary, Color.White, 0.12f),
                        colors.primary,
                        lerp(colors.primary, colors.tertiary, 0.55f),
                    ),
                start = Offset(s * 0.28f, s * 0.40f),
                end = Offset(s * 0.72f, s * 0.57f),
            ),
    )
    clipPath(visor) {
        drawRoundRect(
            brush =
                Brush.horizontalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.02f)),
                    startX = s * 0.288f,
                    endX = s * 0.56f,
                ),
            topLeft = Offset(s * 0.288f, s * 0.414f),
            size = Size(s * 0.25f, s * 0.028f),
            cornerRadius = CornerRadius(s * 0.014f),
        )
        drawRoundRect(
            brush =
                Brush.horizontalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.0f)),
                    startX = s * 0.288f,
                    endX = s * 0.44f,
                ),
            topLeft = Offset(s * 0.288f, s * 0.448f),
            size = Size(s * 0.16f, s * 0.016f),
            cornerRadius = CornerRadius(s * 0.008f),
        )
    }
}

private fun DrawScope.drawFace(
    s: Float,
    colors: ColorScheme,
    detail: Boolean,
) {
    val eyeWidth = s * 0.052f
    val eyeHeight = s * 0.070f
    val eyeY = s * 0.482f
    val eyeRadius = CornerRadius(eyeWidth / 2f)
    listOf(s * 0.412f, s * 0.588f).forEach { eyeX ->
        drawRoundRect(
            color = colors.onPrimary,
            topLeft = Offset(eyeX - eyeWidth / 2f, eyeY - eyeHeight / 2f),
            size = Size(eyeWidth, eyeHeight),
            cornerRadius = eyeRadius,
        )
        drawCircle(
            color = colors.primary.copy(alpha = 0.55f),
            radius = s * 0.011f,
            center = Offset(eyeX - s * 0.010f, eyeY - s * 0.016f),
        )
    }

    drawArc(
        color = colors.secondary,
        startAngle = 18f,
        sweepAngle = 144f,
        useCenter = false,
        topLeft = Offset(s * 0.442f, s * 0.598f),
        size = Size(s * 0.116f, s * 0.076f),
        style = Stroke(width = s * 0.024f, cap = StrokeCap.Round),
    )

    if (detail) {
        drawCircle(
            color = colors.tertiary.copy(alpha = 0.48f),
            radius = s * 0.014f,
            center = Offset(s * 0.335f, s * 0.638f),
        )
        drawCircle(
            color = colors.tertiary.copy(alpha = 0.48f),
            radius = s * 0.014f,
            center = Offset(s * 0.665f, s * 0.638f),
        )
    }
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val waist = radius * 0.24f
    val sparkle =
        Path().apply {
            moveTo(center.x, center.y - radius)
            quadraticTo(center.x + waist, center.y - waist, center.x + radius, center.y)
            quadraticTo(center.x + waist, center.y + waist, center.x, center.y + radius)
            quadraticTo(center.x - waist, center.y + waist, center.x - radius, center.y)
            quadraticTo(center.x - waist, center.y - waist, center.x, center.y - radius)
            close()
        }
    drawPath(path = sparkle, color = color)
}
