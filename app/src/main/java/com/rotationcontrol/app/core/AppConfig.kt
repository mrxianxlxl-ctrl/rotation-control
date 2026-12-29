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
     * 形如：旋转控制 1.0.3 (versionCode 4, Android 15)
     */
    fun feedbackSubject(): String =
        "旋转控制 ${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE}, Android ${Build.VERSION.RELEASE})"

    /**
     * GitHub 仓库地址，用于「检查更新」。
     * 检查逻辑会通过镜像/直连请求：https://api.github.com/repos/<owner>/<repo>/releases/latest
     * 请将其改为你自己的仓库地址（支持 http/https 与末尾斜杠）。
     */
    const val GITHUB_REPO_URL = "https://github.com/mrxianxlxl-ctrl/rotation-control"

    /** GitHub API 原始地址（镜像全部失败时直连兜底）。 */
    const val GITHUB_API_BASE = "https://api.github.com"

    /**
     * GitHub 镜像前缀（按顺序尝试，失败自动切换下一个，最后直连）。
     *  - gh-proxy.com：实测同时支持 api.github.com 接口与 Release 附件下载；
     *  - ghproxy.net：对 api.github.com 支持不稳定，但附件下载可用，放在后面兜底。
     * 可按需增删；每一项都应是「以 / 结尾的前缀」，例如 https://gh-proxy.com/。
     */
    val GITHUB_MIRRORS: List<String> = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/",
    )

    /** Releases 页面地址（浏览器备用下载页）。 */
    fun releasesPageUrl(): String =
        GITHUB_REPO_URL.trim().trimEnd('/').removeSuffix(".git") + "/releases/latest"

    /** 静默检查更新的最小间隔（小时）。 */
    const val UPDATE_CHECK_INTERVAL_HOURS = 12

    /** 检查失败后的静默重试退避（小时），避免频繁请求触发限流。 */
    const val UPDATE_RETRY_INTERVAL_HOURS = 2

    /** 应用包名。 */
    const val PACKAGE_NAME = "com.rotationcontrol.app"
}
