package com.rotationcontrol.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.MainActivity
import com.rotationcontrol.app.R
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.data.OrientationCalculator
import com.rotationcontrol.app.data.PrefsStore
import com.rotationcontrol.app.data.RotationController
import com.rotationcontrol.app.ui.theme.AppPalette
import com.rotationcontrol.app.ui.theme.paletteFor
import com.rotationcontrol.app.ui.theme.resolveDark

/**
 * 前台服务：只要用户处于「运行中」，就由它维持方向策略生效。
 *  - 智能方向（竖屏自动 / 横屏自动 / 全向 / 顺方向 / 反向）：监听加速度计并刷新 USER_ROTATION
 *  - 插拔电源 / 耳机：按设置覆盖当前方向
 *  - 通知栏常驻「方向控制面板」：一排可点击的圆形方向按钮，支持展开 / 折叠，点击立即生效
 *  - 通知栏常驻显示运行状态（可开启通知隐私）
 */
class RotationService : Service(), SensorEventListener {

    private val prefs by lazy { PrefsStore(applicationContext) }
    private var sensorManager: SensorManager? = null
    private var accel: Sensor? = null
    private var sensorRegistered = false
    private val calc = OrientationCalculator()
    private var activeSmartMode: RotationMode? = null
    private var lastWritten = -1
    private var powerConnected = false
    private var headsetConnected = false
    private var receiversRegistered = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val plugged = intent?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val connected = when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> true
                Intent.ACTION_POWER_DISCONNECTED -> false
                else -> plugged != 0
            }
            if (connected != powerConnected) {
                powerConnected = connected
                reapply()
            }
        }
    }

    private val headsetReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val connected = (intent?.getIntExtra("state", 0) ?: 0) == 1
            if (connected != headsetConnected) {
                headsetConnected = connected
                reapply()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppState.init(applicationContext)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        createChannel()
        readStickyStates()
        registerSystemReceivers()
        RotationEngine.service = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        // 通知栏方向按钮点击 / 展开折叠
        if (action == ACTION_NOTIF_MODE || action == ACTION_NOTIF_TOGGLE) {
            AppState.init(applicationContext)
            if (!prefs.loadRunning()) prefs.saveRunning(true)
            if (action == ACTION_NOTIF_MODE) {
                val mode = RotationMode.fromKey(intent.getStringExtra(EXTRA_MODE))
                if (mode != null && mode.isDirection && mode != RotationMode.UNSPECIFIED) {
                    AppState.applyNotificationMode(mode)
                    // 立即生效：手动覆盖当前策略，直到切换应用 / 回到本应用 / 在 App 内重新选择
                    RotationEngine.manualMode = mode
                    RotationEngine.activeMode = mode
                    startInForeground()
                    applyMode(mode)
                    updateNotification(mode)
                    return START_STICKY
                }
            } else {
                prefs.saveNotificationExpanded(!prefs.loadNotificationExpanded())
            }
            startInForeground()
            reapply()
            return START_STICKY
        }

        if (!prefs.loadRunning()) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        reapply()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopSensor()
        unregisterSystemReceivers()
        if (RotationEngine.service === this) RotationEngine.service = null
        super.onDestroy()
    }

    /** 无障碍服务检测到前台应用变化时立即调用（主线程）。 */
    fun onForegroundChanged() {
        if (prefs.loadRunning()) reapply()
    }

    // ---------------- 策略计算与应用 ----------------

    private fun readStickyStates() {
        try {
            val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            powerConnected = (battery?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        } catch (_: Throwable) {
            powerConnected = false
        }
        try {
            val headset = registerReceiver(null, IntentFilter(Intent.ACTION_HEADSET_PLUG))
            headsetConnected = (headset?.getIntExtra("state", 0) ?: 0) == 1
        } catch (_: Throwable) {
            headsetConnected = false
        }
    }

    private fun registerSystemReceivers() {
        if (receiversRegistered) return
        try {
            val powerFilter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }
            ContextCompat.registerReceiver(this, powerReceiver, powerFilter, ContextCompat.RECEIVER_EXPORTED)
            ContextCompat.registerReceiver(
                this,
                headsetReceiver,
                IntentFilter(Intent.ACTION_HEADSET_PLUG),
                ContextCompat.RECEIVER_EXPORTED,
            )
            receiversRegistered = true
        } catch (_: Throwable) {
            receiversRegistered = false
        }
    }

    private fun unregisterSystemReceivers() {
        if (!receiversRegistered) return
        try {
            unregisterReceiver(powerReceiver)
            unregisterReceiver(headsetReceiver)
        } catch (_: Throwable) {
            // 忽略重复注销
        }
        receiversRegistered = false
    }

    /** 当前生效方向：通知栏手动选择 > 耳机 > 电源 > 按应用规则 > 全局方向。 */
    private fun effectiveMode(): RotationMode {
        RotationEngine.manualMode?.let { manual ->
            if (manual.isDirection && manual != RotationMode.UNSPECIFIED) return manual
        }
        val global = prefs.loadGlobalMode()
        val fg = RotationEngine.foregroundPackage
        val rule = fg?.let { prefs.ruleOf(it) }
        val base = when {
            rule == RotationMode.UNSPECIFIED -> RotationMode.UNSPECIFIED
            rule != null -> rule
            else -> global
        }
        if (headsetConnected) {
            val headsetMode = prefs.loadHeadsetMode()
            // UNSPECIFIED 表示「跟随全局」，不覆盖当前策略
            if (headsetMode.isDirection && headsetMode != RotationMode.UNSPECIFIED) return headsetMode
        }
        if (powerConnected && prefs.loadPowerControl()) return prefs.loadPowerMode()
        return base
    }

    private fun reapply() {
        if (!prefs.loadRunning()) return
        val mode = effectiveMode()
        RotationEngine.activeMode = mode
        applyMode(mode)
        updateNotification(mode)
    }

    private fun applyMode(mode: RotationMode) {
        if (mode == RotationMode.UNSPECIFIED) {
            activeSmartMode = null
            stopSensor()
            calc.reset()
            return
        }
        if (mode.isSmart) {
            if (activeSmartMode != mode) {
                activeSmartMode = mode
                calc.reset()
                lastWritten = RotationController.currentUserRotation(this)
                // 切换智能模式时先锁定并应用初始角度，随后由传感器刷新
                RotationController.apply(this, mode)
            }
            startSensor()
        } else {
            activeSmartMode = null
            stopSensor()
            calc.reset()
            RotationController.apply(this, mode)
        }
    }

    // ---------------- 传感器（智能方向） ----------------

    private fun startSensor() {
        if (sensorRegistered) return
        val sm = sensorManager ?: return
        val sensor = accel ?: return
        try {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
            sensorRegistered = true
        } catch (_: Throwable) {
            sensorRegistered = false
        }
    }

    private fun stopSensor() {
        if (!sensorRegistered) return
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Throwable) {
            // 忽略
        }
        sensorRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val mode = activeSmartMode ?: return
        if (!prefs.loadRunning()) return
        val v = event.values
        val sample = calc.feed(v[0], v[1], v[2], bufferEnabled = true, flatKeep = true)
        val rot = calc.smartRotation(mode, sample.sector)
        if (rot != lastWritten) {
            lastWritten = rot
            RotationController.writeUserRotation(this, rot)
            updateNotification(mode)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // ---------------- 通知（含方向控制面板） ----------------

    private fun createChannel() {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "旋转控制状态",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "方向控制运行时的常驻状态通知与通知栏方向按钮"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        } catch (_: Throwable) {
            // 忽略
        }
    }

    private fun currentPalette(): AppPalette {
        val ui = AppState.ui
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val dark = resolveDark(ui.themeMode, systemDark)
        return paletteFor(ui.theme, dark)
    }

    /** 折叠态固定显示的 4 个常用方向。 */
    private val collapsedModes = listOf(
        RotationMode.PORTRAIT,
        RotationMode.LANDSCAPE,
        RotationMode.REVERSE_PORTRAIT,
        RotationMode.REVERSE_LANDSCAPE,
    )

    /** 展开态显示的按钮：跟随主界面「方向按钮」配置（最多 8 个）。 */
    private fun expandedSlots(): List<RotationMode> {
        val main = AppState.ui.mainButtons
        val ordered = RotationMode.entries.filter { it in main && it != RotationMode.UNSPECIFIED }
        val hasSettings = ordered.contains(RotationMode.SETTINGS)
        val dirs = ordered.filter { it != RotationMode.SETTINGS }
        val maxDirs = if (hasSettings) 7 else 8
        val out = dirs.take(maxDirs).toMutableList()
        if (hasSettings) out.add(RotationMode.SETTINGS)
        return out
    }

    private fun buildControlViews(
        expanded: Boolean,
        statusText: String,
        palette: AppPalette,
        activeMode: RotationMode?,
        shape: IconShape,
    ): RemoteViews {
        val layoutRes = if (expanded) R.layout.notification_controls_expanded else R.layout.notification_controls_collapsed
        val rv = RemoteViews(packageName, layoutRes)
        rv.setTextViewText(R.id.notif_title, "旋转控制")
        rv.setTextColor(R.id.notif_title, palette.fg.toArgb())
        rv.setTextViewText(R.id.notif_status, statusText)
        rv.setTextColor(R.id.notif_status, palette.muted.toArgb())
        rv.setOnClickPendingIntent(R.id.notif_root, launchAppIntent())

        val slotIds = if (expanded) SLOT_IDS_EXPANDED else SLOT_IDS_COLLAPSED
        val modes: List<RotationMode> = if (expanded) expandedSlots() else collapsedModes
        for (index in slotIds.indices) {
            val viewId = slotIds[index]
            val mode = modes.getOrNull(index)
            if (mode == null) {
                rv.setViewVisibility(viewId, View.GONE)
                continue
            }
            rv.setViewVisibility(viewId, View.VISIBLE)
            val selected = mode.isDirection && activeMode == mode
            rv.setImageViewBitmap(viewId, NotifIconRenderer.renderMode(mode, selected, palette, shape))
            rv.setOnClickPendingIntent(viewId, modeClickIntent(mode))
        }

        rv.setImageViewBitmap(R.id.notif_btn_toggle, NotifIconRenderer.renderToggle(expanded, palette, shape))
        rv.setOnClickPendingIntent(R.id.notif_btn_toggle, toggleExpandIntent())
        return rv
    }

    private fun buildNotification(mode: RotationMode?): Notification {
        val ui = AppState.ui
        val palette = currentPalette()
        val activeMode = mode ?: prefs.loadGlobalMode()
        val privacy = prefs.loadNotificationPrivacy()
        val statusText = if (privacy) "正在运行" else "正在运行 · ${activeMode.label}"
        val expanded = prefs.loadNotificationExpanded()
        val content = buildControlViews(expanded, statusText, palette, activeMode, ui.iconShape)

        val smallIcon = if (prefs.loadStatusBarTransparent()) {
            R.drawable.ic_stat_transparent
        } else {
            R.drawable.ic_stat_rotation
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(content)
            .setCustomBigContentView(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun launchAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        210,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun modeClickIntent(mode: RotationMode): PendingIntent {
        if (mode == RotationMode.SETTINGS) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_OPEN_TAB, 4)
            }
            return PendingIntent.getActivity(
                this,
                3000 + mode.ordinal,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val intent = Intent(this, RotationService::class.java)
            .setAction(ACTION_NOTIF_MODE)
            .putExtra(EXTRA_MODE, mode.key)
        return PendingIntent.getForegroundService(
            this,
            4000 + mode.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun toggleExpandIntent(): PendingIntent {
        val intent = Intent(this, RotationService::class.java).setAction(ACTION_NOTIF_TOGGLE)
        return PendingIntent.getForegroundService(
            this,
            4100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun startInForeground() {
        val notif = buildNotification(RotationEngine.activeMode ?: prefs.loadGlobalMode())
        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notif, type)
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notif)
            } catch (_: Throwable) {
                // 忽略：极端情况下系统拒绝前台服务
            }
        }
    }

    private fun updateNotification(mode: RotationMode?) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(mode))
        } catch (_: Throwable) {
            // 忽略通知更新失败
        }
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
            // 忽略
        }
    }

    companion object {
        private const val CHANNEL_ID = "rotation_status"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.rotationcontrol.app.action.START"
        const val ACTION_REFRESH = "com.rotationcontrol.app.action.REFRESH"
        const val ACTION_STOP = "com.rotationcontrol.app.action.STOP"
        const val ACTION_NOTIF_MODE = "com.rotationcontrol.app.action.NOTIF_MODE"
        const val ACTION_NOTIF_TOGGLE = "com.rotationcontrol.app.action.NOTIF_TOGGLE"
        const val EXTRA_MODE = "extra_mode"

        private val SLOT_IDS_COLLAPSED = intArrayOf(
            R.id.notif_btn_0, R.id.notif_btn_1, R.id.notif_btn_2, R.id.notif_btn_3,
        )
        private val SLOT_IDS_EXPANDED = intArrayOf(
            R.id.notif_btn_0, R.id.notif_btn_1, R.id.notif_btn_2, R.id.notif_btn_3,
            R.id.notif_btn_4, R.id.notif_btn_5, R.id.notif_btn_6, R.id.notif_btn_7,
        )

        /** 启动（或刷新）前台服务。 */
        fun start(context: Context) {
            try {
                val intent = Intent(context, RotationService::class.java).setAction(ACTION_START)
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // 忽略：后台启动受限时由下次回到前台再触发
            }
        }

        /** 若正在运行则刷新策略与通知（外观、通知设置、方向布局等变化后）。 */
        fun refresh(context: Context) {
            if (!PrefsStore(context).loadRunning()) return
            try {
                val intent = Intent(context, RotationService::class.java).setAction(ACTION_REFRESH)
                context.startService(intent)
            } catch (_: Throwable) {
                start(context)
            }
        }

        /** 停止服务。 */
        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, RotationService::class.java))
            } catch (_: Throwable) {
                // 忽略
            }
        }
    }
}
