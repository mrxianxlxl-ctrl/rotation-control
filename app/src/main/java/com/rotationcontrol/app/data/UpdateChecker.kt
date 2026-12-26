package com.rotationcontrol.app.data

import android.content.Context
import android.os.Build
import com.rotationcontrol.app.BuildConfig
import com.rotationcontrol.app.core.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** GitHub 最新 Release 信息。 */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
)

/**
 * 更新相关的结构化错误。
 * @param openBrowser 是否建议弹出「在浏览器中打开 Releases 页面」备用入口（403/401/HTTP 异常等）
 */
class UpdateException(message: String, val openBrowser: Boolean = false) : Exception(message)

/**
 * 基于 GitHub Releases 的更新检查器。
 *
 * 数据来源：
 *  - 最新 Release：GET https://api.github.com/repos/<owner>/<repo>/releases/latest
 *  - 安装包：优先取 release assets 中第一个 .apk，其次取 release 页面里的 apk 附件链接
 *
 * 为避免匿名 API 限流（60 次/小时/IP）触发 403：
 *  1. 规范的 User-Agent（RotationControl/<版本> (Android <系统>; <厂商> <型号>)）；
 *  2. ETag + If-None-Match 条件请求：内容未变时返回 304，不消耗 API 配额；
 *  3. 缓存最近一次 Release JSON，304 时直接复用；
 *  4. 收到 403/429 时读取 X-RateLimit-Reset / Retry-After，记录退避截止时间，静默检查在退避期内不再请求；
 *  5. 支持可选 GitHub Token（设置页填写，或 AppConfig.GITHUB_TOKEN 常量兜底），限额提升到 5000 次/小时。
 *  - 注意：Token 只发送给 api.github.com，不会附加到安装包下载请求。
 */
object UpdateChecker {

    private const val API_PREFIX = "https://api.github.com/repos"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val DEFAULT_BACKOFF_MS = 15 * 60_000L
    private const val MAX_BACKOFF_MS = 24 * 3600_000L

    /** 从仓库地址中解析 "owner/repo"，非法则返回 null。 */
    fun parseOwnerRepo(repoUrl: String = AppConfig.GITHUB_REPO_URL): String? {
        val cleaned = repoUrl.trim().trimEnd('/').removeSuffix(".git")
        val idx = cleaned.indexOf("github.com/")
        if (idx < 0) return null
        val path = cleaned.substring(idx + "github.com/".length).substringBefore('?').substringBefore('#')
        val parts = path.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        return "${parts[0]}/${parts[1]}"
    }

    /** 生效的 GitHub Token：设置页填写的优先，其次 AppConfig.GITHUB_TOKEN 常量，都没有则匿名。 */
    fun effectiveToken(context: Context): String {
        val saved = PrefsStore(context).loadGithubToken().trim()
        val raw = if (saved.isNotEmpty()) saved else AppConfig.GITHUB_TOKEN.trim()
        // 过滤空白与换行，避免 Header 注入 / 非法请求头
        return raw.filterNot { it == '\r' || it == '\n' || it == ' ' || it == '\t' }
    }

    /** 更新检查使用的规范 User-Agent。 */
    fun userAgent(): String {
        val release = sanitizeHeaderPart(Build.VERSION.RELEASE)
        val manufacturer = sanitizeHeaderPart(Build.MANUFACTURER)
        val model = sanitizeHeaderPart(Build.MODEL)
        return "RotationControl/${BuildConfig.VERSION_NAME} (Android $release; $manufacturer $model)"
    }

    private fun sanitizeHeaderPart(raw: String?): String {
        val cleaned = (raw ?: "").replace(Regex("[^A-Za-z0-9._-]"), " ").trim().replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Device" }.take(32)
    }

    /**
     * 请求最新 Release。
     *  - 200：解析并更新 ETag / 缓存
     *  - 304：内容未变，复用本地缓存
     *  - 404：仓库尚无 Release 或仓库不存在，返回 null
     *  - 401：Token 无效
     *  - 403/429：写入退避时间并返回带处理建议的友好错误（openBrowser = true）
     */
    suspend fun fetchLatest(context: Context): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        val repo = parseOwnerRepo()
            ?: return@withContext Result.failure(
                UpdateException("仓库地址未配置，请先在 AppConfig.kt 中修改 GITHUB_REPO_URL"),
            )
        val prefs = PrefsStore(context)
        val token = effectiveToken(context)
        val url = "$API_PREFIX/$repo/releases/latest"

        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent())
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                if (token.isNotEmpty()) setRequestProperty("Authorization", "Bearer $token")
                val etag = prefs.loadUpdateEtag()
                if (etag.isNotEmpty()) setRequestProperty("If-None-Match", etag)
            }
            try {
                val code = conn.responseCode
                val etag = conn.getHeaderField("ETag")?.trim().orEmpty()
                val rateRemaining = conn.getHeaderField("X-RateLimit-Remaining")?.trim()?.toIntOrNull()
                val rateReset = conn.getHeaderField("X-RateLimit-Reset")?.trim()?.toLongOrNull()
                val retryAfter = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()

                val body = when {
                    code == 304 -> ""
                    code in 200..299 -> conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    else -> conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                }

                when (code) {
                    200 -> {
                        if (etag.isNotEmpty()) prefs.saveUpdateEtag(etag)
                        prefs.saveUpdateCacheJson(body)
                        prefs.saveUpdateRateLimitUntil(0L)
                        val info = parseReleaseJson(body)
                        if (info != null) {
                            Result.success(info)
                        } else {
                            Result.failure(UpdateException("解析更新信息失败：返回内容格式异常，请稍后重试"))
                        }
                    }

                    304 -> {
                        val cached = prefs.loadUpdateCacheJson()
                        val info = if (cached.isNotBlank()) parseReleaseJson(cached) else null
                        if (info != null) {
                            prefs.saveUpdateRateLimitUntil(0L)
                            Result.success(info)
                        } else {
                            // 缓存损坏：清除 ETag，下次强制拉取完整内容
                            prefs.saveUpdateEtag("")
                            Result.failure(UpdateException("本地更新缓存已失效，请重新点击「检查更新」"))
                        }
                    }

                    404 -> {
                        prefs.saveUpdateRateLimitUntil(0L)
                        Result.success(null)
                    }

                    401 -> Result.failure(
                        UpdateException(
                            "GitHub Token 无效或已过期（401）。\n\n请到「设置 → GitHub Token（可选）」更新或清除 Token 后重试，也可以直接用浏览器打开 Releases 页面下载。",
                            openBrowser = true,
                        ),
                    )

                    403, 429 -> {
                        val now = System.currentTimeMillis()
                        var until = 0L
                        if (retryAfter != null && retryAfter > 0) {
                            // 二级限流：Retry-After（秒）
                            until = now + retryAfter * 1000L
                        } else if (rateReset != null && rateReset > 0 && (rateRemaining == null || rateRemaining <= 0)) {
                            // 主限流：X-RateLimit-Reset（UTC 秒级时间戳）
                            until = rateReset * 1000L
                        }
                        val isRateLimit = until > now
                        if (!isRateLimit) until = now + DEFAULT_BACKOFF_MS
                        until = minOf(until, now + MAX_BACKOFF_MS)
                        prefs.saveUpdateRateLimitUntil(until)

                        val minutes = ((until - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(until))
                        val advice = if (token.isNotEmpty()) {
                            "当前已配置 GitHub Token，若仍受限请确认 Token 是否有效、是否具备 public_repo（或公开仓库读取）权限，或稍后重试。"
                        } else {
                            "解决办法：\n• 在「设置 → GitHub Token（可选）」填写 Token（限额提升至 5000 次/小时，可立即解除限制）\n• 或稍后重试；急用可直接用浏览器打开 Releases 页面下载"
                        }
                        val headline = if (isRateLimit) {
                            "GitHub API 访问受限（$code）：请求过于频繁或触发限额，预计 $clock 恢复（约 $minutes 分钟后）。"
                        } else {
                            "GitHub API 访问受限（$code）：当前网络出口被临时限制（共享 IP 的匿名请求过多时容易触发）。"
                        }
                        Result.failure(UpdateException("$headline\n\n$advice", openBrowser = true))
                    }

                    else -> Result.failure(
                        UpdateException("检查更新失败（HTTP $code），请稍后重试。", openBrowser = true),
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: UpdateException) {
            Result.failure(e)
        } catch (_: Throwable) {
            Result.failure(UpdateException("网络连接失败，请检查网络后重试"))
        }
    }

    private fun parseReleaseJson(body: String): ReleaseInfo? {
        return try {
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            val version = tag.removePrefix("v").removePrefix("V")
            if (version.isBlank()) return null
            val notes = json.optString("body").trim()
            val pageUrl = json.optString("html_url")
            var apk: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name").lowercase()
                    if (name.endsWith(".apk")) {
                        apk = a.optString("browser_download_url").ifBlank { null }
                        break
                    }
                }
            }
            if (apk == null) {
                apk = Regex("https?://[^\\s)\"']+\\.apk").find(notes)?.value
            }
            ReleaseInfo(version, notes.ifBlank { "常规更新" }, apk, pageUrl)
        } catch (_: Throwable) {
            null
        }
    }

    /** latest 是否比 current 更新（按数字段比较）。 */
    fun isNewer(latest: String, current: String): Boolean {
        val a = versionParts(latest)
        val b = versionParts(current)
        if (a.isEmpty() || b.isEmpty()) return false
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun versionParts(v: String): List<Int> {
        val s = v.removePrefix("v").removePrefix("V")
        return Regex("\\d+").findAll(s.substringBefore("-")).map { it.value.toIntOrNull() ?: 0 }.toList()
    }

    /**
     * 下载 APK 到应用缓存目录 updates/rotation-update.apk。
     * 下载走普通 HTTPS，不附带 GitHub Token。
     * @param onProgress 0f..1f 进度；未知大小时为 -1f。
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val dest = File(dir, "rotation-update.apk")
            if (dest.exists()) dest.delete()
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent())
                setRequestProperty("Accept", "application/vnd.android.package-archive,*/*")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(
                        UpdateException(
                            "下载更新包失败（HTTP $code）。可稍后重试，或直接用浏览器打开 Releases 页面下载。",
                            openBrowser = true,
                        ),
                    )
                }
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(16 * 1024)
                        var read = 0L
                        var lastReport = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            read += n
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 120) {
                                lastReport = now
                                onProgress(if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else -1f)
                            }
                        }
                        out.flush()
                    }
                }
                if (dest.length() < 1024) {
                    return@withContext Result.failure(
                        UpdateException("更新包为空，下载失败。请稍后重试或打开 Releases 页面手动下载。", openBrowser = true),
                    )
                }
                onProgress(1f)
                Result.success(dest)
            } finally {
                conn.disconnect()
            }
        } catch (e: UpdateException) {
            Result.failure(e)
        } catch (_: Throwable) {
            Result.failure(UpdateException("下载更新包失败，请检查网络后重试。", openBrowser = true))
        }
    }

    /** 拉起系统安装界面。调用前需确保已授予安装未知来源应用权限。 */
    fun installApk(context: Context, apk: File) {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            apk,
        )
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
