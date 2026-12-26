package com.rotationcontrol.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.ui.theme.LocalPalette

/** 取色器：预设色板 + 十六进制输入 + 实时预览。 */
@Composable
fun ColorPickerDialog(
    title: String,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val p = LocalPalette.current
    var hex by remember { mutableStateOf(String.format("#%06X", initial and 0xFFFFFF)) }
    val parsed = parseHexColor(hex)
    val preview: Color = if (parsed != null) Color(0xFF000000.toInt() or parsed) else Color(initial)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 预览
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(preview)
                            .border(1.dp, p.cardBorder, RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(text = "当前颜色", color = p.muted, fontSize = 12.sp)
                        Text(
                            text = String.format("#%06X", (parsed ?: (initial and 0xFFFFFF))),
                            color = p.fg,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                // 预设色板 6 列
                val presets = listOf(
                    0xFF6C5CE7, 0xFF2F80ED, 0xFF00B894, 0xFFE17055, 0xFFFDCB6E, 0xFFE84393,
                    0xFF0984E3, 0xFF8E44AD, 0xFF00CEC9, 0xFFD63031, 0xFFF39C12, 0xFF1ABC9C,
                    0xFF2D3436, 0xFF636E72, 0xFF34495E, 0xFFF3F0FF, 0xFFFFFFFF, 0xFF000000,
                ).map { it.toInt() }
                presets.chunked(6).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        row.forEach { argb ->
                            val c = Color(argb)
                            val isCurrent = (parsed != null) && ((argb and 0xFFFFFF) == parsed)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (isCurrent) 2.5.dp else 1.dp,
                                        color = if (isCurrent) p.base else p.cardBorder,
                                        shape = CircleShape,
                                    )
                                    .clickable { hex = String.format("#%06X", argb and 0xFFFFFF) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCurrent) {
                                    CheckGlyph(
                                        tint = if (isDarkColor(argb)) Color.White else Color.Black,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // 十六进制输入
                Text(text = "自定义颜色（#RRGGBB）", color = p.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.field)
                        .border(1.dp, p.cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = hex,
                        onValueChange = { input ->
                            val cleaned = input.filter { it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(7)
                            hex = cleaned
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = p.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = parsed ?: return@TextButton
                onConfirm(0xFF000000.toInt() or value)
            }) {
                Text("确定", color = p.base, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = p.muted)
            }
        },
    )
}

/** 把 "#RRGGBB" 解析为 0..0xFFFFFF，非法返回 null。 */
fun parseHexColor(text: String): Int? {
    val s = text.trim().removePrefix("#")
    if (s.length != 6) return null
    return try {
        s.toInt(16) and 0xFFFFFF
    } catch (_: Throwable) {
        null
    }
}

fun isDarkColor(argb: Int): Boolean {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (r * 0.299 + g * 0.587 + b * 0.114) < 150
}

/** 单选列表项。 */
data class OptionItem<T>(val value: T, val label: String, val subtitle: String? = null)

/** 通用单选弹窗。 */
@Composable
fun <T> OptionPickerDialog(
    title: String,
    options: List<OptionItem<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { item ->
                    val active = item.value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) p.softBase else Color.Transparent)
                            .clickable { onSelect(item.value) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                color = if (active) p.base else p.fg,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            if (!item.subtitle.isNullOrBlank()) {
                                Text(text = item.subtitle, color = p.muted, fontSize = 12.sp)
                            }
                        }
                        if (active) {
                            CheckGlyph(tint = p.base, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = p.muted)
            }
        },
    )
}

/** 通用信息弹窗（长文本可滚动，正文中的网址 / 邮箱自动识别为可点击超链接）。 */
@Composable
fun InfoDialog(
    title: String,
    body: String,
    confirmText: String = "关闭",
    onDismiss: () -> Unit,
) {
    val p = LocalPalette.current
    val linkColor = p.base
    val bodyText = remember(body, linkColor) { linkifyText(body, linkColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(text = bodyText, color = p.fg.copy(alpha = 0.86f), fontSize = 13.5.sp, lineHeight = 21.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(confirmText, color = p.base, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

/** 确认弹窗。 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String? = "取消",
) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, color = p.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(text = message, color = p.fg.copy(alpha = 0.82f), fontSize = 14.sp, lineHeight = 21.sp)
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = p.base, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = if (dismissText != null) {
            {
                TextButton(onClick = onDismiss) {
                    Text(dismissText, color = p.muted)
                }
            }
        } else null,
    )
}

/**
 * 把纯文本中的 http(s) 链接与邮箱地址转为可点击超链接（Compose LinkAnnotation）。
 * 点击网址直接用浏览器打开，点击邮箱调用邮件应用。
 */
fun linkifyText(text: String, linkColor: Color): AnnotatedString {
    val pattern = Regex("""(https?://[^\s，。；、）)"'<>]+)|([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})""")
    val linkStyle = TextLinkStyles(
        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium),
    )
    return buildAnnotatedString {
        var cursor = 0
        for (match in pattern.findAll(text)) {
            if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
            val raw = match.value
            val isUrl = raw.startsWith("http://") || raw.startsWith("https://")
            var visible = raw
            if (isUrl) {
                while (visible.isNotEmpty() && visible.last() in ".,;:。，；：") visible = visible.dropLast(1)
            }
            if (visible.isNotEmpty()) {
                val target = if (isUrl) visible else "mailto:$visible"
                withLink(LinkAnnotation.Url(target, linkStyle)) { append(visible) }
                val trailing = raw.substring(visible.length)
                if (trailing.isNotEmpty()) append(trailing)
            } else {
                append(raw)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
}
