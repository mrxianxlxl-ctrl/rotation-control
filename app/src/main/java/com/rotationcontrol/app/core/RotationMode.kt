package com.rotationcontrol.app.core

/**
 * 屏幕方向策略。顺序即「外观」页方向按钮网格的展示顺序。
 * [key] 用于持久化，[label] 为界面显示文字。
 */
enum class RotationMode(val key: String, val label: String) {
    PORTRAIT("portrait", "竖屏"),
    LANDSCAPE("landscape", "横屏"),
    REVERSE_PORTRAIT("reverse_portrait", "反向竖屏"),
    REVERSE_LANDSCAPE("reverse_landscape", "反向横屏"),
    UNSPECIFIED("unspecified", "不指定"),
    AUTO("auto", "全自动"),
    PORTRAIT_AUTO("portrait_auto", "竖屏自动"),
    LANDSCAPE_AUTO("landscape_auto", "横屏自动"),
    LEFT_LYING("left_lying", "左侧躺"),
    RIGHT_LYING("right_lying", "右侧躺"),
    UPSIDE_DOWN("upside_down", "倒立"),
    FULL("full", "全向"),
    CLOCKWISE("clockwise", "顺方向"),
    COUNTER_CLOCKWISE("counter_clockwise", "反向"),
    SETTINGS("settings", "设置");

    /** 是否为真实的方向策略（SETTINGS 只是工具栏入口，不是方向）。 */
    val isDirection: Boolean get() = this != SETTINGS

    /** 是否由本应用的传感器服务动态推算方向（智能 / 全向类）。 */
    val isSmart: Boolean
        get() = this == PORTRAIT_AUTO || this == LANDSCAPE_AUTO ||
            this == FULL || this == CLOCKWISE || this == COUNTER_CLOCKWISE

    companion object {
        val directions: List<RotationMode> = entries.filter { it.isDirection }

        fun fromKey(key: String?): RotationMode? = entries.firstOrNull { it.key == key }
    }
}
