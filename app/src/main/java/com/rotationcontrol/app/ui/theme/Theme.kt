package com.rotationcontrol.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rotationcontrol.app.data.AppThemeMode
import com.rotationcontrol.app.data.IconShape
import com.rotationcontrol.app.data.ThemeConfig

/** 由用户自定义主题 + 明暗模式推导出的完整调色板。 */
@Immutable
data class AppPalette(
    val dark: Boolean,
    val bg: Color,
    val fg: Color,
    val selFg: Color,
    val selBg: Color,
    val base: Color,
    val card: Color,
    val cardBorder: Color,
    val muted: Color,
    val field: Color,
    val divider: Color,
    val warningBg: Color,
    val warningFg: Color,
    val softBase: Color,
)

fun paletteFor(theme: ThemeConfig, dark: Boolean): AppPalette {
    val base = Color(theme.baseColor)
    val selBg = Color(theme.selectedBackground)
    val selFg = Color(theme.selectedForeground)
    return if (dark) {
        AppPalette(
            dark = true,
            bg = Color(0xFF15121E),
            fg = Color(0xFFF1EEFC),
            selFg = selFg,
            selBg = selBg,
            base = base,
            card = Color(0xFF201C2C),
            cardBorder = Color(0xFF2E2940),
            muted = Color(0xFFA49FBB),
            field = Color(0xFF2A2538),
            divider = Color(0xFF2C2739),
            warningBg = Color(0xFF0F0D17),
            warningFg = Color(0xFFEDEAF7),
            softBase = Color(0xFF2C2545),
        )
    } else {
        AppPalette(
            dark = false,
            bg = Color(theme.background),
            fg = Color(theme.foreground),
            selFg = selFg,
            selBg = selBg,
            base = base,
            card = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFE8E3F8),
            muted = Color(theme.foreground).copy(alpha = 0.56f),
            field = Color(0xFFFFFFFF),
            divider = Color(0xFFEFEBFA),
            warningBg = Color(0xFF2B2A3D),
            warningFg = Color(0xFFF4F2FF),
            softBase = base.copy(alpha = 0.12f),
        )
    }
}

val LocalPalette = compositionLocalOf { paletteFor(ThemeConfig.Default, false) }
val LocalIconShape = compositionLocalOf { IconShape.CIRCLE }
val LocalDarkTheme = compositionLocalOf { false }

fun resolveDark(mode: AppThemeMode, systemDark: Boolean): Boolean = when (mode) {
    AppThemeMode.SYSTEM -> systemDark
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
}
