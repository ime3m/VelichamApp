package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import com.example.ui.theme.WarmGoldMuted
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom crisp vector Crescent Moon & Eight-Pointed Islamic Star Logo drawn on Canvas.
 */
@Composable
fun CrescentStarEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    primaryGold: Color = WarmGoldBright,
    secondaryGold: Color = WarmGold,
    showOuterHalo: Boolean = true,
    contentDescriptionText: String? = "Velicham crescent moon and star emblem"
) {
    val semanticsModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Canvas(modifier = semanticsModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val radius = minOf(w, h) / 2f

        if (showOuterHalo) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGold.copy(alpha = 0.22f),
                        primaryGold.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Subtle eight-pointed sacred geometry border ring
            val ringRadius = radius * 0.88f
            drawCircle(
                color = secondaryGold.copy(alpha = 0.35f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = radius * 0.025f)
            )
        }

        // Crescent moon via boolean PathOperation.Difference between two circles
        val outerMoonRadius = radius * 0.56f
        val outerCenter = Offset(center.x - radius * 0.04f, center.y)
        val innerMoonRadius = radius * 0.45f
        val innerCenter = Offset(center.x + radius * 0.17f, center.y - radius * 0.07f)

        val outerCircle = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    outerCenter.x - outerMoonRadius,
                    outerCenter.y - outerMoonRadius,
                    outerCenter.x + outerMoonRadius,
                    outerCenter.y + outerMoonRadius
                )
            )
        }
        val innerCircle = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    innerCenter.x - innerMoonRadius,
                    innerCenter.y - innerMoonRadius,
                    innerCenter.x + innerMoonRadius,
                    innerCenter.y + innerMoonRadius
                )
            )
        }

        val crescentPath = Path().apply {
            op(outerCircle, innerCircle, PathOperation.Difference)
        }

        drawPath(
            path = crescentPath,
            brush = Brush.linearGradient(
                colors = listOf(primaryGold, secondaryGold, WarmGoldMuted),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Eight-pointed Rub el Hizb / Islamic star nestled in the crescent's embrace
        val starCenter = Offset(center.x + radius * 0.23f, center.y - radius * 0.08f)
        val starOuter = radius * 0.19f
        val starInner = radius * 0.08f
        val starPath = buildStarPath(starCenter, points = 8, outerR = starOuter, innerR = starInner)
        drawPath(
            path = starPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF4CC), primaryGold, secondaryGold),
                center = starCenter,
                radius = starOuter
            )
        )
    }
}

private fun buildStarPath(
    center: Offset,
    points: Int,
    outerR: Float,
    innerR: Float
): Path {
    val path = Path()
    val totalVertices = points * 2
    val step = (2.0 * PI) / totalVertices
    val startAngle = -PI / 2.0

    for (i in 0 until totalVertices) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = startAngle + i * step
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * Subtle decorative geometric lattice lines for deep emerald backgrounds.
 */
@Composable
fun IslamicGeometricBackdrop(
    modifier: Modifier = Modifier,
    lineColor: Color = WarmGold.copy(alpha = 0.09f)
) {
    Canvas(modifier = modifier) {
        val step = 64.dp.toPx()
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2

        for (r in 0..rows) {
            for (c in 0..cols) {
                val cx = c * step
                val cy = r * step
                val half = step * 0.36f
                rotate(degrees = 45f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = lineColor,
                        topLeft = Offset(cx - half, cy - half),
                        size = androidx.compose.ui.geometry.Size(half * 2, half * 2),
                        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                drawCircle(
                    color = lineColor.copy(alpha = lineColor.alpha * 0.6f),
                    radius = step * 0.16f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
        }
    }
}
