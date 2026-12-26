package com.rotationcontrol.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.AppUiState
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.AppRepository
import com.rotationcontrol.app.ui.components.AlertGlyph
import com.rotationcontrol.app.ui.components.AppIconBadge
import com.rotationcontrol.app.ui.components.ChevronRightGlyph
import com.rotationcontrol.app.ui.components.PauseGlyph
import com.rotationcontrol.app.ui.components.Pill
import com.rotationcontrol.app.ui.components.RowDivider
import com.rotationcontrol.app.ui.components.SectionCard
import com.rotationcontrol.app.ui.theme.LocalPalette

/** 主界面：状态区 + 警告横幅 + 最近使用的应用。 */
@Composable
fun HomeScreen(
    ui: AppUiState,
    writeGranted: Boolean,
    systemAutoOn: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onRequestPermission: () -> Unit,
    onAppClick: (String, String) -> Unit,
    onClearRecent: () -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val running = ui.running
    val subtitle = when {
        running -> "正在控制屏幕方向 · ${ui.globalMode.label}"
        !writeGranted -> "尚未授予修改系统设置权限"
        else -> "未在控制屏幕方向"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))

        // ---------- 状态区 ----------
        SectionCard(contentPadding = PaddingValues(0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(p.softBase),
                    contentAlignment = Alignment.Center,
                ) {
                    PauseGlyph(tint = p.base, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (running) "运行中" else "待机中",
                        color = p.fg,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = p.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                // 开始 / 暂停 按钮
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (running) p.softBase else p.base)
                        .clickable { if (running) onPause() else onStart() }
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (running) "暂停" else "开始",
                        color = if (running) p.base else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---------- 警告横幅 ----------
        if (ui.showSystemWarning && !systemAutoOn && !running) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.warningBg)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlertGlyph(tint = p.warningFg, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(11.dp))
                Text(
                    text = "请启用系统的自动旋转设置。否则，可能无法旋转到反向等方向。",
                    color = p.warningFg,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        // ---------- 未授权提示 ----------
        if (!writeGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.softBase)
                    .clickable(onClick = onRequestPermission)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(p.base),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("!", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("尚未授予「修改系统设置」权限", color = p.base, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("点击前往系统设置开启，才能更改屏幕方向", color = p.base.copy(alpha = 0.72f), fontSize = 11.5.sp)
                }
                ChevronRightGlyph(tint = p.base, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(12.dp))
        }

        // ---------- 最近使用的应用 ----------
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "最近使用的应用",
                color = p.fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (ui.recentApps.isNotEmpty()) {
                Text(
                    text = "清空",
                    color = p.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClearRecent)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        SectionCard(contentPadding = PaddingValues(0.dp)) {
            val apps = ui.recentApps
            if (apps.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("暂无最近使用的应用", color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "开启无障碍服务后，这里会显示你最近打开过的应用，\n并可快速为它们单独设置方向。",
                        color = p.muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column {
                    apps.forEachIndexed { index, pkg ->
                        RecentAppRow(
                            pkg = pkg,
                            rule = ui.appRules[pkg],
                            onClick = { onAppClick(pkg, AppRepository.labelOf(ctx, pkg)) },
                        )
                        if (index < apps.lastIndex) RowDivider(insetStart = 66.dp)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RecentAppRow(pkg: String, rule: RotationMode?, onClick: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val label = remember(pkg) { AppRepository.labelOf(context, pkg) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconBadge(packageName = pkg, label = label, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = p.fg,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pkg,
                color = p.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Pill(
            text = rule?.label ?: "跟随全局",
            background = if (rule != null) p.softBase else p.bg,
            foreground = if (rule != null) p.base else p.muted,
        )
        ChevronRightGlyph(tint = p.muted, modifier = Modifier.size(18.dp))
    }
}
