package com.rotationcontrol.app.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.ui.theme.AppPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 为通知栏 RemoteViews 渲染圆形方向按钮位图。
 * 纯 android.graphics 实现，与 App 内 Compose 手绘图标风格保持一致。
 */
object NotifIconRenderer {

    private const val SIZE = 128

    fun renderMode(
        mode: RotationMode,
        selected: Boolean,
        palette: AppPalette,
        shape: IconShape,
    ): Bitmap {
        val size = SIZE.toFloat()
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val u = size / 24f
        val sw = 1.9f * u

        // 背景形状
        val bgColor = if (selected) palette.selBg else palette.card
        val borderColor = if (selected) palette.selBg else palette.cardBorder
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor.toArgb() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor.toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * u
        }
        val inset = 1.2f * u
        val left = inset
        val top = inset
        val right = size - inset
        val bottom = size - inset
        if (shape != IconShape.PLAIN || selected) {
            when (shape) {
                IconShape.CIRCLE -> {
                    canvas.drawCircle(cx, cy, size / 2f - inset, bgPaint)
                    canvas.drawCircle(cx, cy, size / 2f - inset, borderPaint)
                }

                IconShape.ROUNDED -> {
                    val rad = size * 0.34f
                    canvas.drawRoundRect(left, top, right, bottom, rad, rad, bgPaint)
                    canvas.drawRoundRect(left, top, right, bottom, rad, rad, borderPaint)
                }

                IconShape.SQUARE -> {
                    val rad = size * 0.14f
                    canvas.drawRoundRect(left, top, right, bottom, rad, rad, bgPaint)
                    canvas.drawRoundRect(left, top, right, bottom, rad, rad, borderPaint)
                }

                IconShape.PLAIN -> canvas.drawRect(left, top, right, bottom, bgPaint)
            }
        }

        val fg = (if (selected) palette.selFg else palette.fg).toArgb()
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            style = Paint.Style.FILL
        }
        drawGlyph(canvas, mode, cx, cy, u, sw, stroke, fill)
        return bmp
    }

    /** 展开 / 收起按钮：圆形浅底 + 上下箭头。 */
    fun renderToggle(expanded: Boolean, palette: AppPalette, shape: IconShape = IconShape.CIRCLE): Bitmap {
        val size = SIZE.toFloat()
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val u = size / 24f
        val sw = 2.1f * u
        val inset = 1.2f * u

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.card.toArgb() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.cardBorder.toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * u
        }
        if (shape == IconShape.CIRCLE || shape == IconShape.ROUNDED || shape == IconShape.SQUARE) {
            val rad = when (shape) {
                IconShape.CIRCLE -> size / 2f - inset
                IconShape.ROUNDED -> size * 0.34f
                else -> size * 0.14f
            }
            if (shape == IconShape.CIRCLE) {
                canvas.drawCircle(cx, cy, rad, bgPaint)
                canvas.drawCircle(cx, cy, rad, borderPaint)
            } else {
                canvas.drawRoundRect(inset, inset, size - inset, size - inset, rad, rad, bgPaint)
                canvas.drawRoundRect(inset, inset, size - inset, size - inset, rad, rad, borderPaint)
            }
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.fg.toArgb()
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dir = if (expanded) -1f else 1f
        val path = android.graphics.Path().apply {
            moveTo(cx - 4.6f * u, cy - 1.8f * u * dir)
            lineTo(cx, cy + 2.8f * u * dir)
            lineTo(cx + 4.6f * u, cy - 1.8f * u * dir)
        }
        canvas.drawPath(path, paint)
        return bmp
    }

    private fun drawGlyph(
        canvas: Canvas,
        mode: RotationMode,
        cx: Float,
        cy: Float,
        u: Float,
        sw: Float,
        stroke: Paint,
        fill: Paint,
    ) {
        val thinStroke = Paint(stroke).apply { strokeWidth = sw * 0.75f }

        fun phone(angleDeg: Float, w: Float = 7.4f, h: Float = 12.8f) {
            val save = canvas.save()
            canvas.rotate(angleDeg, cx, cy)
            val l = cx - w * u / 2f
            val t = cy - h * u / 2f
            val r = cx + w * u / 2f
            val b = cy + h * u / 2f
            canvas.drawRoundRect(l, t, r, b, 1.9f * u, 1.9f * u, stroke)
            canvas.drawLine(cx - 1.2f * u, t + 1.35f * u, cx + 1.2f * u, t + 1.35f * u, thinStroke)
            canvas.drawLine(cx - 1.0f * u, b - 1.45f * u, cx + 1.0f * u, b - 1.45f * u, thinStroke)
            canvas.restoreToCount(save)
        }

        fun arrowArc(ccx: Float, ccy: Float, radius: Float, start: Float, sweep: Float, width: Float = sw) {
            val p = Paint(stroke).apply { strokeWidth = width }
            canvas.drawArc(ccx - radius, ccy - radius, ccx + radius, ccy + radius, start, sweep, false, p)
            val endRad = Math.toRadians((start + sweep).toDouble())
            val ex = ccx + radius * cos(endRad).toFloat()
            val ey = ccy + radius * sin(endRad).toFloat()
            val tangent = endRad + (if (sweep >= 0) PI / 2 else -PI / 2)
            val head = 2.2f * u
            for (delta in doubleArrayOf(PI * 0.78, -PI * 0.78)) {
                val a = tangent + delta
                canvas.drawLine(ex, ey, ex + head * cos(a).toFloat(), ey + head * sin(a).toFloat(), p)
            }
        }

        fun autoBadge() {
            arrowArc(cx + 6.3f * u, cy + 5.6f * u, 2.5f * u, -50f, 285f, sw * 0.82f)
        }

        when (mode) {
            RotationMode.PORTRAIT -> phone(0f)
            RotationMode.LANDSCAPE, RotationMode.LEFT_LYING -> phone(90f)
            RotationMode.REVERSE_PORTRAIT, RotationMode.UPSIDE_DOWN -> phone(180f)
            RotationMode.REVERSE_LANDSCAPE, RotationMode.RIGHT_LYING -> phone(270f)

            RotationMode.AUTO -> {
                arrowArc(cx, cy, 6.6f * u, -55f, 300f)
                canvas.drawCircle(cx, cy, 1.6f * u, fill)
            }

            RotationMode.FULL -> {
                arrowArc(cx, cy, 6.5f * u, -35f, 150f)
                arrowArc(cx, cy, 6.5f * u, 145f, 150f)
            }

            RotationMode.CLOCKWISE -> {
                arrowArc(cx, cy, 6.7f * u, -70f, 285f)
                canvas.drawLine(cx - 1.9f * u, cy - 0.6f * u, cx + 1.9f * u, cy - 0.6f * u, thinStroke)
                canvas.drawLine(cx + 1.9f * u, cy - 0.6f * u, cx + 0.6f * u, cy - 1.9f * u, thinStroke)
            }

            RotationMode.COUNTER_CLOCKWISE -> {
                arrowArc(cx, cy, 6.7f * u, 70f, -285f)
                canvas.drawLine(cx + 1.9f * u, cy - 0.6f * u, cx - 1.9f * u, cy - 0.6f * u, thinStroke)
                canvas.drawLine(cx - 1.9f * u, cy - 0.6f * u, cx - 0.6f * u, cy - 1.9f * u, thinStroke)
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
                val dashed = Paint(stroke).apply {
                    strokeWidth = sw
                    pathEffect = DashPathEffect(floatArrayOf(2.4f * u, 2.6f * u), 0f)
                }
                canvas.drawCircle(cx, cy, 6.6f * u, dashed)
                canvas.drawLine(cx - 3.4f * u, cy, cx + 3.4f * u, cy, stroke)
            }

            RotationMode.SETTINGS -> {
                canvas.drawCircle(cx, cy, 5.6f * u, stroke)
                canvas.drawCircle(cx, cy, 1.9f * u, fill)
                for (i in 0 until 8) {
                    val a = i * PI / 4.0
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    canvas.drawLine(
                        cx + dx * 6.6f * u,
                        cy + dy * 6.6f * u,
                        cx + dx * 9.0f * u,
                        cy + dy * 9.0f * u,
                        Paint(stroke).apply { strokeWidth = 2.6f * u },
                    )
                }
            }
        }
    }
}
