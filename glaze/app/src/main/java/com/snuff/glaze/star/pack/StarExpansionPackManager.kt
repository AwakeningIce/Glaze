package com.snuff.glaze.star.pack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/** 标准本地星空扩展资源包清单（支持热插拔替换陪伴星灵图片并启用 GPU 软抠像）。 */
@Serializable
data class StarPackManifest(
    val id: String,
    val name: String,
    val author: String = "本地导入",
    val version: String = "1.0",
    val description: String = "自定义星空陪伴资源包",
    val companionId: String = "cat",
    val companionImage: String = "",
    /** none / green / dark */
    val softKeyMode: String = "none",
)

data class InstalledStarPack(
    val manifest: StarPackManifest,
    val dirPath: String,
    val isActive: Boolean,
)

/**
 * 本地星空扩展资源包管理器。
 * - 存储目录：`filesDir/star_packs/<packId>/`
 * - 安全防护：严格拦截 Zip Slip 路径穿越并限制最大解压体积（32 MB）；
 * - 扩展包异常或被移除时自动回退内置程序化星灵，保证零崩溃。
 */
object StarExpansionPackManager {

    private const val MAX_EXTRACT_BYTES = 32L * 1024L * 1024L
    private const val ACTIVE_PREF = "glaze_star_packs_pref"
    private const val KEY_ACTIVE_ID = "active_pack_id"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private fun rootDir(context: Context): File =
        File(context.filesDir, "star_packs").apply { mkdirs() }

    fun getActivePackId(context: Context): String? =
        context.getSharedPreferences(ACTIVE_PREF, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_ID, null)
            ?.takeIf { it.isNotBlank() }

    fun setActivePack(context: Context, packId: String?) {
        context.getSharedPreferences(ACTIVE_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ID, packId.orEmpty())
            .apply()
    }

    fun listPacks(context: Context): List<InstalledStarPack> {
        val activeId = getActivePackId(context)
        val dirs = rootDir(context).listFiles()?.filter { it.isDirectory }.orEmpty()
        return dirs.mapNotNull { dir ->
            val mf = File(dir, "manifest.json")
            if (!mf.exists()) return@mapNotNull null
            runCatching {
                val manifest = json.decodeFromString<StarPackManifest>(mf.readText())
                InstalledStarPack(
                    manifest = manifest,
                    dirPath = dir.absolutePath,
                    isActive = manifest.id == activeId,
                )
            }.getOrNull()
        }.sortedByDescending { it.isActive }
    }

    fun importZip(context: Context, uri: Uri): Result<StarPackManifest> = runCatching {
        val packId = "pack_${System.currentTimeMillis()}"
        val targetDir = File(rootDir(context), packId).apply { mkdirs() }
        val targetCanonical = targetDir.canonicalPath
        var totalBytes = 0L
        var firstImageRelative = ""

        val input = context.contentResolver.openInputStream(uri)
            ?: error("无法读取所选压缩包")
        try {
            ZipInputStream(input.buffered()).use { zis ->
                var entry = zis.nextEntry
                val buf = ByteArray(8192)
                while (entry != null) {
                    val outFile = File(targetDir, entry.name)
                    // 严格防御 Zip Slip 路径穿越
                    require(outFile.canonicalPath.startsWith(targetCanonical + File.separator)) {
                        "检测到不安全的压缩包路径：${entry.name}"
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            var read = zis.read(buf)
                            while (read != -1) {
                                totalBytes += read
                                require(totalBytes <= MAX_EXTRACT_BYTES) {
                                    "扩展包解压体积超过 32 MB 上限"
                                }
                                fos.write(buf, 0, read)
                                read = zis.read(buf)
                            }
                        }
                        val lower = entry.name.lowercase()
                        if (firstImageRelative.isEmpty() &&
                            (lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg"))
                        ) {
                            firstImageRelative = entry.name
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (t: Throwable) {
            targetDir.deleteRecursively()
            throw t
        }

        val manifestFile = File(targetDir, "manifest.json")
        val manifest = if (manifestFile.exists()) {
            val parsed = json.decodeFromString<StarPackManifest>(manifestFile.readText())
            parsed.copy(id = packId)
        } else {
            StarPackManifest(
                id = packId,
                name = "自定义星灵扩展包",
                companionImage = firstImageRelative,
                softKeyMode = "none",
            )
        }
        manifestFile.writeText(json.encodeToString(manifest))
        setActivePack(context, packId)
        manifest
    }

    fun removePack(context: Context, packId: String) {
        if (getActivePackId(context) == packId) {
            setActivePack(context, null)
        }
        File(rootDir(context), packId).deleteRecursively()
    }

    /**
     * 解析当前启用扩展包中对指定星灵的覆盖位图与软抠像模式：
     * 0 = 透明 PNG 无抠像；1 = 绿幕软抠像；2 = 暗底软抠像。
     */
    fun resolveCompanionSprite(context: Context, companionId: String): Pair<Bitmap, Int>? {
        val active = listPacks(context).firstOrNull { it.isActive } ?: return null
        val m = active.manifest
        if (m.companionId != companionId || m.companionImage.isBlank()) return null
        val imgFile = File(active.dirPath, m.companionImage)
        if (!imgFile.exists()) return null
        val bmp = runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(imgFile.absolutePath, opts)
        }.getOrNull() ?: return null
        val mode = when (m.softKeyMode.lowercase()) {
            "green" -> 1
            "dark" -> 2
            else -> 0
        }
        return bmp to mode
    }
}
