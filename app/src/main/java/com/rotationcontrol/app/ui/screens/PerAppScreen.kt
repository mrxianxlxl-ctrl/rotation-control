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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.data.AppEntry
import com.rotationcontrol.app.data.AppRepository
import com.rotationcontrol.app.ui.components.AppIconBadge
import com.rotationcontrol.app.ui.components.ChevronRightGlyph
import com.rotationcontrol.app.ui.components.CloseGlyph
import com.rotationcontrol.app.ui.components.Pill
import com.rotationcontrol.app.ui.components.SearchGlyph
import com.rotationcontrol.app.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppFilter(val label: String) { ALL("全部"), ICON("有启动图标"), CUSTOM("有单独设置") }

/** 按应用页：搜索 + 筛选 + 应用列表，点击可为单个应用设置方向策略。 */
@Composable
fun PerAppScreen(
    accessibilityEnabled: Boolean,
    onOpenAccessibility: () -> Unit,
    onPickApp: (String, String) -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    val rules = AppState.ui.appRules

    LaunchedEffect(Unit) {
        if (apps == null) {
            val loaded = withContext(Dispatchers.IO) { AppRepository.loadLaunchableApps(context) }
            apps = loaded
        }
    }

    val filtered = remember(apps, query, filter, rules) {
        val all = AppRepository.filter(apps ?: emptyList(), query)
        when (filter) {
            AppFilter.ALL -> all
            AppFilter.ICON -> all
            AppFilter.CUSTOM -> all.filter { rules.containsKey(it.packageName) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(6.dp))

            // 无障碍服务提示
            if (!accessibilityEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.softBase)
                        .clickable(onClick = onOpenAccessibility)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(p.base),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("!", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("按应用方向需要开启无障碍服务", color = p.base, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("点击前往系统设置开启，仅用于识别前台应用包名", color = p.base.copy(alpha = 0.72f), fontSize = 11.sp)
                    }
                    ChevronRightGlyph(tint = p.base, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(10.dp))
            }

            // 搜索框
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.card)
                    .border(1.dp, p.cardBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchGlyph(tint = p.muted, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("搜索应用名称或包名", color = p.muted, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = p.fg, fontSize = 14.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    CloseGlyph(
                        tint = p.muted,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { query = "" },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 筛选标签
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilter.entries.forEach { f ->
                        val active = filter == f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) p.base else p.card)
                                .border(1.dp, if (active) p.base else p.cardBorder, RoundedCornerShape(999.dp))
                                .clickable { filter = f }
                                .padding(horizontal = 13.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = f.label,
                                color = if (active) Color.White else p.muted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (apps != null) {
                    Text(
                        text = "${filtered.size} 个应用",
                        color = p.muted,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        when {
            apps == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = p.base, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                }
            }

            filtered.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (filter == AppFilter.CUSTOM) "还没有为任何应用单独设置方向" else "未找到匹配的应用",
                        color = p.fg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (filter == AppFilter.CUSTOM) "点击应用列表中的任意应用即可设置" else "换个关键词或筛选条件试试",
                        color = p.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val rule = rules[app.packageName]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.card)
                                .border(1.dp, p.cardBorder, RoundedCornerShape(16.dp))
                                .clickable { onPickApp(app.packageName, app.label) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconBadge(packageName = app.packageName, label = app.label, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    color = p.fg,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    color = p.muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Pill(
                                text = rule?.label ?: "全局",
                                background = if (rule != null) p.softBase else p.bg,
                                foreground = if (rule != null) p.base else p.muted,
                            )
                            ChevronRightGlyph(tint = p.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
