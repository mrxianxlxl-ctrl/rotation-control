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
     * 形如：旋转控制 1.0.1 (versionCode 2, Android 15)
     */
    fun feedbackSubject(): String =
        "旋转控制 ${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE}, Android ${Build.VERSION.RELEASE})"

    /**
     * GitHub 仓库地址，用于「检查更新」。
     * 检查逻辑会请求：https://api.github.com/repos/<owner>/<repo>/releases/latest
     * 请将其改为你自己的仓库地址（支持 http/https 与末尾斜杠）。
     */
    const val GITHUB_REPO_URL = "https://github.com/mrxianxlxl-ctrl/rotation-control"

    /** 静默检查更新的最小间隔（小时）。 */
    const val UPDATE_CHECK_INTERVAL_HOURS = 12

    /** 应用包名。 */
    const val PACKAGE_NAME = "com.rotationcontrol.app"
}
