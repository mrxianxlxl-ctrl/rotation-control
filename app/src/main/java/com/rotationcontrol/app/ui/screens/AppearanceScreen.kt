package com.rotationcontrol.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotationcontrol.app.AppState
import com.rotationcontrol.app.core.RotationMode
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.data.ThemeConfig
import com.rotationcontrol.app.ui.components.CheckGlyph
import com.rotationcontrol.app.ui.components.ChevronRightGlyph
import com.rotationcontrol.app.ui.components.ColorPickerDialog
import com.rotationcontrol.app.ui.components.GearGlyph
import com.rotationcontrol.app.ui.components.RowDivider
import com.rotationcontrol.app.ui.components.SectionCard
import com.rotationcontrol.app.ui.components.SectionHeading
import com.rotationcontrol.app.ui.components.SoftButton
import com.rotationcontrol.app.ui.components.ToggleRow
import com.rotationcontrol.app.ui.components.drawModeGlyph
import com.rotationcontrol.app.ui.components.shapeFor
import com.rotationcontrol.app.ui.theme.LocalPalette

private enum class ColorTarget(val title: String) {
    FOREGROUND("前景色"),
    BACKGROUND("背景色"),
    SEL_FOREGROUND("选中时的前景色"),
    SEL_BACKGROUND("选中时的背景色"),
    BASE("基色"),
}

private fun colorOf(theme: ThemeConfig, target: ColorTarget): Int = when (target) {
    ColorTarget.FOREGROUND -> theme.foreground
    ColorTarget.BACKGROUND -> theme.background
    ColorTarget.SEL_FOREGROUND -> theme.selectedForeground
    ColorTarget.SEL_BACKGROUND -> theme.selectedBackground
    ColorTarget.BASE -> theme.baseColor
}

private fun withColor(theme: ThemeConfig, target: ColorTarget, color: Int): ThemeConfig = when (target) {
    ColorTarget.FOREGROUND -> theme.copy(foreground = color)
    ColorTarget.BACKGROUND -> theme.copy(background = color)
    ColorTarget.SEL_FOREGROUND -> theme.copy(selectedForeground = color)
    ColorTarget.SEL_BACKGROUND -> theme.copy(selectedBackground = color)
    ColorTarget.BASE -> theme.copy(baseColor = color)
}

/** 外观页：配色、方向按钮布局、图标形状、状态栏图标。 */
@Composable
fun AppearanceScreen() {
    val ui = AppState.ui
    val p = LocalPalette.current
    var colorTarget by remember { mutableStateOf<ColorTarget?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        SectionHeading("颜色")
        SectionCard {
            ColorTarget.entries.forEachIndexed { index, target ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { colorTarget = target }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = target.title,
                        color = p.fg,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(colorOf(ui.theme, target)))
                            .border(1.dp, p.cardBorder, CircleShape),
                    )
                    Spacer(Modifier.width(4.dp))
                    ChevronRightGlyph(tint = p.muted, modifier = Modifier.size(18.dp))
                }
                if (index < ColorTarget.entries.lastIndex) RowDivider()
            }
        }
        Spacer(Modifier.height(10.dp))
        SoftButton(
            text = "重置主题",
            onClick = { AppState.resetTheme() },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))
        SectionHeading("方向按钮")
        SectionCard(contentPadding = PaddingValues(12.dp)) {
            val mainButtons = ui.mainButtons
            val modes = RotationMode.entries
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.chunked(3).forEach { rowModes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowModes.forEach { mode ->
                            val visible = mode in mainButtons
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (visible) p.softBase else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (visible) p.base.copy(alpha = 0.45f) else p.cardBorder,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { AppState.toggleMainButton(mode) }
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CheckBoxMark(checked = visible)
                                Spacer(Modifier.width(5.dp))
                                if (mode == RotationMode.SETTINGS) {
                                    GearGlyph(tint = if (visible) p.base else p.muted, modifier = Modifier.size(15.dp))
                                } else {
                                    Canvas(modifier = Modifier.size(16.dp)) {
                                        drawModeGlyph(mode, if (visible) p.base else p.muted)
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = mode.label,
                                    color = if (visible) p.fg else p.muted,
                                    fontSize = 12.sp,
                                    fontWeight = if (visible) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(3 - rowModes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SoftButton(
            text = "重置按钮布局",
            onClick = { AppState.resetMainButtons() },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))
        SectionHeading("图标形状")
        SectionCard(contentPadding = PaddingValues(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconShape.entries.forEach { shape ->
                    val active = ui.iconShape == shape
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) p.softBase else Color.Transparent)
                            .clickable { AppState.setIconShape(shape) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(shapeFor(shape, 42.dp))
                                .background(if (active) p.base else p.bg)
                                .border(1.dp, if (active) p.base else p.cardBorder, shapeFor(shape, 42.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(22.dp)) {
                                drawModeGlyph(RotationMode.PORTRAIT, if (active) Color.White else p.fg)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = shape.label,
                            color = if (active) p.base else p.muted,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard {
            ToggleRow(
                title = "将状态栏图标设为透明",
                subtitle = "开启后，常驻通知在状态栏中的图标将不可见",
                checked = ui.statusBarTransparent,
                onCheckedChange = { AppState.setStatusBarTransparent(it) },
            )
        }
        Spacer(Modifier.height(18.dp))
    }

    // 取色器弹窗
    val target = colorTarget
    if (target != null) {
        ColorPickerDialog(
            title = target.title,
            initial = colorOf(ui.theme, target),
            onDismiss = { colorTarget = null },
            onConfirm = { color ->
                AppState.themeMutate { withColor(it, target, color) }
                colorTarget = null
            },
        )
    }
}

@Composable
private fun CheckBoxMark(checked: Boolean) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .size(15.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) p.base else Color.Transparent)
            .border(1.5.dp, if (checked) p.base else p.muted.copy(alpha = 0.6f), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            CheckGlyph(tint = Color.White, modifier = Modifier.size(10.dp))
        }
    }
}
