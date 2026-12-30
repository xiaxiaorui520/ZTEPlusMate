package com.rui.zteplus.mate

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** GitHub Release 中解析出的一个可安装版本。 */
data class ReleaseInfo(
    val versionName: String,
    val tag: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val publishedAt: String,
    val htmlUrl: String
)

/**
 * 在线升级：从 GitHub Releases 读取最新版本、下载 APK、校验签名并拉起系统安装器。
 * 不依赖任何第三方服务，发布新 Release 后客户端即可发现更新。
 */
object Updater {
    const val REPO = "xiaxiaorui520/ZTEPlusMate"
    private const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PREFS = "zteplus_update_prefs"
    private const val KEY_LAST_CHECK = "last_check_at"
    private const val KEY_IGNORED_TAG = "ignored_tag"
    private const val KEY_IGNORED_AT = "ignored_at"
    private const val AUTO_INTERVAL_MS = 6 * 60 * 60 * 1000L      // 自动检查间隔：6 小时
    private const val IGNORE_INTERVAL_MS = 24 * 60 * 60 * 1000L   // 点「稍后」后同一版本静默 24 小时

    private lateinit var prefs: android.content.SharedPreferences

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    // ---------- 检查更新 ----------

    /** 读取 GitHub 上最新的正式 Release；仓库没有任何 Release 时返回 null。 */
    @Throws(IOException::class)
    fun fetchLatest(): ReleaseInfo? {
        val req = Request.Builder()
            .url(API_LATEST)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ZTEPlusMate/${BuildConfig.VERSION_NAME}")
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 404) return null
            if (!resp.isSuccessful) {
                throw IOException(
                    when (resp.code) {
                        403 -> "GitHub 接口访问受限（可能请求过于频繁），请稍后再试"
                        429 -> "请求过于频繁，请稍后再试"
                        else -> "检查更新失败（HTTP ${resp.code}）"
                    }
                )
            }
            val json = JSONObject(raw)
            val tag = json.optString("tag_name").trim()
            if (tag.isEmpty()) return null
            val version = tag.removePrefix("v").removePrefix("V")
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                if (name.endsWith(".apk", ignoreCase = true) && !name.contains(".part", ignoreCase = true)) {
                    apkUrl = a.optString("browser_download_url")
                    apkSize = a.optLong("size")
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return null
            return ReleaseInfo(
                versionName = version,
                tag = tag,
                title = json.optString("name").ifBlank { "ZTEPlus Mate $version" },
                notes = json.optString("body").trim(),
                apkUrl = apkUrl,
                apkSize = apkSize,
                publishedAt = json.optString("published_at"),
                htmlUrl = json.optString("html_url").ifBlank { "https://github.com/$REPO/releases/latest" }
            )
        }
    }

    /** 语义化版本比较：remote 比 current 新时返回 true（1.12.0 > 1.9.3，1.12.0 > 1.12.0-beta）。 */
    fun isNewer(remote: String, current: String): Boolean {
        val a = numericParts(remote)
        val b = numericParts(current)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        // 数字部分相同：正式版 > 预发布版
        val aPre = remote.contains("-") || remote.contains("alpha", true) || remote.contains("beta", true) || remote.contains("rc", true)
        val bPre = current.contains("-") || current.contains("alpha", true) || current.contains("beta", true) || current.contains("rc", true)
        return !aPre && bPre
    }

    private fun numericParts(v: String): List<Int> =
        Regex("\\d+").findAll(v.substringBefore('-')).map { it.value.toIntOrNull() ?: 0 }.toList()

    // ---------- 自动检查节流 / 忽略记录 ----------

    fun shouldAutoCheck(): Boolean {
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= AUTO_INTERVAL_MS
    }

    fun markChecked() {
        prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    fun ignore(tag: String) {
        prefs.edit().putString(KEY_IGNORED_TAG, tag).putLong(KEY_IGNORED_AT, System.currentTimeMillis()).apply()
    }

    fun isIgnored(tag: String): Boolean {
        val t = prefs.getString(KEY_IGNORED_TAG, "") ?: ""
        val at = prefs.getLong(KEY_IGNORED_AT, 0L)
        return t == tag && System.currentTimeMillis() - at < IGNORE_INTERVAL_MS
    }

    // ---------- 下载 ----------

    private fun updateDir(context: Context): File {
        val base = context.getExternalFilesDir("updates") ?: File(context.filesDir, "updates")
        if (!base.exists()) base.mkdirs()
        return base
    }

    private fun apkFile(context: Context, release: ReleaseInfo): File =
        File(updateDir(context), "ZTEPlusMate-${release.versionName}.apk")

    /** 已下载且校验通过的同版本安装包（用于重进应用时直接提示安装）。 */
    fun cachedApk(context: Context, release: ReleaseInfo): File? {
        val f = apkFile(context, release)
        return if (f.isFile && f.length() > 0 && verifyApk(context, f) == null) f else null
    }

    fun cleanupPartial(context: Context) {
        runCatching { updateDir(context).listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() } }
    }

    /**
     * 下载 APK 到应用专属目录，返回校验后的文件。[onProgress] 在 IO 线程回调 (0..1, 已下载字节, 总字节)。
     */
    suspend fun download(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float, Long, Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = updateDir(context)
        val target = apkFile(context, release)
        // 已有完整缓存时直接复用
        if (target.isFile && target.length() > 0 && verifyApk(context, target) == null) {
            onProgress(1f, target.length(), target.length())
            return@withContext target
        }
        val part = File(dir, target.name + ".part")
        if (part.exists()) part.delete()
        val req = Request.Builder()
            .url(release.apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ZTEPlusMate/${BuildConfig.VERSION_NAME}")
            .build()
        try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("下载失败（HTTP ${resp.code}）")
                val body = resp.body ?: throw IOException("下载响应为空")
                val total = body.contentLength().let { if (it > 0) it else release.apkSize }
                var done = 0L
                var lastPercent = -1
                var lastEmit = 0L
                val buf = ByteArray(64 * 1024)
                body.byteStream().use { input ->
                    part.outputStream().use { out ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val pct = if (total > 0) ((done * 100) / total).toInt() else 0
                            val now = System.currentTimeMillis()
                            if (pct != lastPercent && (now - lastEmit >= 120 || pct == 100 || pct == 0)) {
                                lastPercent = pct
                                lastEmit = now
                                onProgress(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f, done, total)
                            }
                        }
                        out.flush()
                    }
                }
                if (done <= 0L) throw IOException("下载内容为空，请稍后重试")
                if (release.apkSize > 0 && done != release.apkSize) {
                    throw IOException("下载文件不完整（$done / ${release.apkSize} 字节），请重试")
                }
            }
            if (part.renameTo(target)) {
                onProgress(1f, target.length(), target.length())
                target
            } else {
                part.delete()
                throw IOException("保存安装包失败，请检查存储空间")
            }
        } catch (e: CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            throw e
        }
    }

    // ---------- 安装包校验与安装 ----------

    private fun currentFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES

    private fun signerDigests(info: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val si = info.signingInfo ?: return emptyList()
            // apkContentsSigners 始终是当前实际签名者，避免证书轮换历史导致误判
            si.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures?.map { sha256(it.toByteArray()) }?.sorted() ?: emptyList()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** 校验安装包：必须能解析、包名一致、签名与当前应用一致；返回错误文案，通过时返回 null。 */
    fun verifyApk(context: Context, file: File): String? {
        return try {
            val pm = context.packageManager
            val flags = currentFlags()
            val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
                ?: return "安装包已损坏或无法解析，请重新下载"
            if (archive.packageName != context.packageName) return "安装包与当前应用不是同一程序，已拒绝安装"
            val installed = pm.getPackageInfo(context.packageName, flags)
            val a = signerDigests(archive)
            val b = signerDigests(installed)
            if (a.isEmpty() || b.isEmpty() || a != b) {
                return "安装包签名与当前应用不一致，无法覆盖安装（可能不是同一把密钥构建的版本）"
            }
            null
        } catch (e: Exception) {
            "安装包校验失败：${e.message ?: "未知错误"}"
        }
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    /** 跳到系统「安装未知应用」授权页。 */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    /**
     * 拉起系统安装界面。缺少「安装未知应用」权限时会先跳到授权页并返回 false，
     * 授权后再次调用即可；其它失败抛出 IOException。
     */
    @Throws(IOException::class)
    fun install(context: Context, file: File): Boolean {
        if (!canInstall(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            throw IOException("无法打开系统安装器：${e.message ?: "未知错误"}")
        }
        return true
    }

    /** 把异常转成用户能看懂的提示。 */
    fun friendlyError(e: Throwable): String {
        val msg = e.message.orEmpty()
        return when {
            e is java.net.UnknownHostException -> "网络不可用，无法连接 GitHub"
            e is java.net.SocketTimeoutException -> "连接 GitHub 超时，请检查网络后重试"
            e is javax.net.ssl.SSLException -> "安全连接失败，请检查网络环境后重试"
            msg.isNotBlank() -> msg
            else -> "操作失败，请稍后重试"
        }
    }
}
