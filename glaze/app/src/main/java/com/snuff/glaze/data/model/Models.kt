package com.snuff.glaze.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

fun nowMillis(): Long = System.currentTimeMillis()

/**
 * 零异常快速解析 `yyyy-MM-dd` 格式日期，避免在列表/统计循环中频繁调用 `runCatching { LocalDate.parse(...) }`。
 */
fun parseIsoDateOrNull(raw: String): LocalDate? {
    if (raw.length != 10 || raw[4] != '-' || raw[7] != '-') return null
    fun digits(start: Int, count: Int): Int {
        var acc = 0
        for (i in start until start + count) {
            val ch = raw[i]
            if (ch < '0' || ch > '9') return -1
            acc = acc * 10 + (ch - '0')
        }
        return acc
    }
    val year = digits(0, 4)
    val month = digits(5, 2)
    val day = digits(8, 2)
    if (year < 1 || month !in 1..12 || day !in 1..31) return null
    return try {
        LocalDate.of(year, month, day)
    } catch (_: Exception) {
        null
    }
}

@Serializable
enum class TodoType(val label: String) {
    NORMAL("普通"),
    GOAL("目标"),
    HABIT("习惯"),
}

@Serializable
enum class TimerMode(val label: String) {
    COUNTDOWN("倒计时"),
    COUNTUP("正计时"),
    NO_TIMER("不计时"),
}

@Serializable
enum class GoalUnitType(val label: String) {
    MINUTES("分钟"),
    HOURS("小时"),
    TIMES("次"),
    CUSTOM("自定义"),
}

@Serializable
enum class HabitPeriod(val label: String) {
    DAILY("每天"),
    WEEKLY("每周"),
    MONTHLY("每月"),
}

@Serializable
enum class FocusStatus(val label: String) {
    COMPLETED("已完成"),
    EARLY_COMPLETED("提前完成"),
    ABANDONED("中途放弃"),
}

@Serializable
enum class ClockOnType(val label: String) {
    WAKE_UP("起床"),
    SLEEP("睡眠"),
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

@Serializable
enum class AppMaterialLevel(val label: String, val desc: String) {
    SOFT("柔光", "完整折射与方向光，层次通透"),
    LIQUID("液态", "清透位移折射，低模糊高灵动"),
    FROSTED("磨砂", "关闭折射边光，保留柔和磨砂"),
    NONE("纯色", "关闭全部玻璃效果，省电流畅"),
}

/** 桌面小组件通透材质风格。 */
@Serializable
enum class WidgetTransparencyStyle(val label: String, val desc: String) {
    GLASS("通透玻璃", "高透轻琉璃质感，融入桌面壁纸"),
    FROSTED("轻柔磨砂", "柔和半透明底色，平衡通透与清晰"),
    SOLID("纯净卡片", "不透明纯色卡片，文字对比度最高"),
}

@Serializable
enum class ClockStyle(val label: String) {
    MODERN("柔光光环"),
    FLIP("液态翻页"),
    DIAL("琉璃表盘"),
    DIGITAL("烟熏辉光"),
    ORBIT("星轨日晷"),
    TYPO("海报大字"),
    CAPSULE("液态胶囊"),
    STACKED("双行堆叠"),
    DOT_MATRIX("点阵像素"),
    GLASS_PILL("分体晶块"),
    CUSTOM("自由 DIY"),
    ;

    companion object {
        val presets: List<ClockStyle> = entries.filter { it != CUSTOM }
    }
}

/** 自由 DIY 时钟 — 底层玻璃容器模块。 */
@Serializable
enum class ClockFrameModule(val label: String) {
    NONE("无底托"),
    GLASS_CIRCLE("玻璃圆盘"),
    GLASS_CARD("玻璃方卡"),
    GLASS_CAPSULE("液态胶囊"),
    SPLIT_TILES("分体晶块"),
    SMOKED_PANEL("烟熏暗玻"),
}

/** 自由 DIY 时钟 — 数字排版模块。 */
@Serializable
enum class ClockLayoutModule(val label: String) {
    INLINE("经典横排"),
    STACKED("双行堆叠"),
    HERO_SEC("巨分小秒"),
    FLIP_CARDS("翻页双卡"),
    DOT_MATRIX("点阵像素"),
    SEVEN_SEG("辉光七段"),
}

/** 自由 DIY 时钟 — 进度指示模块。 */
@Serializable
enum class ClockProgressModule(val label: String) {
    NONE("纯净无环"),
    HALO_RING("柔光圆环"),
    ORBIT_STAR("双轨星环"),
    DIAL_TICKS("精密表圈"),
    FLUID_FILL("液态水位"),
    SLIM_BAR("底部流光"),
}

/** 自由 DIY 时钟 — 字体气质模块。 */
@Serializable
enum class ClockFontModule(val label: String) {
    MODERN_SANS("现代无衬"),
    LIGHT_ELEGANT("纤细优雅"),
    MONO_TECH("精密等宽"),
    EDITORIAL_SERIF("杂志衬线"),
    BOLD_POSTER("海报重黑"),
}

/** 自由 DIY 时钟 — 色彩光泽模块。 */
@Serializable
enum class ClockColorModule(val label: String) {
    AUTO_INK("通透墨色"),
    ACCENT_GRADIENT("主题流光"),
    DUOTONE("分墨秒彩"),
    GLASS_FROST("冰晶透白"),
    NEON_GLOW("霓虹辉光"),
}

/** 自由 DIY 时钟完整组合配置（6 大模块维度 + 比例与辅助显示）。 */
@Immutable
@Serializable
data class ClockDiyConfig(
    val frame: ClockFrameModule = ClockFrameModule.GLASS_CIRCLE,
    val layout: ClockLayoutModule = ClockLayoutModule.INLINE,
    val progress: ClockProgressModule = ClockProgressModule.HALO_RING,
    val font: ClockFontModule = ClockFontModule.MONO_TECH,
    val color: ClockColorModule = ClockColorModule.AUTO_INK,
    val scale: Float = 1.0f,
    val showPercent: Boolean = true,
    val colonPulse: Boolean = true,
) {
    companion object {
        /** 将精选预设映射为最接近的 DIY 积木组合，便于在预设基础上二次微调。 */
        fun fromPreset(style: ClockStyle): ClockDiyConfig = when (style) {
            ClockStyle.MODERN -> ClockDiyConfig(
                frame = ClockFrameModule.GLASS_CIRCLE,
                layout = ClockLayoutModule.INLINE,
                progress = ClockProgressModule.HALO_RING,
                font = ClockFontModule.MONO_TECH,
                color = ClockColorModule.AUTO_INK,
                showPercent = true,
            )
            ClockStyle.FLIP -> ClockDiyConfig(
                frame = ClockFrameModule.NONE,
                layout = ClockLayoutModule.FLIP_CARDS,
                progress = ClockProgressModule.SLIM_BAR,
                font = ClockFontModule.MODERN_SANS,
                color = ClockColorModule.AUTO_INK,
                showPercent = false,
            )
            ClockStyle.DIAL -> ClockDiyConfig(
                frame = ClockFrameModule.GLASS_CIRCLE,
                layout = ClockLayoutModule.INLINE,
                progress = ClockProgressModule.DIAL_TICKS,
                font = ClockFontModule.LIGHT_ELEGANT,
                color = ClockColorModule.DUOTONE,
                showPercent = false,
            )
            ClockStyle.DIGITAL -> ClockDiyConfig(
                frame = ClockFrameModule.SMOKED_PANEL,
                layout = ClockLayoutModule.SEVEN_SEG,
                progress = ClockProgressModule.NONE,
                font = ClockFontModule.MONO_TECH,
                color = ClockColorModule.NEON_GLOW,
                showPercent = false,
            )
            ClockStyle.ORBIT -> ClockDiyConfig(
                frame = ClockFrameModule.GLASS_CIRCLE,
                layout = ClockLayoutModule.INLINE,
                progress = ClockProgressModule.ORBIT_STAR,
                font = ClockFontModule.LIGHT_ELEGANT,
                color = ClockColorModule.AUTO_INK,
                showPercent = true,
            )
            ClockStyle.TYPO -> ClockDiyConfig(
                frame = ClockFrameModule.NONE,
                layout = ClockLayoutModule.HERO_SEC,
                progress = ClockProgressModule.SLIM_BAR,
                font = ClockFontModule.BOLD_POSTER,
                color = ClockColorModule.DUOTONE,
                showPercent = false,
            )
            ClockStyle.CAPSULE -> ClockDiyConfig(
                frame = ClockFrameModule.GLASS_CAPSULE,
                layout = ClockLayoutModule.INLINE,
                progress = ClockProgressModule.FLUID_FILL,
                font = ClockFontModule.MODERN_SANS,
                color = ClockColorModule.AUTO_INK,
                showPercent = true,
            )
            ClockStyle.STACKED -> ClockDiyConfig(
                frame = ClockFrameModule.GLASS_CARD,
                layout = ClockLayoutModule.STACKED,
                progress = ClockProgressModule.SLIM_BAR,
                font = ClockFontModule.EDITORIAL_SERIF,
                color = ClockColorModule.ACCENT_GRADIENT,
                showPercent = true,
            )
            ClockStyle.DOT_MATRIX -> ClockDiyConfig(
                frame = ClockFrameModule.SMOKED_PANEL,
                layout = ClockLayoutModule.DOT_MATRIX,
                progress = ClockProgressModule.SLIM_BAR,
                font = ClockFontModule.MONO_TECH,
                color = ClockColorModule.NEON_GLOW,
                showPercent = false,
            )
            ClockStyle.GLASS_PILL -> ClockDiyConfig(
                frame = ClockFrameModule.SPLIT_TILES,
                layout = ClockLayoutModule.INLINE,
                progress = ClockProgressModule.SLIM_BAR,
                font = ClockFontModule.MODERN_SANS,
                color = ClockColorModule.AUTO_INK,
                showPercent = true,
            )
            ClockStyle.CUSTOM -> ClockDiyConfig()
        }

        /** 生成一组和谐有审美的随机 DIY 灵感组合（避免冲突搭配）。 */
        fun random(): ClockDiyConfig {
            val frame = ClockFrameModule.entries.random()
            val layouts = when (frame) {
                ClockFrameModule.SPLIT_TILES -> listOf(ClockLayoutModule.INLINE)
                ClockFrameModule.GLASS_CIRCLE -> listOf(
                    ClockLayoutModule.INLINE,
                    ClockLayoutModule.STACKED,
                    ClockLayoutModule.HERO_SEC,
                )
                ClockFrameModule.SMOKED_PANEL -> listOf(
                    ClockLayoutModule.SEVEN_SEG,
                    ClockLayoutModule.DOT_MATRIX,
                    ClockLayoutModule.INLINE,
                )
                else -> ClockLayoutModule.entries
            }
            val layout = layouts.random()
            val progresses = when {
                frame == ClockFrameModule.GLASS_CIRCLE -> listOf(
                    ClockProgressModule.HALO_RING,
                    ClockProgressModule.ORBIT_STAR,
                    ClockProgressModule.DIAL_TICKS,
                    ClockProgressModule.FLUID_FILL,
                )
                frame == ClockFrameModule.GLASS_CAPSULE -> listOf(
                    ClockProgressModule.FLUID_FILL,
                    ClockProgressModule.SLIM_BAR,
                    ClockProgressModule.NONE,
                )
                frame == ClockFrameModule.SPLIT_TILES -> listOf(
                    ClockProgressModule.SLIM_BAR,
                    ClockProgressModule.NONE,
                )
                else -> ClockProgressModule.entries
            }
            val colorPool = if (frame == ClockFrameModule.SMOKED_PANEL) {
                listOf(ClockColorModule.NEON_GLOW, ClockColorModule.GLASS_FROST, ClockColorModule.ACCENT_GRADIENT)
            } else {
                ClockColorModule.entries
            }
            return ClockDiyConfig(
                frame = frame,
                layout = layout,
                progress = progresses.random(),
                font = ClockFontModule.entries.random(),
                color = colorPool.random(),
                scale = listOf(0.95f, 1.0f, 1.05f, 1.1f).random(),
                showPercent = listOf(true, false).random(),
                colonPulse = true,
            )
        }
    }
}

/** 待办集（支持顺序连续执行与展开状态记忆）。 */
@Immutable
@Serializable
data class TodoCollection(
    val id: String = newId(),
    val name: String,
    val colorArgb: Long = 0xFF3482FF,
    val sequentialExecution: Boolean = false,
    val expanded: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 待办项（统一覆盖普通待办、目标与习惯）。 */
@Immutable
@Serializable
data class TodoItem(
    val id: String = newId(),
    val title: String,
    val note: String = "",
    val type: TodoType = TodoType.NORMAL,
    val timerMode: TimerMode = TimerMode.COUNTDOWN,
    val durationMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cycleCount: Int = 1,
    val collectionId: String? = null,
    val pinned: Boolean = false,
    val completed: Boolean = false,
    val completedDate: String? = null, // yyyy-MM-dd
    val hideNextDay: Boolean = false,
    val sortOrder: Int = 0,
    // 目标字段
    val goalTarget: Double = 0.0,
    val goalProgress: Double = 0.0,
    val goalUnitType: GoalUnitType = GoalUnitType.MINUTES,
    val goalCustomUnit: String = "",
    val goalDeadlineDate: String? = null, // yyyy-MM-dd
    // 习惯字段
    val habitPeriod: HabitPeriod = HabitPeriod.DAILY,
    val habitTargetValue: Int = 1,
    val habitUnitType: GoalUnitType = GoalUnitType.TIMES,
    val habitCustomUnit: String = "",
    // 轻量标签引用（V3，默认空列表 100% 兼容 V2 旧快照）
    val tagIds: List<String> = emptyList(),
    // 今日聚焦字段（V4，默认空值 100% 兼容 V3 旧快照）
    val inToday: Boolean = false,
    val todayDate: String = "", // yyyy-MM-dd
    val todaySortOrder: Int = 0,
    // 同步基础字段
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
) {
    /**
     * 判断当前待办在 [todayStr] 是否应展示于「今天 / 聚焦」清单。
     * - [carryOver] 为 true：未完成项自动跨天顺延；已完成项仅在完成日或加入日为当天时保留展示。
     * - [carryOver] 为 false：仅展示 `todayDate == todayStr` 的项，不破坏历史字段以便无损恢复。
     */
    fun isEffectiveInToday(todayStr: String, carryOver: Boolean): Boolean {
        if (!inToday) return false
        return if (carryOver) {
            !completed || completedDate == todayStr || todayDate == todayStr
        } else {
            todayDate == todayStr
        }
    }

    fun displayUnit(): String = when (type) {
        TodoType.GOAL -> if (goalUnitType == GoalUnitType.CUSTOM && goalCustomUnit.isNotBlank()) {
            goalCustomUnit
        } else {
            goalUnitType.label
        }
        TodoType.HABIT -> if (habitUnitType == GoalUnitType.CUSTOM && habitCustomUnit.isNotBlank()) {
            habitCustomUnit
        } else {
            habitUnitType.label
        }
        TodoType.NORMAL -> "分钟"
    }

    fun goalRatio(): Float {
        if (type != TodoType.GOAL || goalTarget <= 0.0) return 0f
        return (goalProgress / goalTarget).toFloat().coerceIn(0f, 1f)
    }
}

/** 习惯打卡记录。 */
@Immutable
@Serializable
data class HabitCheckIn(
    val id: String = newId(),
    val todoId: String,
    val businessDate: String, // yyyy-MM-dd
    val value: Double = 1.0,
    val note: String = "",
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 未来倒计时（重要日子）。 */
@Immutable
@Serializable
data class FutureCountdown(
    val id: String = newId(),
    val title: String,
    val description: String = "",
    val targetDate: String, // yyyy-MM-dd
    val showOnTimer: Boolean = false,
    val completed: Boolean = false,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 专注记录（M2/M3 核心表，M1 已建好支持待办合并与统计预览）。 */
@Immutable
@Serializable
data class FocusSession(
    val id: String = newId(),
    val todoId: String?,
    val todoTitleSnapshot: String,
    val startAt: Long,
    val endAt: Long,
    val durationSeconds: Int,
    val businessDate: String, // yyyy-MM-dd
    val status: FocusStatus = FocusStatus.COMPLETED,
    val abandonReason: String = "",
    val reflection: String = "",
    val isManual: Boolean = false,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 起床 / 睡眠打卡记录。 */
@Immutable
@Serializable
data class ClockOnRecord(
    val id: String = newId(),
    val type: ClockOnType,
    val timestamp: Long,
    val businessDate: String, // yyyy-MM-dd
    val isEarly: Boolean,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 待办定时提醒（M2 接 AlarmManager，M1 已建好表）。 */
@Immutable
@Serializable
data class TodoReminder(
    val id: String = newId(),
    val todoId: String,
    val hour: Int,
    val minute: Int,
    val weekdayMask: Int = 0b1111111, // bit0=周一 ... bit6=周日
    val enabled: Boolean = true,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 格言。 */
@Immutable
@Serializable
data class MottoItem(
    val id: String = newId(),
    val content: String,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 待办子步骤（Checklist，V3-M1 新增，沿用同步基础字段）。 */
@Immutable
@Serializable
data class TodoSubtask(
    val id: String = newId(),
    val todoId: String,
    val title: String,
    val completed: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 轻量标签定义（V3-M1 新增，沿用同步基础字段）。 */
@Immutable
@Serializable
data class TodoTag(
    val id: String = newId(),
    val name: String,
    val colorArgb: Long = 0xFF3482FF,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 待办卡片快捷手势模式。 */
@Serializable
enum class TodoGestureMode(val label: String) {
    SWIPE("滑动快捷操作"),
    LONG_PRESS("长按快捷菜单"),
    OFF("关闭"),
}

/** 待办卡片滑动动作。 */
@Serializable
enum class TodoSwipeAction(val label: String) {
    NONE("无动作"),
    ACTION_MENU("展开操作按钮栏"),
    COMPLETE("完成 / 打卡"),
    START_FOCUS("开始专注"),
    PIN("置顶 / 取消置顶"),
    TOGGLE_TODAY("加入 / 移出今天"),
    EDIT("编辑待办"),
    DELETE("删除待办"),
}

/** 进入待办 Tab 时的默认顶部分段落点（V4-M3）。 */
@Serializable
enum class TodoDefaultSegment(val label: String) {
    TODAY("今天"),
    ALL("待办"),
}

/** 顶层主导航 Tab（TODO 与 ME 为核心必留页；0.5 版升级为 5 Tab，时间轴并入统计分段）。 */
@Serializable(with = GlazeMainTabSerializer::class)
enum class GlazeMainTab(val label: String, val required: Boolean) {
    TODO("待办", true),
    GUARD("守护", false),
    STAR("星空", false),
    STATS("统计", false),
    ME("我的", true),
}

/** 兼容旧版备份/云同步中的 "TIMELINE" 及未知值，统一安全映射到 STATS。 */
object GlazeMainTabSerializer : KSerializer<GlazeMainTab> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("GlazeMainTab", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: GlazeMainTab) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): GlazeMainTab {
        val raw = decoder.decodeString()
        if (raw == "TIMELINE") return GlazeMainTab.STATS
        return GlazeMainTab.entries.firstOrNull { it.name == raw } ?: GlazeMainTab.STATS
    }
}

/** 统计页可独立排序/显隐的图表模块。 */
@Serializable
enum class StatsModuleId(val label: String, val summary: String) {
    OVERVIEW("专注总览", "今日/累计专注、活跃天数与日均"),
    COMPARE("节奏对比", "本周与上周专注节奏环比"),
    HEATMAP("月度热力图", "连续专注天数与按月热力网格"),
    HOURLY("时段分析", "24 小时专注高峰分布"),
    RANKING("专注排行", "待办与待办集时长排行及下钻"),
    DONUT("时间分布", "日/周/月/全量环形占比图"),
    TREND("专注趋势", "7 天 / 30 天专注时长曲线"),
    ABANDON("打断原因分布", "中途放弃原因频次统计"),
    SLEEP_WAKE("作息趋势", "近 14 天起床与睡眠打卡曲线"),
    WEEK_BAR("本周节奏", "周一至周日柱状概览与周纵览入口"),
}

/** 待办卡片显示密度。 */
@Serializable
enum class TodoCardDensity(val label: String, val summary: String) {
    COMPACT("紧凑", "更小边距与间距，一屏显示更多待办"),
    STANDARD("标准", "平衡信息量与视觉呼吸感"),
    COMFORTABLE("宽松", "更大留白与触控区，阅读更舒展"),
}

/** 专注计时页时钟区域单击/双击手势动作。 */
@Serializable
enum class TimerGestureAction(val label: String) {
    NONE("无动作"),
    TOGGLE_PAUSE("暂停 / 继续专注"),
    ENTER_IMMERSE("立即进入全黑沉浸"),
    CYCLE_CLOCK_STYLE("切换时钟风格"),
    TOGGLE_BGM_MUTE("静音 / 恢复白噪音"),
}
