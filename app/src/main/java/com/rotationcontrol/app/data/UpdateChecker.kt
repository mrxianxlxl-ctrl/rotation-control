package com.rotationcontrol.app.data

import android.content.Context
import android.os.Build
import com.rotationcontrol.app.BuildConfig
import com.rotationcontrol.app.core.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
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
 * @param openBrowser 是否建议弹出「在浏览器中打开 Releases 页面」备用入口（403/401/下载失败等）
 */
class UpdateException(message: String, val openBrowser: Boolean = false) : Exception(message)

/**
 * 基于 GitHub Releases 的更新检查器（镜像加速 + 本地缓存 + 频率限制，纯匿名请求）。
 *
 * 请求策略：
 *  1. 通过多个 GitHub 镜像前缀依次尝试访问 API（如 https://gh-proxy.com/https://api.github.com/...），
 *     镜像均失败时最后直连 https://api.github.com；镜像返回 HTML 错误页等非法内容会自动跳过。
 *  2. 规范 User-Agent（RotationControl/<版本> (Android <系统>; <厂商> <型号>)），不携带任何鉴权信息。
 *  3. 本地缓存：保存 Release JSON / ETag / 缓存时间；静默检查在 24 小时缓存期内直接使用缓存，不访问网络。
 *  4. 同一版本在任意 24 小时窗口内最多发起 2 次网络检查（手动 + 静默合计）；额度用完后手动检查返回缓存，
 *     无缓存时返回带恢复时间的提示，避免频繁访问与 403。
 *  5. ETag + If-None-Match 条件请求：内容未变返回 304，直接复用本地缓存。
 *  6. 收到 403/429 时读取 Retry-After / X-RateLimit-Reset 记录退避截止时间，静默检查在退避期内不再请求。
 */
object UpdateChecker {

    private const val API_PREFIX = "https://api.github.com/repos"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val DEFAULT_BACKOFF_MS = 15 * 60_000L
    private const val MAX_BACKOFF_MS = 24 * 3600_000L

    /** 本地缓存有效期与请求计数窗口：24 小时。 */
    private const val CACHE_WINDOW_MS = 24 * 3600_000L

    /** 同一版本在一个 24 小时窗口内最多发起的网络检查次数。 */
    private const val MAX_NETWORK_CHECKS_PER_WINDOW = 2

    private const val MIN_APK_BYTES = 1024L

    private data class HttpResult(
        val code: Int,
        val body: String,
        val etag: String,
        val rateRemaining: Int?,
        val rateReset: Long?,
        val retryAfter: Long?,
    )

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

    /** 生成 API 候选地址：镜像优先（按配置顺序），原始地址最后兜底。 */
    private fun apiCandidates(apiUrl: String): List<String> {
        val out = ArrayList<String>()
        AppConfig.GITHUB_MIRRORS.forEach { prefix ->
            val p = prefix.trim().trimEnd('/')
            if (p.isNotEmpty()) out.add("$p/$apiUrl")
        }
        out.add(apiUrl)
        return out.distinct()
    }

    /** 生成附件下载候选地址：镜像优先，GitHub 原始地址最后兜底。 */
    private fun downloadCandidates(url: String): List<String> {
        val out = ArrayList<String>()
        AppConfig.GITHUB_MIRRORS.forEach { prefix ->
            val p = prefix.trim().trimEnd('/')
            if (p.isNotEmpty()) out.add("$p/$url")
        }
        out.add(url)
        return out.distinct()
    }

    /** 版本变化时重置缓存与请求计数（保证「同一个版本 24 小时内最多 2 次」按版本独立统计）。 */
    private fun prepareVersionScope(prefs: PrefsStore) {
        val current = BuildConfig.VERSION_NAME
        if (prefs.loadUpdateCacheVersion() != current) {
            prefs.saveUpdateCacheVersion(current)
            prefs.saveUpdateCacheJson("")
            prefs.saveUpdateCacheTime(0L)
            prefs.saveUpdateEtag("")
            prefs.saveUpdateRequestTimes(emptyList())
        }
    }

    /**
     * 检查最新 Release。
     *
     * @param manual true = 用户主动点击「检查更新」（24 小时内最多发起 2 次网络请求，额度用完后返回缓存）；
     *               false = 启动静默检查（24 小时缓存期内直接返回缓存，不访问网络）。
     */
    suspend fun fetchLatest(context: Context, manual: Boolean = true): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        val repo = parseOwnerRepo()
            ?: return@withContext Result.failure(
                UpdateException("仓库地址未配置，请先在 AppConfig.kt 中修改 GITHUB_REPO_URL"),
            )
        val prefs = PrefsStore(context)
        val now = System.currentTimeMillis()
        prepareVersionScope(prefs)

        val cachedJson = prefs.loadUpdateCacheJson()
        val cachedInfo = if (cachedJson.isNotBlank()) parseReleaseJson(cachedJson) else null
        val cacheAge = now - prefs.loadUpdateCacheTime()
        val cacheFresh = cachedInfo != null && cacheAge in 0 until CACHE_WINDOW_MS

        // 静默检查：24 小时内已有缓存则直接使用，不消耗请求次数
        if (!manual && cacheFresh) {
            return@withContext Result.success(cachedInfo)
        }

        // 同一版本在任意连续 24 小时内最多 2 次网络检查（滚动窗口，按请求时间戳精确统计）
        val recentRequests = prefs.loadUpdateRequestTimes()
            .filter { it in (now - CACHE_WINDOW_MS + 1)..now }
            .sorted()
        if (recentRequests.size >= MAX_NETWORK_CHECKS_PER_WINDOW) {
            return@withContext if (cachedInfo != null) {
                Result.success(cachedInfo)
            } else {
                // 最早一次请求满 24 小时后释放一个名额
                val resetAt = recentRequests.first() + CACHE_WINDOW_MS
                val minutes = ((resetAt - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                Result.failure(
                    UpdateException(
                        "24 小时内已完成 2 次更新检查，请约 $minutes 分钟后再试。\n\n也可直接用浏览器打开 Releases 页面下载。",
                        openBrowser = true,
                    ),
                )
            }
        }
        // 先占用一次请求额度（无论成功失败都计入，避免失败后无限重试）
        prefs.saveUpdateRequestTimes(recentRequests + now)

        val apiUrl = "$API_PREFIX/$repo/releases/latest"
        val etag = if (cachedInfo != null) prefs.loadUpdateEtag() else ""
        var lastError: UpdateException? = null
        var sawNotFound = false
        var hasOtherError = false
        var rateLimitUntil = 0L

        for (candidate in apiCandidates(apiUrl)) {
            val r = try {
                request(candidate, etag)
            } catch (_: Throwable) {
                hasOtherError = true
                lastError = UpdateException("网络连接失败，请检查网络后重试。", openBrowser = true)
                continue
            }

            when (r.code) {
                200 -> {
                    val info = parseReleaseJson(r.body)
                    if (info == null) {
                        // 镜像可能返回 HTML 拦截页/错误页，继续尝试下一个候选地址
                        hasOtherError = true
                        lastError = UpdateException("解析更新信息失败：返回内容格式异常，请稍后重试。", openBrowser = true)
                        continue
                    }
                    if (r.etag.isNotEmpty()) prefs.saveUpdateEtag(r.etag)
                    prefs.saveUpdateCacheJson(r.body)
                    prefs.saveUpdateCacheTime(now)
                    prefs.saveUpdateRateLimitUntil(0L)
                    return@withContext Result.success(info)
                }

                304 -> {
                    if (cachedInfo != null) {
                        prefs.saveUpdateCacheTime(now)
                        prefs.saveUpdateRateLimitUntil(0L)
                        return@withContext Result.success(cachedInfo)
                    }
                    // 没有可用缓存：清除失效 ETag，继续尝试其他线路
                    prefs.saveUpdateEtag("")
                    hasOtherError = true
                    lastError = UpdateException("本地更新缓存已失效，请重新点击「检查更新」", openBrowser = true)
                }

                404 -> {
                    // 仓库尚无 Release（或镜像路径无效）；若所有线路都 404 且无其他错误，则按无 Release 处理
                    sawNotFound = true
                }

                401 -> {
                    hasOtherError = true
                    lastError = UpdateException(
                        "GitHub API 拒绝访问（401）。\n\n请稍后重试，或直接用浏览器打开 Releases 页面下载。",
                        openBrowser = true,
                    )
                }

                403, 429 -> {
                    hasOtherError = true
                    val limitSignal = r.code == 429 || r.retryAfter != null ||
                        (r.rateRemaining != null && r.rateRemaining <= 0) ||
                        r.body.contains("rate limit", ignoreCase = true)
                    if (limitSignal) {
                        val until = computeRateLimitUntil(r, now)
                        if (until > rateLimitUntil) rateLimitUntil = until
                        val minutes = ((until - now + 59_999L) / 60_000L).coerceAtLeast(1L)
                        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(until))
                        val kind = if (r.rateRemaining == 0 || r.body.contains("rate limit", ignoreCase = true) || r.code == 429) {
                            "匿名请求超出频率限制"
                        } else {
                            "请求被临时限制"
                        }
                        lastError = UpdateException(
                            "GitHub API 访问受限（${r.code}）：$kind，预计 $clock 恢复（约 $minutes 分钟后）。\n\n" +
                                "请稍后重试，或直接用浏览器打开 Releases 页面下载。",
                            openBrowser = true,
                        )
                    } else {
                        lastError = UpdateException(
                            "更新接口暂时不可用（HTTP 403），正在尝试其他线路。\n\n请稍后重试，或直接用浏览器打开 Releases 页面下载。",
                            openBrowser = true,
                        )
                    }
                }

                else -> {
                    hasOtherError = true
                    lastError = UpdateException("检查更新失败（HTTP ${r.code}），请稍后重试。", openBrowser = true)
                }
            }
        }

        if (rateLimitUntil > 0L) prefs.saveUpdateRateLimitUntil(rateLimitUntil)

        // 所有线路（镜像 + 直连）都失败：优先用本地缓存兜底
        if (cachedInfo != null) {
            return@withContext Result.success(cachedInfo)
        }
        if (sawNotFound && !hasOtherError) {
            return@withContext Result.success(null)
        }
        Result.failure(lastError ?: UpdateException("检查更新失败，请稍后重试。", openBrowser = true))
    }

    /** 发起单次 GET 请求（带 ETag 条件请求头）；异常由调用方捕获。 */
    private fun request(url: String, etag: String): HttpResult {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent())
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (etag.isNotEmpty()) setRequestProperty("If-None-Match", etag)
        }
        try {
            val code = conn.responseCode
            val body = when {
                code == 304 -> ""
                code in 200..299 -> conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                else -> conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            }
            return HttpResult(
                code = code,
                body = body,
                etag = conn.getHeaderField("ETag")?.trim().orEmpty(),
                rateRemaining = conn.getHeaderField("X-RateLimit-Remaining")?.trim()?.toIntOrNull(),
                rateReset = conn.getHeaderField("X-RateLimit-Reset")?.trim()?.toLongOrNull(),
                retryAfter = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull(),
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun computeRateLimitUntil(r: HttpResult, now: Long): Long {
        var until = 0L
        if (r.retryAfter != null && r.retryAfter > 0) {
            until = now + r.retryAfter * 1000L
        } else if (r.rateReset != null && r.rateReset > 0 && (r.rateRemaining == null || r.rateRemaining <= 0)) {
            until = r.rateReset * 1000L
        }
        if (until <= now) until = now + DEFAULT_BACKOFF_MS
        return minOf(until, now + MAX_BACKOFF_MS)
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
     * 依次尝试镜像与 GitHub 原始地址；校验文件为 ZIP/APK 头部后才算成功。
     * @param onProgress 0f..1f 进度；未知大小时为 -1f。
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val dest = File(dir, "rotation-update.apk")
        var lastCode = 0

        for (candidate in downloadCandidates(url)) {
            if (dest.exists()) dest.delete()
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(candidate).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", userAgent())
                    setRequestProperty("Accept", "application/vnd.android.package-archive,*/*")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    lastCode = code
                    continue
                }
                lastCode = 0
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
                if (dest.length() >= MIN_APK_BYTES && hasZipHeader(dest)) {
                    onProgress(1f)
                    return@withContext Result.success(dest)
                }
                // 镜像返回了 HTML 错误页或空文件：删除后尝试下一个线路
                dest.delete()
            } catch (_: Throwable) {
                dest.delete()
                lastCode = 0
            } finally {
                conn?.disconnect()
            }
        }

        val msg = if (lastCode > 0) {
            "下载更新包失败（HTTP $lastCode）。可稍后重试，或直接用浏览器打开 Releases 页面下载。"
        } else {
            "下载更新包失败，请检查网络后重试，或直接用浏览器打开 Releases 页面下载。"
        }
        Result.failure(UpdateException(msg, openBrowser = true))
    }

    private fun hasZipHeader(file: File): Boolean {
        return try {
            val head = ByteArray(4)
            FileInputStream(file).use { input ->
                if (input.read(head) < 4) return false
            }
            head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
                head[2] == 0x03.toByte() && head[3] == 0x04.toByte()
        } catch (_: Throwable) {
            false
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
