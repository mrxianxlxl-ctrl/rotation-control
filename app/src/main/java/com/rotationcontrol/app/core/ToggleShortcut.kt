package com.rotationcontrol.app.core

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.rotationcontrol.app.R
import com.rotationcontrol.app.ShortcutActivity

/**
 * 桌面长按快捷方式（单按钮切换）：
 *  - 未运行：显示「开始」，点击后开始旋转控制；
 *  - 运行中：显示「暂停」，点击后暂停旋转控制。
 *
 * 使用系统动态快捷方式（ShortcutManagerCompat）实现文案与图标随状态切换，
 * 每次只发布 1 个快捷方式，保证长按桌面图标只出现一个按钮。
 */
object ToggleShortcut {

    const val SHORTCUT_ID = "shortcut_toggle"

    /** 根据当前运行状态刷新快捷方式文案与图标；失败静默忽略（个别桌面不支持动态快捷方式）。 */
    fun sync(context: Context, running: Boolean) {
        try {
            val app = context.applicationContext
            val shortLabel = app.getString(if (running) R.string.shortcut_pause_short else R.string.shortcut_start_short)
            val longLabel = app.getString(if (running) R.string.shortcut_pause_long else R.string.shortcut_start_long)
            val iconRes = if (running) R.drawable.ic_shortcut_pause else R.drawable.ic_shortcut_start
            val intent = Intent(app, ShortcutActivity::class.java).apply {
                action = ShortcutActivity.ACTION_SHORTCUT_TOGGLE
            }
            val shortcut = ShortcutInfoCompat.Builder(app, SHORTCUT_ID)
                .setShortLabel(shortLabel)
                .setLongLabel(longLabel)
                .setIcon(IconCompat.createWithResource(app, iconRes))
                .setIntent(intent)
                .build()
            // setDynamicShortcuts 会用当前列表替换全部动态快捷方式，确保只存在这一个按钮
            ShortcutManagerCompat.setDynamicShortcuts(app, listOf(shortcut))
        } catch (_: Throwable) {
            // 忽略：部分定制桌面/系统不支持或限制了动态快捷方式
        }
    }
}
