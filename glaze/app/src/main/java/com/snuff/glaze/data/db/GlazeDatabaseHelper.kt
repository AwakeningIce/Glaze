package com.snuff.glaze.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.snuff.glaze.data.model.newId
import com.snuff.glaze.data.model.nowMillis

/**
 * 本地 SQLite 数据库（glaze.db）。
 *
 * 所有业务表均统一包含 UUID 主键、`created_at`、`updated_at`、`deleted_at` 软删除字段，
 * 以便 V2 无痛接入 WebDAV 双向合并同步。
 */
class GlazeDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        // WAL 模式下使用 NORMAL 同步级别，保证崩溃安全的同时显著降低写入 fsync 开销
        db.execSQL("PRAGMA synchronous = NORMAL;")
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE todo_collections (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                color_argb INTEGER NOT NULL,
                sequential_execution INTEGER NOT NULL DEFAULT 0,
                expanded INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE todo_items (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                type TEXT NOT NULL,
                timer_mode TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL,
                short_break_minutes INTEGER NOT NULL,
                long_break_minutes INTEGER NOT NULL,
                cycle_count INTEGER NOT NULL,
                collection_id TEXT,
                pinned INTEGER NOT NULL DEFAULT 0,
                completed INTEGER NOT NULL DEFAULT 0,
                completed_date TEXT,
                hide_next_day INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0,
                goal_target REAL NOT NULL DEFAULT 0,
                goal_progress REAL NOT NULL DEFAULT 0,
                goal_unit_type TEXT NOT NULL,
                goal_custom_unit TEXT NOT NULL DEFAULT '',
                goal_deadline_date TEXT,
                habit_period TEXT NOT NULL,
                habit_target_value INTEGER NOT NULL DEFAULT 1,
                habit_unit_type TEXT NOT NULL,
                habit_custom_unit TEXT NOT NULL DEFAULT '',
                tag_ids_json TEXT NOT NULL DEFAULT '[]',
                in_today INTEGER NOT NULL DEFAULT 0,
                today_date TEXT NOT NULL DEFAULT '',
                today_sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE habit_check_ins (
                id TEXT PRIMARY KEY NOT NULL,
                todo_id TEXT NOT NULL,
                business_date TEXT NOT NULL,
                value REAL NOT NULL DEFAULT 1,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE future_countdowns (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                target_date TEXT NOT NULL,
                show_on_timer INTEGER NOT NULL DEFAULT 0,
                completed INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE focus_sessions (
                id TEXT PRIMARY KEY NOT NULL,
                todo_id TEXT,
                todo_title_snapshot TEXT NOT NULL,
                start_at INTEGER NOT NULL,
                end_at INTEGER NOT NULL,
                duration_seconds INTEGER NOT NULL,
                business_date TEXT NOT NULL,
                status TEXT NOT NULL,
                abandon_reason TEXT NOT NULL DEFAULT '',
                reflection TEXT NOT NULL DEFAULT '',
                is_manual INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE clock_on_records (
                id TEXT PRIMARY KEY NOT NULL,
                type TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                business_date TEXT NOT NULL,
                is_early INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE todo_reminders (
                id TEXT PRIMARY KEY NOT NULL,
                todo_id TEXT NOT NULL,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                weekday_mask INTEGER NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE mottos (
                id TEXT PRIMARY KEY NOT NULL,
                content TEXT NOT NULL,
                is_built_in INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_todo_items_collection ON todo_items(collection_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_habit_check_ins_todo_date ON habit_check_ins(todo_id, business_date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_focus_sessions_date ON focus_sessions(business_date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_clock_on_date ON clock_on_records(business_date, type)")
        createPerformanceIndexes(db)
        createV3TablesAndColumns(db)
        createV4Columns(db)
        createV5GuardAndStarTables(db)

        seedBuiltInMottos(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createPerformanceIndexes(db)
        }
        if (oldVersion < 3) {
            createV3TablesAndColumns(db)
        }
        if (oldVersion < 4) {
            createV4Columns(db)
        }
        if (oldVersion < 5) {
            createV5GuardAndStarTables(db)
        }
    }

    private fun createV5GuardAndStarTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_app_rules (
                id TEXT PRIMARY KEY NOT NULL,
                package_name TEXT NOT NULL,
                app_label TEXT NOT NULL,
                daily_max_opens INTEGER NOT NULL DEFAULT 5,
                daily_max_minutes INTEGER NOT NULL DEFAULT 30,
                pending_max_opens INTEGER,
                pending_max_minutes INTEGER,
                pending_effective_date TEXT,
                streak_days INTEGER NOT NULL DEFAULT 0,
                last_settled_date TEXT,
                enabled INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_suggested_apps (
                id TEXT PRIMARY KEY NOT NULL,
                package_name TEXT NOT NULL,
                app_label TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_timed_schedules (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                start_minute INTEGER NOT NULL,
                end_minute INTEGER NOT NULL,
                weekday_mask INTEGER NOT NULL DEFAULT 127,
                enabled INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_website_rules (
                id TEXT PRIMARY KEY NOT NULL,
                domain TEXT NOT NULL,
                daily_max_opens INTEGER NOT NULL DEFAULT 5,
                daily_max_minutes INTEGER NOT NULL DEFAULT 20,
                enabled INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_shield_presets (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                theme_key TEXT NOT NULL DEFAULT 'aurora_night',
                is_selected INTEGER NOT NULL DEFAULT 0,
                is_built_in INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS guard_unlock_logs (
                id TEXT PRIMARY KEY NOT NULL,
                package_name TEXT NOT NULL,
                app_label TEXT NOT NULL,
                action_type TEXT NOT NULL,
                purpose TEXT NOT NULL DEFAULT '',
                grant_minutes INTEGER NOT NULL DEFAULT 0,
                grant_expire_at INTEGER NOT NULL DEFAULT 0,
                is_extra_grant INTEGER NOT NULL DEFAULT 0,
                business_date TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS star_collection_records (
                id TEXT PRIMARY KEY NOT NULL,
                ordinal INTEGER NOT NULL,
                source_type TEXT NOT NULL,
                source_label TEXT NOT NULL,
                constellation_index INTEGER NOT NULL,
                constellation_name TEXT NOT NULL,
                slot_index INTEGER NOT NULL,
                rare_gem_type TEXT,
                business_date TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS star_milestone_state (
                id TEXT PRIMARY KEY NOT NULL,
                current_streak_days INTEGER NOT NULL DEFAULT 0,
                best_streak_days INTEGER NOT NULL DEFAULT 0,
                is_frozen INTEGER NOT NULL DEFAULT 0,
                frozen_date TEXT,
                last_evaluated_date TEXT,
                unlocked_badges_json TEXT NOT NULL DEFAULT '["DAY_0"]',
                unlocked_planets_json TEXT NOT NULL DEFAULT '[]',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS audio_spectrum_cache (
                id TEXT PRIMARY KEY NOT NULL,
                audio_key TEXT NOT NULL,
                source_uri TEXT NOT NULL,
                fps INTEGER NOT NULL DEFAULT 30,
                band_count INTEGER NOT NULL DEFAULT 6,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                spectrum_blob_path TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_guard_rules_pkg ON guard_app_rules(deleted_at, package_name)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_guard_suggested_sort ON guard_suggested_apps(deleted_at, sort_order)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_guard_schedules_deleted ON guard_timed_schedules(deleted_at, enabled)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_guard_unlock_date_pkg ON guard_unlock_logs(deleted_at, business_date, package_name)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_star_records_date ON star_collection_records(deleted_at, business_date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_star_records_ordinal ON star_collection_records(deleted_at, ordinal)")

        // 幂等写入内置拦截盾牌文案预设与里程碑单例行
        var hasShieldPreset = false
        db.rawQuery("SELECT COUNT(*) FROM guard_shield_presets WHERE deleted_at IS NULL", null).use { c ->
            if (c.moveToFirst()) hasShieldPreset = c.getInt(0) > 0
        }
        if (!hasShieldPreset) {
            val now = nowMillis()
            BUILT_IN_SHIELD_PRESETS.forEachIndexed { idx, (title, subtitle, themeKey) ->
                val v = ContentValues().apply {
                    put("id", "shield_builtin_$idx")
                    put("title", title)
                    put("subtitle", subtitle)
                    put("theme_key", themeKey)
                    put("is_selected", if (idx == 0) 1 else 0)
                    put("is_built_in", 1)
                    put("created_at", now + idx)
                    put("updated_at", now + idx)
                }
                db.insertWithOnConflict("guard_shield_presets", null, v, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }

        val now = nowMillis()
        val milestone = ContentValues().apply {
            put("id", "glaze_star_milestone_singleton")
            put("current_streak_days", 0)
            put("best_streak_days", 0)
            put("is_frozen", 0)
            put("unlocked_badges_json", "[\"DAY_0\"]")
            put("unlocked_planets_json", "[]")
            put("created_at", now)
            put("updated_at", now)
        }
        db.insertWithOnConflict("star_milestone_state", null, milestone, SQLiteDatabase.CONFLICT_IGNORE)
    }

    private fun createV4Columns(db: SQLiteDatabase) {
        val existingCols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(todo_items)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(c.getString(nameIdx))
            }
        }
        if ("in_today" !in existingCols) {
            db.execSQL("ALTER TABLE todo_items ADD COLUMN in_today INTEGER NOT NULL DEFAULT 0")
        }
        if ("today_date" !in existingCols) {
            db.execSQL("ALTER TABLE todo_items ADD COLUMN today_date TEXT NOT NULL DEFAULT ''")
        }
        if ("today_sort_order" !in existingCols) {
            db.execSQL("ALTER TABLE todo_items ADD COLUMN today_sort_order INTEGER NOT NULL DEFAULT 0")
        }
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_todo_items_today ON todo_items(deleted_at, in_today, today_sort_order)")
    }

    private fun createV3TablesAndColumns(db: SQLiteDatabase) {
        // 幂等为存量 todo_items 补充 tag_ids_json 列（向后兼容 V2）
        var hasTagColumn = false
        db.rawQuery("PRAGMA table_info(todo_items)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0 && c.getString(nameIdx) == "tag_ids_json") {
                    hasTagColumn = true
                    break
                }
            }
        }
        if (!hasTagColumn) {
            db.execSQL("ALTER TABLE todo_items ADD COLUMN tag_ids_json TEXT NOT NULL DEFAULT '[]'")
        }

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS todo_subtasks (
                id TEXT PRIMARY KEY NOT NULL,
                todo_id TEXT NOT NULL,
                title TEXT NOT NULL,
                completed INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS todo_tags (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                color_argb INTEGER NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_subtasks_todo_deleted ON todo_subtasks(todo_id, deleted_at, sort_order)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tags_deleted_sort ON todo_tags(deleted_at, sort_order)")
    }

    private fun createPerformanceIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_todo_items_deleted_sort ON todo_items(deleted_at, pinned, sort_order)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_focus_sessions_deleted_start ON focus_sessions(deleted_at, start_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reminders_todo ON todo_reminders(todo_id, deleted_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_habit_check_ins_deleted ON habit_check_ins(deleted_at, todo_id, business_date)")
    }

    private fun seedBuiltInMottos(db: SQLiteDatabase) {
        val now = nowMillis()
        BUILT_IN_MOTTOS.forEachIndexed { idx, text ->
            val values = ContentValues().apply {
                put("id", newId())
                put("content", text)
                put("is_built_in", 1)
                put("created_at", now + idx)
                put("updated_at", now + idx)
            }
            db.insert("mottos", null, values)
        }
    }

    companion object {
        const val DB_NAME = "glaze.db"
        const val DB_VERSION = 5

        val BUILT_IN_SHIELD_PRESETS = listOf(
            Triple("这一次打开，是你真正想要的吗？", "深呼吸，把注意力留给当下更重要的事。", "aurora_night"),
            Triple("先停顿五秒钟", "如果只是无意识划过，不如退回桌面点亮一颗星。", "deep_space"),
            Triple("未来的你会感谢此刻的克制", "每一份不被刷走的时间，都在替你攒下星光。", "nebula_calm"),
            Triple("只看真正需要的内容", "确认有明确目的后，再申请临时使用。", "frost_glass"),
        )

        val BUILT_IN_MOTTOS = listOf(
            "千里之行，始于足下。",
            "专注当下的这一分钟，其余交给时间。",
            "不要因为走得太远，就忘了当初为什么出发。",
            "慢一点没关系，只要一直在向前。",
            "把大目标拆成今天就能完成的一小步。",
            "行动是焦虑最好的解药。",
            "你投入注意力的地方，就是你成长的地方。",
            "完成比完美更重要。",
            "每一次深呼吸，都是重新开始的机会。",
            "保持节奏，长期主义自有回响。",
            "静下心来，效率自然会来。",
            "今天的自律，是明天自由的底气。",
            "不必事事满分，但求件件有回应。",
            "少一点同时进行，多一点逐个击破。",
            "时间会奖励每一个认真生活的人。",
            "先开始五分钟，阻力往往只存在于想象中。",
            "好的习惯像复利，前期缓慢，后期惊人。",
            "休息也是推进工作的一部分。",
            "别和昨天的懒惰纠缠，从现在重新计时。",
            "秩序感能带来意想不到的松弛感。",
            "写下来，心就不乱了。",
            "一次只做好一件事，就是最快的捷径。",
            "种一棵树最好的时间是十年前，其次是现在。",
            "允许偶尔停下来，但别忘了回到轨道。",
            "真正的清晰，来自于行动后的反馈。",
            "愿你拥有不被打扰的宁静时光。",
            "琐碎也能被温柔地安排妥当。",
            "专注力是你最稀缺、也最珍贵的资源。",
            "每天进步百分之一，一年之后便是全新的自己。",
            "把今天过好，就已经赢了大多数人。",
        )
    }
}
