package com.rotationcontrol.app.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    var showTokenDialog by remember { mutableStateOf(false) }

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
                title = "GitHub Token（可选）",
                value = if (ui.githubToken.isNotEmpty()) "已设置" else "未设置",
                subtitle = "填写后以登录身份请求更新接口（限额 5000 次/小时），避免匿名 403；仅保存在本机",
                onClick = { showTokenDialog = true },
            )
            RowDivider()
            ChoiceRow(
                title = "检查更新",
                value = "当前 v${BuildConfig.VERSION_NAME}",
                subtitle = "从 GitHub Releases 获取最新版本",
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
    if (showTokenDialog) {
        GithubTokenDialog(
            current = ui.githubToken,
            onDismiss = { showTokenDialog = false },
            onSave = { token ->
                AppState.setGithubToken(token)
                showTokenDialog = false
                Toast.makeText(
                    context,
                    if (token.isBlank()) "已清除 GitHub Token" else "已保存 GitHub Token",
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }
}

/** 可选的 GitHub Token 输入弹窗：用于提高 API 限额、彻底避免匿名 403；仅保存在本机。 */
@Composable
private fun GithubTokenDialog(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val p = LocalPalette.current
    var text by remember { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("GitHub Token（可选）", color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                Text(
                    text = "匿名访问 GitHub API 每 IP 仅 60 次/小时，容易触发 403；填写 Token 后提升至 5000 次/小时。\n\n生成：GitHub → Settings → Developer settings → Personal access tokens。经典 Token 勾选 public_repo 即可；Fine-grained Token 需包含公开仓库读取权限。\n\nToken 仅保存在本机，只会随 api.github.com 请求发送，不会写入日志或上传。",
                    color = p.fg.copy(alpha = 0.85f),
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.field)
                        .border(1.dp, p.cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (text.isEmpty()) {
                        Text("粘贴 Token（ghp_… 或 github_pat_…）", color = p.muted, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { input -> text = input.filterNot { it.isWhitespace() } },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(color = p.fg, fontSize = 14.sp),
                        cursorBrush = SolidColor(p.base),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (current.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "清除已保存的 Token",
                        color = p.base,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSave("") }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text("保存", color = p.base, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = p.muted)
            }
        },
    )
}
