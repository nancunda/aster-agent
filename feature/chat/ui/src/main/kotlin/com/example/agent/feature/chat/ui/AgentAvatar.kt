@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Aster mark: a white field, graphite disc, cream four-point spark and a rose center.
 *
 * The geometry is fixed across sizes; no gradients, robot face, orbit or decoration.
 */
@Composable
internal fun AgentAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val extent = this.size.minDimension
        val insetX = (this.size.width - extent) / 2f
        val insetY = (this.size.height - extent) / 2f
        translate(left = insetX, top = insetY) {
            drawMark(extent = extent)
        }
    }
}

private fun DrawScope.drawMark(extent: Float) {
    val s = extent
    val center = Offset(s / 2f, s / 2f)

    drawCircle(color = Color.White, radius = s / 2f)
    drawCircle(
        color = MARK_BORDER,
        radius = s / 2f - 0.5.dp.toPx(),
        style = Stroke(width = 1.dp.toPx()),
    )
    drawCircle(
        color = MARK_DISC,
        radius = s * DISC_RADIUS_RATIO,
        center = center,
    )

    val sparkRadius = s * SPARK_RADIUS_RATIO
    val spark =
        Path().apply {
            moveTo(center.x, center.y - sparkRadius)
            cubicTo(
                center.x + sparkRadius * 0.086f,
                center.y - sparkRadius * 0.310f,
                center.x + sparkRadius * 0.310f,
                center.y - sparkRadius * 0.086f,
                center.x + sparkRadius,
                center.y,
            )
            cubicTo(
                center.x + sparkRadius * 0.310f,
                center.y + sparkRadius * 0.086f,
                center.x + sparkRadius * 0.086f,
                center.y + sparkRadius * 0.310f,
                center.x,
                center.y + sparkRadius,
            )
            cubicTo(
                center.x - sparkRadius * 0.086f,
                center.y + sparkRadius * 0.310f,
                center.x - sparkRadius * 0.310f,
                center.y + sparkRadius * 0.086f,
                center.x - sparkRadius,
                center.y,
            )
            cubicTo(
                center.x - sparkRadius * 0.310f,
                center.y - sparkRadius * 0.086f,
                center.x - sparkRadius * 0.086f,
                center.y - sparkRadius * 0.310f,
                center.x,
                center.y - sparkRadius,
            )
            close()
        }
    drawPath(path = spark, color = MARK_SPARK)

    drawCircle(
        color = MARK_DOT,
        radius = s * DOT_RADIUS_RATIO,
        center = center,
    )
}

private val MARK_DISC = Color(0xFF2A2A2E)
private val MARK_SPARK = Color(0xFFF7F3E8)
private val MARK_DOT = Color(0xFFF43F5E)
private val MARK_BORDER = Color(0xFFE4E5EA)

private const val DISC_RADIUS_RATIO = 0.332f
private const val SPARK_RADIUS_RATIO = 0.227f
private const val DOT_RADIUS_RATIO = 0.047f
