package com.rotationcontrol.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rotationcontrol.app.core.ToggleShortcut
import com.rotationcontrol.app.data.PrefsStore

/**
 * 应用被覆盖安装后（ACTION_MY_PACKAGE_REPLACED）立即按本地保存的运行状态
 * 发布 / 刷新桌面长按单按钮快捷方式，无需等用户先打开 App。
 */
class ShortcutSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        try {
            val running = PrefsStore(context).loadRunning()
            ToggleShortcut.sync(context, running)
        } catch (_: Throwable) {
            // 忽略：快捷方式发布失败不影响应用功能
        }
    }
}
