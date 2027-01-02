package com.snuff.glaze.data.backup

import android.content.Context
import com.snuff.glaze.data.model.AudioSpectrumCache
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardShieldPreset
import com.snuff.glaze.data.model.GuardSuggestedApp
import com.snuff.glaze.data.model.GuardTimedSchedule
import com.snuff.glaze.data.model.GuardUnlockLog
import com.snuff.glaze.data.model.GuardWebsiteRule
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.MottoItem
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.parseIsoDateOrNull
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.data.repository.GuardStarRepository
import com.snuff.glaze.reminder.ReminderScheduler
import com.snuff.glaze.sync.PreferenceSyncPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class GlazeBackupSnapshot(
    val schemaVersion: Int = 2,
    val appVersion: String = "",
    val exportedAt: Long = 0L,
    val collections: List<TodoCollection> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val habitCheckIns: List<HabitCheckIn> = emptyList(),
    val futureCountdowns: List<FutureCountdown> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val clockOnRecords: List<ClockOnRecord> = emptyList(),
    val reminders: List<TodoReminder> = emptyList(),
    val mottos: List<MottoItem> = emptyList(),
    val subtasks: List<TodoSubtask> = emptyList(),
    val tags: List<TodoTag> = emptyList(),
    // V5-M5 新增 9 张守护与星空同步表（默认值兼容旧版 v1 备份）
    val guardAppRules: List<GuardAppRule> = emptyList(),
    val guardSuggestedApps: List<GuardSuggestedApp> = emptyList(),
    val guardTimedSchedules: List<GuardTimedSchedule> = emptyList(),
    val guardWebsiteRules: List<GuardWebsiteRule> = emptyList(),
    val guardShieldPresets: List<GuardShieldPreset> = emptyList(),
    val guardUnlockLogs: List<GuardUnlockLog> = emptyList(),
    val starCollectionRecords: List<StarCollectionRecord> = emptyList(),
    val starMilestoneStates: List<StarMilestoneState> = emptyList(),
    val audioSpectrumCaches: List<AudioSpectrumCache> = emptyList(),
    val preferences: PreferenceSyncPayload? = null,
)

data class BackupImportResult(
    val appliedCount: Int,
    val totalRecordsInFile: Int,
    val rescheduledReminders: Int,
    val restoredPreferences: Boolean = false,
)

data class LocalStorageStats(
    val dbSizeBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val softDeletedCount: Int = 0,
)

/**
 * 本地 JSON 全量备份/恢复、专注与作息 CSV 导出及存储维护引擎。
 * 快照包含软删除字段，与云同步格式保持一致。
 */
class GlazeBackupManager(
    private val context: Context,
    private val repository: GlazeRepository,
    private val guardStarRepository: GuardStarRepository,
    private val preferences: GlazePreferences,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    suspend fun readFullSnapshot19(): GlazeBackupSnapshot = withContext(Dispatchers.IO) {
        val base = repository.readAllRawSnapshot()
        val g = guardStarRepository.readAllRawData()
        base.copy(
            schemaVersion = 2,
            guardAppRules = g.appRules,
            guardSuggestedApps = g.suggestedApps,
            guardTimedSchedules = g.timedSchedules,
            guardWebsiteRules = g.websiteRules,
            guardShieldPresets = g.shieldPresets,
            guardUnlockLogs = g.unlockLogs,
            starCollectionRecords = g.starRecords,
            starMilestoneStates = g.milestoneStates,
            audioSpectrumCaches = g.spectrumCaches,
        )
    }

    suspend fun applyFullSnapshot19(snapshot: GlazeBackupSnapshot, mergeMode: Boolean): Int =
        withContext(Dispatchers.IO) {
            val appliedBase = repository.applySnapshot(snapshot, mergeMode = mergeMode)
            val appliedGuard = guardStarRepository.applyRawData(
                GuardStarRepository.RawSyncPayload(
                    appRules = snapshot.guardAppRules,
                    suggestedApps = snapshot.guardSuggestedApps,
                    timedSchedules = snapshot.guardTimedSchedules,
                    websiteRules = snapshot.guardWebsiteRules,
                    shieldPresets = snapshot.guardShieldPresets,
                    unlockLogs = snapshot.guardUnlockLogs,
                    starRecords = snapshot.starCollectionRecords,
                    milestoneStates = snapshot.starMilestoneStates,
                    spectrumCaches = snapshot.audioSpectrumCaches,
                ),
                mergeMode = mergeMode,
            )
            appliedBase + appliedGuard
        }

    suspend fun exportJson(
        outputStream: OutputStream,
        includePreferences: Boolean = false,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val baseSnapshot = readFullSnapshot19()
            val snapshot = if (includePreferences) {
                baseSnapshot.copy(preferences = preferences.exportPreferencePayload(includeDevice = true))
            } else {
                baseSnapshot
            }
            val encoded = json.encodeToString(snapshot)
            outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(encoded)
                writer.flush()
            }
            snapshot.totalCount()
        }
    }

    suspend fun importJson(
        inputStream: InputStream,
        mergeMode: Boolean,
        restorePreferences: Boolean = false,
        restoreDevicePreferences: Boolean = false,
    ): Result<BackupImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            require(raw.isNotBlank()) { "备份文件内容为空" }
            val snapshot = json.decodeFromString<GlazeBackupSnapshot>(raw)
            val applied = applyFullSnapshot19(snapshot, mergeMode = mergeMode)
            var restoredPrefs = false
            if (restorePreferences && snapshot.preferences != null) {
                preferences.applyPreferencePayload(
                    payload = snapshot.preferences,
                    includeDevice = restoreDevicePreferences,
                )
                restoredPrefs = true
            }

            val rescheduled = rescheduleAllReminders()
            BackupImportResult(
                appliedCount = applied,
                totalRecordsInFile = snapshot.totalCount(),
                rescheduledReminders = rescheduled,
                restoredPreferences = restoredPrefs,
            )
        }
    }

    /** 根据当前数据库中的待办与提醒重新排程全部系统闹钟。 */
    fun rescheduleAllReminders(): Int {
        val activeTodos = repository.todos.value.associateBy { it.id }
        var rescheduled = 0
        repository.reminders.value.forEach { reminder ->
            if (reminder.enabled && reminder.deletedAt == null) {
                val todo = activeTodos[reminder.todoId]
                if (todo != null) {
                    ReminderScheduler.schedule(context, reminder, todo.title)
                    rescheduled++
                }
            } else {
                ReminderScheduler.cancel(context, reminder.id)
            }
        }
        return rescheduled
    }

    suspend fun exportFocusSessionsCsv(
        outputStream: OutputStream,
        sessions: List<FocusSession>,
        startDate: LocalDate?,
        endDate: LocalDate?,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val filtered = sessions.filter { s ->
                val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
                val afterStart = startDate == null || !d.isBefore(startDate)
                val beforeEnd = endDate == null || !d.isAfter(endDate)
                afterStart && beforeEnd
            }.sortedByDescending { it.startAt }

            val zone = ZoneId.systemDefault()
            outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                // 写入 UTF-8 BOM，确保 Excel 打开中文不乱码
                writer.write('\uFEFF'.code)
                writer.write("日期,开始时间,结束时间,待办名称,时长(分钟),状态,打断原因,心得,来源\r\n")
                filtered.forEach { s ->
                    val startStr = Instant.ofEpochMilli(s.startAt).atZone(zone).toLocalTime().format(timeFmt)
                    val endStr = Instant.ofEpochMilli(s.endAt).atZone(zone).toLocalTime().format(timeFmt)
                    val minutes = String.format(Locale.US, "%.1f", s.durationSeconds / 60.0)
                    val source = if (s.isManual) "手动补录" else "专注计时"
                    val row = listOf(
                        s.businessDate,
                        startStr,
                        endStr,
                        s.todoTitleSnapshot,
                        minutes,
                        s.status.label,
                        s.abandonReason,
                        s.reflection,
                        source,
                    ).joinToString(",") { escapeCsvField(it) }
                    writer.write(row)
                    writer.write("\r\n")
                }
                writer.flush()
            }
            filtered.size
        }
    }

    /** 导出作息打卡记录 CSV（自动写入 UTF-8 BOM，Excel 打开中文无乱码）。 */
    suspend fun exportClockOnCsv(
        outputStream: OutputStream,
        records: List<ClockOnRecord>,
        startDate: LocalDate?,
        endDate: LocalDate?,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val filtered = records.filter { r ->
                val d = parseIsoDateOrNull(r.businessDate) ?: return@filter false
                val afterStart = startDate == null || !d.isBefore(startDate)
                val beforeEnd = endDate == null || !d.isAfter(endDate)
                afterStart && beforeEnd
            }.sortedByDescending { it.timestamp }

            val zone = ZoneId.systemDefault()
            outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write('\uFEFF'.code)
                writer.write("日期,类型,打卡时间,是否达标\r\n")
                filtered.forEach { r ->
                    val timeStr = Instant.ofEpochMilli(r.timestamp).atZone(zone).toLocalTime().format(timeFmt)
                    val resultLabel = when (r.type) {
                        ClockOnType.WAKE_UP -> if (r.isEarly) "早起达标" else "晚起"
                        ClockOnType.SLEEP -> if (r.isEarly) "早睡达标" else "晚睡"
                    }
                    val row = listOf(
                        r.businessDate,
                        r.type.label,
                        timeStr,
                        resultLabel,
                    ).joinToString(",") { escapeCsvField(it) }
                    writer.write(row)
                    writer.write("\r\n")
                }
                writer.flush()
            }
            filtered.size
        }
    }

    /** 计算本地数据库体积、更新与临时缓存体积以及软删除墓碑条数。 */
    suspend fun computeLocalStorageStats(): LocalStorageStats = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("glaze.db")
        val walFile = File("${dbFile.absolutePath}-wal")
        val shmFile = File("${dbFile.absolutePath}-shm")
        val dbBytes = listOf(dbFile, walFile, shmFile)
            .filter { it.exists() }
            .sumOf { it.length() }

        val cacheBytes = dirSizeBytes(File(context.cacheDir, "updates")) +
            context.cacheDir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".apk")) }
                ?.sumOf { it.length() }
                .orZero()

        val deletedCount = runCatching {
            repository.countSoftDeletedRecords() + guardStarRepository.countSoftDeletedRecords()
        }.getOrDefault(0)
        LocalStorageStats(
            dbSizeBytes = dbBytes,
            cacheBytes = cacheBytes,
            softDeletedCount = deletedCount,
        )
    }

    /** 清理下载的更新包缓存与过期临时文件，返回实际释放字节数。 */
    suspend fun clearLocalCaches(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        val updatesDir = File(context.cacheDir, "updates")
        if (updatesDir.exists()) {
            freed += dirSizeBytes(updatesDir)
            updatesDir.deleteRecursively()
        }
        context.cacheDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".apk")) }
            ?.forEach { f ->
                val len = f.length()
                if (f.delete()) freed += len
            }
        freed
    }

    suspend fun purgeOldSoftDeleted(olderThanDays: Int = 30): Int =
        repository.purgeOldSoftDeletedRecords(olderThanDays) +
            guardStarRepository.purgeOldSoftDeletedRecords(olderThanDays)

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun Long?.orZero(): Long = this ?: 0L

    private fun escapeCsvField(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(',') || cleaned.contains('"') || cleaned.contains('\n')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun GlazeBackupSnapshot.totalCount(): Int =
        collections.size + todos.size + habitCheckIns.size + futureCountdowns.size +
            focusSessions.size + clockOnRecords.size + reminders.size + mottos.size +
            subtasks.size + tags.size +
            guardAppRules.size + guardSuggestedApps.size + guardTimedSchedules.size +
            guardWebsiteRules.size + guardShieldPresets.size + guardUnlockLogs.size +
            starCollectionRecords.size + starMilestoneStates.size + audioSpectrumCaches.size
}

fun formatStorageSize(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}
