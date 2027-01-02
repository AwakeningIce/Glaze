package com.snuff.glaze.data.repository

import android.content.ContentValues
import android.database.Cursor
import androidx.compose.runtime.Immutable
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.data.backup.GlazeBackupSnapshot
import com.snuff.glaze.data.db.GlazeDatabaseHelper
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.GoalUnitType
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.HabitPeriod
import com.snuff.glaze.data.model.MottoItem
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.model.newId
import com.snuff.glaze.data.model.nowMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** 全站 10 张业务表 + 加载态的不可变原子快照，避免冷启动与云同步期间多次级联重组。 */
@Immutable
data class GlazeDataSnapshot(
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
    val isLoaded: Boolean = false,
    val dataChangeTick: Long = 0L,
)

class GlazeRepository(private val dbHelper: GlazeDatabaseHelper) {

    private val _collections = MutableStateFlow<List<TodoCollection>>(emptyList())
    val collections: StateFlow<List<TodoCollection>> = _collections.asStateFlow()

    private val _todos = MutableStateFlow<List<TodoItem>>(emptyList())
    val todos: StateFlow<List<TodoItem>> = _todos.asStateFlow()

    private val _habitCheckIns = MutableStateFlow<List<HabitCheckIn>>(emptyList())
    val habitCheckIns: StateFlow<List<HabitCheckIn>> = _habitCheckIns.asStateFlow()

    private val _futureCountdowns = MutableStateFlow<List<FutureCountdown>>(emptyList())
    val futureCountdowns: StateFlow<List<FutureCountdown>> = _futureCountdowns.asStateFlow()

    private val _focusSessions = MutableStateFlow<List<FocusSession>>(emptyList())
    val focusSessions: StateFlow<List<FocusSession>> = _focusSessions.asStateFlow()

    private val _clockOnRecords = MutableStateFlow<List<ClockOnRecord>>(emptyList())
    val clockOnRecords: StateFlow<List<ClockOnRecord>> = _clockOnRecords.asStateFlow()

    private val _reminders = MutableStateFlow<List<TodoReminder>>(emptyList())
    val reminders: StateFlow<List<TodoReminder>> = _reminders.asStateFlow()

    private val _mottos = MutableStateFlow<List<MottoItem>>(emptyList())
    val mottos: StateFlow<List<MottoItem>> = _mottos.asStateFlow()

    private val _subtasks = MutableStateFlow<List<TodoSubtask>>(emptyList())
    val subtasks: StateFlow<List<TodoSubtask>> = _subtasks.asStateFlow()

    private val _tags = MutableStateFlow<List<TodoTag>>(emptyList())
    val tags: StateFlow<List<TodoTag>> = _tags.asStateFlow()

    private val tagJson = Json { ignoreUnknownKeys = true }

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    /** 每次本地业务数据写入时递增，供云同步引擎做防抖自动同步。 */
    private val _dataChangeTick = MutableStateFlow(0L)
    val dataChangeTick: StateFlow<Long> = _dataChangeTick.asStateFlow()

    /** V5 星星联动回调：待办完成或习惯打卡时通知外层按偏好防刷规则点亮星星。 */
    var onTodoCompletedStarHook: ((title: String) -> Unit)? = null
    var onHabitCheckInStarHook: ((todoId: String) -> Unit)? = null

    private val _snapshot = MutableStateFlow(GlazeDataSnapshot())
    val snapshot: StateFlow<GlazeDataSnapshot> = _snapshot.asStateFlow()

    private fun publishSnapshot() {
        _snapshot.value = GlazeDataSnapshot(
            collections = _collections.value,
            todos = _todos.value,
            habitCheckIns = _habitCheckIns.value,
            futureCountdowns = _futureCountdowns.value,
            focusSessions = _focusSessions.value,
            clockOnRecords = _clockOnRecords.value,
            reminders = _reminders.value,
            mottos = _mottos.value,
            subtasks = _subtasks.value,
            tags = _tags.value,
            isLoaded = _isLoaded.value,
            dataChangeTick = _dataChangeTick.value,
        )
    }

    private fun markLocalDataChanged() {
        _dataChangeTick.value = _dataChangeTick.value + 1L
        publishSnapshot()
    }

    suspend fun reloadAll(notifyChange: Boolean = false) = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cols: List<TodoCollection>
        val todoList: List<TodoItem>
        val checkInList: List<HabitCheckIn>
        val countdownList: List<FutureCountdown>
        val sessionList: List<FocusSession>
        val clockOnList: List<ClockOnRecord>
        val reminderList: List<TodoReminder>
        val mottoList: List<MottoItem>
        val subtaskList: List<TodoSubtask>
        val tagList: List<TodoTag>
        db.beginTransactionNonExclusive()
        try {
            cols = queryCollections()
            todoList = queryTodos()
            checkInList = queryHabitCheckIns()
            countdownList = queryFutureCountdowns()
            sessionList = queryFocusSessions()
            clockOnList = queryClockOnRecords()
            reminderList = queryReminders()
            mottoList = queryMottos()
            subtaskList = querySubtasks()
            tagList = queryTags()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _collections.value = cols
        _todos.value = todoList
        _habitCheckIns.value = checkInList
        _futureCountdowns.value = countdownList
        _focusSessions.value = sessionList
        _clockOnRecords.value = clockOnList
        _reminders.value = reminderList
        _mottos.value = mottoList
        _subtasks.value = subtaskList
        _tags.value = tagList
        _isLoaded.value = true
        if (notifyChange) markLocalDataChanged() else publishSnapshot()
    }

    /** 统计 10 张业务表中处于软删除状态（墓碑标记）的历史记录总数。 */
    suspend fun countSoftDeletedRecords(): Int = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val tables = ALL_SYNC_TABLES
        var total = 0
        tables.forEach { table ->
            db.rawQuery("SELECT COUNT(*) FROM $table WHERE deleted_at IS NOT NULL", null).use { c ->
                if (c.moveToFirst()) total += c.getInt(0)
            }
        }
        total
    }

    /**
     * 物理清理早于 [olderThanDays] 天的软删除墓碑记录，并执行 WAL 检查点收敛数据库体积。
     * @return 实际删除的记录数。
     */
    suspend fun purgeOldSoftDeletedRecords(olderThanDays: Int = 30): Int = withContext(Dispatchers.IO) {
        val cutoff = nowMillis() - olderThanDays.coerceAtLeast(0).toLong() * 86_400_000L
        val db = dbHelper.writableDatabase
        val tables = ALL_SYNC_TABLES
        var removed = 0
        db.beginTransaction()
        try {
            tables.forEach { table ->
                removed += db.delete(table, "deleted_at IS NOT NULL AND deleted_at < ?", arrayOf(cutoff.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        checkpointDatabase()
        removed
    }

    /** 将 WAL 日志刷回主数据库文件并截断，减小本地占用体积。 */
    suspend fun checkpointDatabase() = withContext(Dispatchers.IO) {
        runCatching {
            dbHelper.writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }
    }

    // region 待办集 CRUD
    suspend fun upsertCollection(item: TodoCollection) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val updated = item.copy(
            updatedAt = now,
            sortOrder = if (_collections.value.none { it.id == item.id }) {
                (_collections.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            } else item.sortOrder,
        )
        val cv = ContentValues().apply {
            put("id", updated.id)
            put("name", updated.name)
            put("color_argb", updated.colorArgb)
            put("sequential_execution", if (updated.sequentialExecution) 1 else 0)
            put("expanded", if (updated.expanded) 1 else 0)
            put("sort_order", updated.sortOrder)
            put("created_at", updated.createdAt)
            put("updated_at", updated.updatedAt)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "todo_collections",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _collections.value = queryCollections()
        markLocalDataChanged()
    }

    suspend fun toggleCollectionExpanded(id: String, expanded: Boolean) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("expanded", if (expanded) 1 else 0)
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("todo_collections", cv, "id = ?", arrayOf(id))
        _collections.value = queryCollections()
        markLocalDataChanged()
    }

    suspend fun deleteCollection(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.update(
                "todo_collections",
                ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                },
                "id = ?",
                arrayOf(id),
            )
            // 子待办移回独立待办列表，避免数据丢失
            db.update(
                "todo_items",
                ContentValues().apply {
                    putNull("collection_id")
                    put("updated_at", now)
                },
                "collection_id = ? AND deleted_at IS NULL",
                arrayOf(id),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _collections.value = queryCollections()
        _todos.value = queryTodos()
        markLocalDataChanged()
    }
    // endregion

    // region 待办 CRUD、排序、合并
    suspend fun upsertTodo(item: TodoItem) = withContext(Dispatchers.IO) {
        val exists = _todos.value.any { it.id == item.id }
        val now = nowMillis()
        val updated = item.copy(
            updatedAt = now,
            sortOrder = if (!exists) {
                (_todos.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            } else item.sortOrder,
        )
        writeTodo(updated)
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    suspend fun toggleTodoPinned(id: String) = withContext(Dispatchers.IO) {
        val item = _todos.value.firstOrNull { it.id == id } ?: return@withContext
        val cv = ContentValues().apply {
            put("pinned", if (item.pinned) 0 else 1)
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("todo_items", cv, "id = ?", arrayOf(id))
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    suspend fun toggleTodoCompleted(id: String) = withContext(Dispatchers.IO) {
        val item = _todos.value.firstOrNull { it.id == id } ?: return@withContext
        val nextDone = !item.completed
        val today = LocalDate.now().toString()
        val cv = ContentValues().apply {
            put("completed", if (nextDone) 1 else 0)
            if (nextDone) put("completed_date", today) else putNull("completed_date")
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("todo_items", cv, "id = ?", arrayOf(id))
        _todos.value = queryTodos()
        markLocalDataChanged()
        if (nextDone) {
            onTodoCompletedStarHook?.invoke(item.title)
        }
    }

    suspend fun moveTodoToCollection(todoId: String, collectionId: String?) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            if (collectionId == null) putNull("collection_id") else put("collection_id", collectionId)
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("todo_items", cv, "id = ?", arrayOf(todoId))
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    suspend fun deleteTodo(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.update(
                "todo_items",
                ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                },
                "id = ?",
                arrayOf(id),
            )
            // 同步软删除该待办下的全部子步骤
            db.update(
                "todo_subtasks",
                ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                },
                "todo_id = ? AND deleted_at IS NULL",
                arrayOf(id),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _todos.value = queryTodos()
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun reorderTodos(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            orderedIds.forEachIndexed { idx, id ->
                db.update(
                    "todo_items",
                    ContentValues().apply {
                        put("sort_order", idx)
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(id),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    /** 将 sourceId 的专注记录、习惯打卡与目标进度合并到 targetId，然后软删除 sourceId。 */
    suspend fun mergeTodos(targetId: String, sourceId: String, mergedTitle: String) =
        withContext(Dispatchers.IO) {
            if (targetId == sourceId) return@withContext
            val target = _todos.value.firstOrNull { it.id == targetId } ?: return@withContext
            val source = _todos.value.firstOrNull { it.id == sourceId } ?: return@withContext
            val now = nowMillis()
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                // 迁移专注记录
                db.update(
                    "focus_sessions",
                    ContentValues().apply {
                        put("todo_id", targetId)
                        put("todo_title_snapshot", mergedTitle)
                        put("updated_at", now)
                    },
                    "todo_id = ? AND deleted_at IS NULL",
                    arrayOf(sourceId),
                )
                // 迁移习惯打卡
                db.update(
                    "habit_check_ins",
                    ContentValues().apply {
                        put("todo_id", targetId)
                        put("updated_at", now)
                    },
                    "todo_id = ? AND deleted_at IS NULL",
                    arrayOf(sourceId),
                )
                // 迁移子步骤
                db.update(
                    "todo_subtasks",
                    ContentValues().apply {
                        put("todo_id", targetId)
                        put("updated_at", now)
                    },
                    "todo_id = ? AND deleted_at IS NULL",
                    arrayOf(sourceId),
                )
                // 合并目标名称、标签与进度
                val mergedTags = (target.tagIds + source.tagIds).distinct()
                val newProgress = if (target.type == TodoType.GOAL && source.type == TodoType.GOAL) {
                    target.goalProgress + source.goalProgress
                } else {
                    target.goalProgress
                }
                val newCompleted = if (target.type == TodoType.GOAL && target.goalTarget > 0) {
                    newProgress >= target.goalTarget
                } else {
                    target.completed
                }
                val mergedInToday = target.inToday || source.inToday
                val mergedTodayDate = when {
                    target.inToday && target.todayDate.isNotBlank() -> target.todayDate
                    source.inToday && source.todayDate.isNotBlank() -> source.todayDate
                    mergedInToday -> LocalDate.now().toString()
                    else -> ""
                }
                db.update(
                    "todo_items",
                    ContentValues().apply {
                        put("title", mergedTitle.trim().ifEmpty { target.title })
                        put("goal_progress", newProgress)
                        put("completed", if (newCompleted) 1 else 0)
                        put("tag_ids_json", encodeTagIds(mergedTags))
                        put("in_today", if (mergedInToday) 1 else 0)
                        put("today_date", mergedTodayDate)
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(targetId),
                )
                // 软删除源待办
                db.update(
                    "todo_items",
                    ContentValues().apply {
                        put("deleted_at", now)
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(sourceId),
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            _todos.value = queryTodos()
            _subtasks.value = querySubtasks()
            _habitCheckIns.value = queryHabitCheckIns()
            _focusSessions.value = queryFocusSessions()
            markLocalDataChanged()
        }

    suspend fun addGoalProgress(todoId: String, delta: Double) = withContext(Dispatchers.IO) {
        val item = _todos.value.firstOrNull { it.id == todoId } ?: return@withContext
        val next = (item.goalProgress + delta).coerceAtLeast(0.0)
        val done = item.goalTarget > 0.0 && next >= item.goalTarget
        val cv = ContentValues().apply {
            put("goal_progress", next)
            put("completed", if (done) 1 else 0)
            if (done) put("completed_date", LocalDate.now().toString())
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("todo_items", cv, "id = ?", arrayOf(todoId))
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    // region 今日聚焦（V4-M3）
    suspend fun setTodoInToday(
        id: String,
        inToday: Boolean,
        businessDate: String = LocalDate.now().toString(),
    ) = withContext(Dispatchers.IO) {
        val current = _todos.value.firstOrNull { it.id == id } ?: return@withContext
        val now = nowMillis()
        val cv = ContentValues().apply {
            put("in_today", if (inToday) 1 else 0)
            put("today_date", if (inToday) businessDate else "")
            if (inToday && !current.inToday) {
                val maxOrder = _todos.value.filter { it.inToday }.maxOfOrNull { it.todaySortOrder } ?: -1
                put("today_sort_order", maxOrder + 1)
            }
            put("updated_at", now)
        }
        dbHelper.writableDatabase.update("todo_items", cv, "id = ?", arrayOf(id))
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    suspend fun batchSetTodosInToday(
        selectedIds: Set<String>,
        businessDate: String = LocalDate.now().toString(),
    ) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        var nextOrder = (_todos.value.filter { it.inToday }.maxOfOrNull { it.todaySortOrder } ?: -1) + 1
        db.beginTransaction()
        try {
            _todos.value.filter { it.type != TodoType.HABIT }.forEach { item ->
                val shouldBeIn = item.id in selectedIds
                if (shouldBeIn) {
                    val cv = ContentValues().apply {
                        put("in_today", 1)
                        put("today_date", businessDate)
                        if (!item.inToday) {
                            put("today_sort_order", nextOrder++)
                        }
                        put("updated_at", now)
                    }
                    if (!item.inToday || item.todayDate != businessDate) {
                        db.update("todo_items", cv, "id = ?", arrayOf(item.id))
                    }
                } else if (item.inToday) {
                    val cv = ContentValues().apply {
                        put("in_today", 0)
                        put("today_date", "")
                        put("updated_at", now)
                    }
                    db.update("todo_items", cv, "id = ?", arrayOf(item.id))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _todos.value = queryTodos()
        markLocalDataChanged()
    }

    suspend fun reorderTodayTodos(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            orderedIds.forEachIndexed { idx, id ->
                db.update(
                    "todo_items",
                    ContentValues().apply {
                        put("today_sort_order", idx)
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(id),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _todos.value = queryTodos()
        markLocalDataChanged()
    }
    // endregion
    // endregion

    // region 习惯打卡与统计计算
    suspend fun addHabitCheckIn(todoId: String, date: LocalDate = LocalDate.now(), value: Double = 1.0) =
        withContext(Dispatchers.IO) {
            val now = nowMillis()
            val cv = ContentValues().apply {
                put("id", newId())
                put("todo_id", todoId)
                put("business_date", date.toString())
                put("value", value)
                put("note", "")
                put("created_at", now)
                put("updated_at", now)
            }
            dbHelper.writableDatabase.insert("habit_check_ins", null, cv)
            _habitCheckIns.value = queryHabitCheckIns()
            markLocalDataChanged()
            onHabitCheckInStarHook?.invoke(todoId)
        }

    suspend fun toggleHabitCheckInForDate(todoId: String, date: LocalDate = LocalDate.now()) =
        withContext(Dispatchers.IO) {
            val dateStr = date.toString()
            val existing = _habitCheckIns.value.filter { it.todoId == todoId && it.businessDate == dateStr }
            val now = nowMillis()
            if (existing.isNotEmpty()) {
                val db = dbHelper.writableDatabase
                existing.forEach { rec ->
                    db.update(
                        "habit_check_ins",
                        ContentValues().apply {
                            put("deleted_at", now)
                            put("updated_at", now)
                        },
                        "id = ?",
                        arrayOf(rec.id),
                    )
                }
            } else {
                dbHelper.writableDatabase.insert(
                    "habit_check_ins",
                    null,
                    ContentValues().apply {
                        put("id", newId())
                        put("todo_id", todoId)
                        put("business_date", dateStr)
                        put("value", 1.0)
                        put("note", "")
                        put("created_at", now)
                        put("updated_at", now)
                    },
                )
            }
            _habitCheckIns.value = queryHabitCheckIns()
            markLocalDataChanged()
        }

    fun habitProgressInCurrentPeriod(item: TodoItem, today: LocalDate = LocalDate.now()): Double {
        val records = _habitCheckIns.value.filter { it.todoId == item.id }
        return when (item.habitPeriod) {
            HabitPeriod.DAILY -> {
                val key = today.toString()
                records.filter { it.businessDate == key }.sumOf { it.value }
            }
            HabitPeriod.WEEKLY -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val end = start.plusDays(6)
                records.filter {
                    val d = runCatching { LocalDate.parse(it.businessDate) }.getOrNull() ?: return@filter false
                    !d.isBefore(start) && !d.isAfter(end)
                }.sumOf { it.value }
            }
            HabitPeriod.MONTHLY -> {
                val prefix = today.toString().substring(0, 7)
                records.filter { it.businessDate.startsWith(prefix) }.sumOf { it.value }
            }
        }
    }

    fun habitCheckInDates(todoId: String): Set<LocalDate> =
        _habitCheckIns.value.asSequence()
            .filter { it.todoId == todoId }
            .mapNotNull { runCatching { LocalDate.parse(it.businessDate) }.getOrNull() }
            .toSet()

    fun habitStreakDays(todoId: String, today: LocalDate = LocalDate.now()): Int {
        val dates = habitCheckInDates(todoId)
        if (dates.isEmpty()) return 0
        var cursor = if (dates.contains(today)) today else today.minusDays(1)
        var streak = 0
        while (dates.contains(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
    // endregion

    // region 未来倒计时 CRUD
    suspend fun upsertFutureCountdown(item: FutureCountdown) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val cv = ContentValues().apply {
            put("id", item.id)
            put("title", item.title)
            put("description", item.description)
            put("target_date", item.targetDate)
            put("show_on_timer", if (item.showOnTimer) 1 else 0)
            put("completed", if (item.completed) 1 else 0)
            put("created_at", item.createdAt)
            put("updated_at", now)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "future_countdowns",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _futureCountdowns.value = queryFutureCountdowns()
        markLocalDataChanged()
    }

    suspend fun toggleFutureShowOnTimer(id: String) = withContext(Dispatchers.IO) {
        val item = _futureCountdowns.value.firstOrNull { it.id == id } ?: return@withContext
        val cv = ContentValues().apply {
            put("show_on_timer", if (item.showOnTimer) 0 else 1)
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("future_countdowns", cv, "id = ?", arrayOf(id))
        _futureCountdowns.value = queryFutureCountdowns()
        markLocalDataChanged()
    }

    suspend fun toggleFutureCompleted(id: String) = withContext(Dispatchers.IO) {
        val item = _futureCountdowns.value.firstOrNull { it.id == id } ?: return@withContext
        val cv = ContentValues().apply {
            put("completed", if (item.completed) 0 else 1)
            put("updated_at", nowMillis())
        }
        dbHelper.writableDatabase.update("future_countdowns", cv, "id = ?", arrayOf(id))
        _futureCountdowns.value = queryFutureCountdowns()
        markLocalDataChanged()
    }

    suspend fun deleteFutureCountdown(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "future_countdowns",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _futureCountdowns.value = queryFutureCountdowns()
        markLocalDataChanged()
    }
    // endregion

    // region 起床 / 睡眠打卡
    suspend fun recordClockOn(
        type: ClockOnType,
        wakeThresholdMinutes: Int,
        sleepThresholdMinutes: Int,
        timestamp: Long = nowMillis(),
    ) = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(timestamp).atZone(zone)
        val dateStr = zdt.toLocalDate().toString()
        val minutesOfDay = zdt.hour * 60 + zdt.minute
        val isEarly = when (type) {
            ClockOnType.WAKE_UP -> minutesOfDay <= wakeThresholdMinutes
            ClockOnType.SLEEP -> minutesOfDay in (18 * 60)..sleepThresholdMinutes
        }
        val now = nowMillis()
        // 同日同类型只保留最新一条（覆盖更新，避免重复打卡）
        val existing = _clockOnRecords.value.firstOrNull { it.businessDate == dateStr && it.type == type }
        val cv = ContentValues().apply {
            put("id", existing?.id ?: newId())
            put("type", type.name)
            put("timestamp", timestamp)
            put("business_date", dateStr)
            put("is_early", if (isEarly) 1 else 0)
            put("created_at", existing?.createdAt ?: now)
            put("updated_at", now)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "clock_on_records",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _clockOnRecords.value = queryClockOnRecords()
        markLocalDataChanged()
    }

    fun formatRecordTime(timestamp: Long): String {
        val zdt = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
        return LocalTime.of(zdt.hour, zdt.minute).toString()
    }

    /** 补录或修改指定日期的起床/睡眠打卡。 */
    suspend fun upsertClockOnForDate(
        type: ClockOnType,
        date: LocalDate,
        hour: Int,
        minute: Int,
        wakeThresholdMinutes: Int,
        sleepThresholdMinutes: Int,
    ) = withContext(Dispatchers.IO) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val zdt = date.atTime(safeHour, safeMin).atZone(ZoneId.systemDefault())
        val ts = zdt.toInstant().toEpochMilli()
        val dateStr = date.toString()
        val minutesOfDay = safeHour * 60 + safeMin
        val isEarly = when (type) {
            ClockOnType.WAKE_UP -> minutesOfDay <= wakeThresholdMinutes
            ClockOnType.SLEEP -> minutesOfDay in (18 * 60)..sleepThresholdMinutes
        }
        val now = nowMillis()
        val existing = _clockOnRecords.value.firstOrNull { it.businessDate == dateStr && it.type == type }
        val cv = ContentValues().apply {
            put("id", existing?.id ?: newId())
            put("type", type.name)
            put("timestamp", ts)
            put("business_date", dateStr)
            put("is_early", if (isEarly) 1 else 0)
            put("created_at", existing?.createdAt ?: now)
            put("updated_at", now)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "clock_on_records",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _clockOnRecords.value = queryClockOnRecords()
        markLocalDataChanged()
    }

    /** 软删除一条作息打卡记录。 */
    suspend fun deleteClockOnRecord(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "clock_on_records",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _clockOnRecords.value = queryClockOnRecords()
        markLocalDataChanged()
    }
    // endregion

    // region 专注记录（支持跨零点拆分与午夜模式）
    suspend fun saveFocusSession(
        session: FocusSession,
        midnightMode: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val startZdt = Instant.ofEpochMilli(session.startAt).atZone(zone)
        val endZdt = Instant.ofEpochMilli(session.endAt).atZone(zone)
        val now = nowMillis()

        val savedId = if (!midnightMode && startZdt.toLocalDate() != endZdt.toLocalDate() && session.endAt > session.startAt) {
            // 跨零点自动拆分为两条记录
            val midnightMillis = startZdt.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val firstSec = ((midnightMillis - session.startAt) / 1000L).toInt().coerceAtLeast(1)
            val secondSec = (session.durationSeconds - firstSec).coerceAtLeast(1)
            val part1 = session.copy(
                id = session.id,
                endAt = midnightMillis,
                durationSeconds = firstSec,
                businessDate = startZdt.toLocalDate().toString(),
                createdAt = now,
                updatedAt = now,
            )
            val part2 = session.copy(
                id = newId(),
                startAt = midnightMillis,
                endAt = session.endAt,
                durationSeconds = secondSec,
                businessDate = endZdt.toLocalDate().toString(),
                createdAt = now + 1,
                updatedAt = now + 1,
            )
            writeFocusSession(part1)
            writeFocusSession(part2)
            part2.id
        } else {
            val businessDate = if (midnightMode && isMidnightPreviousDay(startZdt)) {
                startZdt.toLocalDate().minusDays(1).toString()
            } else {
                startZdt.toLocalDate().toString()
            }
            val single = session.copy(
                businessDate = businessDate,
                createdAt = now,
                updatedAt = now,
            )
            writeFocusSession(single)
            single.id
        }

        // 已完成/提前完成时自动累加目标进度或写入习惯打卡
        if (session.todoId != null && session.status != FocusStatus.ABANDONED && session.durationSeconds > 0) {
            val todo = _todos.value.firstOrNull { it.id == session.todoId }
            if (todo != null) {
                val mins = session.durationSeconds / 60.0
                when (todo.type) {
                    TodoType.GOAL -> {
                        val delta = when (todo.goalUnitType) {
                            GoalUnitType.MINUTES -> mins
                            GoalUnitType.HOURS -> mins / 60.0
                            GoalUnitType.TIMES -> 1.0
                            GoalUnitType.CUSTOM -> 0.0 // 自定义量词由总结弹窗手动录入
                        }
                        if (delta > 0.0) {
                            val next = todo.goalProgress + delta
                            val done = todo.goalTarget > 0.0 && next >= todo.goalTarget
                            dbHelper.writableDatabase.update(
                                "todo_items",
                                ContentValues().apply {
                                    put("goal_progress", next)
                                    put("completed", if (done) 1 else 0)
                                    if (done) put("completed_date", LocalDate.now().toString())
                                    put("updated_at", nowMillis())
                                },
                                "id = ?",
                                arrayOf(todo.id),
                            )
                            _todos.value = queryTodos()
                        }
                    }
                    TodoType.HABIT -> {
                        val value = when (todo.habitUnitType) {
                            GoalUnitType.MINUTES -> mins
                            GoalUnitType.HOURS -> mins / 60.0
                            else -> 1.0
                        }
                        val bDate = if (midnightMode && isMidnightPreviousDay(startZdt)) {
                            startZdt.toLocalDate().minusDays(1).toString()
                        } else {
                            startZdt.toLocalDate().toString()
                        }
                        dbHelper.writableDatabase.insert(
                            "habit_check_ins",
                            null,
                            ContentValues().apply {
                                put("id", newId())
                                put("todo_id", todo.id)
                                put("business_date", bDate)
                                put("value", value)
                                put("note", "")
                                put("created_at", now)
                                put("updated_at", now)
                            },
                        )
                        _habitCheckIns.value = queryHabitCheckIns()
                    }
                    TodoType.NORMAL -> Unit
                }
            }
        }

        _focusSessions.value = queryFocusSessions()
        markLocalDataChanged()
        savedId
    }

    suspend fun updateSessionReflection(sessionId: String, reflection: String) =
        withContext(Dispatchers.IO) {
            dbHelper.writableDatabase.update(
                "focus_sessions",
                ContentValues().apply {
                    put("reflection", reflection.trim())
                    put("updated_at", nowMillis())
                },
                "id = ?",
                arrayOf(sessionId),
            )
            _focusSessions.value = queryFocusSessions()
            markLocalDataChanged()
        }

    /**
     * 手动补录专注记录（限制：近 30 天内、单次 1~480 分钟、当日手动补录总时长 ≤ 24 小时）。
     */
    suspend fun addManualFocusSession(
        todo: TodoItem?,
        startAt: Long,
        durationMinutes: Int,
        reflection: String,
        midnightMode: Boolean,
        customTitle: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeMinutes = durationMinutes.coerceIn(0, 10000)
        if (safeMinutes !in 1..480) {
            return@withContext Result.failure(IllegalArgumentException("单次补录时长需在 1～480 分钟之间"))
        }
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate()
        val today = LocalDate.now()
        if (startDate.isAfter(today)) {
            return@withContext Result.failure(IllegalArgumentException("无法补录未来的日期"))
        }
        if (startDate.isBefore(today.minusDays(30))) {
            return@withContext Result.failure(IllegalArgumentException("仅支持补录近 30 天内的专注记录"))
        }
        val dateStr = startDate.toString()
        val manualSecondsThatDay = _focusSessions.value
            .filter { it.isManual && it.businessDate == dateStr }
            .sumOf { it.durationSeconds }
        if (manualSecondsThatDay + safeMinutes * 60 > 24 * 3600) {
            return@withContext Result.failure(IllegalArgumentException("当日手动补录累计时长不可超过 24 小时"))
        }
        val durationSec = safeMinutes * 60
        val title = todo?.title ?: customTitle.trim().ifEmpty { "手动补录专注" }
        val session = FocusSession(
            id = newId(),
            todoId = todo?.id,
            todoTitleSnapshot = title,
            startAt = startAt,
            endAt = startAt + durationSec * 1000L,
            durationSeconds = durationSec,
            businessDate = dateStr,
            status = FocusStatus.COMPLETED,
            reflection = reflection.trim(),
            isManual = true,
        )
        val savedId = saveFocusSession(session, midnightMode)
        Result.success(savedId)
    }

    /** 编辑专注记录（支持缩短时长、转移所属待办与修改心得）。 */
    suspend fun updateFocusSession(
        id: String,
        newDurationSeconds: Int,
        newTodoId: String?,
        newTodoTitle: String,
        reflection: String,
    ) = withContext(Dispatchers.IO) {
        val current = _focusSessions.value.firstOrNull { it.id == id } ?: return@withContext
        val clampedDuration = newDurationSeconds.coerceIn(60, current.durationSeconds.coerceAtLeast(60))
        val newEndAt = current.startAt + clampedDuration * 1000L
        dbHelper.writableDatabase.update(
            "focus_sessions",
            ContentValues().apply {
                put("duration_seconds", clampedDuration)
                put("end_at", newEndAt)
                if (newTodoId == null) putNull("todo_id") else put("todo_id", newTodoId)
                put("todo_title_snapshot", newTodoTitle.trim().ifEmpty { current.todoTitleSnapshot })
                put("reflection", reflection.trim())
                put("updated_at", nowMillis())
            },
            "id = ?",
            arrayOf(id),
        )
        _focusSessions.value = queryFocusSessions()
        markLocalDataChanged()
    }

    /** 软删除专注记录。 */
    suspend fun deleteFocusSession(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "focus_sessions",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _focusSessions.value = queryFocusSessions()
        markLocalDataChanged()
    }

    private fun writeFocusSession(session: FocusSession) {
        val cv = ContentValues().apply {
            put("id", session.id)
            if (session.todoId == null) putNull("todo_id") else put("todo_id", session.todoId)
            put("todo_title_snapshot", session.todoTitleSnapshot)
            put("start_at", session.startAt)
            put("end_at", session.endAt)
            put("duration_seconds", session.durationSeconds)
            put("business_date", session.businessDate)
            put("status", session.status.name)
            put("abandon_reason", session.abandonReason)
            put("reflection", session.reflection)
            put("is_manual", if (session.isManual) 1 else 0)
            put("created_at", session.createdAt)
            put("updated_at", session.updatedAt)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "focus_sessions",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }
    // endregion

    // region 定时提醒 CRUD
    suspend fun upsertReminder(reminder: TodoReminder) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val cv = ContentValues().apply {
            put("id", reminder.id)
            put("todo_id", reminder.todoId)
            put("hour", reminder.hour)
            put("minute", reminder.minute)
            put("weekday_mask", reminder.weekdayMask)
            put("enabled", if (reminder.enabled) 1 else 0)
            put("created_at", reminder.createdAt)
            put("updated_at", now)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "todo_reminders",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _reminders.value = queryReminders()
        markLocalDataChanged()
    }

    suspend fun toggleReminder(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update(
            "todo_reminders",
            ContentValues().apply {
                put("enabled", if (enabled) 1 else 0)
                put("updated_at", nowMillis())
            },
            "id = ?",
            arrayOf(id),
        )
        _reminders.value = queryReminders()
        markLocalDataChanged()
    }

    suspend fun deleteReminder(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "todo_reminders",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _reminders.value = queryReminders()
        markLocalDataChanged()
    }
    // endregion

    // region 格言管理
    suspend fun addMotto(content: String) = withContext(Dispatchers.IO) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return@withContext
        val now = nowMillis()
        val cv = ContentValues().apply {
            put("id", newId())
            put("content", trimmed)
            put("is_built_in", 0)
            put("created_at", now)
            put("updated_at", now)
        }
        dbHelper.writableDatabase.insert("mottos", null, cv)
        _mottos.value = queryMottos()
        markLocalDataChanged()
    }

    suspend fun deleteMotto(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "mottos",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _mottos.value = queryMottos()
        markLocalDataChanged()
    }
    // endregion

    // region 子步骤 Checklist CRUD (V3-M1)
    suspend fun addSubtask(todoId: String, title: String) = withContext(Dispatchers.IO) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return@withContext
        val now = nowMillis()
        val nextSort = (_subtasks.value.filter { it.todoId == todoId }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        dbHelper.writableDatabase.insert(
            "todo_subtasks",
            null,
            ContentValues().apply {
                put("id", newId())
                put("todo_id", todoId)
                put("title", trimmed)
                put("completed", 0)
                put("sort_order", nextSort)
                put("created_at", now)
                put("updated_at", now)
            },
        )
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun toggleSubtask(id: String) = withContext(Dispatchers.IO) {
        val item = _subtasks.value.firstOrNull { it.id == id } ?: return@withContext
        dbHelper.writableDatabase.update(
            "todo_subtasks",
            ContentValues().apply {
                put("completed", if (item.completed) 0 else 1)
                put("updated_at", nowMillis())
            },
            "id = ?",
            arrayOf(id),
        )
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun updateSubtaskTitle(id: String, title: String) = withContext(Dispatchers.IO) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return@withContext
        dbHelper.writableDatabase.update(
            "todo_subtasks",
            ContentValues().apply {
                put("title", trimmed)
                put("updated_at", nowMillis())
            },
            "id = ?",
            arrayOf(id),
        )
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun deleteSubtask(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        dbHelper.writableDatabase.update(
            "todo_subtasks",
            ContentValues().apply {
                put("deleted_at", now)
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id),
        )
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun reorderSubtasks(todoId: String, orderedIds: List<String>) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            orderedIds.forEachIndexed { idx, id ->
                db.update(
                    "todo_subtasks",
                    ContentValues().apply {
                        put("sort_order", idx)
                        put("updated_at", now)
                    },
                    "id = ? AND todo_id = ?",
                    arrayOf(id, todoId),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }

    suspend fun replaceSubtasksForNewTodo(todoId: String, titles: List<String>) = withContext(Dispatchers.IO) {
        val cleaned = titles.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return@withContext
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            cleaned.forEachIndexed { idx, title ->
                db.insert(
                    "todo_subtasks",
                    null,
                    ContentValues().apply {
                        put("id", newId())
                        put("todo_id", todoId)
                        put("title", title)
                        put("completed", 0)
                        put("sort_order", idx)
                        put("created_at", now + idx)
                        put("updated_at", now + idx)
                    },
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _subtasks.value = querySubtasks()
        markLocalDataChanged()
    }
    // endregion

    // region 轻量标签 CRUD (V3-M1)
    suspend fun upsertTag(tag: TodoTag) = withContext(Dispatchers.IO) {
        val trimmed = tag.name.trim()
        if (trimmed.isEmpty()) return@withContext
        val now = nowMillis()
        val exists = _tags.value.any { it.id == tag.id }
        val sort = if (!exists) (_tags.value.maxOfOrNull { it.sortOrder } ?: -1) + 1 else tag.sortOrder
        val cv = ContentValues().apply {
            put("id", tag.id)
            put("name", trimmed)
            put("color_argb", tag.colorArgb)
            put("sort_order", sort)
            put("created_at", tag.createdAt)
            put("updated_at", now)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "todo_tags",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        _tags.value = queryTags()
        markLocalDataChanged()
    }

    suspend fun deleteTag(id: String) = withContext(Dispatchers.IO) {
        val now = nowMillis()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.update(
                "todo_tags",
                ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                },
                "id = ?",
                arrayOf(id),
            )
            // 同步移除引用该标签的待办关联
            _todos.value.filter { it.tagIds.contains(id) }.forEach { todo ->
                val remaining = todo.tagIds.filter { it != id }
                db.update(
                    "todo_items",
                    ContentValues().apply {
                        put("tag_ids_json", encodeTagIds(remaining))
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(todo.id),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _tags.value = queryTags()
        _todos.value = queryTodos()
        markLocalDataChanged()
    }
    // endregion

    // region 全量快照读写（供 JSON 备份恢复与 V2/V3 同步复用）
    suspend fun readAllRawSnapshot(): GlazeBackupSnapshot = withContext(Dispatchers.IO) {
        GlazeBackupSnapshot(
            schemaVersion = 3,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = nowMillis(),
            collections = queryCollections(includeDeleted = true),
            todos = queryTodos(includeDeleted = true),
            habitCheckIns = queryHabitCheckIns(includeDeleted = true),
            futureCountdowns = queryFutureCountdowns(includeDeleted = true),
            focusSessions = queryFocusSessions(includeDeleted = true),
            clockOnRecords = queryClockOnRecords(includeDeleted = true),
            reminders = queryReminders(includeDeleted = true),
            mottos = queryMottos(includeDeleted = true),
            subtasks = querySubtasks(includeDeleted = true),
            tags = queryTags(includeDeleted = true),
        )
    }

    /**
     * 导入全量快照（事务执行）。
     * - mergeMode = true：按主键 id + updatedAt 保留较新记录；
     * - mergeMode = false：清空现有业务表后全量覆写。
     */
    suspend fun applySnapshot(
        snapshot: GlazeBackupSnapshot,
        mergeMode: Boolean,
    ): Int = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        var appliedCount = 0
        db.beginTransaction()
        try {
            if (!mergeMode) {
                ALL_SYNC_TABLES.forEach { table -> db.delete(table, null, null) }
            }

            fun shouldWrite(table: String, id: String, incomingUpdatedAt: Long): Boolean {
                if (!mergeMode) return true
                db.rawQuery("SELECT updated_at FROM $table WHERE id = ?", arrayOf(id)).use { c ->
                    return !c.moveToFirst() || incomingUpdatedAt >= c.getLong(0)
                }
            }

            snapshot.collections.forEach { item ->
                if (shouldWrite("todo_collections", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("color_argb", item.colorArgb)
                        put("sequential_execution", if (item.sequentialExecution) 1 else 0)
                        put("expanded", if (item.expanded) 1 else 0)
                        put("sort_order", item.sortOrder)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("todo_collections", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.todos.forEach { item ->
                if (shouldWrite("todo_items", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("note", item.note)
                        put("type", item.type.name)
                        put("timer_mode", item.timerMode.name)
                        put("duration_minutes", item.durationMinutes)
                        put("short_break_minutes", item.shortBreakMinutes)
                        put("long_break_minutes", item.longBreakMinutes)
                        put("cycle_count", item.cycleCount)
                        if (item.collectionId == null) putNull("collection_id") else put("collection_id", item.collectionId)
                        put("pinned", if (item.pinned) 1 else 0)
                        put("completed", if (item.completed) 1 else 0)
                        if (item.completedDate == null) putNull("completed_date") else put("completed_date", item.completedDate)
                        put("hide_next_day", if (item.hideNextDay) 1 else 0)
                        put("sort_order", item.sortOrder)
                        put("goal_target", item.goalTarget)
                        put("goal_progress", item.goalProgress)
                        put("goal_unit_type", item.goalUnitType.name)
                        put("goal_custom_unit", item.goalCustomUnit)
                        if (item.goalDeadlineDate == null) putNull("goal_deadline_date") else put("goal_deadline_date", item.goalDeadlineDate)
                        put("habit_period", item.habitPeriod.name)
                        put("habit_target_value", item.habitTargetValue)
                        put("habit_unit_type", item.habitUnitType.name)
                        put("habit_custom_unit", item.habitCustomUnit)
                        put("tag_ids_json", encodeTagIds(item.tagIds))
                        put("in_today", if (item.inToday) 1 else 0)
                        put("today_date", item.todayDate)
                        put("today_sort_order", item.todaySortOrder)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("todo_items", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.habitCheckIns.forEach { item ->
                if (shouldWrite("habit_check_ins", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("todo_id", item.todoId)
                        put("business_date", item.businessDate)
                        put("value", item.value)
                        put("note", item.note)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("habit_check_ins", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.futureCountdowns.forEach { item ->
                if (shouldWrite("future_countdowns", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("description", item.description)
                        put("target_date", item.targetDate)
                        put("show_on_timer", if (item.showOnTimer) 1 else 0)
                        put("completed", if (item.completed) 1 else 0)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("future_countdowns", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.focusSessions.forEach { item ->
                if (shouldWrite("focus_sessions", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        if (item.todoId == null) putNull("todo_id") else put("todo_id", item.todoId)
                        put("todo_title_snapshot", item.todoTitleSnapshot)
                        put("start_at", item.startAt)
                        put("end_at", item.endAt)
                        put("duration_seconds", item.durationSeconds)
                        put("business_date", item.businessDate)
                        put("status", item.status.name)
                        put("abandon_reason", item.abandonReason)
                        put("reflection", item.reflection)
                        put("is_manual", if (item.isManual) 1 else 0)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("focus_sessions", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.clockOnRecords.forEach { item ->
                if (shouldWrite("clock_on_records", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("type", item.type.name)
                        put("timestamp", item.timestamp)
                        put("business_date", item.businessDate)
                        put("is_early", if (item.isEarly) 1 else 0)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("clock_on_records", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.reminders.forEach { item ->
                if (shouldWrite("todo_reminders", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("todo_id", item.todoId)
                        put("hour", item.hour)
                        put("minute", item.minute)
                        put("weekday_mask", item.weekdayMask)
                        put("enabled", if (item.enabled) 1 else 0)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("todo_reminders", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.mottos.forEach { item ->
                // 双设备各自初始化的 30 条内置格言 UUID 不同，合并模式按正文去重防止翻倍。
                if (mergeMode && item.isBuiltIn) {
                    val existingBuiltIn = db.rawQuery(
                        "SELECT id, updated_at FROM mottos WHERE is_built_in = 1 AND content = ? LIMIT 1",
                        arrayOf(item.content),
                    ).use { c ->
                        if (c.moveToFirst()) c.getString(0) to c.getLong(1) else null
                    }
                    if (existingBuiltIn != null && existingBuiltIn.first != item.id) {
                        if (item.updatedAt > existingBuiltIn.second) {
                            val cv = ContentValues().apply {
                                put("updated_at", item.updatedAt)
                                if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                            }
                            db.update("mottos", cv, "id = ?", arrayOf(existingBuiltIn.first))
                            appliedCount++
                        }
                        return@forEach
                    }
                }
                if (shouldWrite("mottos", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("content", item.content)
                        put("is_built_in", if (item.isBuiltIn) 1 else 0)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("mottos", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.subtasks.forEach { item ->
                if (shouldWrite("todo_subtasks", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("todo_id", item.todoId)
                        put("title", item.title)
                        put("completed", if (item.completed) 1 else 0)
                        put("sort_order", item.sortOrder)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("todo_subtasks", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            snapshot.tags.forEach { item ->
                if (shouldWrite("todo_tags", item.id, item.updatedAt)) {
                    val cv = ContentValues().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("color_argb", item.colorArgb)
                        put("sort_order", item.sortOrder)
                        put("created_at", item.createdAt)
                        put("updated_at", item.updatedAt)
                        if (item.deletedAt == null) putNull("deleted_at") else put("deleted_at", item.deletedAt)
                    }
                    db.insertWithOnConflict("todo_tags", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    appliedCount++
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadAll()
        appliedCount
    }
    // endregion

    // region 内部读写映射
    private fun writeTodo(item: TodoItem) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("title", item.title)
            put("note", item.note)
            put("type", item.type.name)
            put("timer_mode", item.timerMode.name)
            put("duration_minutes", item.durationMinutes)
            put("short_break_minutes", item.shortBreakMinutes)
            put("long_break_minutes", item.longBreakMinutes)
            put("cycle_count", item.cycleCount)
            if (item.collectionId == null) putNull("collection_id") else put("collection_id", item.collectionId)
            put("pinned", if (item.pinned) 1 else 0)
            put("completed", if (item.completed) 1 else 0)
            if (item.completedDate == null) putNull("completed_date") else put("completed_date", item.completedDate)
            put("hide_next_day", if (item.hideNextDay) 1 else 0)
            put("sort_order", item.sortOrder)
            put("goal_target", item.goalTarget)
            put("goal_progress", item.goalProgress)
            put("goal_unit_type", item.goalUnitType.name)
            put("goal_custom_unit", item.goalCustomUnit)
            if (item.goalDeadlineDate == null) putNull("goal_deadline_date") else put("goal_deadline_date", item.goalDeadlineDate)
            put("habit_period", item.habitPeriod.name)
            put("habit_target_value", item.habitTargetValue)
            put("habit_unit_type", item.habitUnitType.name)
            put("habit_custom_unit", item.habitCustomUnit)
            put("tag_ids_json", encodeTagIds(item.tagIds))
            put("in_today", if (item.inToday) 1 else 0)
            put("today_date", item.todayDate)
            put("today_sort_order", item.todaySortOrder)
            put("created_at", item.createdAt)
            put("updated_at", item.updatedAt)
            putNull("deleted_at")
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "todo_items",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun queryCollections(includeDeleted: Boolean = false): List<TodoCollection> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM todo_collections ORDER BY sort_order ASC, created_at ASC"
            else "SELECT * FROM todo_collections WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        TodoCollection(
                            id = c.str("id"),
                            name = c.str("name"),
                            colorArgb = c.lng("color_argb"),
                            sequentialExecution = c.bool("sequential_execution"),
                            expanded = c.bool("expanded"),
                            sortOrder = c.num("sort_order"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryTodos(includeDeleted: Boolean = false): List<TodoItem> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM todo_items ORDER BY pinned DESC, sort_order ASC, created_at ASC"
            else "SELECT * FROM todo_items WHERE deleted_at IS NULL ORDER BY pinned DESC, sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        TodoItem(
                            id = c.str("id"),
                            title = c.str("title"),
                            note = c.str("note"),
                            type = runCatching { TodoType.valueOf(c.str("type")) }.getOrDefault(TodoType.NORMAL),
                            timerMode = runCatching { TimerMode.valueOf(c.str("timer_mode")) }.getOrDefault(TimerMode.COUNTDOWN),
                            durationMinutes = c.num("duration_minutes"),
                            shortBreakMinutes = c.num("short_break_minutes"),
                            longBreakMinutes = c.num("long_break_minutes"),
                            cycleCount = c.num("cycle_count"),
                            collectionId = c.strOrNull("collection_id"),
                            pinned = c.bool("pinned"),
                            completed = c.bool("completed"),
                            completedDate = c.strOrNull("completed_date"),
                            hideNextDay = c.bool("hide_next_day"),
                            sortOrder = c.num("sort_order"),
                            goalTarget = c.dbl("goal_target"),
                            goalProgress = c.dbl("goal_progress"),
                            goalUnitType = runCatching { GoalUnitType.valueOf(c.str("goal_unit_type")) }.getOrDefault(GoalUnitType.MINUTES),
                            goalCustomUnit = c.str("goal_custom_unit"),
                            goalDeadlineDate = c.strOrNull("goal_deadline_date"),
                            habitPeriod = runCatching { HabitPeriod.valueOf(c.str("habit_period")) }.getOrDefault(HabitPeriod.DAILY),
                            habitTargetValue = c.num("habit_target_value"),
                            habitUnitType = runCatching { GoalUnitType.valueOf(c.str("habit_unit_type")) }.getOrDefault(GoalUnitType.TIMES),
                            habitCustomUnit = c.str("habit_custom_unit"),
                            tagIds = decodeTagIds(c.strOrNull("tag_ids_json")),
                            inToday = c.bool("in_today"),
                            todayDate = c.strOrNull("today_date").orEmpty(),
                            todaySortOrder = c.num("today_sort_order"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryHabitCheckIns(includeDeleted: Boolean = false): List<HabitCheckIn> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM habit_check_ins ORDER BY business_date DESC, created_at DESC"
            else "SELECT * FROM habit_check_ins WHERE deleted_at IS NULL ORDER BY business_date DESC, created_at DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        HabitCheckIn(
                            id = c.str("id"),
                            todoId = c.str("todo_id"),
                            businessDate = c.str("business_date"),
                            value = c.dbl("value"),
                            note = c.str("note"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryFutureCountdowns(includeDeleted: Boolean = false): List<FutureCountdown> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM future_countdowns ORDER BY completed ASC, target_date ASC"
            else "SELECT * FROM future_countdowns WHERE deleted_at IS NULL ORDER BY completed ASC, target_date ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        FutureCountdown(
                            id = c.str("id"),
                            title = c.str("title"),
                            description = c.str("description"),
                            targetDate = c.str("target_date"),
                            showOnTimer = c.bool("show_on_timer"),
                            completed = c.bool("completed"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryFocusSessions(includeDeleted: Boolean = false): List<FocusSession> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM focus_sessions ORDER BY start_at DESC"
            else "SELECT * FROM focus_sessions WHERE deleted_at IS NULL ORDER BY start_at DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        FocusSession(
                            id = c.str("id"),
                            todoId = c.strOrNull("todo_id"),
                            todoTitleSnapshot = c.str("todo_title_snapshot"),
                            startAt = c.lng("start_at"),
                            endAt = c.lng("end_at"),
                            durationSeconds = c.num("duration_seconds"),
                            businessDate = c.str("business_date"),
                            status = runCatching { FocusStatus.valueOf(c.str("status")) }.getOrDefault(FocusStatus.COMPLETED),
                            abandonReason = c.str("abandon_reason"),
                            reflection = c.str("reflection"),
                            isManual = c.bool("is_manual"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryClockOnRecords(includeDeleted: Boolean = false): List<ClockOnRecord> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM clock_on_records ORDER BY timestamp DESC"
            else "SELECT * FROM clock_on_records WHERE deleted_at IS NULL ORDER BY timestamp DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        ClockOnRecord(
                            id = c.str("id"),
                            type = runCatching { ClockOnType.valueOf(c.str("type")) }.getOrDefault(ClockOnType.WAKE_UP),
                            timestamp = c.lng("timestamp"),
                            businessDate = c.str("business_date"),
                            isEarly = c.bool("is_early"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryReminders(includeDeleted: Boolean = false): List<TodoReminder> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM todo_reminders ORDER BY hour ASC, minute ASC"
            else "SELECT * FROM todo_reminders WHERE deleted_at IS NULL ORDER BY hour ASC, minute ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        TodoReminder(
                            id = c.str("id"),
                            todoId = c.str("todo_id"),
                            hour = c.num("hour"),
                            minute = c.num("minute"),
                            weekdayMask = c.num("weekday_mask"),
                            enabled = c.bool("enabled"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryMottos(includeDeleted: Boolean = false): List<MottoItem> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM mottos ORDER BY is_built_in ASC, created_at DESC"
            else "SELECT * FROM mottos WHERE deleted_at IS NULL ORDER BY is_built_in ASC, created_at DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        MottoItem(
                            id = c.str("id"),
                            content = c.str("content"),
                            isBuiltIn = c.bool("is_built_in"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun querySubtasks(includeDeleted: Boolean = false): List<TodoSubtask> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM todo_subtasks ORDER BY sort_order ASC, created_at ASC"
            else "SELECT * FROM todo_subtasks WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        TodoSubtask(
                            id = c.str("id"),
                            todoId = c.str("todo_id"),
                            title = c.str("title"),
                            completed = c.bool("completed"),
                            sortOrder = c.num("sort_order"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun queryTags(includeDeleted: Boolean = false): List<TodoTag> =
        dbHelper.readableDatabase.rawQuery(
            if (includeDeleted) "SELECT * FROM todo_tags ORDER BY sort_order ASC, created_at ASC"
            else "SELECT * FROM todo_tags WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        TodoTag(
                            id = c.str("id"),
                            name = c.str("name"),
                            colorArgb = c.lng("color_argb"),
                            sortOrder = c.num("sort_order"),
                            createdAt = c.lng("created_at"),
                            updatedAt = c.lng("updated_at"),
                            deletedAt = c.lngOrNull("deleted_at"),
                        ),
                    )
                }
            }
        }

    private fun encodeTagIds(tagIds: List<String>): String =
        if (tagIds.isEmpty()) "[]" else tagJson.encodeToString(tagIds.distinct())

    private fun decodeTagIds(raw: String?): List<String> {
        if (raw.isNullOrBlank() || raw == "[]") return emptyList()
        return runCatching { tagJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    /** 午夜模式口径：00:00–04:00（含 04:00 整）均归入前一天。 */
    private fun isMidnightPreviousDay(zdt: java.time.ZonedDateTime): Boolean =
        zdt.hour < 4 || (zdt.hour == 4 && zdt.minute == 0)

    companion object {
        private val ALL_SYNC_TABLES = listOf(
            "todo_collections",
            "todo_items",
            "habit_check_ins",
            "future_countdowns",
            "focus_sessions",
            "clock_on_records",
            "todo_reminders",
            "mottos",
            "todo_subtasks",
            "todo_tags",
        )
    }

    private fun Cursor.str(col: String): String = getString(getColumnIndexOrThrow(col)) ?: ""
    private fun Cursor.strOrNull(col: String): String? {
        val i = getColumnIndexOrThrow(col)
        return if (isNull(i)) null else getString(i)
    }
    private fun Cursor.num(col: String): Int = getInt(getColumnIndexOrThrow(col))
    private fun Cursor.lng(col: String): Long = getLong(getColumnIndexOrThrow(col))
    private fun Cursor.lngOrNull(col: String): Long? {
        val i = getColumnIndexOrThrow(col)
        return if (isNull(i)) null else getLong(i)
    }
    private fun Cursor.dbl(col: String): Double = getDouble(getColumnIndexOrThrow(col))
    private fun Cursor.bool(col: String): Boolean = getInt(getColumnIndexOrThrow(col)) != 0
    // endregion
}
