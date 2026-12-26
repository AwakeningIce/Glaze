package com.snuff.glaze.data.backup

import android.content.Context
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.MottoItem
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class GlazeBackupSnapshot(
    val schemaVersion: Int = 1,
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
)

data class BackupImportResult(
    val appliedCount: Int,
    val totalRecordsInFile: Int,
    val rescheduledReminders: Int,
)

/**
 * 本地 JSON 全量备份/恢复与专注记录 CSV 导出引擎。
 * 快照包含软删除字段，与 V2 WebDAV 云同步格式保持一致。
 */
class GlazeBackupManager(
    private val context: Context,
    private val repository: GlazeRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    suspend fun exportJson(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.readAllRawSnapshot()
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
    ): Result<BackupImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            require(raw.isNotBlank()) { "备份文件内容为空" }
            val snapshot = json.decodeFromString<GlazeBackupSnapshot>(raw)
            val applied = repository.applySnapshot(snapshot, mergeMode = mergeMode)

            val rescheduled = rescheduleAllReminders()
            BackupImportResult(
                appliedCount = applied,
                totalRecordsInFile = snapshot.totalCount(),
                rescheduledReminders = rescheduled,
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
                val d = runCatching { LocalDate.parse(s.businessDate) }.getOrNull() ?: return@filter false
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
            focusSessions.size + clockOnRecords.size + reminders.size + mottos.size
}
