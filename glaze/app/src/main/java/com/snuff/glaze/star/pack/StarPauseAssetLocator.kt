package com.snuff.glaze.star.pack

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.MediaPlayer
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * StarPause 高精资产安全定位与兜底加载器。
 *
 * 对应本机脚本 `glaze/scripts/sync_starpause_assets.ps1` 同步至
 * `app/src/main/assets/starpause_pack/` 的约 120MB 本地资源。
 * 所有访问均捕获异常并缓存存在性结果，确保未同步资产时优雅降级、零崩溃。
 */
object StarPauseAssetLocator {

    const val PACK_ROOT = "starpause_pack"

    private val existsCache = ConcurrentHashMap<String, Boolean>()
    private val dirListingCache = ConcurrentHashMap<String, Set<String>>()

    /** 规范化相对路径（支持传入带或不带 `starpause_pack/` 前缀）。 */
    fun fullPath(relPath: String): String {
        val cleaned = relPath.trimStart('/', '\\').replace('\\', '/')
        return if (cleaned.startsWith("$PACK_ROOT/")) cleaned else "$PACK_ROOT/$cleaned"
    }

    /** 探测某个资产文件是否存在（结果进程内缓存）。 */
    fun exists(context: Context, relPath: String): Boolean {
        val path = fullPath(relPath)
        existsCache[path]?.let { return it }
        val ok = runCatching {
            val slash = path.lastIndexOf('/')
            if (slash <= 0) {
                context.assets.open(path).use { true }
            } else {
                val dir = path.substring(0, slash)
                val name = path.substring(slash + 1)
                val names = dirListingCache.getOrPut(dir) {
                    context.assets.list(dir)?.toSet().orEmpty()
                }
                name in names
            }
        }.getOrDefault(false)
        existsCache[path] = ok
        return ok
    }

    /** 安全探测整个本地扩展资产包是否已同步就位。 */
    fun packReady(context: Context): Boolean =
        exists(context, "catalog/starry_sky_catalog.bin")

    /** 列出指定资产子目录下的文件名列表。 */
    fun listNames(context: Context, relDir: String): Set<String> {
        val dir = fullPath(relDir).trimEnd('/')
        return dirListingCache.getOrPut(dir) {
            runCatching { context.assets.list(dir)?.toSet().orEmpty() }.getOrDefault(emptySet())
        }
    }

    /** 安全打开输入流；缺失或读取异常返回 null。 */
    fun openStreamOrNull(context: Context, relPath: String): InputStream? {
        val path = fullPath(relPath)
        return runCatching { context.assets.open(path) }.getOrNull()
    }

    /** 安全读取全部字节；缺失或读取异常返回 null。 */
    fun openBytesOrNull(context: Context, relPath: String): ByteArray? =
        openStreamOrNull(context, relPath)?.use { stream ->
            runCatching { stream.readBytes() }.getOrNull()
        }

    /** 安全读取 UTF-8 文本；缺失或读取异常返回 null。 */
    fun openTextOrNull(context: Context, relPath: String): String? =
        openBytesOrNull(context, relPath)?.toString(Charsets.UTF_8)

    /** 安全打开未压缩资产文件描述符（用于 MediaPlayer / SoundPool）。 */
    fun openFdOrNull(context: Context, relPath: String): AssetFileDescriptor? {
        val path = fullPath(relPath)
        return runCatching { context.assets.openFd(path) }.getOrNull()
    }

    /**
     * 安全获取本地媒体文件：若资产存在，按需流式解压缓存至 `cacheDir/starpause_media/` 并复用。
     * 缺失或拷贝失败返回 null。
     */
    fun resolveMediaFileOrNull(context: Context, relPath: String): File? {
        val cleaned = relPath.trimStart('/', '\\').replace('\\', '/')
            .removePrefix("$PACK_ROOT/")
        if (!exists(context, cleaned)) return null
        val target = File(context.cacheDir, "starpause_media/$cleaned")
        if (target.exists() && target.length() > 0L) return target
        return runCatching {
            target.parentFile?.let { dir -> if (!dir.exists()) dir.mkdirs() }
            val tmp = File(target.parentFile, "${target.name}.tmp")
            openStreamOrNull(context, cleaned)?.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
            } ?: return null
            if (tmp.length() <= 0L) {
                tmp.delete()
                return null
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target
        }.getOrNull()
    }

    /**
     * 将 `starpause_pack` 中的音视频资产安全绑定到 `MediaPlayer` 数据源。
     * 优先通过 `openFdOrNull` 零拷贝直读；若不可用则回退到 `cacheDir/starpause_media/` 缓存文件。
     */
    fun applyToMediaPlayer(context: Context, relPath: String, player: MediaPlayer): Boolean {
        val cleaned = relPath.trimStart('/', '\\').replace('\\', '/')
            .removePrefix("$PACK_ROOT/")
        if (!exists(context, cleaned)) return false
        val fdOk = runCatching {
            openFdOrNull(context, cleaned)?.use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                true
            } ?: false
        }.getOrDefault(false)
        if (fdOk) return true
        val file = resolveMediaFileOrNull(context, cleaned) ?: return false
        return runCatching {
            player.setDataSource(file.absolutePath)
            true
        }.getOrDefault(false)
    }

    /** 清理探测缓存（供热更新资源包后重新检测）。 */
    fun clearCache() {
        existsCache.clear()
        dirListingCache.clear()
    }
}
