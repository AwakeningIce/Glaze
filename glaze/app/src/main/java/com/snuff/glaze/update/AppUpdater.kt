package com.snuff.glaze.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.snuff.glaze.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

@Serializable
enum class UpdateChannel(val label: String) {
    GITEE("Gitee"),
    GITHUB("GitHub"),
}

/** GitHub / Gitee 双渠道 Releases 应用内更新器（统一按 versionCode 比较，支持检测最新 Beta 与正式版）。 */
object AppUpdater {
    const val DEFAULT_GITHUB_REPO = "AwakeningIce/Glaze"
    const val DEFAULT_GITEE_REPO = "AwakeningIce/Glaze"
    const val GITHUB_RELEASES_URL = "https://github.com/AwakeningIce/Glaze/releases"
    private const val GITHUB_RELEASES_API_URL =
        "https://api.github.com/repos/$DEFAULT_GITHUB_REPO/releases?per_page=15"

    fun releasesPageUrl(
        channel: UpdateChannel,
        giteeRepo: String = DEFAULT_GITEE_REPO,
    ): String = when (channel) {
        UpdateChannel.GITHUB -> GITHUB_RELEASES_URL
        UpdateChannel.GITEE -> {
            val clean = giteeRepo.trim().trim('/').ifEmpty { DEFAULT_GITEE_REPO }
            "https://gitee.com/$clean/releases"
        }
    }

    data class ReleaseInfo(
        val tagName: String,
        val releasePageUrl: String,
        val notes: String,
        val apkDownloadUrl: String?,
        val apkSizeBytes: Long,
        val hasNewVersion: Boolean,
        val channel: UpdateChannel = UpdateChannel.GITEE,
        val versionCode: Int? = null,
        val isPrerelease: Boolean = false,
    )

    private val ANDROID_EXPLICIT_VC_REGEX =
        Regex("(?i)\\bandroid[-_ ]?(?:version[-_ ]?code|versioncode|vc|code)\\s*[:=：]\\s*(\\d+)")
    private val EXPLICIT_VC_REGEX =
        Regex("(?i)(?<![A-Za-z])(?:versionCode|version_code|code|vc)\\s*[:=：]\\s*(\\d+)")
    private val APK_VC_REGEX = Regex("(?i)(?:vc|code)[-_]?(\\d+)\\.apk")
    private val PAREN_VC_REGEX = Regex("(?i)(?:beta|re)-[\\d.]+\\s*[(\\（]\\s*(\\d+)\\s*[)\\）]")

    /** 从 Release 标题、正文或 APK 文件名中提取整数 versionCode（优先识别 Android 标识，不受 Windows 标识干扰）。 */
    fun extractVersionCode(
        tagName: String,
        releaseName: String,
        body: String,
        apkName: String,
    ): Int? {
        fun parseValid(raw: String?): Int? {
            val v = raw?.toIntOrNull() ?: return null
            return if (v in 1..999_999) v else null
        }

        ANDROID_EXPLICIT_VC_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        ANDROID_EXPLICIT_VC_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        APK_VC_REGEX.find(apkName)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        EXPLICIT_VC_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        EXPLICIT_VC_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        PAREN_VC_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        val firstLine = body.lineSequence().firstOrNull().orEmpty()
        PAREN_VC_REGEX.find(firstLine)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        PAREN_VC_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.let { m ->
            parseValid(m)?.let { return it }
        }
        return null
    }

    suspend fun fetchLatestRelease(
        channel: UpdateChannel = UpdateChannel.GITEE,
        giteeRepo: String = DEFAULT_GITEE_REPO,
    ): ReleaseInfo = withContext(Dispatchers.IO) {
        val cleanGiteeRepo = giteeRepo.trim().trim('/').ifEmpty { DEFAULT_GITEE_REPO }
        // 改用 /releases 列表接口，确保包含预发布 Beta 与正式版全部 Release
        val apiUrl = when (channel) {
            UpdateChannel.GITHUB -> GITHUB_RELEASES_API_URL
            UpdateChannel.GITEE -> "https://gitee.com/api/v5/repos/$cleanGiteeRepo/releases?per_page=15&direction=desc"
        }
        val fallbackPageUrl = releasesPageUrl(channel, cleanGiteeRepo)
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty(
                "Accept",
                if (channel == UpdateChannel.GITHUB) "application/vnd.github+json" else "application/json",
            )
            setRequestProperty("User-Agent", "Glaze-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code == 404) {
                return@withContext ReleaseInfo(
                    tagName = "",
                    releasePageUrl = fallbackPageUrl,
                    notes = "当前 ${channel.label} 仓库尚未发布任何 Release。",
                    apkDownloadUrl = null,
                    apkSizeBytes = 0L,
                    hasNewVersion = false,
                    channel = channel,
                )
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val array = Json.parseToJsonElement(text).jsonArray

            val candidates = ArrayList<ReleaseInfo>()
            for (elem in array) {
                val obj = elem.jsonObject
                val isDraft = obj["draft"]?.jsonPrimitive?.booleanOrNull == true
                if (isDraft) continue

                val tagName = obj["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                val releaseName = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty()
                val isPrerelease = obj["prerelease"]?.jsonPrimitive?.booleanOrNull == true ||
                    tagName.contains("beta", ignoreCase = true)
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.content?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: if (channel == UpdateChannel.GITEE && tagName.isNotEmpty()) {
                        "https://gitee.com/$cleanGiteeRepo/releases/tag/$tagName"
                    } else {
                        fallbackPageUrl
                    }
                val notes = obj["body"]?.jsonPrimitive?.content?.trim().orEmpty()

                var apkUrl: String? = null
                var apkName = ""
                var apkSize = 0L
                val assets = obj["assets"]?.jsonArray
                if (assets != null) {
                    for (assetElem in assets) {
                        val assetObj = assetElem.jsonObject
                        val name = assetObj["name"]?.jsonPrimitive?.content.orEmpty()
                        // 跳过源码包与 Windows (.exe/.zip) 资产，仅选择 .apk 资产
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkName = name
                            apkUrl = assetObj["browser_download_url"]?.jsonPrimitive?.content?.trim()
                            apkSize = assetObj["size"]?.jsonPrimitive?.longOrNull ?: 0L
                            break
                        }
                    }
                }

                // 若该 Release 仅包含 Windows 资产而没有任何 APK，则忽略，不触发手机端更新
                if (apkUrl == null) continue

                val parsedVc = extractVersionCode(tagName, releaseName, notes, apkName)
                candidates.add(
                    ReleaseInfo(
                        tagName = tagName,
                        releasePageUrl = htmlUrl,
                        notes = notes,
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        hasNewVersion = false,
                        channel = channel,
                        versionCode = parsedVc,
                        isPrerelease = isPrerelease,
                    ),
                )
            }

            if (candidates.isEmpty()) {
                return@withContext ReleaseInfo(
                    tagName = "",
                    releasePageUrl = fallbackPageUrl,
                    notes = "当前 ${channel.label} 仓库尚未发布任何可用版本。",
                    apkDownloadUrl = null,
                    apkSizeBytes = 0L,
                    hasNewVersion = false,
                    channel = channel,
                )
            }

            // 优先选出 versionCode 最大且带 APK 的候选；若有未标注 versionCode 且按版本号更新的条目则作为回退保护
            val withVc = candidates.filter { it.versionCode != null }
            val bestWithVc = withVc.maxWithOrNull(
                compareBy<ReleaseInfo> { it.versionCode ?: 0 }
                    .thenBy { if (it.apkDownloadUrl != null) 1 else 0 },
            )
            val newestWithoutVc = candidates.firstOrNull { it.versionCode == null }
            val best = when {
                bestWithVc == null -> candidates.first()
                newestWithoutVc != null &&
                    bestWithVc.versionCode!! <= BuildConfig.VERSION_CODE &&
                    isRemoteVersionNewer(newestWithoutVc.tagName, BuildConfig.VERSION_NAME) -> newestWithoutVc
                else -> bestWithVc
            }

            val hasNew = if (best.versionCode != null) {
                best.versionCode > BuildConfig.VERSION_CODE
            } else {
                isRemoteVersionNewer(best.tagName, BuildConfig.VERSION_NAME)
            }

            best.copy(hasNewVersion = hasNew)
        } finally {
            conn.disconnect()
        }
    }

    /** 下载 APK 到应用缓存目录并实时回调进度 (0f..1f, downloadedBytes, totalBytes)。 */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        expectedSize: Long,
        onProgress: (Float, Long, Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val tmpFile = File(dir, "Glaze-update.apk.tmp")
        val targetFile = File(dir, "Glaze-update.apk")
        tmpFile.delete()

        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Glaze-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("下载失败 HTTP $code")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        onProgress(progress, downloaded, total)
                    }
                    output.flush()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            targetFile
        } finally {
            conn.disconnect()
        }
    }

    /** 调起系统安装器安装 APK；若未授予未知来源安装权限则返回 false 并跳转设置页。 */
    fun installApkOrRequestPermission(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }

    /** 历史未标注 versionCode 时的兜底比较逻辑。 */
    fun isRemoteVersionNewer(remote: String, local: String): Boolean {
        fun parseParts(v: String): Pair<Boolean, List<Int>> {
            val lower = v.lowercase().removePrefix("v")
            val isRelease = !lower.contains("beta")
            val rawNums = Regex("\\d+").findAll(lower).map { it.value.toIntOrNull() ?: 0 }.toList()
            val nums = if (!isRelease && rawNums.size == 2 && rawNums[0] == 0) {
                listOf(0, 0, rawNums[1])
            } else {
                rawNums
            }
            return isRelease to nums
        }
        if (remote.isBlank()) return false
        val (rRel, rNums) = parseParts(remote)
        val (lRel, lNums) = parseParts(local)
        val len = maxOf(rNums.size, lNums.size)
        for (i in 0 until len) {
            val r = rNums.getOrElse(i) { 0 }
            val l = lNums.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return rRel && !lRel
    }
}
