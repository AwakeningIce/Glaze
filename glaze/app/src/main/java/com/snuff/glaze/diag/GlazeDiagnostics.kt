package com.snuff.glaze.diag

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import com.snuff.glaze.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 实时双写诊断日志系统（用于真机复现「外观与玻璃材质」打不开等问题）。
 *
 * - 每条日志同步追加写入 `filesDir/glaze_diag.log` 与 `getExternalFilesDir(null)/glaze_diag.log` 并立即 flush；
 * - 启动时自动采集 Android 11+ `getHistoricalProcessExitReasons`（含 Native SIGSEGV/ANR trace 前 6KB）；
 * - 拦截未捕获异常并同步落盘后再转交系统默认处理器。
 */
object GlazeDiagnostics {

    private const val FILE_NAME = "glaze_diag.log"
    private const val PREFS_NAME = "glaze_diag_prefs"
    private const val KEY_LAST_EXIT_TS = "last_exit_ts"
    private const val MAX_FILE_BYTES = 256 * 1024L
    private const val KEEP_TAIL_BYTES = 180 * 1024
    private const val MAX_TRACE_BYTES = 6 * 1024

    private val lock = Any()
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val logExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "GlazeDiagWriter").apply { isDaemon = true }
    }

    @Volatile
    private var internalFile: File? = null

    @Volatile
    private var externalFile: File? = null

    @Volatile
    private var initialized = false

    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun init(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            if (initialized) return
            initialized = true
            internalFile = File(appCtx.filesDir, FILE_NAME)
        }

        installCrashHandler()
        if (!BuildConfig.DEBUG) return

        // Debug 版后台采集初始化与历史退出，Release 版保持零调试日志开销
        logExecutor.execute {
            runCatching {
                externalFile = appCtx.getExternalFilesDir(null)?.let { dir ->
                    if (!dir.exists()) dir.mkdirs()
                    File(dir, FILE_NAME)
                }
            }.getOrNull()
            val header = buildString {
                appendLine("========== Glaze Session Start ==========")
                append("app=").append(BuildConfig.VERSION_NAME)
                    .append(" (code=").append(BuildConfig.VERSION_CODE).append(')')
                    .append(" pkg=").append(appCtx.packageName).appendLine()
                append("device=").append(Build.MANUFACTURER).append(' ')
                    .append(Build.MODEL).append(" (").append(Build.DEVICE).append(')').appendLine()
                append("android=").append(Build.VERSION.RELEASE)
                    .append(" sdk=").append(Build.VERSION.SDK_INT)
                    .append(" abi=").append(Build.SUPPORTED_ABIS.joinToString(",")).appendLine()
                append("fingerprint=").append(Build.FINGERPRINT).appendLine()
                append("extLog=").append(externalFile?.absolutePath ?: "unavailable")
            }
            logSync("INIT", header)
            captureHistoricalExits(appCtx)
        }
    }

    private fun installCrashHandler() {
        val existing = Thread.getDefaultUncaughtExceptionHandler()
        if (existing === crashHandler) return
        defaultHandler = existing
        Thread.setDefaultUncaughtExceptionHandler(crashHandler)
    }

    private val crashHandler = Thread.UncaughtExceptionHandler { thread, throwable ->
        runCatching {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            logSync("UNCAUGHT", "thread=${thread.name}\n$sw")
        }.getOrNull()
        defaultHandler?.uncaughtException(thread, throwable)
    }

    private fun captureHistoricalExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastTs = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
            val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
            var maxSeen = lastTs
            exits.sortedBy { it.timestamp }.forEach { info ->
                if (info.timestamp <= lastTs) return@forEach
                if (info.timestamp > maxSeen) maxSeen = info.timestamp
                val reasonName = exitReasonName(info.reason)
                val tsStr = synchronized(lock) { dateFmt.format(Date(info.timestamp)) }
                val traceSnippet = runCatching {
                    info.traceInputStream?.use { stream ->
                        val buf = ByteArray(MAX_TRACE_BYTES)
                        val read = stream.read(buf)
                        if (read > 0) {
                            // 过滤 Native tombstone protobuf 中的不可打印字节，保留清晰可读的栈符号与换行
                            val raw = String(buf, 0, read, StandardCharsets.UTF_8)
                            raw.map { ch ->
                                when {
                                    ch == '\n' || ch == '\t' -> ch
                                    ch.code in 32..126 -> ch
                                    else -> ' '
                                }
                            }.joinToString("").replace(Regex(" {3,}"), " ").trim()
                        } else ""
                    } ?: ""
                }.getOrDefault("")
                val msg = buildString {
                    append("ts=").append(tsStr)
                        .append(" pid=").append(info.pid)
                        .append(" reason=").append(reasonName).append('(').append(info.reason).append(')')
                        .append(" status=").append(info.status)
                        .append(" importance=").append(info.importance)
                        .append(" desc=").append(info.description ?: "")
                    if (traceSnippet.isNotBlank()) {
                        append("\n--- trace (head ${MAX_TRACE_BYTES}B) ---\n")
                        append(traceSnippet.trimEnd())
                        append("\n--- end trace ---")
                    }
                }
                log("EXIT_HISTORY", msg)
            }
            if (maxSeen > lastTs) {
                prefs.edit().putLong(KEY_LAST_EXIT_TS, maxSeen).apply()
            }
        }.onFailure { err ->
            log("EXIT_HISTORY", "query failed: ${err.javaClass.simpleName}: ${err.message}")
        }
    }

    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_UNKNOWN -> "UNKNOWN"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERM_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        else -> "OTHER_$reason"
    }

    /** 常规日志仅在 Debug 版异步落盘，Release 版完全静默。 */
    fun log(tag: String, message: String) {
        if (!BuildConfig.DEBUG) return
        val threadName = Thread.currentThread().name
        val line = synchronized(lock) {
            val ts = dateFmt.format(Date())
            "$ts [$threadName] [$tag] $message\n"
        }
        Log.d("GlazeDiag/$tag", message)
        logExecutor.execute {
            synchronized(lock) {
                appendLocked(internalFile, line)
                appendLocked(externalFile, line)
            }
        }
    }

    /** 关键节点/未捕获崩溃同步落盘，确保进程立即终止时现场不丢失。 */
    fun logSync(tag: String, message: String) {
        val threadName = Thread.currentThread().name
        val line = synchronized(lock) {
            val ts = dateFmt.format(Date())
            "$ts [$threadName] [$tag] $message\n"
        }
        Log.d("GlazeDiag/$tag", message)
        synchronized(lock) {
            appendLocked(internalFile, line)
            appendLocked(externalFile, line)
        }
    }

    private fun appendLocked(file: File?, line: String) {
        if (file == null) return
        runCatching {
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                val bytes = file.readBytes()
                val start = (bytes.size - KEEP_TAIL_BYTES).coerceAtLeast(0)
                val tail = String(bytes, start, bytes.size - start, StandardCharsets.UTF_8)
                file.writeText("[... truncated to tail ...]\n$tail", StandardCharsets.UTF_8)
            }
        }.getOrNull()
        runCatching {
            java.io.FileOutputStream(file, true).use { fos ->
                fos.write(line.toByteArray(StandardCharsets.UTF_8))
                fos.flush()
            }
        }.getOrNull()
    }

    fun readAll(): String = synchronized(lock) {
        val file = externalFile?.takeIf { it.exists() && it.length() > 0L }
            ?: internalFile?.takeIf { it.exists() }
            ?: return "暂无诊断日志。"
        runCatching { file.readText(StandardCharsets.UTF_8) }
            .getOrElse { "读取日志失败：${it.message}" }
    }

    fun clear() = synchronized(lock) {
        runCatching { internalFile?.writeText("", StandardCharsets.UTF_8) }.getOrNull()
        runCatching { externalFile?.writeText("", StandardCharsets.UTF_8) }.getOrNull()
    }

    fun externalLogPath(): String =
        externalFile?.absolutePath
            ?: internalFile?.absolutePath
            ?: "Android/data/com.snuff.glaze/files/$FILE_NAME"
}
