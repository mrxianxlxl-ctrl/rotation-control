package com.rotationcontrol.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.data.PrefsStore

/**
 * 无障碍服务：仅用于获知「当前前台应用的包名」，从而按应用应用方向策略。
 * 不读取、不存储任何界面内容。
 */
class RotationAccessibilityService : AccessibilityService() {

    private val prefs by lazy { PrefsStore(applicationContext) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppState.init(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // 回到本应用时清除通知栏手动覆盖，并按全局方向处理（避免沿用上一个应用的专属规则）
        if (pkg == packageName) {
            val changed = RotationEngine.foregroundPackage != pkg
            if (changed) {
                RotationEngine.manualMode = null
                RotationEngine.foregroundPackage = pkg
                if (prefs.loadRunning()) {
                    RotationEngine.service?.onForegroundChanged()
                }
            }
            return
        }
        if (pkg == "com.android.systemui") return

        val previous = RotationEngine.foregroundPackage
        if (previous != pkg) {
            // 切换前台应用：结束上一次在通知栏做的手动覆盖，重新按规则/全局应用
            RotationEngine.manualMode = null
            RotationEngine.foregroundPackage = pkg
            AppState.init(applicationContext)
            AppState.onForegroundApp(pkg)
            if (prefs.loadRunning()) {
                RotationEngine.service?.onForegroundChanged()
            }
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        /** 无障碍服务是否已在系统设置中启用。 */
        fun isEnabled(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                ) ?: return false
                enabled.split(':').any { item ->
                    item.contains(context.packageName) && item.contains("RotationAccessibilityService")
                }
            } catch (_: Throwable) {
                false
            }
        }
    }
}
