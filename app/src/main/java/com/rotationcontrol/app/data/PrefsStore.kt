package com.rotationcontrol.app.data

import android.content.Context
import android.content.SharedPreferences
import com.rotationcontrol.app.core.RotationMode
import org.json.JSONObject

/** 图标形状。 */
enum class IconShape(val key: String, val label: String) {
    CIRCLE("circle", "圆形"),
    ROUNDED("rounded", "圆角"),
    SQUARE("square", "方形"),
    PLAIN("plain", "无边框");

    companion object {
        fun fromKey(key: String?): IconShape = entries.firstOrNull { it.key == key } ?: CIRCLE
    }
}

/** 可自定义配色（ARGB Int）。 */
data class ThemeConfig(
    val foreground: Int = 0xFF3D3A5C.toInt(),
    val background: Int = 0xFFF3F0FF.toInt(),
    val selectedForeground: Int = 0xFFFFFFFF.toInt(),
    val selectedBackground: Int = 0xFF2F80ED.toInt(),
    val baseColor: Int = 0xFF6C5CE7.toInt(),
) {
    companion object {
        val Default = ThemeConfig()
    }
}

/** 应用主题模式。 */
enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    companion object {
        fun fromKey(key: String?): AppThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * 本地持久化仓库：所有配置写入 SharedPreferences。
 * 业务层只通过此类读写，不直接接触 SharedPreferences。
 */
class PrefsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("rotation_prefs", Context.MODE_PRIVATE)

    // ---------- 主题外观 ----------
    fun loadTheme(): ThemeConfig = ThemeConfig(
        foreground = prefs.getInt(K_THEME_FG, ThemeConfig.Default.foreground),
        background = prefs.getInt(K_THEME_BG, ThemeConfig.Default.background),
        selectedForeground = prefs.getInt(K_THEME_SEL_FG, ThemeConfig.Default.selectedForeground),
        selectedBackground = prefs.getInt(K_THEME_SEL_BG, ThemeConfig.Default.selectedBackground),
        baseColor = prefs.getInt(K_THEME_BASE, ThemeConfig.Default.baseColor),
    )

    fun saveTheme(theme: ThemeConfig) {
        prefs.edit()
            .putInt(K_THEME_FG, theme.foreground)
            .putInt(K_THEME_BG, theme.background)
            .putInt(K_THEME_SEL_FG, theme.selectedForeground)
            .putInt(K_THEME_SEL_BG, theme.selectedBackground)
            .putInt(K_THEME_BASE, theme.baseColor)
            .apply()
    }

    fun loadIconShape(): IconShape = IconShape.fromKey(prefs.getString(K_ICON_SHAPE, null))
    fun saveIconShape(shape: IconShape) = prefs.edit().putString(K_ICON_SHAPE, shape.key).apply()

    fun loadStatusBarTransparent(): Boolean = prefs.getBoolean(K_STATUSBAR_TRANSPARENT, false)
    fun saveStatusBarTransparent(v: Boolean) = prefs.edit().putBoolean(K_STATUSBAR_TRANSPARENT, v).apply()

    // ---------- 工具栏按钮布局 ----------
    fun loadMainButtons(): Set<String> {
        val def = DEFAULT_MAIN_BUTTONS
        val saved = prefs.getStringSet(K_MAIN_BUTTONS, null) ?: return def.map { it.key }.toSet()
        // 过滤已不存在的 key，并保持非空
        val valid = saved.filter { RotationMode.fromKey(it) != null }.toSet()
        return valid.ifEmpty { def.map { it.key }.toSet() }
    }

    fun saveMainButtons(keys: Set<String>) = prefs.edit().putStringSet(K_MAIN_BUTTONS, keys).apply()

    // ---------- 全局方向与运行状态 ----------
    fun loadGlobalMode(): RotationMode =
        RotationMode.fromKey(prefs.getString(K_GLOBAL_MODE, null)) ?: RotationMode.PORTRAIT

    fun saveGlobalMode(mode: RotationMode) = prefs.edit().putString(K_GLOBAL_MODE, mode.key).apply()

    fun loadRunning(): Boolean = prefs.getBoolean(K_RUNNING, false)
    fun saveRunning(v: Boolean) = prefs.edit().putBoolean(K_RUNNING, v).apply()

    // ---------- 按应用策略 ----------
    suspend fun loadAppRules(): Map<String, RotationMode> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val out = HashMap<String, RotationMode>()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(PREFIX_RULE) && v is String) {
                RotationMode.fromKey(v)?.let { out[k.removePrefix(PREFIX_RULE)] = it }
            }
        }
        out
    }

    fun loadAppRulesSync(): Map<String, RotationMode> {
        val out = HashMap<String, RotationMode>()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(PREFIX_RULE) && v is String) {
                RotationMode.fromKey(v)?.let { out[k.removePrefix(PREFIX_RULE)] = it }
            }
        }
        return out
    }

    fun saveAppRule(pkg: String, mode: RotationMode?) {
        val e = prefs.edit()
        if (mode == null || !mode.isDirection) e.remove(PREFIX_RULE + pkg) else e.putString(PREFIX_RULE + pkg, mode.key)
        e.apply()
    }

    fun ruleOf(pkg: String): RotationMode? =
        RotationMode.fromKey(prefs.getString(PREFIX_RULE + pkg, null))

    // ---------- 最近使用的应用 ----------
    fun loadRecentApps(): List<String> =
        prefs.getString(K_RECENT_APPS, null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    fun pushRecentApp(pkg: String) {
        if (pkg == com.rotationcontrol.app.core.AppConfig.PACKAGE_NAME) return
        val list = loadRecentApps().toMutableList()
        list.remove(pkg)
        list.add(0, pkg)
        while (list.size > 8) list.removeAt(list.size - 1)
        prefs.edit().putString(K_RECENT_APPS, list.joinToString("\n")).apply()
    }

    fun clearRecentApps() = prefs.edit().remove(K_RECENT_APPS).apply()

    // ---------- 设置项 ----------
    fun loadThemeMode(): AppThemeMode = AppThemeMode.fromKey(prefs.getString(K_APP_THEME, null))
    fun saveThemeMode(m: AppThemeMode) = prefs.edit().putString(K_APP_THEME, m.key).apply()

    fun loadPowerControl(): Boolean = prefs.getBoolean(K_POWER_CONTROL, false)
    fun savePowerControl(v: Boolean) = prefs.edit().putBoolean(K_POWER_CONTROL, v).apply()

    fun loadPowerMode(): RotationMode = RotationMode.fromKey(prefs.getString(K_POWER_MODE, null)) ?: RotationMode.LANDSCAPE
    fun savePowerMode(m: RotationMode) = prefs.edit().putString(K_POWER_MODE, m.key).apply()

    fun loadHeadsetMode(): RotationMode = RotationMode.fromKey(prefs.getString(K_HEADSET_MODE, null)) ?: RotationMode.UNSPECIFIED
    fun saveHeadsetMode(m: RotationMode) = prefs.edit().putString(K_HEADSET_MODE, m.key).apply()

    fun loadShowSystemWarning(): Boolean = prefs.getBoolean(K_SYSTEM_WARNING, true)
    fun saveShowSystemWarning(v: Boolean) = prefs.edit().putBoolean(K_SYSTEM_WARNING, v).apply()

    fun loadNotificationPrivacy(): Boolean = prefs.getBoolean(K_NOTIF_PRIVACY, false)
    fun saveNotificationPrivacy(v: Boolean) = prefs.edit().putBoolean(K_NOTIF_PRIVACY, v).apply()

    /** 通知栏方向按钮是否处于展开状态（显示全部按钮 / 折叠只显示常用四个）。 */
    fun loadNotificationExpanded(): Boolean = prefs.getBoolean(K_NOTIF_EXPANDED, false)
    fun saveNotificationExpanded(v: Boolean) = prefs.edit().putBoolean(K_NOTIF_EXPANDED, v).apply()

    // ---------- 诊断选项 ----------
    fun loadDiagFlatKeep(): Boolean = prefs.getBoolean(K_DIAG_FLAT, true)
    fun saveDiagFlatKeep(v: Boolean) = prefs.edit().putBoolean(K_DIAG_FLAT, v).apply()

    fun loadDiagBuffer(): Boolean = prefs.getBoolean(K_DIAG_BUFFER, true)
    fun saveDiagBuffer(v: Boolean) = prefs.edit().putBoolean(K_DIAG_BUFFER, v).apply()

    // ---------- 更新检查 ----------
    fun loadLastUpdateCheck(): Long = prefs.getLong(K_LAST_UPDATE_CHECK, 0L)
    fun saveLastUpdateCheck(t: Long) = prefs.edit().putLong(K_LAST_UPDATE_CHECK, t).apply()

    /** 上次成功检查更新的时间；-1 表示尚未记录。 */
    fun loadUpdateLastSuccess(): Long = prefs.getLong(K_UPDATE_LAST_SUCCESS, -1L)
    fun saveUpdateLastSuccess(t: Long) = prefs.edit().putLong(K_UPDATE_LAST_SUCCESS, t).apply()

    /** 最近一次 Release JSON 的 ETag（用于 If-None-Match 条件请求，304 不消耗配额）。 */
    fun loadUpdateEtag(): String = prefs.getString(K_UPDATE_ETAG, "") ?: ""
    fun saveUpdateEtag(v: String) = prefs.edit().putString(K_UPDATE_ETAG, v).apply()

    /** 最近一次 Release JSON 原文缓存（304 / 24 小时缓存期内直接复用）。 */
    fun loadUpdateCacheJson(): String = prefs.getString(K_UPDATE_CACHE_JSON, "") ?: ""
    fun saveUpdateCacheJson(v: String) = prefs.edit().putString(K_UPDATE_CACHE_JSON, v).apply()

    /** 最近一次成功获取/验证 Release 的本地时间（毫秒时间戳，0 表示无缓存）。 */
    fun loadUpdateCacheTime(): Long = prefs.getLong(K_UPDATE_CACHE_TIME, 0L)
    fun saveUpdateCacheTime(v: Long) = prefs.edit().putLong(K_UPDATE_CACHE_TIME, v).apply()

    /** 本地缓存对应的应用版本；版本变化时重置缓存与 24 小时请求计数。 */
    fun loadUpdateCacheVersion(): String = prefs.getString(K_UPDATE_CACHE_VERSION, "") ?: ""
    fun saveUpdateCacheVersion(v: String) = prefs.edit().putString(K_UPDATE_CACHE_VERSION, v).apply()

    /** 最近 24 小时内的网络检查时间戳（毫秒，逗号分隔；同一版本滚动窗口内最多 2 个）。 */
    fun loadUpdateRequestTimes(): List<Long> =
        (prefs.getString(K_UPDATE_REQUEST_TIMES, "") ?: "")
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }

    fun saveUpdateRequestTimes(times: List<Long>) =
        prefs.edit().putString(K_UPDATE_REQUEST_TIMES, times.joinToString(",")).apply()

    /** 因 403/429 限流进入退避的截止时间（毫秒时间戳，0 表示无）。 */
    fun loadUpdateRateLimitUntil(): Long = prefs.getLong(K_UPDATE_RATE_LIMIT_UNTIL, 0L)
    fun saveUpdateRateLimitUntil(v: Long) = prefs.edit().putLong(K_UPDATE_RATE_LIMIT_UNTIL, v).apply()

    /** 用于调试：把当前所有规则导出为 JSON 字符串（未使用时可忽略）。 */
    fun dumpRulesJson(): String {
        val obj = JSONObject()
        loadAppRulesSync().forEach { (k, v) -> obj.put(k, v.key) }
        return obj.toString()
    }

    companion object {
        private const val K_THEME_FG = "theme_fg"
        private const val K_THEME_BG = "theme_bg"
        private const val K_THEME_SEL_FG = "theme_sel_fg"
        private const val K_THEME_SEL_BG = "theme_sel_bg"
        private const val K_THEME_BASE = "theme_base"
        private const val K_ICON_SHAPE = "icon_shape"
        private const val K_STATUSBAR_TRANSPARENT = "statusbar_transparent"
        private const val K_MAIN_BUTTONS = "main_buttons"
        private const val K_GLOBAL_MODE = "global_mode"
        private const val K_RUNNING = "running"
        private const val PREFIX_RULE = "rule_"
        private const val K_RECENT_APPS = "recent_apps"
        private const val K_APP_THEME = "app_theme_mode"
        private const val K_POWER_CONTROL = "power_control"
        private const val K_POWER_MODE = "power_mode"
        private const val K_HEADSET_MODE = "headset_mode"
        private const val K_SYSTEM_WARNING = "system_warning"
        private const val K_NOTIF_PRIVACY = "notif_privacy"
        private const val K_NOTIF_EXPANDED = "notif_expanded"
        private const val K_DIAG_FLAT = "diag_flat"
        private const val K_DIAG_BUFFER = "diag_buffer"
        private const val K_LAST_UPDATE_CHECK = "last_update_check"
        private const val K_UPDATE_LAST_SUCCESS = "update_last_success"
        private const val K_UPDATE_ETAG = "update_etag"
        private const val K_UPDATE_CACHE_JSON = "update_cache_json"
        private const val K_UPDATE_CACHE_TIME = "update_cache_time"
        private const val K_UPDATE_CACHE_VERSION = "update_cache_version"
        private const val K_UPDATE_REQUEST_TIMES = "update_request_times"
        private const val K_UPDATE_RATE_LIMIT_UNTIL = "update_rate_limit_until"

        /** 默认主界面工具栏显示的方向。 */
        val DEFAULT_MAIN_BUTTONS: List<RotationMode> = listOf(
            RotationMode.PORTRAIT,
            RotationMode.LANDSCAPE,
            RotationMode.REVERSE_PORTRAIT,
            RotationMode.REVERSE_LANDSCAPE,
            RotationMode.AUTO,
            RotationMode.SETTINGS,
        )
    }
}
