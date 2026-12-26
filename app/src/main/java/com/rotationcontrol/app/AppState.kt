package com.rotationcontrol.app

import android.content.Context
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.AppThemeMode
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.data.PrefsStore
import com.rotationcontrol.app.data.RotationController
import com.rotationcontrol.app.data.ThemeConfig
import com.rotationcontrol.app.service.RotationEngine
import com.rotationcontrol.app.service.RotationService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 界面状态的唯一数据源（表现层状态持有者）。
 * 所有修改都先持久化到 [PrefsStore]，再更新可观察状态并触发必要副作用（如重启服务）。
 */
data class AppUiState(
    val ready: Boolean = false,
    val running: Boolean = false,
    val globalMode: RotationMode = RotationMode.PORTRAIT,
    val theme: ThemeConfig = ThemeConfig.Default,
    val iconShape: IconShape = IconShape.CIRCLE,
    val statusBarTransparent: Boolean = false,
    val mainButtons: Set<RotationMode> = PrefsStore.DEFAULT_MAIN_BUTTONS.toSet(),
    val appRules: Map<String, RotationMode> = emptyMap(),
    val recentApps: List<String> = emptyList(),
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val powerControl: Boolean = false,
    val powerMode: RotationMode = RotationMode.LANDSCAPE,
    /** 连接耳机时的方向；UNSPECIFIED 表示跟随全局。 */
    val headsetMode: RotationMode = RotationMode.UNSPECIFIED,
    val showSystemWarning: Boolean = true,
    val notificationPrivacy: Boolean = false,
    val diagFlatKeep: Boolean = true,
    val diagBuffer: Boolean = true,
    /** 最近一次检测到的前台应用包名（无障碍服务可用时）。 */
    val foregroundPackage: String? = null,
    /** 设置页填写的可选 GitHub Token（仅本机保存，用于更新检查请求）。 */
    val githubToken: String = "",
)

object AppState {

    private lateinit var app: Context
    private lateinit var store: PrefsStore

    var ui by mutableStateOf(AppUiState())
        private set

    val context: Context get() = app

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        store = PrefsStore(app)
        reload()
    }

    fun reload() {
        ui = AppUiState(
            ready = true,
            running = store.loadRunning(),
            globalMode = store.loadGlobalMode(),
            theme = store.loadTheme(),
            iconShape = store.loadIconShape(),
            statusBarTransparent = store.loadStatusBarTransparent(),
            mainButtons = store.loadMainButtons().mapNotNull { RotationMode.fromKey(it) }.toSet()
                .ifEmpty { PrefsStore.DEFAULT_MAIN_BUTTONS.toSet() },
            appRules = store.loadAppRulesSync(),
            recentApps = store.loadRecentApps(),
            themeMode = store.loadThemeMode(),
            powerControl = store.loadPowerControl(),
            powerMode = store.loadPowerMode(),
            headsetMode = store.loadHeadsetMode(),
            showSystemWarning = store.loadShowSystemWarning(),
            notificationPrivacy = store.loadNotificationPrivacy(),
            diagFlatKeep = store.loadDiagFlatKeep(),
            diagBuffer = store.loadDiagBuffer(),
            foregroundPackage = ui.foregroundPackage,
            githubToken = store.loadGithubToken(),
        )
    }

    // ---------------- 方向控制 ----------------

    /** 点击主界面方向图标：保存为全局方向，并立即开始控制。 */
    fun selectDirection(mode: RotationMode): ApplyResultCode {
        if (!mode.isDirection) return ApplyResultCode.IGNORED
        RotationEngine.manualMode = null
        store.saveGlobalMode(mode)
        if (mode == RotationMode.UNSPECIFIED) {
            // 不指定：释放控制，若正在运行则回到待机并恢复系统自动旋转
            if (ui.running) {
                store.saveRunning(false)
                RotationService.stop(app)
                if (RotationController.canWrite(app)) RotationController.setAuto(app)
            }
            ui = ui.copy(globalMode = mode, running = false)
            return ApplyResultCode.OK
        }
        val res = RotationController.apply(app, mode)
        if (res == com.rotationcontrol.app.data.ApplyResult.NO_PERMISSION) {
            // 没有权限时仍保留选择，但不标记为运行中
            ui = ui.copy(globalMode = mode)
            return ApplyResultCode.NO_PERMISSION
        }
        store.saveRunning(true)
        ui = ui.copy(globalMode = mode, running = true)
        RotationService.start(app)
        return ApplyResultCode.OK
    }

    /** 点击「开始」：按当前选中的全局方向启动控制。 */
    fun startControl(): ApplyResultCode {
        val mode = ui.globalMode
        if (!mode.isDirection) return ApplyResultCode.IGNORED
        if (mode == RotationMode.UNSPECIFIED) return ApplyResultCode.IGNORED
        RotationEngine.manualMode = null
        val res = RotationController.apply(app, mode)
        if (res == com.rotationcontrol.app.data.ApplyResult.NO_PERMISSION) return ApplyResultCode.NO_PERMISSION
        store.saveRunning(true)
        ui = ui.copy(running = true)
        RotationService.start(app)
        return ApplyResultCode.OK
    }

    /** 点击「暂停」：停止服务并归还系统自动旋转。 */
    fun pauseControl() {
        RotationEngine.manualMode = null
        store.saveRunning(false)
        ui = ui.copy(running = false)
        RotationService.stop(app)
        if (RotationController.canWrite(app)) RotationController.setAuto(app)
    }

    /**
     * 用户在通知栏点击方向按钮时调用（由 [RotationService] 处理）。
     * 更新全局方向并保持运行状态，使主界面同步高亮。
     */
    fun applyNotificationMode(mode: RotationMode) {
        if (!mode.isDirection || mode == RotationMode.UNSPECIFIED) return
        store.saveGlobalMode(mode)
        store.saveRunning(true)
        ui = ui.copy(globalMode = mode, running = true)
    }

    /** 诊断页的「测试方向」：直接应用一次，不改变运行状态。 */
    fun testApply(mode: RotationMode): ApplyResultCode {
        return when (RotationController.apply(app, mode)) {
            com.rotationcontrol.app.data.ApplyResult.OK -> ApplyResultCode.OK
            com.rotationcontrol.app.data.ApplyResult.NO_PERMISSION -> ApplyResultCode.NO_PERMISSION
            else -> ApplyResultCode.IGNORED
        }
    }

    // ---------------- 按应用策略 ----------------

    fun setAppRule(pkg: String, mode: RotationMode?) {
        store.saveAppRule(pkg, mode)
        RotationEngine.manualMode = null
        val next = ui.appRules.toMutableMap()
        if (mode == null || !mode.isDirection) next.remove(pkg) else next[pkg] = mode
        ui = ui.copy(appRules = next)
    }

    /** 无障碍服务回调：记录最近使用的应用并感知前台变化。 */
    fun onForegroundApp(pkg: String) {
        if (pkg == app.packageName) return
        val recent = store.loadRecentApps()
        if (recent.firstOrNull() != pkg) store.pushRecentApp(pkg)
        ui = ui.copy(
            recentApps = store.loadRecentApps(),
            foregroundPackage = pkg,
        )
    }

    fun clearRecentApps() {
        store.clearRecentApps()
        ui = ui.copy(recentApps = emptyList())
    }

    // ---------------- 外观 ----------------

    fun themeMutate(transform: (ThemeConfig) -> ThemeConfig) {
        val next = transform(ui.theme)
        store.saveTheme(next)
        ui = ui.copy(theme = next)
        RotationService.refresh(app)
    }

    fun resetTheme() {
        store.saveTheme(ThemeConfig.Default)
        ui = ui.copy(theme = ThemeConfig.Default)
        RotationService.refresh(app)
    }

    fun setIconShape(shape: IconShape) {
        store.saveIconShape(shape)
        ui = ui.copy(iconShape = shape)
        RotationService.refresh(app)
    }

    fun setStatusBarTransparent(v: Boolean) {
        store.saveStatusBarTransparent(v)
        ui = ui.copy(statusBarTransparent = v)
        RotationService.refresh(app)
    }

    fun toggleMainButton(mode: RotationMode) {
        val next = ui.mainButtons.toMutableSet()
        if (!next.add(mode)) next.remove(mode)
        if (next.isEmpty()) return
        store.saveMainButtons(next.map { it.key }.toSet())
        ui = ui.copy(mainButtons = next)
        RotationService.refresh(app)
    }

    fun resetMainButtons() {
        val def = PrefsStore.DEFAULT_MAIN_BUTTONS.toSet()
        store.saveMainButtons(def.map { it.key }.toSet())
        ui = ui.copy(mainButtons = def)
        RotationService.refresh(app)
    }

    // ---------------- 设置 ----------------

    fun setThemeMode(mode: AppThemeMode) {
        store.saveThemeMode(mode)
        ui = ui.copy(themeMode = mode)
        RotationService.refresh(app)
    }

    fun setPowerControl(v: Boolean) {
        store.savePowerControl(v)
        ui = ui.copy(powerControl = v)
    }

    fun setPowerMode(mode: RotationMode) {
        store.savePowerMode(mode)
        ui = ui.copy(powerMode = mode)
    }

    fun setHeadsetMode(mode: RotationMode) {
        store.saveHeadsetMode(mode)
        ui = ui.copy(headsetMode = mode)
    }

    fun setShowSystemWarning(v: Boolean) {
        store.saveShowSystemWarning(v)
        ui = ui.copy(showSystemWarning = v)
    }

    fun setNotificationPrivacy(v: Boolean) {
        store.saveNotificationPrivacy(v)
        ui = ui.copy(notificationPrivacy = v)
        RotationService.refresh(app)
    }

    // ---------------- 更新检查 ----------------

    /** 记录一次更新检查尝试（成功或失败都记录，静默检查据此退避，避免反复请求触发限流）。 */
    fun markUpdateChecked() {
        store.saveLastUpdateCheck(System.currentTimeMillis())
    }

    fun lastUpdateCheck(): Long = store.loadLastUpdateCheck()

    /** 记录一次成功的更新检查（200 / 304 均算成功）。 */
    fun markUpdateSucceeded() {
        val now = System.currentTimeMillis()
        store.saveLastUpdateCheck(now)
        store.saveUpdateLastSuccess(now)
    }

    /** 上次成功检查时间；老版本仅记录 last_update_check，这里做一次兼容回退。 */
    fun lastUpdateSuccess(): Long {
        val saved = store.loadUpdateLastSuccess()
        return if (saved >= 0L) saved else store.loadLastUpdateCheck()
    }

    /** 403/429 退避截止时间（0 表示无退避）。 */
    fun updateRateLimitedUntil(): Long = store.loadUpdateRateLimitUntil()

    /**
     * 保存或清除 GitHub Token（去空白）。保存后解除 403 退避并清空 ETag，
     * 让下一次检查以新身份重新请求。
     */
    fun setGithubToken(token: String) {
        val cleaned = token.trim().filterNot { it == '\r' || it == '\n' || it == ' ' || it == '\t' }
        store.saveGithubToken(cleaned)
        store.saveUpdateRateLimitUntil(0L)
        store.saveUpdateEtag("")
        ui = ui.copy(githubToken = cleaned)
    }

    // ---------------- 诊断选项 ----------------

    fun setDiagFlatKeep(v: Boolean) {
        store.saveDiagFlatKeep(v)
        ui = ui.copy(diagFlatKeep = v)
    }

    fun setDiagBuffer(v: Boolean) {
        store.saveDiagBuffer(v)
        ui = ui.copy(diagBuffer = v)
    }
}

/** 对界面隐藏数据层枚举的轻量结果类型。 */
enum class ApplyResultCode { OK, NO_PERMISSION, IGNORED }
