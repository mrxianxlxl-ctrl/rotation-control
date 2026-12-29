package com.rotationcontrol.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.rotationcontrol.app.core.RotationMode

/**
 * 桌面长按唯一快捷方式入口（单按钮切换）：
 *  - 当前未运行 → 开始旋转控制；
 *  - 当前运行中 → 暂停旋转控制。
 *
 * 不展示任何界面：执行切换并显示简短提示后立即结束；
 * 快捷方式自身的「开始 / 暂停」文案与图标由 [com.rotationcontrol.app.core.ToggleShortcut] 同步刷新。
 */
class ShortcutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppState.init(applicationContext)
        if (intent?.action == ACTION_SHORTCUT_TOGGLE) {
            toggleFromShortcut()
        }
        finish()
    }

    private fun toggleFromShortcut() {
        if (AppState.ui.running) {
            AppState.pauseControl()
            toast("已暂停旋转控制")
        } else {
            startFromShortcut()
        }
    }

    private fun startFromShortcut() {
        val mode = AppState.ui.globalMode
        if (!mode.isDirection || mode == RotationMode.UNSPECIFIED) {
            toast("请先在应用内选择一个旋转方向")
            openApp()
            return
        }
        when (AppState.startControl()) {
            ApplyResultCode.OK -> toast("已开始旋转控制：${mode.label}")
            ApplyResultCode.NO_PERMISSION -> {
                toast("请先授予「修改系统设置」权限")
                openApp()
            }
            ApplyResultCode.IGNORED -> {
                toast("请先在应用内选择一个旋转方向")
                openApp()
            }
        }
    }

    private fun openApp() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        } catch (_: Throwable) {
            // 忽略：极少数系统限制后台启动界面
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_SHORTCUT_TOGGLE = "com.rotationcontrol.app.action.SHORTCUT_TOGGLE"
    }
}
