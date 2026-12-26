package com.rotationcontrol.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.drawable.toBitmap

/** 一个可启动的应用条目。 */
data class AppEntry(
    val packageName: String,
    val label: String,
)

/**
 * 读取设备上可启动的第三方应用列表。
 */
object AppRepository {

    /** 加载所有带启动图标（LAUNCHER 类别）的应用，按中文排序。 */
    @Suppress("DEPRECATION")
    fun loadLaunchableApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                pm.queryIntentActivities(intent, 0)
            }
        } catch (_: Throwable) {
            emptyList()
        }
        val self = context.packageName
        return resolved
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == self) return@mapNotNull null
                val label = try {
                    ri.loadLabel(pm).toString()
                } catch (_: Throwable) {
                    pkg
                }
                AppEntry(pkg, label)
            }
            .distinctBy { it.packageName }
            .sortedWith { a, b -> compareLabels(a.label, b.label) }
    }

    /** 按应用名称或包名过滤。 */
    fun filter(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return apps
        return apps.filter { app ->
            app.label.lowercase().contains(q) || app.packageName.lowercase().contains(q)
        }
    }

    /** 获取应用显示名称（失败时返回包名）。 */
    fun labelOf(context: Context, packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (_: Throwable) {
        packageName
    }

    /** 获取应用图标并转为 Compose 可用的 Bitmap（失败返回 null）。 */
    fun loadIconBitmap(context: Context, packageName: String): Bitmap? =
        try {
            val d = context.packageManager.getApplicationIcon(packageName)
            d.toBitmap(width = 96, height = 96)
        } catch (_: Throwable) {
            null
        }

    private fun compareLabels(a: String, b: String): Int = try {
        java.text.Collator.getInstance(java.util.Locale.CHINA).run {
            compare(a, b)
        }
    } catch (_: Throwable) {
        a.compareTo(b)
    }
}
