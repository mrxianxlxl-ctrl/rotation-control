package com.rotationcontrol.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 内置线性图标（24×24 归一化坐标），替代 Material Icons 依赖，保证离线可构建、风格统一。
 */

@Composable
fun CheckGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val w = 2.6f * u
        val path = Path().apply {
            moveTo(5f * u, 12.5f * u)
            lineTo(10f * u, 17.5f * u)
            lineTo(19f * u, 7f * u)
        }
        drawPath(path, color = tint, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ChevronRightGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(9f * u, 5f * u)
            lineTo(16f * u, 12f * u)
            lineTo(9f * u, 19f * u)
        }
        drawPath(
            path,
            color = tint,
            style = Stroke(width = 2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun ArrowBackGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val w = 2.3f * u
        drawLine(tint, Offset(19f * u, 12f * u), Offset(5.5f * u, 12f * u), w, StrokeCap.Round)
        drawLine(tint, Offset(5.5f * u, 12f * u), Offset(11f * u, 6.5f * u), w, StrokeCap.Round)
        drawLine(tint, Offset(5.5f * u, 12f * u), Offset(11f * u, 17.5f * u), w, StrokeCap.Round)
    }
}

@Composable
fun MoreVertGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val cx = size.width / 2f
        drawCircle(tint, radius = 1.9f * u, center = Offset(cx, 5.4f * u))
        drawCircle(tint, radius = 1.9f * u, center = Offset(cx, 12f * u))
        drawCircle(tint, radius = 1.9f * u, center = Offset(cx, 18.6f * u))
    }
}

@Composable
fun SearchGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val c = Offset(10.5f * u, 10.5f * u)
        drawCircle(tint, radius = 6.2f * u, center = c, style = Stroke(2.2f * u))
        drawLine(tint, Offset(15.3f * u, 15.3f * u), Offset(19.6f * u, 19.6f * u), 2.5f * u, StrokeCap.Round)
    }
}

@Composable
fun CloseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val w = 2.4f * u
        drawLine(tint, Offset(6f * u, 6f * u), Offset(18f * u, 18f * u), w, StrokeCap.Round)
        drawLine(tint, Offset(18f * u, 6f * u), Offset(6f * u, 18f * u), w, StrokeCap.Round)
    }
}

@Composable
fun GearGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(tint, radius = 5.6f * u, center = c, style = Stroke(2.2f * u))
        drawCircle(tint, radius = 1.9f * u, center = c)
        for (i in 0 until 8) {
            val a = i * PI / 4.0
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color = tint,
                start = Offset(c.x + dx * 6.6f * u, c.y + dy * 6.6f * u),
                end = Offset(c.x + dx * 9.0f * u, c.y + dy * 9.0f * u),
                strokeWidth = 2.6f * u,
                cap = StrokeCap.Round,
            )
        }
    }
}
