package com.rotationcontrol.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/** 首页图标（小房子）。 */
@Composable
fun HomeGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val sw = 2.0f * u
        val roof = Path().apply {
            moveTo(3.4f * u, 11.2f * u)
            lineTo(12f * u, 4.2f * u)
            lineTo(20.6f * u, 11.2f * u)
        }
        drawPath(roof, color = tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val body = Path().apply {
            moveTo(6f * u, 10.6f * u)
            lineTo(6f * u, 19.6f * u)
            lineTo(18f * u, 19.6f * u)
            lineTo(18f * u, 10.6f * u)
        }
        drawPath(body, color = tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val door = Path().apply {
            moveTo(10f * u, 19.6f * u)
            lineTo(10f * u, 14.2f * u)
            lineTo(14f * u, 14.2f * u)
            lineTo(14f * u, 19.6f * u)
        }
        drawPath(door, color = tint, style = Stroke(sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 底部标签图标：0 外观 / 1 按应用 / 2 诊断。 */
@Composable
fun TabGlyph(index: Int, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val u = s / 24f
        val c = Offset(size.width / 2f, size.height / 2f)
        val sw = 1.9f * u
        when (index) {
            // 外观：调色盘
            0 -> {
                drawCircle(color = tint, radius = 8.2f * u, center = c, style = Stroke(sw))
                drawCircle(color = tint, radius = 1.7f * u, center = Offset(c.x - 3.4f * u, c.y - 1.0f * u))
                drawCircle(color = tint, radius = 1.7f * u, center = Offset(c.x + 0.2f * u, c.y - 3.6f * u))
                drawCircle(color = tint, radius = 1.7f * u, center = Offset(c.x + 3.2f * u, c.y + 0.2f * u))
                drawCircle(color = tint, radius = 2.1f * u, center = Offset(c.x - 2.2f * u, c.y + 3.4f * u))
            }
            // 按应用：四宫格
            1 -> {
                val sq = 6.4f * u
                val gap = 3.0f * u
                val startX = c.x - sq - gap / 2f
                val startY = c.y - sq - gap / 2f
                val cr = CornerRadius(1.8f * u, 1.8f * u)
                for (row in 0..1) for (col in 0..1) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(startX + col * (sq + gap), startY + row * (sq + gap)),
                        size = Size(sq, sq),
                        cornerRadius = cr,
                        style = Stroke(sw),
                    )
                }
            }
            // 诊断：雷达准星
            2 -> {
                drawCircle(color = tint, radius = 7.8f * u, center = c, style = Stroke(sw))
                drawCircle(color = tint, radius = 3.4f * u, center = c, style = Stroke(sw * 0.8f))
                drawLine(tint, Offset(c.x, c.y - 8.6f * u), Offset(c.x, c.y - 5.0f * u), sw, StrokeCap.Round)
                drawLine(tint, Offset(c.x, c.y + 5.0f * u), Offset(c.x, c.y + 8.6f * u), sw, StrokeCap.Round)
                drawLine(tint, Offset(c.x - 8.6f * u, c.y), Offset(c.x - 5.0f * u, c.y), sw, StrokeCap.Round)
                drawLine(tint, Offset(c.x + 5.0f * u, c.y), Offset(c.x + 8.6f * u, c.y), sw, StrokeCap.Round)
                drawCircle(color = tint, radius = 1.4f * u, center = c)
            }
            else -> {
                drawCircle(color = tint, radius = 8.0f * u, center = c, style = Stroke(sw))
            }
        }
    }
}

/** 暂停图标（两条竖线）。 */
@Composable
fun PauseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val u = s / 24f
        val c = Offset(size.width / 2f, size.height / 2f)
        val w = 4.0f * u
        val h = 11.5f * u
        val gap = 2.6f * u
        drawRoundRect(
            color = tint,
            topLeft = Offset(c.x - gap - w, c.y - h / 2f),
            size = Size(w, h),
            cornerRadius = CornerRadius(1.3f * u, 1.3f * u),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(c.x + gap, c.y - h / 2f),
            size = Size(w, h),
            cornerRadius = CornerRadius(1.3f * u, 1.3f * u),
        )
    }
}

/** 圆形「!」感叹号图标。 */
@Composable
fun AlertGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val u = s / 24f
        val c = Offset(size.width / 2f, size.height / 2f)
        val sw = 1.8f * u
        drawCircle(color = tint, radius = 10.0f * u, center = c, style = Stroke(sw))
        drawLine(tint, Offset(c.x, c.y - 5.2f * u), Offset(c.x, c.y + 1.4f * u), sw * 1.15f, StrokeCap.Round)
        drawCircle(color = tint, radius = 1.25f * u, center = Offset(c.x, c.y + 5.2f * u))
    }
}
