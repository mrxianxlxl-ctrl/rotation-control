package com.rotationcontrol.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.rotationcontrol.app.core.RotationMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 用 Canvas 手绘每个方向策略的图标，保证风格统一且无需额外图标资源。
 * 坐标系：24x24 归一化单位。
 */
fun DrawScope.drawModeGlyph(mode: RotationMode, tint: Color) {
    val s = size.minDimension
    val u = s / 24f
    val sw = 1.9f * u
    val c = Offset(size.width / 2f, size.height / 2f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun arrowArc(center: Offset, radius: Float, start: Float, sweep: Float, width: Float = sw) {
        drawArc(
            color = tint,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = width, cap = StrokeCap.Round),
        )
        val endRad = (start + sweep) * PI / 180.0
        val ex = center.x + radius * cos(endRad).toFloat()
        val ey = center.y + radius * sin(endRad).toFloat()
        val tangent = endRad + (if (sweep >= 0) PI / 2 else -PI / 2)
        val head = 2.2f * u
        for (side in doubleArrayOf(tangent + PI * 0.78, tangent - PI * 0.78)) {
            drawLine(
                color = tint,
                start = Offset(ex, ey),
                end = Offset(ex + head * cos(side).toFloat(), ey + head * sin(side).toFloat()),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
    }

    fun phone(angle: Float, w: Float = 7.4f, h: Float = 12.8f) {
        rotate(degrees = angle, pivot = c) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(c.x - w * u / 2f, c.y - h * u / 2f),
                size = Size(w * u, h * u),
                cornerRadius = CornerRadius(1.9f * u, 1.9f * u),
                style = stroke,
            )
            // 听筒
            drawLine(
                color = tint,
                start = Offset(c.x - 1.2f * u, c.y - h * u / 2f + 1.35f * u),
                end = Offset(c.x + 1.2f * u, c.y - h * u / 2f + 1.35f * u),
                strokeWidth = sw * 0.75f,
                cap = StrokeCap.Round,
            )
            // Home 指示条
            drawLine(
                color = tint,
                start = Offset(c.x - 1.0f * u, c.y + h * u / 2f - 1.45f * u),
                end = Offset(c.x + 1.0f * u, c.y + h * u / 2f - 1.45f * u),
                strokeWidth = sw * 0.75f,
                cap = StrokeCap.Round,
            )
        }
    }

    fun autoBadge() {
        arrowArc(
            center = Offset(c.x + 6.3f * u, c.y + 5.6f * u),
            radius = 2.5f * u,
            start = -50f,
            sweep = 285f,
            width = sw * 0.82f,
        )
    }

    when (mode) {
        RotationMode.PORTRAIT -> phone(0f)
        RotationMode.LANDSCAPE, RotationMode.LEFT_LYING -> phone(90f)
        RotationMode.REVERSE_PORTRAIT, RotationMode.UPSIDE_DOWN -> phone(180f)
        RotationMode.REVERSE_LANDSCAPE, RotationMode.RIGHT_LYING -> phone(270f)

        RotationMode.AUTO -> {
            arrowArc(center = c, radius = 6.6f * u, start = -55f, sweep = 300f)
            drawCircle(color = tint, radius = 1.6f * u, center = c)
        }

        RotationMode.FULL -> {
            val r = 6.5f * u
            arrowArc(center = c, radius = r, start = -35f, sweep = 150f)
            arrowArc(center = c, radius = r, start = 145f, sweep = 150f)
        }

        RotationMode.CLOCKWISE -> {
            arrowArc(center = c, radius = 6.7f * u, start = -70f, sweep = 285f)
            // 中心顺时针小箭头
            drawLine(tint, Offset(c.x - 1.9f * u, c.y - 0.6f * u), Offset(c.x + 1.9f * u, c.y - 0.6f * u), sw * 0.8f, StrokeCap.Round)
            drawLine(tint, Offset(c.x + 1.9f * u, c.y - 0.6f * u), Offset(c.x + 0.6f * u, c.y - 1.9f * u), sw * 0.8f, StrokeCap.Round)
        }

        RotationMode.COUNTER_CLOCKWISE -> {
            arrowArc(center = c, radius = 6.7f * u, start = 70f, sweep = -285f)
            drawLine(tint, Offset(c.x + 1.9f * u, c.y - 0.6f * u), Offset(c.x - 1.9f * u, c.y - 0.6f * u), sw * 0.8f, StrokeCap.Round)
            drawLine(tint, Offset(c.x - 1.9f * u, c.y - 0.6f * u), Offset(c.x - 0.6f * u, c.y - 1.9f * u), sw * 0.8f, StrokeCap.Round)
        }

        RotationMode.PORTRAIT_AUTO -> {
            phone(0f, 6.6f, 11.4f)
            autoBadge()
        }

        RotationMode.LANDSCAPE_AUTO -> {
            phone(90f, 6.6f, 11.4f)
            autoBadge()
        }

        RotationMode.UNSPECIFIED -> {
            drawCircle(
                color = tint,
                radius = 6.6f * u,
                center = c,
                style = Stroke(
                    width = sw,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.4f * u, 2.6f * u), 0f),
                ),
            )
            drawLine(tint, Offset(c.x - 3.4f * u, c.y), Offset(c.x + 3.4f * u, c.y), sw, StrokeCap.Round)
        }

        RotationMode.SETTINGS -> {
            drawCircle(color = tint, radius = 3.0f * u, center = c, style = stroke)
            drawCircle(color = tint, radius = 6.6f * u, center = c, style = stroke)
        }
    }
}
