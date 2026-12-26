package com.rotationcontrol.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.data.ReleaseInfo
import com.rotationcontrol.app.ui.theme.LocalPalette

/** 更新流程的所有界面状态。 */
sealed interface UpdateDialogState {
    data object Checking : UpdateDialogState
    data class UpToDate(val current: String) : UpdateDialogState
    data class Available(val info: ReleaseInfo, val current: String) : UpdateDialogState
    data class Downloading(val info: ReleaseInfo, val progress: Float) : UpdateDialogState

    /**
     * @param showOpenReleases 是否显示「在浏览器中打开 Releases 页面」备用按钮（403 限流 / Token 无效 / 下载失败等）
     */
    data class Error(val message: String, val showOpenReleases: Boolean = false) : UpdateDialogState
}

/** 更新弹窗宿主：检查中 / 已是最新 / 发现新版本 / 下载中 / 失败（含浏览器备用入口）。 */
@Composable
fun UpdateDialogHost(
    state: UpdateDialogState,
    onDismiss: () -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onRetry: () -> Unit,
    onOpenReleases: () -> Unit = {},
) {
    val p = LocalPalette.current
    when (state) {
        is UpdateDialogState.Checking -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = p.card,
                shape = RoundedCornerShape(24.dp),
                title = { Text("检查更新", color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = p.base,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("正在从 GitHub 检查最新版本…", color = p.muted, fontSize = 14.sp)
                    }
                },
                confirmButton = {},
            )
        }

        is UpdateDialogState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = p.card,
                shape = RoundedCornerShape(24.dp),
                title = { Text("已是最新版本", color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
                text = {
                    Text(
                        text = "当前版本 v${state.current} 已是最新，无需更新。",
                        color = p.fg.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("好的", color = p.base, fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        }

        is UpdateDialogState.Available -> {
            val info = state.info
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = p.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = "发现新版本 v${info.version}",
                        color = p.fg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text("当前版本：v${state.current}", color = p.muted, fontSize = 13.sp)
                        Spacer(Modifier.height(2.dp))
                        Text("最新版本：v${info.version}", color = p.muted, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("更新说明", color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = info.notes.ifBlank { "常规更新" },
                            color = p.fg.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (info.apkUrl != null) {
                                "点击「立即更新」将自动下载 APK 并打开安装界面。"
                            } else {
                                "该版本未附带 APK 安装包，可前往 GitHub Releases 页面手动下载。"
                            },
                            color = p.muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onDownload(info) }) {
                        Text("立即更新", color = p.base, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("稍后再说", color = p.muted)
                    }
                },
            )
        }

        is UpdateDialogState.Downloading -> {
            val progress = state.progress
            AlertDialog(
                onDismissRequest = {},
                containerColor = p.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = "正在下载 v${state.info.version}",
                        color = p.fg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Column {
                        LinearProgressIndicator(
                            progress = { if (progress < 0f) 0f else progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = p.base,
                            trackColor = p.divider,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (progress < 0f) "正在下载…" else "已完成 ${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                            color = p.fg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "下载完成后将自动打开系统安装界面。",
                            color = p.muted,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { if (progress < 0f) 0.3f else progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = p.base.copy(alpha = 0.35f),
                            trackColor = p.card,
                        )
                    }
                },
                confirmButton = {},
            )
        }

        is UpdateDialogState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = p.card,
                shape = RoundedCornerShape(24.dp),
                title = { Text("检查更新失败", color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
                text = {
                    Column {
                        Text(
                            text = state.message,
                            color = p.fg.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        )
                        if (state.showOpenReleases) {
                            Spacer(Modifier.height(14.dp))
                            // 备用入口：直接用系统浏览器打开 GitHub Releases 页面下载
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(p.softBase)
                                    .clickable(onClick = onOpenReleases)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "在浏览器中打开 Releases 页面",
                                    color = p.base,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "↗",
                                    color = p.base,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onRetry) {
                        Text("重新检查", color = p.base, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("关闭", color = p.muted)
                    }
                },
            )
        }
    }
}
