package com.shuting.music.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val changelog: String,
    val apkUrl: String,
    val mirrorUrl: String = "",
    val sha256: String = "",
)

/**
 * 应用内更新：启动自动检测 + 手动检查；
 * 下载走直链并显示进度，完成后用系统安装器直接安装（不跳浏览器）。
 * 更新清单 update.json 随每次发版更新，apkUrl 指向该版 APK 直链。
 */
object Updater {
    // PR 合并到 main 后改为 main 分支地址
    const val MANIFEST_URL =
        "https://raw.githubusercontent.com/shuting52/ShutingMusic/feature/phase1-native-player/update.json"

    suspend fun check(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val text = httpGet(MANIFEST_URL) ?: return@runCatching null
            val o = JSONObject(text)
            val info = UpdateInfo(
                versionCode = o.optInt("versionCode", 0),
                versionName = o.optString("versionName", ""),
                changelog = o.optString("changelog", ""),
                apkUrl = o.optString("apkUrl", ""),
                mirrorUrl = o.optString("mirrorUrl", ""),
                sha256 = o.optString("sha256", ""),
            )
            if (info.versionCode > currentVersionCode && info.apkUrl.isNotBlank()) info else null
        }.getOrNull()
    }

    /** 下载 APK 到缓存，onProgress(0f..1f)；主直链失败自动切镜像。 */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, "update/ShutingMusic-${info.versionName}.apk")
        target.parentFile?.mkdirs()
        val urls = listOf(info.apkUrl, info.mirrorUrl).filter { it.isNotBlank() }
        for (url in urls) {
            val ok = runCatching { downloadTo(url, target, onProgress) }.getOrDefault(false)
            if (ok && target.length() > 0) {
                if (info.sha256.isBlank() || sha256(target).equals(info.sha256, true)) {
                    return@withContext target
                }
            }
        }
        null
    }

    private fun downloadTo(url: String, target: File, onProgress: (Float) -> Unit): Boolean {
        var conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 20_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "ShutingMusic-Updater")
        if (conn.responseCode !in 200..299) return false
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            target.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        onProgress(1f)
        return true
    }

    private fun httpGet(url: String): String? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "ShutingMusic-Updater")
        if (conn.responseCode !in 200..299) return null
        return conn.inputStream.bufferedReader().readText()
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 拉起系统安装器直接安装（覆盖升级，签名一致无需卸载）。 */
    fun install(context: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= 26 &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            // 首次需用户允许「安装未知应用」，跳到本应用的授权页
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
