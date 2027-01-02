package com.snuff.glaze.data.repository

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.Immutable
import com.snuff.glaze.data.db.GlazeDatabaseHelper
import com.snuff.glaze.data.model.AudioSpectrumCache
import com.snuff.glaze.data.model.BadgeMilestone
import com.snuff.glaze.data.model.GuardActionType
import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardShieldPreset
import com.snuff.glaze.data.model.GuardSuggestedApp
import com.snuff.glaze.data.model.GuardTimedSchedule
import com.snuff.glaze.data.model.GuardUnlockLog
import com.snuff.glaze.data.model.GuardWebsiteRule
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.data.model.StarSourceType
import com.snuff.glaze.data.model.newId
import com.snuff.glaze.data.model.nowMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/** 当日（05:00 结算制）某个受限应用的实时计数快照。 */
@Immutable
data class TodayAppGuardStats(
    val openedCount: Int = 0,
    val usedMinutes: Int = 0,
    val extraGrantUsed: Boolean = false,
    val activeGrantExpireAt: Long = 0L,
    val activeGrantPurpose: String = "",
) {
    fun isTempUnlocked(nowMs: Long = System.currentTimeMillis()): Boolean =
        activeGrantExpireAt > nowMs
}

/** 守护与星空数据统一仓库（同步友好软删除 + 次日 05:00 规则生效 + 双兼容连胜冻结）。 */
class GuardStarRepository(private val dbHelper: GlazeDatabaseHelper) {

    private val json = Json { ignoreUnknownKeys = true }

    private val _appRules = MutableStateFlow<List<GuardAppRule>>(emptyList())
    val appRules: StateFlow<List<GuardAppRule>> = _appRules.asStateFlow()

    private val _suggestedApps = MutableStateFlow<List<GuardSuggestedApp>>(emptyList())
    val suggestedApps: StateFlow<List<GuardSuggestedApp>> = _suggestedApps.asStateFlow()

    private val _timedSchedules = MutableStateFlow<List<GuardTimedSchedule>>(emptyList())
    val timedSchedules: StateFlow<List<GuardTimedSchedule>> = _timedSchedules.asStateFlow()

    private val _websiteRules = MutableStateFlow<List<GuardWebsiteRule>>(emptyList())
    val websiteRules: StateFlow<List<GuardWebsiteRule>> = _websiteRules.asStateFlow()

    private val _shieldPresets = MutableStateFlow<List<GuardShieldPreset>>(emptyList())
    val shieldPresets: StateFlow<List<GuardShieldPreset>> = _shieldPresets.asStateFlow()

    private val _unlockLogs = MutableStateFlow<List<GuardUnlockLog>>(emptyList())
    val unlockLogs: StateFlow<List<GuardUnlockLog>> = _unlockLogs.asStateFlow()

    private val _starRecords = MutableStateFlow<List<StarCollectionRecord>>(emptyList())
    val starRecords: StateFlow<List<StarCollectionRecord>> = _starRecords.asStateFlow()

    private val _milestoneState = MutableStateFlow(StarMilestoneState())
    val milestoneState: StateFlow<StarMilestoneState> = _milestoneState.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    /** V5-M5：任意守护/星空数据变更递增，驱动云同步防抖上传与桌面小组件静默刷新。 */
    private val _dataChangeTick = MutableStateFlow(0L)
    val dataChangeTick: StateFlow<Long> = _dataChangeTick.asStateFlow()

    private fun bumpChangeTick() {
        _dataChangeTick.value = _dataChangeTick.value + 1L
    }

    /** 最新一次刚点亮的星星（供 UI 浮层/奖励提示消费后清空）。 */
    private val _recentAwardedStar = MutableStateFlow<StarCollectionRecord?>(null)
    val recentAwardedStar: StateFlow<StarCollectionRecord?> = _recentAwardedStar.asStateFlow()

    /** 守护模块业务日（每日 05:00 结算切换）。 */
    fun currentSettlementDate(now: LocalDateTime = LocalDateTime.now()): String {
        val date = if (now.hour < 5) now.toLocalDate().minusDays(1) else now.toLocalDate()
        return date.toString()
    }

    fun nextSettlementDate(now: LocalDateTime = LocalDateTime.now()): String {
        val today = if (now.hour < 5) now.toLocalDate().minusDays(1) else now.toLocalDate()
        return today.plusDays(1).toString()
    }

    fun consumeRecentAwardedStar() {
        _recentAwardedStar.value = null
    }

    suspend fun reloadAll() = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val todaySettlement = currentSettlementDate()
        applyPendingRuleChangesIfDue(todaySettlement)

        _appRules.value = queryAppRules(db)
        _suggestedApps.value = querySuggestedApps(db)
        _timedSchedules.value = queryTimedSchedules(db)
        _websiteRules.value = queryWebsiteRules(db)
        _shieldPresets.value = queryShieldPresets(db)
        _unlockLogs.value = queryUnlockLogs(db)
        _starRecords.value = queryStarRecords(db)
        _milestoneState.value = queryMilestoneState(db)
        _isLoaded.value = true
        bumpChangeTick()
    }

    /** 将到达次日 05:00 的待生效规则修改正式切换为当前规则。 */
    private fun applyPendingRuleChangesIfDue(todaySettlement: String) {
        val db = dbHelper.writableDatabase
        val pendingIds = mutableListOf<Triple<String, Int?, Int?>>()
        db.rawQuery(
            """
            SELECT id, pending_max_opens, pending_max_minutes, pending_effective_date
            FROM guard_app_rules
            WHERE deleted_at IS NULL AND pending_effective_date IS NOT NULL AND pending_effective_date <= ?
            """.trimIndent(),
            arrayOf(todaySettlement),
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val opens = if (c.isNull(1)) null else c.getInt(1)
                val mins = if (c.isNull(2)) null else c.getInt(2)
                pendingIds.add(Triple(id, opens, mins))
            }
        }
        if (pendingIds.isEmpty()) return
        val now = nowMillis()
        db.beginTransaction()
        try {
            pendingIds.forEach { (id, pendingOpens, pendingMins) ->
                val v = ContentValues().apply {
                    if (pendingOpens != null) put("daily_max_opens", pendingOpens)
                    if (pendingMins != null) put("daily_max_minutes", pendingMins)
                    putNull("pending_max_opens")
                    putNull("pending_max_minutes")
                    putNull("pending_effective_date")
                    put("updated_at", now)
                }
                db.update("guard_app_rules", v, "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ==================== 想少用规则 CRUD ====================

    suspend fun addAppRulesBatch(
        apps: List<Pair<String, String>>,
        dailyMaxOpens: Int,
        dailyMaxMinutes: Int,
    ) = withContext(Dispatchers.IO) {
        if (apps.isEmpty()) return@withContext
        val db = dbHelper.writableDatabase
        val existingPkgs = _appRules.value.map { it.packageName }.toSet()
        val now = nowMillis()
        var nextSort = (_appRules.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.beginTransaction()
        try {
            apps.forEach { (pkg, label) ->
                if (pkg in existingPkgs) return@forEach
                val v = ContentValues().apply {
                    put("id", newId())
                    put("package_name", pkg)
                    put("app_label", label)
                    put("daily_max_opens", dailyMaxOpens.coerceAtLeast(0))
                    put("daily_max_minutes", dailyMaxMinutes.coerceAtLeast(0))
                    put("streak_days", 0)
                    put("enabled", 1)
                    put("sort_order", nextSort++)
                    put("created_at", now)
                    put("updated_at", now)
                }
                db.insert("guard_app_rules", null, v)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _appRules.value = queryAppRules(db)
    }

    /**
     * 修改现有规则限额：严格执行「次日 05:00 生效」防作弊机制。
     * 若目标值与当前相同则清除待生效修改。
     */
    suspend fun scheduleRuleLimitChange(
        ruleId: String,
        newMaxOpens: Int,
        newMaxMinutes: Int,
    ) = withContext(Dispatchers.IO) {
        val current = _appRules.value.firstOrNull { it.id == ruleId } ?: return@withContext
        val safeOpens = newMaxOpens.coerceAtLeast(0)
        val safeMins = newMaxMinutes.coerceAtLeast(0)
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            if (safeOpens == current.dailyMaxOpens && safeMins == current.dailyMaxMinutes) {
                putNull("pending_max_opens")
                putNull("pending_max_minutes")
                putNull("pending_effective_date")
            } else {
                put("pending_max_opens", safeOpens)
                put("pending_max_minutes", safeMins)
                put("pending_effective_date", nextSettlementDate())
            }
            put("updated_at", now)
        }
        db.update("guard_app_rules", v, "id = ?", arrayOf(ruleId))
        _appRules.value = queryAppRules(db)
    }

    suspend fun toggleRuleEnabled(ruleId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val v = ContentValues().apply {
            put("enabled", if (enabled) 1 else 0)
            put("updated_at", nowMillis())
        }
        db.update("guard_app_rules", v, "id = ?", arrayOf(ruleId))
        _appRules.value = queryAppRules(db)
    }

    suspend fun deleteAppRule(ruleId: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("deleted_at", now)
            put("updated_at", now)
        }
        db.update("guard_app_rules", v, "id = ?", arrayOf(ruleId))
        _appRules.value = queryAppRules(db)
    }

    // ==================== 想多用应用 CRUD ====================

    suspend fun addSuggestedAppsBatch(apps: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        if (apps.isEmpty()) return@withContext
        val db = dbHelper.writableDatabase
        val existingPkgs = _suggestedApps.value.map { it.packageName }.toSet()
        val now = nowMillis()
        var nextSort = (_suggestedApps.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.beginTransaction()
        try {
            apps.forEach { (pkg, label) ->
                if (pkg in existingPkgs) return@forEach
                val v = ContentValues().apply {
                    put("id", newId())
                    put("package_name", pkg)
                    put("app_label", label)
                    put("sort_order", nextSort++)
                    put("created_at", now)
                    put("updated_at", now)
                }
                db.insert("guard_suggested_apps", null, v)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _suggestedApps.value = querySuggestedApps(db)
    }

    suspend fun deleteSuggestedApp(id: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("deleted_at", now)
            put("updated_at", now)
        }
        db.update("guard_suggested_apps", v, "id = ?", arrayOf(id))
        _suggestedApps.value = querySuggestedApps(db)
    }

    // ==================== 定时屏蔽时段 CRUD ====================

    suspend fun upsertTimedSchedule(schedule: GuardTimedSchedule) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("id", schedule.id)
            put("name", schedule.name.trim().ifEmpty { "定时屏蔽" })
            put("start_minute", schedule.startMinute.coerceIn(0, 1439))
            put("end_minute", schedule.endMinute.coerceIn(0, 1439))
            put("weekday_mask", schedule.weekdayMask)
            put("enabled", if (schedule.enabled) 1 else 0)
            put("sort_order", schedule.sortOrder)
            put("created_at", schedule.createdAt)
            put("updated_at", now)
            putNull("deleted_at")
        }
        db.insertWithOnConflict("guard_timed_schedules", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        _timedSchedules.value = queryTimedSchedules(db)
    }

    suspend fun toggleTimedSchedule(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val v = ContentValues().apply {
            put("enabled", if (enabled) 1 else 0)
            put("updated_at", nowMillis())
        }
        db.update("guard_timed_schedules", v, "id = ?", arrayOf(id))
        _timedSchedules.value = queryTimedSchedules(db)
    }

    suspend fun deleteTimedSchedule(id: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("deleted_at", now)
            put("updated_at", now)
        }
        db.update("guard_timed_schedules", v, "id = ?", arrayOf(id))
        _timedSchedules.value = queryTimedSchedules(db)
    }

    // ==================== 浏览器网址域名拦截 CRUD ====================

    suspend fun addWebsiteRule(
        rawDomain: String,
        dailyMaxOpens: Int = 5,
        dailyMaxMinutes: Int = 20,
    ): GuardWebsiteRule? = withContext(Dispatchers.IO) {
        val domain = normalizeDomain(rawDomain) ?: return@withContext null
        val existing = _websiteRules.value.firstOrNull { it.domain == domain }
        if (existing != null) return@withContext existing
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val rule = GuardWebsiteRule(
            id = newId(),
            domain = domain,
            dailyMaxOpens = dailyMaxOpens.coerceAtLeast(0),
            dailyMaxMinutes = dailyMaxMinutes.coerceAtLeast(0),
            enabled = true,
            createdAt = now,
            updatedAt = now,
        )
        val v = ContentValues().apply {
            put("id", rule.id)
            put("domain", rule.domain)
            put("daily_max_opens", rule.dailyMaxOpens)
            put("daily_max_minutes", rule.dailyMaxMinutes)
            put("enabled", 1)
            put("created_at", now)
            put("updated_at", now)
        }
        db.insert("guard_website_rules", null, v)
        _websiteRules.value = queryWebsiteRules(db)
        rule
    }

    suspend fun toggleWebsiteRule(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val v = ContentValues().apply {
            put("enabled", if (enabled) 1 else 0)
            put("updated_at", nowMillis())
        }
        db.update("guard_website_rules", v, "id = ?", arrayOf(id))
        _websiteRules.value = queryWebsiteRules(db)
    }

    suspend fun deleteWebsiteRule(id: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("deleted_at", now)
            put("updated_at", now)
        }
        db.update("guard_website_rules", v, "id = ?", arrayOf(id))
        _websiteRules.value = queryWebsiteRules(db)
    }

    // ==================== 音频频谱缓存索引 CRUD ====================

    suspend fun getSpectrumCache(audioKey: String): AudioSpectrumCache? = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        db.rawQuery(
            "SELECT * FROM audio_spectrum_cache WHERE deleted_at IS NULL AND audio_key = ? LIMIT 1",
            arrayOf(audioKey),
        ).use { c ->
            if (!c.moveToFirst()) return@withContext null
            AudioSpectrumCache(
                id = c.getString(c.getColumnIndexOrThrow("id")),
                audioKey = c.getString(c.getColumnIndexOrThrow("audio_key")),
                sourceUri = c.getString(c.getColumnIndexOrThrow("source_uri")),
                fps = c.getInt(c.getColumnIndexOrThrow("fps")),
                bandCount = c.getInt(c.getColumnIndexOrThrow("band_count")),
                durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms")),
                spectrumBlobPath = c.getString(c.getColumnIndexOrThrow("spectrum_blob_path")),
                createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                deletedAt = c.longOrNull("deleted_at"),
            )
        }
    }

    suspend fun upsertSpectrumCache(cache: AudioSpectrumCache) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val existingId = db.rawQuery(
            "SELECT id FROM audio_spectrum_cache WHERE audio_key = ? LIMIT 1",
            arrayOf(cache.audioKey),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
        val targetId = existingId ?: cache.id
        val v = ContentValues().apply {
            put("id", targetId)
            put("audio_key", cache.audioKey)
            put("source_uri", cache.sourceUri)
            put("fps", cache.fps)
            put("band_count", cache.bandCount)
            put("duration_ms", cache.durationMs)
            put("spectrum_blob_path", cache.spectrumBlobPath)
            put("created_at", cache.createdAt)
            put("updated_at", now)
            putNull("deleted_at")
        }
        db.insertWithOnConflict("audio_spectrum_cache", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun normalizeDomain(raw: String): String? {
        var s = raw.trim().lowercase()
        if (s.isEmpty()) return null
        s = s.removePrefix("https://").removePrefix("http://")
        s = s.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        s = s.removePrefix("www.").removePrefix("m.")
        if (!s.contains('.') || s.contains(' ') || s.length < 4) return null
        return s
    }

    // ==================== 盾牌文案预设 ====================

    suspend fun selectShieldPreset(id: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        db.beginTransaction()
        try {
            val clear = ContentValues().apply {
                put("is_selected", 0)
                put("updated_at", now)
            }
            db.update("guard_shield_presets", clear, "deleted_at IS NULL", null)
            val pick = ContentValues().apply {
                put("is_selected", 1)
                put("updated_at", now)
            }
            db.update("guard_shield_presets", pick, "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _shieldPresets.value = queryShieldPresets(db)
    }

    suspend fun addShieldPreset(title: String, subtitle: String, themeKey: String = "aurora_night") =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return@withContext
            val db = dbHelper.writableDatabase
            val now = nowMillis()
            val v = ContentValues().apply {
                put("id", newId())
                put("title", cleanTitle)
                put("subtitle", subtitle.trim().ifEmpty { "深呼吸，想一想再决定。" })
                put("theme_key", themeKey)
                put("is_selected", 0)
                put("is_built_in", 0)
                put("created_at", now)
                put("updated_at", now)
            }
            db.insert("guard_shield_presets", null, v)
            _shieldPresets.value = queryShieldPresets(db)
        }

    suspend fun deleteShieldPreset(id: String) = withContext(Dispatchers.IO) {
        val preset = _shieldPresets.value.firstOrNull { it.id == id } ?: return@withContext
        if (preset.isBuiltIn) return@withContext
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val v = ContentValues().apply {
            put("deleted_at", now)
            put("updated_at", now)
        }
        db.update("guard_shield_presets", v, "id = ?", arrayOf(id))
        val refreshed = queryShieldPresets(db)
        if (refreshed.none { it.isSelected } && refreshed.isNotEmpty()) {
            selectShieldPreset(refreshed.first().id)
        } else {
            _shieldPresets.value = refreshed
        }
    }

    fun selectedShieldPreset(): GuardShieldPreset =
        _shieldPresets.value.firstOrNull { it.isSelected }
            ?: _shieldPresets.value.firstOrNull()
            ?: GuardShieldPreset(
                id = "fallback",
                title = "这一次打开，是你真正想要的吗？",
                subtitle = "深呼吸，把注意力留给当下更重要的事。",
                isSelected = true,
                isBuiltIn = true,
            )

    // ==================== 拦截 / 放行日志与实时统计 ====================

    suspend fun recordGuardAction(
        packageName: String,
        appLabel: String,
        actionType: GuardActionType,
        purpose: String = "",
        grantMinutes: Int = 0,
        grantExpireAt: Long = 0L,
        isExtraGrant: Boolean = false,
    ): GuardUnlockLog = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val log = GuardUnlockLog(
            id = newId(),
            packageName = packageName,
            appLabel = appLabel,
            actionType = actionType,
            purpose = purpose.trim(),
            grantMinutes = grantMinutes.coerceAtLeast(0),
            grantExpireAt = grantExpireAt,
            isExtraGrant = isExtraGrant,
            businessDate = currentSettlementDate(),
            createdAt = now,
            updatedAt = now,
        )
        val v = ContentValues().apply {
            put("id", log.id)
            put("package_name", log.packageName)
            put("app_label", log.appLabel)
            put("action_type", log.actionType.name)
            put("purpose", log.purpose)
            put("grant_minutes", log.grantMinutes)
            put("grant_expire_at", log.grantExpireAt)
            put("is_extra_grant", if (log.isExtraGrant) 1 else 0)
            put("business_date", log.businessDate)
            put("created_at", log.createdAt)
            put("updated_at", log.updatedAt)
        }
        db.insert("guard_unlock_logs", null, v)
        _unlockLogs.value = queryUnlockLogs(db)
        log
    }

    /** 立即终止某应用的临时放行窗口并记录强制上锁日志。 */
    suspend fun forceRelockApp(packageName: String, appLabel: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = nowMillis()
        val today = currentSettlementDate()
        val v = ContentValues().apply {
            put("grant_expire_at", now)
            put("updated_at", now)
        }
        db.update(
            "guard_unlock_logs",
            v,
            "deleted_at IS NULL AND business_date = ? AND package_name = ? AND grant_expire_at > ?",
            arrayOf(today, packageName, now.toString()),
        )
        recordGuardAction(
            packageName = packageName,
            appLabel = appLabel,
            actionType = GuardActionType.FORCE_RELOCK,
        )
    }

    fun getTodayStatsForApp(
        packageName: String,
        todayDate: String = currentSettlementDate(),
    ): TodayAppGuardStats {
        val now = System.currentTimeMillis()
        var opens = 0
        var mins = 0
        var extraUsed = false
        var activeExpire = 0L
        var activePurpose = ""
        _unlockLogs.value.forEach { log ->
            if (log.businessDate == todayDate && log.packageName == packageName) {
                when (log.actionType) {
                    GuardActionType.TEMP_UNLOCK -> {
                        opens++
                        mins += log.grantMinutes
                        if (log.grantExpireAt > activeExpire) {
                            activeExpire = log.grantExpireAt
                            activePurpose = log.purpose
                        }
                    }
                    GuardActionType.EXTRA_GRANT -> {
                        extraUsed = true
                        mins += log.grantMinutes
                        if (log.grantExpireAt > activeExpire) {
                            activeExpire = log.grantExpireAt
                            activePurpose = log.purpose
                        }
                    }
                    else -> Unit
                }
            }
        }
        return TodayAppGuardStats(
            openedCount = opens,
            usedMinutes = mins,
            extraGrantUsed = extraUsed,
            activeGrantExpireAt = if (activeExpire > now) activeExpire else 0L,
            activeGrantPurpose = if (activeExpire > now) activePurpose else "",
        )
    }

    /** 违规超额时执行连胜冻结判定（首次冻结，再一次清零；已解锁徽章永久保留）。 */
    suspend fun recordStreakViolation() = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val state = queryMilestoneState(db)
        val today = currentSettlementDate()
        val updated = when {
            state.currentStreakDays <= 0 -> state
            !state.isFrozen -> state.copy(
                isFrozen = true,
                frozenDate = today,
                updatedAt = nowMillis(),
            )
            state.frozenDate != today -> state.copy(
                currentStreakDays = 0,
                isFrozen = false,
                frozenDate = null,
                updatedAt = nowMillis(),
            )
            else -> state
        }
        saveMilestoneState(db, updated)
        _milestoneState.value = updated
    }

    // ==================== 星星收集与双兼容总连胜 ====================

    /**
     * 点亮一颗新星星：
     * - TODO / HABIT 来源按 [dailyTodoLimit] 防刷上限控制；
     * - 88 星座顺序分配星位；
     * - 每次 12% 概率判定稀有宝石星（优先未收集品种）。
     */
    suspend fun awardStar(
        sourceType: StarSourceType,
        sourceLabel: String,
        allowTodoHabit: Boolean = true,
        dailyTodoLimit: Int = 5,
    ): StarCollectionRecord? = withContext(Dispatchers.IO) {
        val today = currentSettlementDate()
        if (sourceType == StarSourceType.TODO || sourceType == StarSourceType.HABIT) {
            if (!allowTodoHabit) return@withContext null
            val todayTodoHabitCount = _starRecords.value.count {
                it.businessDate == today &&
                    (it.sourceType == StarSourceType.TODO || it.sourceType == StarSourceType.HABIT)
            }
            if (todayTodoHabitCount >= dailyTodoLimit) return@withContext null
        }

        val db = dbHelper.writableDatabase
        val currentList = queryStarRecords(db)
        val ordinal = (currentList.maxOfOrNull { it.ordinal } ?: 0) + 1
        val constIdx = StarConstellationCatalog.constellationIndexForOrdinal(ordinal)
        val slotIdx = StarConstellationCatalog.slotIndexForOrdinal(ordinal)
        val rareGem = rollRareGem(currentList)
        val now = nowMillis()

        val record = StarCollectionRecord(
            id = newId(),
            ordinal = ordinal,
            sourceType = sourceType,
            sourceLabel = sourceLabel.ifBlank { sourceType.label },
            constellationIndex = constIdx,
            constellationName = StarConstellationCatalog.nameAt(constIdx),
            slotIndex = slotIdx,
            rareGemType = rareGem,
            businessDate = today,
            createdAt = now,
            updatedAt = now,
        )
        val v = ContentValues().apply {
            put("id", record.id)
            put("ordinal", record.ordinal)
            put("source_type", record.sourceType.name)
            put("source_label", record.sourceLabel)
            put("constellation_index", record.constellationIndex)
            put("constellation_name", record.constellationName)
            put("slot_index", record.slotIndex)
            if (record.rareGemType != null) put("rare_gem_type", record.rareGemType.name)
            put("business_date", record.businessDate)
            put("created_at", record.createdAt)
            put("updated_at", record.updatedAt)
        }
        db.insert("star_collection_records", null, v)
        _starRecords.value = queryStarRecords(db)
        _recentAwardedStar.value = record
        // 达成新的一天即尝试推进连胜与 7 枚徽章
        evaluateStreakForToday(today, hasPositiveActivityToday = true)
        record
    }

    private fun rollRareGem(existing: List<StarCollectionRecord>): RareGemType? {
        if (Random.nextFloat() >= 0.12f) return null
        val owned = existing.mapNotNull { it.rareGemType }.toSet()
        val missing = RareGemType.entries.filterNot { it in owned }
        return if (missing.isNotEmpty()) missing.random() else RareGemType.entries.random()
    }

    /** 双兼容连胜评估：若当日未评估过且有专注/待办/克制正反馈，则推进连胜并自动解锁对应徽章。 */
    suspend fun evaluateStreakForToday(
        today: String = currentSettlementDate(),
        hasPositiveActivityToday: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val state = queryMilestoneState(db)
        if (state.lastEvaluatedDate == today) return@withContext
        val hasEnabledRules = _appRules.value.any { it.enabled }
        val qualified = if (hasEnabledRules) {
            // 有规则且当日尚未触发冻结违规，且有正向克制或专注活动
            hasPositiveActivityToday && state.frozenDate != today
        } else {
            hasPositiveActivityToday
        }
        if (!qualified) return@withContext

        val yesterday = LocalDate.parse(today).minusDays(1).toString()
        val nextStreak = if (state.lastEvaluatedDate == yesterday || state.currentStreakDays == 0) {
            state.currentStreakDays + 1
        } else if (state.isFrozen) {
            // 冻结缓冲日恢复后保留连续性
            state.currentStreakDays + 1
        } else {
            1
        }
        val nextBest = maxOf(state.bestStreakDays, nextStreak)
        val badges = state.unlockedBadges.toMutableSet()
        BadgeMilestone.entries.forEach { if (nextStreak >= it.requiredDays) badges.add(it) }

        val updated = state.copy(
            currentStreakDays = nextStreak,
            bestStreakDays = nextBest,
            isFrozen = false,
            frozenDate = null,
            lastEvaluatedDate = today,
            unlockedBadges = badges.sortedBy { it.requiredDays },
            updatedAt = nowMillis(),
        )
        saveMilestoneState(db, updated)
        _milestoneState.value = updated
    }

    private fun saveMilestoneState(db: android.database.sqlite.SQLiteDatabase, state: StarMilestoneState) {
        val v = ContentValues().apply {
            put("id", StarMilestoneState.SINGLETON_ID)
            put("current_streak_days", state.currentStreakDays)
            put("best_streak_days", state.bestStreakDays)
            put("is_frozen", if (state.isFrozen) 1 else 0)
            if (state.frozenDate != null) put("frozen_date", state.frozenDate) else putNull("frozen_date")
            if (state.lastEvaluatedDate != null) put("last_evaluated_date", state.lastEvaluatedDate) else putNull("last_evaluated_date")
            put("unlocked_badges_json", json.encodeToString(state.unlockedBadges.map { it.name }))
            put("unlocked_planets_json", json.encodeToString(state.unlockedPlanets))
            put("created_at", state.createdAt)
            put("updated_at", state.updatedAt)
        }
        db.insertWithOnConflict("star_milestone_state", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ==================== 内部查询映射 ====================

    private fun queryAppRules(db: android.database.sqlite.SQLiteDatabase): List<GuardAppRule> {
        val list = mutableListOf<GuardAppRule>()
        db.rawQuery(
            "SELECT * FROM guard_app_rules WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    GuardAppRule(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                        appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                        dailyMaxOpens = c.getInt(c.getColumnIndexOrThrow("daily_max_opens")),
                        dailyMaxMinutes = c.getInt(c.getColumnIndexOrThrow("daily_max_minutes")),
                        pendingMaxOpens = c.intOrNull("pending_max_opens"),
                        pendingMaxMinutes = c.intOrNull("pending_max_minutes"),
                        pendingEffectiveDate = c.stringOrNull("pending_effective_date"),
                        streakDays = c.getInt(c.getColumnIndexOrThrow("streak_days")),
                        lastSettledDate = c.stringOrNull("last_settled_date"),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun querySuggestedApps(db: android.database.sqlite.SQLiteDatabase): List<GuardSuggestedApp> {
        val list = mutableListOf<GuardSuggestedApp>()
        db.rawQuery(
            "SELECT * FROM guard_suggested_apps WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    GuardSuggestedApp(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                        appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                        sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryTimedSchedules(db: android.database.sqlite.SQLiteDatabase): List<GuardTimedSchedule> {
        val list = mutableListOf<GuardTimedSchedule>()
        db.rawQuery(
            "SELECT * FROM guard_timed_schedules WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    GuardTimedSchedule(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        startMinute = c.getInt(c.getColumnIndexOrThrow("start_minute")),
                        endMinute = c.getInt(c.getColumnIndexOrThrow("end_minute")),
                        weekdayMask = c.getInt(c.getColumnIndexOrThrow("weekday_mask")),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryWebsiteRules(db: android.database.sqlite.SQLiteDatabase): List<GuardWebsiteRule> {
        val list = mutableListOf<GuardWebsiteRule>()
        db.rawQuery(
            "SELECT * FROM guard_website_rules WHERE deleted_at IS NULL ORDER BY created_at ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    GuardWebsiteRule(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        domain = c.getString(c.getColumnIndexOrThrow("domain")),
                        dailyMaxOpens = c.getInt(c.getColumnIndexOrThrow("daily_max_opens")),
                        dailyMaxMinutes = c.getInt(c.getColumnIndexOrThrow("daily_max_minutes")),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryShieldPresets(db: android.database.sqlite.SQLiteDatabase): List<GuardShieldPreset> {
        val list = mutableListOf<GuardShieldPreset>()
        db.rawQuery(
            "SELECT * FROM guard_shield_presets WHERE deleted_at IS NULL ORDER BY is_built_in DESC, created_at ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    GuardShieldPreset(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        subtitle = c.getString(c.getColumnIndexOrThrow("subtitle")),
                        themeKey = c.getString(c.getColumnIndexOrThrow("theme_key")),
                        isSelected = c.getInt(c.getColumnIndexOrThrow("is_selected")) == 1,
                        isBuiltIn = c.getInt(c.getColumnIndexOrThrow("is_built_in")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryUnlockLogs(db: android.database.sqlite.SQLiteDatabase): List<GuardUnlockLog> {
        val list = mutableListOf<GuardUnlockLog>()
        db.rawQuery(
            "SELECT * FROM guard_unlock_logs WHERE deleted_at IS NULL ORDER BY created_at DESC LIMIT 500",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val actionRaw = c.getString(c.getColumnIndexOrThrow("action_type"))
                val action = runCatching { GuardActionType.valueOf(actionRaw) }.getOrDefault(GuardActionType.INTERCEPTED)
                list.add(
                    GuardUnlockLog(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                        appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                        actionType = action,
                        purpose = c.getString(c.getColumnIndexOrThrow("purpose")),
                        grantMinutes = c.getInt(c.getColumnIndexOrThrow("grant_minutes")),
                        grantExpireAt = c.getLong(c.getColumnIndexOrThrow("grant_expire_at")),
                        isExtraGrant = c.getInt(c.getColumnIndexOrThrow("is_extra_grant")) == 1,
                        businessDate = c.getString(c.getColumnIndexOrThrow("business_date")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryStarRecords(db: android.database.sqlite.SQLiteDatabase): List<StarCollectionRecord> {
        val list = mutableListOf<StarCollectionRecord>()
        db.rawQuery(
            "SELECT * FROM star_collection_records WHERE deleted_at IS NULL ORDER BY ordinal DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val srcRaw = c.getString(c.getColumnIndexOrThrow("source_type"))
                val src = runCatching { StarSourceType.valueOf(srcRaw) }.getOrDefault(StarSourceType.FOCUS)
                val gemRaw = c.stringOrNull("rare_gem_type")
                val gem = gemRaw?.let { runCatching { RareGemType.valueOf(it) }.getOrNull() }
                list.add(
                    StarCollectionRecord(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        ordinal = c.getInt(c.getColumnIndexOrThrow("ordinal")),
                        sourceType = src,
                        sourceLabel = c.getString(c.getColumnIndexOrThrow("source_label")),
                        constellationIndex = c.getInt(c.getColumnIndexOrThrow("constellation_index")),
                        constellationName = c.getString(c.getColumnIndexOrThrow("constellation_name")),
                        slotIndex = c.getInt(c.getColumnIndexOrThrow("slot_index")),
                        rareGemType = gem,
                        businessDate = c.getString(c.getColumnIndexOrThrow("business_date")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        deletedAt = c.longOrNull("deleted_at"),
                    ),
                )
            }
        }
        return list
    }

    private fun queryMilestoneState(db: android.database.sqlite.SQLiteDatabase): StarMilestoneState {
        db.rawQuery(
            "SELECT * FROM star_milestone_state WHERE id = ? LIMIT 1",
            arrayOf(StarMilestoneState.SINGLETON_ID),
        ).use { c ->
            if (c.moveToFirst()) {
                val badgesRaw = c.getString(c.getColumnIndexOrThrow("unlocked_badges_json"))
                val badges = runCatching {
                    json.decodeFromString<List<String>>(badgesRaw)
                        .mapNotNull { runCatching { BadgeMilestone.valueOf(it) }.getOrNull() }
                }.getOrDefault(listOf(BadgeMilestone.DAY_0))
                    .ifEmpty { listOf(BadgeMilestone.DAY_0) }
                val planetsRaw = c.getString(c.getColumnIndexOrThrow("unlocked_planets_json"))
                val planets = runCatching { json.decodeFromString<List<String>>(planetsRaw) }.getOrDefault(emptyList())
                return StarMilestoneState(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    currentStreakDays = c.getInt(c.getColumnIndexOrThrow("current_streak_days")),
                    bestStreakDays = c.getInt(c.getColumnIndexOrThrow("best_streak_days")),
                    isFrozen = c.getInt(c.getColumnIndexOrThrow("is_frozen")) == 1,
                    frozenDate = c.stringOrNull("frozen_date"),
                    lastEvaluatedDate = c.stringOrNull("last_evaluated_date"),
                    unlockedBadges = badges,
                    unlockedPlanets = planets,
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            }
        }
        return StarMilestoneState()
    }

    // ==================== V5-M5：9 张新表全量备份与 LWW 双向同步 ====================

    data class RawSyncPayload(
        val appRules: List<GuardAppRule> = emptyList(),
        val suggestedApps: List<GuardSuggestedApp> = emptyList(),
        val timedSchedules: List<GuardTimedSchedule> = emptyList(),
        val websiteRules: List<GuardWebsiteRule> = emptyList(),
        val shieldPresets: List<GuardShieldPreset> = emptyList(),
        val unlockLogs: List<GuardUnlockLog> = emptyList(),
        val starRecords: List<StarCollectionRecord> = emptyList(),
        val milestoneStates: List<StarMilestoneState> = emptyList(),
        val spectrumCaches: List<AudioSpectrumCache> = emptyList(),
    )

    suspend fun readAllRawData(): RawSyncPayload = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        RawSyncPayload(
            appRules = queryAllAppRulesRaw(db),
            suggestedApps = queryAllSuggestedAppsRaw(db),
            timedSchedules = queryAllTimedSchedulesRaw(db),
            websiteRules = queryAllWebsiteRulesRaw(db),
            shieldPresets = queryAllShieldPresetsRaw(db),
            unlockLogs = queryAllUnlockLogsRaw(db),
            starRecords = queryAllStarRecordsRaw(db),
            milestoneStates = queryAllMilestoneStatesRaw(db),
            spectrumCaches = queryAllSpectrumCachesRaw(db),
        )
    }

    suspend fun applyRawData(payload: RawSyncPayload, mergeMode: Boolean): Int = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        var applied = 0
        db.beginTransaction()
        try {
            if (!mergeMode) {
                listOf(
                    "guard_app_rules",
                    "guard_suggested_apps",
                    "guard_timed_schedules",
                    "guard_website_rules",
                    "guard_shield_presets",
                    "guard_unlock_logs",
                    "star_collection_records",
                    "star_milestone_state",
                    "audio_spectrum_cache",
                ).forEach { table -> db.delete(table, null, null) }
            }

            fun shouldWrite(table: String, id: String, incomingUpdatedAt: Long): Boolean {
                if (!mergeMode) return true
                db.rawQuery("SELECT updated_at FROM $table WHERE id = ? LIMIT 1", arrayOf(id)).use { c ->
                    return !c.moveToFirst() || incomingUpdatedAt > c.getLong(0)
                }
            }

            payload.appRules.forEach { r ->
                if (shouldWrite("guard_app_rules", r.id, r.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", r.id)
                        put("package_name", r.packageName)
                        put("app_label", r.appLabel)
                        put("daily_max_opens", r.dailyMaxOpens)
                        put("daily_max_minutes", r.dailyMaxMinutes)
                        if (r.pendingMaxOpens != null) put("pending_max_opens", r.pendingMaxOpens) else putNull("pending_max_opens")
                        if (r.pendingMaxMinutes != null) put("pending_max_minutes", r.pendingMaxMinutes) else putNull("pending_max_minutes")
                        if (r.pendingEffectiveDate != null) put("pending_effective_date", r.pendingEffectiveDate) else putNull("pending_effective_date")
                        put("streak_days", r.streakDays)
                        if (r.lastSettledDate != null) put("last_settled_date", r.lastSettledDate) else putNull("last_settled_date")
                        put("enabled", if (r.enabled) 1 else 0)
                        put("sort_order", r.sortOrder)
                        put("created_at", r.createdAt)
                        put("updated_at", r.updatedAt)
                        if (r.deletedAt != null) put("deleted_at", r.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_app_rules", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.suggestedApps.forEach { s ->
                if (shouldWrite("guard_suggested_apps", s.id, s.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", s.id)
                        put("package_name", s.packageName)
                        put("app_label", s.appLabel)
                        put("sort_order", s.sortOrder)
                        put("created_at", s.createdAt)
                        put("updated_at", s.updatedAt)
                        if (s.deletedAt != null) put("deleted_at", s.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_suggested_apps", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.timedSchedules.forEach { t ->
                if (shouldWrite("guard_timed_schedules", t.id, t.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("start_minute", t.startMinute)
                        put("end_minute", t.endMinute)
                        put("weekday_mask", t.weekdayMask)
                        put("enabled", if (t.enabled) 1 else 0)
                        put("sort_order", t.sortOrder)
                        put("created_at", t.createdAt)
                        put("updated_at", t.updatedAt)
                        if (t.deletedAt != null) put("deleted_at", t.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_timed_schedules", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.websiteRules.forEach { w ->
                if (shouldWrite("guard_website_rules", w.id, w.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", w.id)
                        put("domain", w.domain)
                        put("daily_max_opens", w.dailyMaxOpens)
                        put("daily_max_minutes", w.dailyMaxMinutes)
                        put("enabled", if (w.enabled) 1 else 0)
                        put("created_at", w.createdAt)
                        put("updated_at", w.updatedAt)
                        if (w.deletedAt != null) put("deleted_at", w.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_website_rules", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.shieldPresets.forEach { p ->
                if (shouldWrite("guard_shield_presets", p.id, p.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("subtitle", p.subtitle)
                        put("theme_key", p.themeKey)
                        put("is_selected", if (p.isSelected) 1 else 0)
                        put("is_built_in", if (p.isBuiltIn) 1 else 0)
                        put("created_at", p.createdAt)
                        put("updated_at", p.updatedAt)
                        if (p.deletedAt != null) put("deleted_at", p.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_shield_presets", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.unlockLogs.forEach { l ->
                if (shouldWrite("guard_unlock_logs", l.id, l.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", l.id)
                        put("package_name", l.packageName)
                        put("app_label", l.appLabel)
                        put("action_type", l.actionType.name)
                        put("purpose", l.purpose)
                        put("grant_minutes", l.grantMinutes)
                        put("grant_expire_at", l.grantExpireAt)
                        put("is_extra_grant", if (l.isExtraGrant) 1 else 0)
                        put("business_date", l.businessDate)
                        put("created_at", l.createdAt)
                        put("updated_at", l.updatedAt)
                        if (l.deletedAt != null) put("deleted_at", l.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("guard_unlock_logs", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.starRecords.forEach { r ->
                if (shouldWrite("star_collection_records", r.id, r.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", r.id)
                        put("ordinal", r.ordinal)
                        put("source_type", r.sourceType.name)
                        put("source_label", r.sourceLabel)
                        put("constellation_index", r.constellationIndex)
                        put("constellation_name", r.constellationName)
                        put("slot_index", r.slotIndex)
                        if (r.rareGemType != null) put("rare_gem_type", r.rareGemType.name) else putNull("rare_gem_type")
                        put("business_date", r.businessDate)
                        put("created_at", r.createdAt)
                        put("updated_at", r.updatedAt)
                        if (r.deletedAt != null) put("deleted_at", r.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("star_collection_records", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            payload.milestoneStates.forEach { m ->
                if (shouldWrite("star_milestone_state", m.id, m.updatedAt)) {
                    saveMilestoneState(db, m)
                    applied++
                }
            }

            payload.spectrumCaches.forEach { c ->
                if (shouldWrite("audio_spectrum_cache", c.id, c.updatedAt)) {
                    val v = ContentValues().apply {
                        put("id", c.id)
                        put("audio_key", c.audioKey)
                        put("source_uri", c.sourceUri)
                        put("fps", c.fps)
                        put("band_count", c.bandCount)
                        put("duration_ms", c.durationMs)
                        put("spectrum_blob_path", c.spectrumBlobPath)
                        put("created_at", c.createdAt)
                        put("updated_at", c.updatedAt)
                        if (c.deletedAt != null) put("deleted_at", c.deletedAt) else putNull("deleted_at")
                    }
                    db.insertWithOnConflict("audio_spectrum_cache", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                    applied++
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadAll()
        applied
    }

    suspend fun countSoftDeletedRecords(): Int = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val tables = listOf(
            "guard_app_rules", "guard_suggested_apps", "guard_timed_schedules",
            "guard_website_rules", "guard_shield_presets", "guard_unlock_logs",
            "star_collection_records", "audio_spectrum_cache",
        )
        tables.sumOf { t ->
            db.rawQuery("SELECT COUNT(*) FROM $t WHERE deleted_at IS NOT NULL", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    }

    suspend fun purgeOldSoftDeletedRecords(olderThanDays: Int): Int = withContext(Dispatchers.IO) {
        val cutoff = nowMillis() - olderThanDays * 86_400_000L
        val db = dbHelper.writableDatabase
        val tables = listOf(
            "guard_app_rules", "guard_suggested_apps", "guard_timed_schedules",
            "guard_website_rules", "guard_shield_presets", "guard_unlock_logs",
            "star_collection_records", "audio_spectrum_cache",
        )
        var removed = 0
        tables.forEach { t ->
            removed += db.delete(t, "deleted_at IS NOT NULL AND deleted_at < ?", arrayOf(cutoff.toString()))
        }
        removed
    }

    private fun queryAllAppRulesRaw(db: SQLiteDatabase): List<GuardAppRule> = buildList {
        db.rawQuery("SELECT * FROM guard_app_rules", null).use { c ->
            while (c.moveToNext()) add(
                GuardAppRule(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                    appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                    dailyMaxOpens = c.getInt(c.getColumnIndexOrThrow("daily_max_opens")),
                    dailyMaxMinutes = c.getInt(c.getColumnIndexOrThrow("daily_max_minutes")),
                    pendingMaxOpens = c.intOrNull("pending_max_opens"),
                    pendingMaxMinutes = c.intOrNull("pending_max_minutes"),
                    pendingEffectiveDate = c.stringOrNull("pending_effective_date"),
                    streakDays = c.getInt(c.getColumnIndexOrThrow("streak_days")),
                    lastSettledDate = c.stringOrNull("last_settled_date"),
                    enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                    sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllSuggestedAppsRaw(db: SQLiteDatabase): List<GuardSuggestedApp> = buildList {
        db.rawQuery("SELECT * FROM guard_suggested_apps", null).use { c ->
            while (c.moveToNext()) add(
                GuardSuggestedApp(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                    appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                    sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllTimedSchedulesRaw(db: SQLiteDatabase): List<GuardTimedSchedule> = buildList {
        db.rawQuery("SELECT * FROM guard_timed_schedules", null).use { c ->
            while (c.moveToNext()) add(
                GuardTimedSchedule(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    name = c.getString(c.getColumnIndexOrThrow("name")),
                    startMinute = c.getInt(c.getColumnIndexOrThrow("start_minute")),
                    endMinute = c.getInt(c.getColumnIndexOrThrow("end_minute")),
                    weekdayMask = c.getInt(c.getColumnIndexOrThrow("weekday_mask")),
                    enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                    sortOrder = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllWebsiteRulesRaw(db: SQLiteDatabase): List<GuardWebsiteRule> = buildList {
        db.rawQuery("SELECT * FROM guard_website_rules", null).use { c ->
            while (c.moveToNext()) add(
                GuardWebsiteRule(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    domain = c.getString(c.getColumnIndexOrThrow("domain")),
                    dailyMaxOpens = c.getInt(c.getColumnIndexOrThrow("daily_max_opens")),
                    dailyMaxMinutes = c.getInt(c.getColumnIndexOrThrow("daily_max_minutes")),
                    enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllShieldPresetsRaw(db: SQLiteDatabase): List<GuardShieldPreset> = buildList {
        db.rawQuery("SELECT * FROM guard_shield_presets", null).use { c ->
            while (c.moveToNext()) add(
                GuardShieldPreset(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    subtitle = c.getString(c.getColumnIndexOrThrow("subtitle")),
                    themeKey = c.getString(c.getColumnIndexOrThrow("theme_key")),
                    isSelected = c.getInt(c.getColumnIndexOrThrow("is_selected")) == 1,
                    isBuiltIn = c.getInt(c.getColumnIndexOrThrow("is_built_in")) == 1,
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllUnlockLogsRaw(db: SQLiteDatabase): List<GuardUnlockLog> = buildList {
        db.rawQuery("SELECT * FROM guard_unlock_logs ORDER BY created_at DESC LIMIT 2000", null).use { c ->
            while (c.moveToNext()) add(
                GuardUnlockLog(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                    appLabel = c.getString(c.getColumnIndexOrThrow("app_label")),
                    actionType = runCatching { GuardActionType.valueOf(c.getString(c.getColumnIndexOrThrow("action_type"))) }
                        .getOrDefault(GuardActionType.INTERCEPTED),
                    purpose = c.getString(c.getColumnIndexOrThrow("purpose")),
                    grantMinutes = c.getInt(c.getColumnIndexOrThrow("grant_minutes")),
                    grantExpireAt = c.getLong(c.getColumnIndexOrThrow("grant_expire_at")),
                    isExtraGrant = c.getInt(c.getColumnIndexOrThrow("is_extra_grant")) == 1,
                    businessDate = c.getString(c.getColumnIndexOrThrow("business_date")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllStarRecordsRaw(db: SQLiteDatabase): List<StarCollectionRecord> = buildList {
        db.rawQuery("SELECT * FROM star_collection_records ORDER BY ordinal ASC", null).use { c ->
            while (c.moveToNext()) add(
                StarCollectionRecord(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    ordinal = c.getInt(c.getColumnIndexOrThrow("ordinal")),
                    sourceType = runCatching { StarSourceType.valueOf(c.getString(c.getColumnIndexOrThrow("source_type"))) }
                        .getOrDefault(StarSourceType.FOCUS),
                    sourceLabel = c.getString(c.getColumnIndexOrThrow("source_label")),
                    constellationIndex = c.getInt(c.getColumnIndexOrThrow("constellation_index")),
                    constellationName = c.getString(c.getColumnIndexOrThrow("constellation_name")),
                    slotIndex = c.getInt(c.getColumnIndexOrThrow("slot_index")),
                    rareGemType = c.stringOrNull("rare_gem_type")?.let { runCatching { RareGemType.valueOf(it) }.getOrNull() },
                    businessDate = c.getString(c.getColumnIndexOrThrow("business_date")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun queryAllMilestoneStatesRaw(db: SQLiteDatabase): List<StarMilestoneState> =
        listOf(queryMilestoneState(db))

    private fun queryAllSpectrumCachesRaw(db: SQLiteDatabase): List<AudioSpectrumCache> = buildList {
        db.rawQuery("SELECT * FROM audio_spectrum_cache", null).use { c ->
            while (c.moveToNext()) add(
                AudioSpectrumCache(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    audioKey = c.getString(c.getColumnIndexOrThrow("audio_key")),
                    sourceUri = c.getString(c.getColumnIndexOrThrow("source_uri")),
                    fps = c.getInt(c.getColumnIndexOrThrow("fps")),
                    bandCount = c.getInt(c.getColumnIndexOrThrow("band_count")),
                    durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms")),
                    spectrumBlobPath = c.getString(c.getColumnIndexOrThrow("spectrum_blob_path")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    deletedAt = c.longOrNull("deleted_at"),
                )
            )
        }
    }

    private fun Cursor.intOrNull(col: String): Int? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getInt(idx)
    }

    private fun Cursor.longOrNull(col: String): Long? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getLong(idx)
    }

    private fun Cursor.stringOrNull(col: String): String? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getString(idx)
    }
}
