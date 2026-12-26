package com.rotationcontrol.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.rotationcontrol.app.core.RotationMode

/** 应用方向策略的结果。 */
enum class ApplyResult { OK, NO_PERMISSION, IGNORED }

/**
 * 方向控制的唯一出口：所有对系统屏幕方向的修改都经由此类。
 *
 * 原理：通过 Settings.System 写入
 *  - ACCELEROMETER_ROTATION（是否自动旋转）
 *  - USER_ROTATION（锁定时使用的旋转角度，0/1/2/3 对应 0°/90°/180°/270°）
 * 属于「修改系统设置」特殊权限（WRITE_SETTINGS），需用户手动授予。
 */
object RotationController {

    /** 是否已获得修改系统设置的权限。 */
    fun canWrite(context: Context): Boolean =
        try {
            Settings.System.canWrite(context)
        } catch (_: Throwable) {
            false
        }

    /** 系统「自动旋转」当前是否开启。 */
    fun isSystemAutoRotateOn(context: Context): Boolean =
        try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Throwable) {
            false
        }

    /** 当前系统记录的锁定旋转角（0..3）。 */
    fun currentUserRotation(context: Context): Int =
        try {
            Settings.System.getInt(context.contentResolver, Settings.System.USER_ROTATION, 0) and 3
        } catch (_: Throwable) {
            0
        }

    /**
     * 应用策略。
     * UNSPECIFIED（不指定）不会修改任何系统设置。
     * 智能方向（PORTRAIT_AUTO / LANDSCAPE_AUTO / FULL / CLOCKWISE / COUNTER_CLOCKWISE）
     * 先锁定到初始角度，随后由前台服务根据传感器持续刷新 USER_ROTATION。
     */
    fun apply(context: Context, mode: RotationMode): ApplyResult {
        if (!mode.isDirection || mode == RotationMode.UNSPECIFIED) return ApplyResult.IGNORED
        if (!canWrite(context)) return ApplyResult.NO_PERMISSION
        return try {
            when (mode) {
                RotationMode.PORTRAIT -> setLocked(context, 0)
                RotationMode.LANDSCAPE, RotationMode.LEFT_LYING -> setLocked(context, 1)
                RotationMode.REVERSE_PORTRAIT, RotationMode.UPSIDE_DOWN -> setLocked(context, 2)
                RotationMode.REVERSE_LANDSCAPE, RotationMode.RIGHT_LYING -> setLocked(context, 3)
                RotationMode.AUTO -> setAuto(context)
                RotationMode.PORTRAIT_AUTO -> setLocked(context, 0)
                RotationMode.LANDSCAPE_AUTO -> setLocked(context, 1)
                RotationMode.FULL, RotationMode.CLOCKWISE, RotationMode.COUNTER_CLOCKWISE ->
                    setLocked(context, currentUserRotation(context))
                RotationMode.UNSPECIFIED, RotationMode.SETTINGS -> return ApplyResult.IGNORED
            }
            ApplyResult.OK
        } catch (_: Throwable) {
            ApplyResult.NO_PERMISSION
        }
    }

    /** 解锁并交给系统自动旋转。 */
    fun setAuto(context: Context): ApplyResult {
        if (!canWrite(context)) return ApplyResult.NO_PERMISSION
        return try {
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1)
            ApplyResult.OK
        } catch (_: Throwable) {
            ApplyResult.NO_PERMISSION
        }
    }

    /** 锁定到指定角度（自动旋转关闭）。 */
    fun setLocked(context: Context, rotation: Int): ApplyResult {
        if (!canWrite(context)) return ApplyResult.NO_PERMISSION
        return try {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0)
            Settings.System.putInt(cr, Settings.System.USER_ROTATION, rotation and 3)
            ApplyResult.OK
        } catch (_: Throwable) {
            ApplyResult.NO_PERMISSION
        }
    }

    /** 仅更新旋转角度（不改变自动旋转开关），供智能模式使用。 */
    fun writeUserRotation(context: Context, rotation: Int) {
        if (!canWrite(context)) return
        try {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.USER_ROTATION, rotation and 3)
        } catch (_: Throwable) {
            // 忽略系统拒绝
        }
    }

    /** 跳转到「修改系统设置」授权页。 */
    fun writeSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 获取安装未知来源应用的权限页。 */
    fun installPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 当前是否允许安装未知来源应用。 */
    fun canInstallPackages(context: Context): Boolean =
        try {
            context.packageManager.canRequestPackageInstalls()
        } catch (_: Throwable) {
            false
        }

    /** 将 rotation 索引转为中文方向名。 */
    fun rotationLabel(rotation: Int): String = when (rotation and 3) {
        0 -> "竖屏"
        1 -> "横屏"
        2 -> "反向竖屏"
        else -> "反向横屏"
    }

    /** 把角度（-180..180 的 atan2 结果）归一化为 0..360。 */
    fun normalizeAngle(raw: Float): Float {
        var a = raw % 360f
        if (a < 0) a += 360f
        return a
    }
}
