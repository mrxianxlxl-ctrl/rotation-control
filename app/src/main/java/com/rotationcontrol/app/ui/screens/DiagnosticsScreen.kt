package com.rotationcontrol.app.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.OrientationCalculator
import com.rotationcontrol.app.data.SensorSample
import com.rotationcontrol.app.ui.components.RowDivider
import com.rotationcontrol.app.ui.components.SectionCard
import com.rotationcontrol.app.ui.components.SectionHeading
import com.rotationcontrol.app.ui.components.ToggleRow
import com.rotationcontrol.app.ui.components.drawModeGlyph
import com.rotationcontrol.app.ui.theme.AppPalette
import com.rotationcontrol.app.ui.theme.LocalPalette
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 诊断页：测试方向 + 判定结果 + 姿态雷达 + 实时传感器数值 + 选项。 */
@Composable
fun DiagnosticsScreen(onTestMode: (RotationMode) -> Unit) {
    val p = LocalPalette.current
    val ui = AppState.ui
    val context = LocalContext.current
    var sample by remember { mutableStateOf<SensorSample?>(null) }
    val calc = remember { OrientationCalculator() }
    val bufferEnabled = rememberUpdatedState(ui.diagBuffer)
    val flatKeep = rememberUpdatedState(ui.diagFlatKeep)

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var lastUiAt = 0L
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val v = event.values
                val s = calc.feed(v[0], v[1], v[2], bufferEnabled.value, flatKeep.value)
                val now = SystemClock.uptimeMillis()
                if (now - lastUiAt >= 60L) {
                    lastUiAt = now
                    sample = s
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sm != null && accel != null) {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            try {
                sm?.unregisterListener(listener)
            } catch (_: Throwable) {
                // 忽略
            }
        }
    }

    val detected = sample?.detected ?: RotationMode.PORTRAIT
    val hasSample = sample != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))

        // ---------- 测试方向 ----------
        SectionHeading("测试方向")
        SectionCard(contentPadding = PaddingValues(10.dp)) {
            RotationMode.directions.chunked(3).forEachIndexed { rowIndex, rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowModes.forEach { mode ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onTestMode(mode) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(p.bg)
                                    .border(1.dp, p.cardBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.size(21.dp)) {
                                    drawModeGlyph(mode, p.fg)
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = mode.label,
                                color = p.fg,
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                    repeat(3 - rowModes.size) { Spacer(Modifier.weight(1f)) }
                }
                if (rowIndex < RotationMode.directions.chunked(3).lastIndex) {
                    // 行间留白由 padding 控制
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ---------- 判定结果 ----------
        SectionHeading("判定结果")
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(p.softBase),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(28.dp)) {
                        drawModeGlyph(detected, p.base)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("当前检测到的方向", color = p.muted, fontSize = 12.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hasSample) detected.label else "等待传感器数据…",
                        color = p.fg,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hasSample) {
                            "倾斜角度 ${String.format(Locale.US, "%.0f", sample?.angle ?: 0f)}°" +
                                if (sample?.flat == true) " · 平放" else ""
                        } else {
                            "请将手机朝不同方向倾斜试试"
                        },
                        color = p.muted,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 姿态雷达 ----------
        SectionCard(contentPadding = PaddingValues(0.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(26.dp),
            ) {
                RadarCanvas(sample = sample, palette = p, modifier = Modifier.fillMaxSize())
                Text("竖屏", color = p.muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp))
                Text("横屏", color = p.muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))
                Text("反向竖屏", color = p.muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp))
                Text("反向横屏", color = p.muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 2.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 实时数值 ----------
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ValueCell("X", sample?.let { String.format(Locale.US, "%.2f", it.x) } ?: "--", Modifier.weight(1f))
                ValueDivider(p)
                ValueCell("Y", sample?.let { String.format(Locale.US, "%.2f", it.y) } ?: "--", Modifier.weight(1f))
                ValueDivider(p)
                ValueCell("Z", sample?.let { String.format(Locale.US, "%.2f", it.z) } ?: "--", Modifier.weight(1f))
                ValueDivider(p)
                ValueCell(
                    "角度",
                    sample?.let { String.format(Locale.US, "%.0f°", it.angle) } ?: "--",
                    Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 选项 ----------
        SectionCard {
            ToggleRow(
                title = "平放时保持方向",
                subtitle = "手机水平放置时，保持上一次判定的方向",
                checked = ui.diagFlatKeep,
                onCheckedChange = { AppState.setDiagFlatKeep(it) },
            )
            RowDivider()
            ToggleRow(
                title = "边界缓冲（±5°）",
                subtitle = "接近临界角度时增加 5° 容差，避免方向来回抖动",
                checked = ui.diagBuffer,
                onCheckedChange = { AppState.setDiagBuffer(it) },
            )
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ValueCell(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = p.muted, fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        Text(text = value, color = p.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ValueDivider(p: AppPalette) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(p.divider),
    )
}

/** 圆盘雷达：显示当前倾斜方向的扇区、指针与指示点。 */
@Composable
private fun RadarCanvas(sample: SensorSample?, palette: AppPalette, modifier: Modifier = Modifier) {
    val p = palette
    val angle = sample?.angle ?: 0f
    val flat = sample?.flat == true
    Canvas(modifier = modifier) {
        val side = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = side / 2f * 0.88f
        val thin = 1.2.dp.toPx()

        // 底盘
        drawCircle(color = p.bg, radius = r * 1.0f, center = center)
        // 同心圆
        drawCircle(color = p.cardBorder, radius = r, center = center, style = Stroke(1.6.dp.toPx()))
        drawCircle(color = p.cardBorder, radius = r * 0.66f, center = center, style = Stroke(thin))
        drawCircle(color = p.cardBorder, radius = r * 0.33f, center = center, style = Stroke(thin))
        // 十字线
        drawLine(p.cardBorder, Offset(center.x - r, center.y), Offset(center.x + r, center.y), thin)
        drawLine(p.cardBorder, Offset(center.x, center.y - r), Offset(center.x, center.y + r), thin)
        // 45° 刻度
        for (i in 0 until 4) {
            val a = Math.toRadians((45.0 + i * 90.0))
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color = p.cardBorder,
                start = Offset(center.x + dx * r * 0.9f, center.y + dy * r * 0.9f),
                end = Offset(center.x + dx * r, center.y + dy * r),
                strokeWidth = thin,
                cap = StrokeCap.Round,
            )
        }

        if (sample != null) {
            // Canvas 角度：0° 在 3 点钟方向；物理 0° 对应顶部 → 减 90°
            val canvasAngle = angle - 90f
            val rad = Math.toRadians(canvasAngle.toDouble())

            // 紫色扇区（当前方向的 ±45°）
            val sectorRadius = r * 0.86f
            drawArc(
                color = p.base.copy(alpha = if (flat) 0.10f else 0.22f),
                startAngle = canvasAngle - 45f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(center.x - sectorRadius, center.y - sectorRadius),
                size = Size(sectorRadius * 2f, sectorRadius * 2f),
            )
            // 扇区弧边
            drawArc(
                color = p.base.copy(alpha = 0.5f),
                startAngle = canvasAngle - 45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - sectorRadius, center.y - sectorRadius),
                size = Size(sectorRadius * 2f, sectorRadius * 2f),
                style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round),
            )

            // 指针
            val needleLen = sectorRadius * 0.82f
            val tip = Offset(
                center.x + needleLen * cos(rad).toFloat(),
                center.y + needleLen * sin(rad).toFloat(),
            )
            drawLine(
                color = p.base.copy(alpha = if (flat) 0.45f else 0.95f),
                start = center,
                end = tip,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // 指示点
            drawCircle(color = Color.White, radius = 7.dp.toPx(), center = tip)
            drawCircle(color = p.base.copy(alpha = if (flat) 0.5f else 1f), radius = 5.dp.toPx(), center = tip)
        }

        // 中心点
        drawCircle(color = p.card, radius = 8.5.dp.toPx(), center = center)
        drawCircle(color = p.base, radius = 5.5.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
        drawCircle(color = p.base, radius = 1.8.dp.toPx(), center = center)
    }
}
