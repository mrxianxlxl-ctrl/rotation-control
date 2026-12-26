package com.rotationcontrol.app.data

import com.rotationcontrol.app.core.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** GitHub 最新 Release 信息。 */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
)

/** 更新相关的结构化错误。 */
class UpdateException(message: String) : Exception(message)

/**
 * 基于 GitHub Releases 的更新检查器。
 *
 * 数据来源：
 *  - 最新 Release：GET https://api.github.com/repos/<owner>/<repo>/releases/latest
 *  - 安装包：优先取 release assets 中第一个 .apk，其次取 release 页面里的 apk 附件链接
 */
object UpdateChecker {

    private const val API_PREFIX = "https://api.github.com/repos"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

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

    /**
     * 请求最新 Release。
     * 404 表示仓库尚无 Release 或仓库不存在，返回 null。
     */
    suspend fun fetchLatest(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        val repo = parseOwnerRepo()
            ?: return@withContext Result.failure(UpdateException("仓库地址未配置，请先在 AppConfig.kt 中修改 GITHUB_REPO_URL"))
        val url = "$API_PREFIX/$repo/releases/latest"
        try {
            val (code, body) = httpGet(url)
            when (code) {
                200 -> {
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name").trim()
                    val version = tag.removePrefix("v").removePrefix("V")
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
                        val m = Regex("https?://[^\\s)\"']+\\.apk").find(notes)
                        apk = m?.value
                    }
                    if (version.isBlank()) {
                        Result.failure(UpdateException("解析更新信息失败：缺少版本号"))
                    } else {
                        Result.success(ReleaseInfo(version, notes.ifBlank { "常规更新" }, apk, pageUrl))
                    }
                }
                404 -> Result.success(null)
                403 -> Result.failure(UpdateException("GitHub API 访问受限（403），请稍后重试"))
                else -> Result.failure(UpdateException("检查更新失败（HTTP $code）"))
            }
        } catch (e: UpdateException) {
            Result.failure(e)
        } catch (_: Throwable) {
            Result.failure(UpdateException("网络连接失败，请检查网络后重试"))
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
        val nums = Regex("\\d+").findAll(s.substringBefore("-")).map { it.value.toIntOrNull() ?: 0 }.toList()
        return nums
    }

    /**
     * 下载 APK 到应用缓存目录 updates/rotation-update.apk。
     * @param onProgress 0f..1f 进度；未知大小时为 -1f。
     */
    suspend fun downloadApk(
        context: android.content.Context,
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
                setRequestProperty("User-Agent", "RotationControl-Android")
                setRequestProperty("Accept", "application/vnd.android.package-archive,*/*")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(UpdateException("下载更新包失败（HTTP $code）"))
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
                    return@withContext Result.failure(UpdateException("更新包为空，下载失败"))
                }
                onProgress(1f)
                Result.success(dest)
            } finally {
                conn.disconnect()
            }
        } catch (e: UpdateException) {
            Result.failure(e)
        } catch (_: Throwable) {
            Result.failure(UpdateException("下载更新包失败，请检查网络"))
        }
    }

    /** 拉起系统安装界面。调用前需确保已授予安装未知来源应用权限。 */
    fun installApk(context: android.content.Context, apk: File) {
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

    private fun httpGet(url: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RotationControl-Android")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            code to body
        } finally {
            conn.disconnect()
        }
    }
}
