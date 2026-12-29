package com.rotationcontrol.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.ApplyResultCode
import com.rotationcontrol.app.BuildConfig
import com.rotationcontrol.app.core.AppConfig
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.RotationController
import com.rotationcontrol.app.data.UpdateChecker
import com.rotationcontrol.app.data.UpdateException
import com.rotationcontrol.app.service.RotationAccessibilityService
import com.rotationcontrol.app.service.RotationService
import com.rotationcontrol.app.ui.components.ArrowBackGlyph
import com.rotationcontrol.app.ui.components.GearGlyph
import com.rotationcontrol.app.ui.components.HomeGlyph
import com.rotationcontrol.app.ui.components.InfoDialog
import com.rotationcontrol.app.ui.components.ModeButton
import com.rotationcontrol.app.ui.components.MoreVertGlyph
import com.rotationcontrol.app.ui.components.OptionItem
import com.rotationcontrol.app.ui.components.OptionPickerDialog
import com.rotationcontrol.app.ui.components.TabGlyph
import com.rotationcontrol.app.ui.components.UpdateDialogHost
import com.rotationcontrol.app.ui.components.UpdateDialogState
import com.rotationcontrol.app.ui.screens.AppearanceScreen
import com.rotationcontrol.app.ui.screens.DiagnosticsScreen
import com.rotationcontrol.app.ui.screens.HomeScreen
import com.rotationcontrol.app.ui.screens.PerAppScreen
import com.rotationcontrol.app.ui.screens.SettingsScreen
import com.rotationcontrol.app.ui.theme.LocalDarkTheme
import com.rotationcontrol.app.ui.theme.LocalIconShape
import com.rotationcontrol.app.ui.theme.LocalPalette
import com.rotationcontrol.app.ui.theme.paletteFor
import com.rotationcontrol.app.ui.theme.resolveDark
import androidx.compose.foundation.layout.systemBarsPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class InfoKind { LICENSES, PRIVACY, ABOUT }

/** 点击「检查更新」后的冷却时间：期间按钮禁用，避免连续点击（要求 3~5 秒）。 */
private const val UPDATE_CLICK_COOLDOWN_MS = 4_000L

/**
 * 应用根界面：顶部标题栏 + 方向图标行 + 页面内容 + 底部五标签（首页 / 外观 / 按应用 / 诊断 / 设置）+ 全局弹窗。
 *
 * @param requestedTab 外部入口（如通知栏「设置」按钮）请求打开的标签页；处理完成后调用 [onRequestedTabHandled]
 */
@Composable
fun RotationApp(
    requestedTab: Int? = null,
    onRequestedTabHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val ui = AppState.ui
    val systemDark = isSystemInDarkTheme()
    val dark = resolveDark(ui.themeMode, systemDark)
    val palette = remember(ui.themeMode, ui.theme, systemDark) { paletteFor(ui.theme, resolveDark(ui.themeMode, systemDark)) }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var infoKind by remember { mutableStateOf<InfoKind?>(null) }
    var permissionDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var writeGranted by remember { mutableStateOf(RotationController.canWrite(context)) }
    var accessibilityEnabled by remember { mutableStateOf(RotationAccessibilityService.isEnabled(context)) }
    var systemAutoOn by remember { mutableStateOf(RotationController.isSystemAutoRotateOn(context)) }
    var ruleDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var updateDialog by remember { mutableStateOf<UpdateDialogState?>(null) }
    var updateInFlight by remember { mutableStateOf(false) }
    var updateCooldownUntil by remember { mutableStateOf(0L) }
    var updateClock by remember { mutableStateOf(System.currentTimeMillis()) }

    // 检查更新冷却倒计时：点击后 4 秒内两个入口（设置行 / 三点菜单）均不可点击
    LaunchedEffect(updateCooldownUntil) {
        val end = updateCooldownUntil
        if (end > System.currentTimeMillis()) {
            while (true) {
                val now = System.currentTimeMillis()
                updateClock = now
                if (now >= end) break
                delay(200)
            }
        }
    }
    val updateCooldownSeconds = (((updateCooldownUntil - updateClock) + 999L) / 1000L).coerceAtLeast(0L).toInt()
    val updateBusy = updateInFlight ||
        updateDialog is UpdateDialogState.Checking ||
        updateDialog is UpdateDialogState.Downloading

    // 外部入口（通知栏「设置」按钮等）请求切换标签页
    LaunchedEffect(requestedTab) {
        if (requestedTab != null && requestedTab in 0..4) {
            tab = requestedTab
            onRequestedTabHandled()
        }
    }

    // 状态栏图标深浅跟随页面明暗
    val view = LocalView.current
    SideEffect {
        val activity = context as? Activity
        if (activity != null && !view.isInEditMode) {
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    fun refreshSystemState() {
        val granted = RotationController.canWrite(context)
        writeGranted = granted
        accessibilityEnabled = RotationAccessibilityService.isEnabled(context)
        systemAutoOn = RotationController.isSystemAutoRotateOn(context)
    }

    // 回到前台时刷新权限/系统状态，并继续因授权而挂起的操作
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = RotationController.canWrite(context)
                writeGranted = granted
                accessibilityEnabled = RotationAccessibilityService.isEnabled(context)
                systemAutoOn = RotationController.isSystemAutoRotateOn(context)
                if (AppState.ui.running) RotationService.refresh(context)
                if (granted) {
                    pendingAction?.let { act ->
                        pendingAction = null
                        act()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ---------------- 业务动作 ----------------

    fun handleSelectDirection(mode: RotationMode) {
        if (mode == RotationMode.SETTINGS) {
            tab = 4
            return
        }
        when (AppState.selectDirection(mode)) {
            ApplyResultCode.OK -> refreshSystemState()
            ApplyResultCode.NO_PERMISSION -> {
                pendingAction = { handleSelectDirection(mode) }
                permissionDialog = true
            }
            ApplyResultCode.IGNORED -> Unit
        }
    }

    fun handleStart() {
        when (AppState.startControl()) {
            ApplyResultCode.OK -> refreshSystemState()
            ApplyResultCode.NO_PERMISSION -> {
                pendingAction = { handleStart() }
                permissionDialog = true
            }
            ApplyResultCode.IGNORED -> Unit
        }
    }

    fun handlePause() {
        AppState.pauseControl()
        refreshSystemState()
    }

    fun handleTestMode(mode: RotationMode) {
        when (AppState.testApply(mode)) {
            ApplyResultCode.OK -> {
                Toast.makeText(context, "已应用：${mode.label}", Toast.LENGTH_SHORT).show()
                refreshSystemState()
            }
            ApplyResultCode.NO_PERMISSION -> {
                pendingAction = { handleTestMode(mode) }
                permissionDialog = true
            }
            ApplyResultCode.IGNORED -> Unit
        }
    }

    fun openAccessibilitySettings() {
        try {
            context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Toast.makeText(context, "请在无障碍列表中找到「旋转控制 · 按应用方向」并开启", Toast.LENGTH_LONG).show()
        } catch (_: Throwable) {
            Toast.makeText(context, "无法打开无障碍设置，请手动前往系统设置", Toast.LENGTH_SHORT).show()
        }
    }

    /** 403 等无法通过 API 检查时的备用入口：用系统浏览器打开 GitHub Releases 页面。 */
    fun openReleasesInBrowser() {
        val url = AppConfig.releasesPageUrl()
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            Toast.makeText(context, "无法打开浏览器，请手动访问 $url", Toast.LENGTH_LONG).show()
        }
    }

    fun runUpdateCheck(manual: Boolean) {
        if (updateInFlight) return
        val cur = updateDialog
        if (cur is UpdateDialogState.Checking || cur is UpdateDialogState.Downloading) return
        val now = System.currentTimeMillis()
        if (manual && now < updateCooldownUntil) return
        if (manual) {
            updateCooldownUntil = now + UPDATE_CLICK_COOLDOWN_MS
            updateClock = now
            updateDialog = UpdateDialogState.Checking
        }
        updateInFlight = true
        scope.launch {
            try {
                val result = UpdateChecker.fetchLatest(context, manual)
                // 成功或失败都记录本次尝试，静默检查据此退避，避免反复请求触发限流
                AppState.markUpdateChecked()
                result.onSuccess { info ->
                    AppState.markUpdateSucceeded()
                    if (info != null && UpdateChecker.isNewer(info.version, BuildConfig.VERSION_NAME)) {
                        updateDialog = UpdateDialogState.Available(info, BuildConfig.VERSION_NAME)
                    } else if (manual) {
                        updateDialog = UpdateDialogState.UpToDate(BuildConfig.VERSION_NAME)
                    }
                }.onFailure { err ->
                    if (manual) {
                        val openBrowser = (err as? UpdateException)?.openBrowser == true
                        updateDialog = UpdateDialogState.Error(
                            err.message ?: "检查更新失败",
                            showOpenReleases = openBrowser,
                        )
                    }
                }
            } finally {
                updateInFlight = false
            }
        }
    }

    fun startDownload(info: com.rotationcontrol.app.data.ReleaseInfo) {
        val url = info.apkUrl
        if (url.isNullOrBlank()) {
            updateDialog = UpdateDialogState.Error(
                "该版本未附带 APK 安装包，请前往 GitHub Releases 页面手动下载。",
                showOpenReleases = true,
            )
            return
        }
        if (!RotationController.canInstallPackages(context)) {
            try {
                context.startActivity(RotationController.installPermissionIntent(context))
            } catch (_: Throwable) {
                // 忽略
            }
            Toast.makeText(context, "请允许「安装未知应用」，返回后再次点击「立即更新」", Toast.LENGTH_LONG).show()
            return
        }
        updateDialog = UpdateDialogState.Downloading(info, 0f)
        scope.launch {
            val result = UpdateChecker.downloadApk(context, url) { progress ->
                mainHandler.post {
                    val current = updateDialog
                    if (current is UpdateDialogState.Downloading) {
                        updateDialog = current.copy(progress = progress)
                    }
                }
            }
            result.onSuccess { file ->
                updateDialog = null
                try {
                    UpdateChecker.installApk(context, file)
                } catch (e: Throwable) {
                    updateDialog = UpdateDialogState.Error("无法打开安装界面：${e.message ?: "未知错误"}")
                }
            }.onFailure { err ->
                updateDialog = UpdateDialogState.Error(
                    err.message ?: "下载更新包失败",
                    showOpenReleases = (err as? UpdateException)?.openBrowser == true,
                )
            }
        }
    }

    // 启动时静默检查更新：24 小时缓存期内直接用缓存；成功后 12 小时内不重复；失败后至少退避 2 小时；403 限流期内不请求
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        val dueBySuccess = now - AppState.lastUpdateSuccess() >= AppConfig.UPDATE_CHECK_INTERVAL_HOURS * 3600_000L
        val failedRecently = now - AppState.lastUpdateCheck() < AppConfig.UPDATE_RETRY_INTERVAL_HOURS * 3600_000L
        val rateLimited = now < AppState.updateRateLimitedUntil()
        if (dueBySuccess && !failedRecently && !rateLimited && !updateInFlight) {
            updateInFlight = true
            try {
                val result = UpdateChecker.fetchLatest(context, manual = false)
                AppState.markUpdateChecked()
                result.onSuccess { info ->
                    AppState.markUpdateSucceeded()
                    if (info != null && UpdateChecker.isNewer(info.version, BuildConfig.VERSION_NAME) && updateDialog == null) {
                        updateDialog = UpdateDialogState.Available(info, BuildConfig.VERSION_NAME)
                    }
                }
                // 失败静默，不打扰；退避由 markUpdateChecked + updateRateLimitUntil 控制
            } finally {
                updateInFlight = false
            }
        }
    }

    // ---------------- 界面 ----------------

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalIconShape provides ui.iconShape,
        LocalDarkTheme provides dark,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
            ) {
                TopBar(
                    tab = tab,
                    onBack = { tab = 0 },
                    onMenuClick = { menuOpen = true },
                )
                DirectionToolbar(
                    buttons = RotationMode.entries.filter { it in ui.mainButtons },
                    globalMode = ui.globalMode,
                    tab = tab,
                    onSelect = { mode -> handleSelectDirection(mode) },
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (tab) {
                        1 -> AppearanceScreen()
                        2 -> PerAppScreen(
                            accessibilityEnabled = accessibilityEnabled,
                            onOpenAccessibility = { openAccessibilitySettings() },
                            onPickApp = { pkg, label -> ruleDialog = pkg to label },
                        )
                        3 -> DiagnosticsScreen(onTestMode = { mode -> handleTestMode(mode) })
                        4 -> SettingsScreen(
                            writeGranted = writeGranted,
                            accessibilityEnabled = accessibilityEnabled,
                            updateChecking = updateBusy,
                            updateCooldownSeconds = updateCooldownSeconds,
                            onRequestWritePermission = {
                                if (RotationController.canWrite(context)) {
                                    Toast.makeText(context, "已获得修改系统设置权限", Toast.LENGTH_SHORT).show()
                                } else {
                                    permissionDialog = true
                                }
                            },
                            onOpenAccessibility = { openAccessibilitySettings() },
                            onCheckUpdate = { runUpdateCheck(true) },
                            onOpenAppInfo = { infoKind = InfoKind.ABOUT },
                        )
                        else -> HomeScreen(
                            ui = ui,
                            writeGranted = writeGranted,
                            systemAutoOn = systemAutoOn,
                            onStart = { handleStart() },
                            onPause = { handlePause() },
                            onRequestPermission = { permissionDialog = true },
                            onAppClick = { pkg, label -> ruleDialog = pkg to label },
                            onClearRecent = { AppState.clearRecentApps() },
                        )
                    }
                }
                BottomTabBar(
                    tab = tab,
                    onTabClick = { target -> tab = target },
                )
            }

            // ---------- 右上角三点菜单 ----------
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .systemBarsPadding(),
            ) {
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = palette.card,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    val items = listOf(
                        "开源许可" to { infoKind = InfoKind.LICENSES },
                        "隐私政策" to { infoKind = InfoKind.PRIVACY },
                        "给开发者发邮件" to { sendFeedbackEmail(context) },
                        "分享此应用" to { shareApp(context) },
                    )
                    items.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(label, color = palette.fg, fontSize = 14.sp) },
                            onClick = {
                                menuOpen = false
                                action()
                            },
                        )
                    }
                    val canCheckUpdate = !updateBusy && updateCooldownSeconds <= 0
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = when {
                                    updateBusy -> "检查更新（进行中…）"
                                    updateCooldownSeconds > 0 -> "检查更新（${updateCooldownSeconds}s 后可点）"
                                    else -> "检查更新"
                                },
                                color = if (canCheckUpdate) palette.fg else palette.muted,
                                fontSize = 14.sp,
                            )
                        },
                        enabled = canCheckUpdate,
                        onClick = {
                            menuOpen = false
                            runUpdateCheck(true)
                        },
                    )
                }
            }
        }

        // ---------- 按应用方向选择弹窗 ----------
        val rd = ruleDialog
        if (rd != null) {
            val (pkg, label) = rd
            val currentRule = AppState.ui.appRules[pkg]
            val options = listOf(
                OptionItem<RotationMode?>(null, "跟随全局", "使用主界面的全局方向设置"),
            ) + RotationMode.directions.map { OptionItem<RotationMode?>(it, it.label) }
            OptionPickerDialog(
                title = label,
                options = options,
                selected = currentRule,
                onSelect = { mode ->
                    AppState.setAppRule(pkg, mode)
                    ruleDialog = null
                },
                onDismiss = { ruleDialog = null },
            )
        }

        // ---------- 授权引导弹窗 ----------
        if (permissionDialog) {
            AlertDialog(
                onDismissRequest = {
                    permissionDialog = false
                    pendingAction = null
                },
                containerColor = palette.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text("需要「修改系统设置」权限", color = palette.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Text(
                        text = "旋转控制需要此权限才能更改屏幕方向。\n\n点击「去授权」后，请在系统页面中打开「允许修改系统设置」，返回应用后会自动继续刚才的操作。",
                        color = palette.fg.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        permissionDialog = false
                        try {
                            context.startActivity(RotationController.writeSettingsIntent(context))
                        } catch (_: Throwable) {
                            Toast.makeText(context, "无法打开系统设置页面", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("去授权", color = palette.base, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        permissionDialog = false
                        pendingAction = null
                    }) {
                        Text("取消", color = palette.muted)
                    }
                },
            )
        }

        // ---------- 信息弹窗 ----------
        val kind = infoKind
        if (kind != null) {
            when (kind) {
                InfoKind.LICENSES -> InfoDialog(
                    title = "开源许可",
                    body = LICENSES_TEXT,
                    onDismiss = { infoKind = null },
                )
                InfoKind.PRIVACY -> InfoDialog(
                    title = "隐私政策",
                    body = PRIVACY_TEXT,
                    onDismiss = { infoKind = null },
                )
                InfoKind.ABOUT -> InfoDialog(
                    title = "应用信息",
                    body = aboutText(),
                    onDismiss = { infoKind = null },
                )
            }
        }

        // ---------- 更新弹窗 ----------
        val upd = updateDialog
        if (upd != null) {
            UpdateDialogHost(
                state = upd,
                onDismiss = { updateDialog = null },
                onDownload = { info -> startDownload(info) },
                onRetry = {
                    val now = System.currentTimeMillis()
                    if (!updateInFlight && now >= updateCooldownUntil) {
                        updateDialog = null
                        runUpdateCheck(true)
                    } else {
                        val wait = (((updateCooldownUntil - now) + 999L) / 1000L).coerceAtLeast(1L)
                        Toast.makeText(context, "请稍候 ${wait} 秒后再试", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenReleases = {
                    updateDialog = null
                    openReleasesInBrowser()
                },
            )
        }
    }
}

// ---------------- 组件 ----------------

@Composable
private fun TopBar(tab: Int, onBack: () -> Unit, onMenuClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 2.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tab != 0) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                ArrowBackGlyph(tint = p.fg, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            text = "旋转控制",
            color = p.fg,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = if (tab == 0) 8.dp else 2.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(p.base)
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(
                text = BuildConfig.VERSION_NAME,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onMenuClick, modifier = Modifier.size(42.dp)) {
            MoreVertGlyph(tint = p.fg, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun DirectionToolbar(
    buttons: List<RotationMode>,
    globalMode: RotationMode,
    tab: Int,
    onSelect: (RotationMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        buttons.forEach { mode ->
            val selected = if (mode == RotationMode.SETTINGS) tab == 4 else mode == globalMode
            ModeButton(
                mode = mode,
                selected = selected,
                size = 44.dp,
                onClick = { onSelect(mode) },
            )
        }
    }
}

@Composable
private fun BottomTabBar(tab: Int, onTabClick: (Int) -> Unit) {
    val p = LocalPalette.current
    // 标签顺序即 tab 索引：0 首页 / 1 外观 / 2 按应用 / 3 诊断 / 4 设置
    val labels = listOf("首页", "外观", "按应用", "诊断", "设置")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(p.card)
            .border(1.dp, p.cardBorder, RoundedCornerShape(22.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = tab == index
            val tint = if (active) p.base else p.muted
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (active) p.softBase else Color.Transparent)
                    .clickable { onTabClick(index) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (index) {
                    0 -> HomeGlyph(tint = tint, modifier = Modifier.size(21.dp))
                    1 -> TabGlyph(index = 0, tint = tint, modifier = Modifier.size(21.dp))
                    2 -> TabGlyph(index = 1, tint = tint, modifier = Modifier.size(21.dp))
                    3 -> TabGlyph(index = 2, tint = tint, modifier = Modifier.size(21.dp))
                    else -> GearGlyph(tint = tint, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

// ---------------- 外部 Intent 与文案 ----------------

private fun sendFeedbackEmail(context: Context) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(AppConfig.DEVELOPER_EMAIL))).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(AppConfig.DEVELOPER_EMAIL))
        // 主题自动附带版本号、versionCode 与 Android 版本
        putExtra(Intent.EXTRA_SUBJECT, AppConfig.feedbackSubject())
        putExtra(Intent.EXTRA_TEXT, "")
    }
    try {
        context.startActivity(Intent.createChooser(intent, "发送邮件"))
    } catch (_: Throwable) {
        Toast.makeText(
            context,
            "未找到邮件应用，请手动发送邮件至 ${AppConfig.DEVELOPER_EMAIL}",
            Toast.LENGTH_LONG,
        ).show()
    }
}

private fun shareApp(context: Context) {
    val text = "旋转控制 —— 一款轻量的安卓屏幕方向控制工具，支持按应用单独设置方向。\n${AppConfig.GITHUB_REPO_URL}"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "分享应用：旋转控制")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "分享此应用"))
    } catch (_: Throwable) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }
}

private fun aboutText(): String = """
旋转控制
版本 v${BuildConfig.VERSION_NAME}（versionCode ${BuildConfig.VERSION_CODE}）

一款安卓屏幕方向控制工具：支持强制控制屏幕方向、按应用单独设置方向、通知栏方向按钮、实时传感器诊断，以及可自定义的图标与配色外观。

包名：${AppConfig.PACKAGE_NAME}
开发者邮箱：${AppConfig.DEVELOPER_EMAIL}
项目地址：${AppConfig.GITHUB_REPO_URL}

本应用完全在本地运行，不收集任何数据。
点击上方项目地址可直接用浏览器打开。
""".trimIndent()

private val LICENSES_TEXT = """
本应用使用了以下开源组件：

• AndroidX / Jetpack Compose（Google）
  Apache License 2.0
• Kotlin 标准库与协程（JetBrains）
  Apache License 2.0
• Material Components for Android（Google）
  Apache License 2.0

以上组件均以 Apache License 2.0 授权，许可证全文可在以下地址获取：
https://www.apache.org/licenses/LICENSE-2.0

本应用未使用任何闭源第三方 SDK。
""".trimIndent()

private val PRIVACY_TEXT = """
旋转控制重视你的隐私，遵循最小化原则：

1. 不收集、不上传、不分享任何数据。
2. 方向策略、按应用规则、外观配色等所有配置仅保存在本机，卸载即清除。
3. 网络仅用于「检查更新」：以匿名方式访问 GitHub Releases API 获取版本信息并下载安装包，不会发送任何设备或使用数据。
4. 无障碍服务仅用于识别当前前台应用的包名，以便应用你为其设置的方向策略；不会读取屏幕内容、文本或输入。
5. 修改系统设置权限仅用于更改屏幕方向与自动旋转状态。
6. 安装未知应用权限仅在下载更新包后拉起系统安装界面时使用。
7. 本应用不含广告、统计或崩溃上报组件。
""".trimIndent()
