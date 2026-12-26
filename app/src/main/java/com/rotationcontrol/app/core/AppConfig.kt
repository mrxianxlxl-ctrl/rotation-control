package com.rotationcontrol.app.core

import android.os.Build
import com.rotationcontrol.app.BuildConfig

/**
 * 应用级常量。发布到 GitHub 或更换开发者邮箱时，只需修改这里。
 */
object AppConfig {
    /** 开发者邮箱：右上角菜单「给开发者发邮件」的收件人。 */
    const val DEVELOPER_EMAIL = "mebot@qq.com"

    /**
     * 反馈邮件主题：自动附带当前版本号、versionCode 与 Android 版本。
     * 形如：旋转控制 1.0.2 (versionCode 3, Android 15)
     */
    fun feedbackSubject(): String =
        "旋转控制 ${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE}, Android ${Build.VERSION.RELEASE})"

    /**
     * GitHub 仓库地址，用于「检查更新」。
     * 检查逻辑会请求：https://api.github.com/repos/<owner>/<repo>/releases/latest
     * 请将其改为你自己的仓库地址（支持 http/https 与末尾斜杠）。
     */
    const val GITHUB_REPO_URL = "https://github.com/mrxianxlxl-ctrl/rotation-control"

    /** Releases 页面地址（浏览器备用下载页）。 */
    fun releasesPageUrl(): String =
        GITHUB_REPO_URL.trim().trimEnd('/').removeSuffix(".git") + "/releases/latest"

    /**
     * 可选：GitHub Token 常量（默认留空）。
     *
     * 优先级：设置页填写的 Token > 这里的常量 > 匿名请求。
     * 匿名请求每个 IP 仅 60 次/小时，容易触发 403；填写 Token 后提升到 5000 次/小时。
     * 也可直接在 App「设置 → GitHub Token（可选）」中填写，无需改代码。
     *
     * 生成方式：GitHub → Settings → Developer settings → Personal access tokens
     *  - 经典 Token：勾选 public_repo 即可（仅读取公开仓库）
     *  - Fine-grained Token：勾选 Public Repositories 读取权限即可
     * 注意：不要把真实 Token 提交到公开仓库。
     */
    const val GITHUB_TOKEN = ""

    /** 静默检查更新的最小间隔（小时）。 */
    const val UPDATE_CHECK_INTERVAL_HOURS = 12

    /** 检查失败后的静默重试退避（小时），避免频繁请求触发限流。 */
    const val UPDATE_RETRY_INTERVAL_HOURS = 2

    /** 应用包名。 */
    const val PACKAGE_NAME = "com.rotationcontrol.app"
}
