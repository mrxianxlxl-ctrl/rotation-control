package com.rotationcontrol.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.BuildConfig
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.AppThemeMode
import com.rotationcontrol.app.ui.components.ChoiceRow
import com.rotationcontrol.app.ui.components.OptionItem
import com.rotationcontrol.app.ui.components.OptionPickerDialog
import com.rotationcontrol.app.ui.components.RowDivider
import com.rotationcontrol.app.ui.components.SectionCard
import com.rotationcontrol.app.ui.components.SectionHeading
import com.rotationcontrol.app.ui.components.ToggleRow
import com.rotationcontrol.app.ui.theme.LocalPalette

/** 设置页：主题、电源/耳机控制、提示与隐私、权限状态、关于与更新。 */
@Composable
fun SettingsScreen(
    writeGranted: Boolean,
    accessibilityEnabled: Boolean,
    updateChecking: Boolean,
    updateCooldownSeconds: Int,
    onRequestWritePermission: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val ui = AppState.ui

    var showThemePicker by remember { mutableStateOf(false) }
    var showPowerPicker by remember { mutableStateOf(false) }
    var showHeadsetPicker by remember { mutableStateOf(false) }

    val directionOptions = remember { RotationMode.directions.map { OptionItem(it, it.label) } }
    val headsetOptions = remember {
        listOf(OptionItem(RotationMode.UNSPECIFIED, "跟随全局", "连接耳机时沿用当前全局或按应用方向")) +
            RotationMode.directions.map { OptionItem(it, it.label) }
    }

    fun openNotificationSettings() {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Throwable) {
                // 忽略：极少数系统无对应设置页
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))

        SectionHeading("外观")
        SectionCard {
            ChoiceRow(
                title = "应用主题",
                value = ui.themeMode.label,
                onClick = { showThemePicker = true },
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading("自动控制")
        SectionCard {
            ToggleRow(
                title = "根据电源类型控制",
                subtitle = "连接电源时自动切换到指定方向，断开后恢复",
                checked = ui.powerControl,
                onCheckedChange = { AppState.setPowerControl(it) },
            )
            if (ui.powerControl) {
                RowDivider()
                ChoiceRow(
                    title = "连接电源时的屏幕方向",
                    value = ui.powerMode.label,
                    onClick = { showPowerPicker = true },
                )
            }
            RowDivider()
            ChoiceRow(
                title = "连接耳机时的屏幕方向",
                value = if (ui.headsetMode == RotationMode.UNSPECIFIED) "跟随全局" else ui.headsetMode.label,
                onClick = { showHeadsetPicker = true },
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading("提示与隐私")
        SectionCard {
            ToggleRow(
                title = "系统设置警告",
                subtitle = "系统自动旋转未开启时，在主界面显示警告横幅",
                checked = ui.showSystemWarning,
                onCheckedChange = { AppState.setShowSystemWarning(it) },
            )
            RowDivider()
            ToggleRow(
                title = "通知隐私",
                subtitle = "常驻通知中不显示当前方向",
                checked = ui.notificationPrivacy,
                onCheckedChange = { AppState.setNotificationPrivacy(it) },
            )
            RowDivider()
            ChoiceRow(
                title = "通知设置",
                value = "系统通知设置",
                onClick = { openNotificationSettings() },
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading("权限")
        SectionCard {
            ChoiceRow(
                title = "修改系统设置",
                value = if (writeGranted) "已授权" else "未授权",
                subtitle = "控制屏幕方向所必需",
                onClick = onRequestWritePermission,
            )
            RowDivider()
            ChoiceRow(
                title = "无障碍服务",
                value = if (accessibilityEnabled) "已开启" else "未开启",
                subtitle = "用于识别前台应用，按应用单独控制方向",
                onClick = onOpenAccessibility,
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading("关于")
        SectionCard {
            ChoiceRow(
                title = "应用信息",
                value = "v${BuildConfig.VERSION_NAME}",
                onClick = onOpenAppInfo,
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading("更新")
        SectionCard {
            ChoiceRow(
                title = "检查更新",
                value = when {
                    updateChecking -> "正在检查…"
                    updateCooldownSeconds > 0 -> "${updateCooldownSeconds} 秒后可再次检查"
                    else -> "当前 v${BuildConfig.VERSION_NAME}"
                },
                subtitle = "经 GitHub 镜像检查 Releases（24 小时内最多请求 2 次）",
                enabled = !updateChecking && updateCooldownSeconds <= 0,
                onClick = onCheckUpdate,
            )
        }

        Spacer(Modifier.height(24.dp))
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "旋转控制 v${BuildConfig.VERSION_NAME}",
                color = p.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "本地运行 · 不收集任何数据",
                color = p.muted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showThemePicker) {
        OptionPickerDialog(
            title = "应用主题",
            options = AppThemeMode.entries.map { OptionItem(it, it.label) },
            selected = ui.themeMode,
            onSelect = {
                AppState.setThemeMode(it)
                showThemePicker = false
            },
            onDismiss = { showThemePicker = false },
        )
    }
    if (showPowerPicker) {
        OptionPickerDialog(
            title = "连接电源时的屏幕方向",
            options = directionOptions,
            selected = ui.powerMode,
            onSelect = {
                AppState.setPowerMode(it)
                showPowerPicker = false
            },
            onDismiss = { showPowerPicker = false },
        )
    }
    if (showHeadsetPicker) {
        OptionPickerDialog(
            title = "连接耳机时的屏幕方向",
            options = headsetOptions,
            selected = ui.headsetMode,
            onSelect = {
                AppState.setHeadsetMode(it)
                showHeadsetPicker = false
            },
            onDismiss = { showHeadsetPicker = false },
        )
    }
}
