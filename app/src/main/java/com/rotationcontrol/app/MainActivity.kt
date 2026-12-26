package com.rotationcontrol.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.rotationcontrol.app.ui.RotationApp

class MainActivity : ComponentActivity() {

    /** 通知栏「设置」按钮等外部入口请求打开的标签页（0 首页 / 1 外观 / 2 按应用 / 3 诊断 / 4 设置）。 */
    private var requestedTab by mutableStateOf<Int?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* 拒绝也不影响核心功能 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppState.init(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOpenTabIntent(intent)
        setContent {
            RotationApp(
                requestedTab = requestedTab,
                onRequestedTabHandled = { requestedTab = null },
            )
        }
        requestNotificationPermissionIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenTabIntent(intent)
    }

    private fun handleOpenTabIntent(intent: Intent?) {
        val target = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        if (target in 0..4) {
            requestedTab = target
            intent?.removeExtra(EXTRA_OPEN_TAB)
        }
    }

    /** Android 13+ 运行通知权限（用于常驻运行状态通知）。 */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            try {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Throwable) {
                // 忽略
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "open_tab"
    }
}
