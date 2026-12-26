package com.rotationcontrol.app.data

import com.rotationcontrol.app.core.RotationMode
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** 一次传感器采样对应的诊断结果。 */
data class SensorSample(
    val x: Float,
    val y: Float,
    val z: Float,
    /** 0..360，0° 表示顶部朝上的竖直状态。 */
    val angle: Float,
    /** 0=竖屏 1=横屏 2=反向竖屏 3=反向横屏 */
    val sector: Int,
    val detected: RotationMode,
    val flat: Boolean,
)

/**
 * 由加速度计数据推算屏幕方向。
 * 坐标定义（设备系）：x 向右，y 向上（顶部），z 垂直屏幕向外。
 *  - 竖持顶部朝上：y≈+9.8  → 0°
 *  - 顶部朝左（左侧躺/横屏）：x≈+9.8 → 90°
 *  - 顶部朝下（倒立）：y≈-9.8 → 180°
 *  - 顶部朝右（右侧躺/反向横屏）：x≈-9.8 → 270°
 */
class OrientationCalculator {

    private var lastSector = 0
    private var lastDetected: RotationMode? = null
    private var hasSample = false

    fun reset() {
        lastSector = 0
        lastDetected = null
        hasSample = false
    }

    /**
     * @param bufferEnabled 边界缓冲（±5°），在临界角度附近避免来回抖动
     * @param flatKeep      平放时保持上一次判定的方向
     */
    fun feed(x: Float, y: Float, z: Float, bufferEnabled: Boolean, flatKeep: Boolean): SensorSample {
        val rawDeg = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
        val angle = RotationController.normalizeAngle(rawDeg)
        val horizontal = sqrt(x * x + y * y)
        val flat = abs(z) > 8.0f && horizontal < 2.5f

        var sector = (((angle + 45f) % 360f) / 90f).toInt() and 3

        if (bufferEnabled && hasSample) {
            val center = lastSector * 90f
            val delta = angularDelta(angle, center)
            // 45° 分界 + 5° 缓冲
            if (abs(delta) <= 50f) sector = lastSector
        }
        if (flat && flatKeep && lastDetected != null) {
            sector = lastSector
        }

        val detected = sectorToMode(sector)
        lastSector = sector
        lastDetected = detected
        hasSample = true

        return SensorSample(
            x = x,
            y = y,
            z = z,
            angle = angle,
            sector = sector,
            detected = detected,
            flat = flat,
        )
    }

    /** 智能方向的命中角度：0/1/2/3 → USER_ROTATION。 */
    fun smartRotation(mode: RotationMode, sector: Int): Int = when (mode) {
        RotationMode.PORTRAIT_AUTO -> if (sector == 2 || sector == 3) 2 else 0
        RotationMode.LANDSCAPE_AUTO -> if (sector == 2 || sector == 3) 3 else 1
        else -> sector and 3
    }

    private fun angularDelta(angle: Float, center: Float): Float {
        var d = (angle - center) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    companion object {
        fun sectorToMode(sector: Int): RotationMode = when (sector and 3) {
            0 -> RotationMode.PORTRAIT
            1 -> RotationMode.LANDSCAPE
            2 -> RotationMode.REVERSE_PORTRAIT
            else -> RotationMode.REVERSE_LANDSCAPE
        }
    }
}
