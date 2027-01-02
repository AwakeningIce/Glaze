package com.snuff.glaze.guard

import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardTimedSchedule
import com.snuff.glaze.data.repository.TodayAppGuardStats
import java.time.LocalDateTime

enum class GuardBlockReason(val label: String) {
    APP_RULE("应用限额提醒"),
    QUOTA_EXCEEDED("今日额度已用完"),
    TIMED_SCHEDULE("处于定时屏蔽时段"),
    FOCUS_SESSION("专注计时进行中"),
}

data class GuardDecision(
    val shouldBlock: Boolean,
    val rule: GuardAppRule? = null,
    val reason: GuardBlockReason = GuardBlockReason.APP_RULE,
    val scheduleName: String? = null,
)

/** 纯函数规则判定引擎（支持跨午夜时段、临时放行窗口、限额超标判定与专注联动）。 */
object GuardRuleEngine {

    fun evaluate(
        packageName: String,
        globalEnabled: Boolean,
        isFocusing: Boolean,
        focusAutoShieldLimited: Boolean = true,
        focusExtraShieldPackages: Set<String> = emptySet(),
        rules: List<GuardAppRule>,
        schedules: List<GuardTimedSchedule>,
        stats: TodayAppGuardStats,
        now: LocalDateTime = LocalDateTime.now(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): GuardDecision {
        // 1. 专注期额外屏蔽名单（无需依赖日常想少用规则）
        if (isFocusing && packageName in focusExtraShieldPackages) {
            if (stats.isTempUnlocked(nowEpochMs)) return GuardDecision(false)
            val matchedRule = rules.firstOrNull { it.packageName == packageName }
            return GuardDecision(
                shouldBlock = true,
                rule = matchedRule ?: GuardAppRule(packageName = packageName, appLabel = packageName),
                reason = GuardBlockReason.FOCUS_SESSION,
            )
        }
        if (!globalEnabled) return GuardDecision(false)
        val rule = rules.firstOrNull { it.enabled && it.packageName == packageName }
            ?: return GuardDecision(false)
        // 当前处于有效临时放行期内则不拦截
        if (stats.isTempUnlocked(nowEpochMs)) {
            return GuardDecision(false, rule = rule)
        }
        // 2. 专注中自动包含想少用列表
        if (isFocusing && focusAutoShieldLimited) {
            return GuardDecision(true, rule = rule, reason = GuardBlockReason.FOCUS_SESSION)
        }
        // 3. 命中定时屏蔽时段
        val activeSchedule = schedules.firstOrNull { it.enabled && isScheduleActive(it, now) }
        if (activeSchedule != null) {
            return GuardDecision(
                shouldBlock = true,
                rule = rule,
                reason = GuardBlockReason.TIMED_SCHEDULE,
                scheduleName = activeSchedule.name,
            )
        }
        // 4. 命中每日次数或时长上限
        val opensExhausted = rule.dailyMaxOpens > 0 && stats.openedCount >= rule.dailyMaxOpens
        val minsExhausted = rule.dailyMaxMinutes > 0 && stats.usedMinutes >= rule.dailyMaxMinutes
        if (opensExhausted || minsExhausted) {
            return GuardDecision(true, rule = rule, reason = GuardBlockReason.QUOTA_EXCEEDED)
        }
        return GuardDecision(true, rule = rule, reason = GuardBlockReason.APP_RULE)
    }

    fun isScheduleActive(schedule: GuardTimedSchedule, now: LocalDateTime): Boolean {
        val dayBit = 1 shl (now.dayOfWeek.value - 1) // 周一=bit0..周日=bit6
        val curMin = now.hour * 60 + now.minute
        return if (schedule.startMinute <= schedule.endMinute) {
            (schedule.weekdayMask and dayBit) != 0 &&
                curMin >= schedule.startMinute && curMin < schedule.endMinute
        } else {
            // 跨午夜时段（如 22:30 - 07:00）
            val prevDayBit = 1 shl ((now.dayOfWeek.value + 5) % 7)
            val inLatePart = (schedule.weekdayMask and dayBit) != 0 && curMin >= schedule.startMinute
            val inEarlyPart = (schedule.weekdayMask and prevDayBit) != 0 && curMin < schedule.endMinute
            inLatePart || inEarlyPart
        }
    }
}
