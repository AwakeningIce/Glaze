package com.snuff.glaze.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

fun nowMillis(): Long = System.currentTimeMillis()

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

@Serializable
enum class ClockStyle(val label: String) {
    MODERN("现代数字"),
    FLIP("翻页时钟"),
    DIAL("极简表盘"),
    DIGITAL("电子数码管"),
}

/** 待办集（支持顺序连续执行与展开状态记忆）。 */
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
    // 同步基础字段
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
) {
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
@Serializable
data class MottoItem(
    val id: String = newId(),
    val content: String,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)
