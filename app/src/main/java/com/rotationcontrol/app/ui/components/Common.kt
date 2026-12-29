package com.rotationcontrol.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.AppRepository
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.ui.theme.LocalIconShape
import com.rotationcontrol.app.ui.theme.LocalPalette

/** 图标形状 → 实际 Shape（无边框模式使用直角矩形，保持透明背景）。 */
fun shapeFor(shape: IconShape, size: Dp = 46.dp): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.ROUNDED -> RoundedCornerShape(size * 0.34f)
    IconShape.SQUARE -> RoundedCornerShape(size * 0.14f)
    IconShape.PLAIN -> RoundedCornerShape(0.dp)
}

/** 圆形方向按钮（选中时用「选中背景色」高亮）。 */
@Composable
fun ModeButton(
    mode: RotationMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val shapeStyle = LocalIconShape.current
    val shape = shapeFor(shapeStyle, size)
    val bg = when {
        selected -> p.selBg
        shapeStyle == IconShape.PLAIN -> Color.Transparent
        else -> p.card
    }
    val fg = if (selected) p.selFg else p.fg
    val borderModifier = when {
        selected -> Modifier.border(1.5.dp, p.selBg, shape)
        shapeStyle == IconShape.PLAIN -> Modifier.border(1.dp, p.cardBorder, shape)
        else -> Modifier.border(1.dp, p.cardBorder, shape)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(borderModifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (mode == RotationMode.SETTINGS) {
            GearGlyph(tint = fg, modifier = Modifier.size(size * 0.48f))
        } else {
            Box(modifier = Modifier.size(size * 0.52f)) {
                Canvas(modifier = Modifier.size(size * 0.52f)) {
                    drawModeGlyph(mode, fg)
                }
            }
        }
    }
}

/** 通用胶囊标签。 */
@Composable
fun Pill(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    fontSize: Int = 11,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 4.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = foreground,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 圆角卡片容器，可带小标题。 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(p.card)
            .border(1.dp, p.cardBorder, RoundedCornerShape(20.dp))
            .padding(contentPadding),
    ) {
        if (title != null) {
            Text(
                text = title,
                color = p.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
            )
        }
        content()
    }
}

/** 区块标题（卡片外）。 */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Text(
        text = text,
        color = p.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp, top = 2.dp),
    )
}

/** 设置行：标题 + 副标题 + 右侧内容。 */
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.42f)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = p.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = p.muted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

/** 行内分隔线。 */
@Composable
fun RowDivider(insetStart: Dp = 16.dp, insetEnd: Dp = 16.dp) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = insetStart, end = insetEnd)
            .height(1.dp)
            .background(p.divider),
    )
}

/** 自定义配色的开关。 */
@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = p.base,
            checkedBorderColor = p.base,
            uncheckedThumbColor = Color(0xFFB9B4CC),
            uncheckedTrackColor = if (p.dark) Color(0xFF2E2940) else Color(0xFFE6E1F5),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** 带开关的设置行。 */
@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SettingRow(title = title, subtitle = subtitle) {
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** 右侧为「当前值 + 箭头」的选择行。 */
@Composable
fun ChoiceRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val p = LocalPalette.current
    SettingRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        enabled = enabled,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = value, color = p.muted, fontSize = 14.sp)
                ChevronRightGlyph(tint = p.muted, modifier = Modifier.size(20.dp))
            }
        },
    )
}

/** 主按钮（实心基色）。 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) p.base else p.base.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 次要按钮（浅底基色文字）。 */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(p.softBase)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = p.base, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 应用图标，加载失败时用首字母色块兜底。 */
@Composable
fun AppIconBadge(packageName: String, label: String, size: Dp = 40.dp) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        try {
            AppRepository.loadIconBitmap(context, packageName)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.26f)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.26f))
                .background(p.softBase),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.take(1).uppercase(),
                color = p.base,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
