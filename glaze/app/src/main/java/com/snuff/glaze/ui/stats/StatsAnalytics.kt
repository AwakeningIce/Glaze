package com.snuff.glaze.ui.stats

import androidx.compose.runtime.Immutable
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.parseIsoDateOrNull
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** 连续专注连胜与年度活跃汇总。 */
@Immutable
data class StreakSummary(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val yearActiveDays: Int,
    val yearTotalSeconds: Int,
)

/** 年度 52 周热力图网格数据（预计算每格色阶与今日索引，Canvas 绘制期零哈希/字符串分配）。 */
@Immutable
data class YearHeatmapData(
    val weeks: List<List<LocalDate?>>,
    val maxDaySeconds: Int,
    val monthMarkers: List<Pair<Int, String>>,
    val dayLevels: ByteArray = ByteArray(52 * 7) { -1 },
    val todayIndex: Int = -1,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is YearHeatmapData) return false
        return maxDaySeconds == other.maxDaySeconds &&
            todayIndex == other.todayIndex &&
            monthMarkers == other.monthMarkers &&
            weeks == other.weeks &&
            dayLevels.contentEquals(other.dayLevels)
    }

    override fun hashCode(): Int {
        var result = weeks.hashCode()
        result = 31 * result + maxDaySeconds
        result = 31 * result + monthMarkers.hashCode()
        result = 31 * result + dayLevels.contentHashCode()
        result = 31 * result + todayIndex
        return result
    }
}

/** 周 / 月环比对比数据。 */
@Immutable
data class PeriodCompareSummary(
    val periodLabel: String,
    val prevLabel: String,
    val currentSeconds: Int,
    val prevSeconds: Int,
    val currentCount: Int,
    val prevCount: Int,
    val currentActiveDays: Int,
    val prevActiveDays: Int,
    val insightText: String,
)

/** 24 小时高效时段分布数据。 */
@Immutable
data class HourlyDistributionData(
    val hourMinutes: FloatArray,
    val peakHour: Int,
    val peakRangeLabel: String,
    val totalMinutes: Float,
    val bucketRatios: List<Pair<String, Float>>,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HourlyDistributionData) return false
        return peakHour == other.peakHour &&
            peakRangeLabel == other.peakRangeLabel &&
            totalMinutes == other.totalMinutes &&
            bucketRatios == other.bucketRatios &&
            hourMinutes.contentEquals(other.hourMinutes)
    }

    override fun hashCode(): Int {
        var result = hourMinutes.contentHashCode()
        result = 31 * result + peakHour
        result = 31 * result + peakRangeLabel.hashCode()
        result = 31 * result + totalMinutes.hashCode()
        result = 31 * result + bucketRatios.hashCode()
        return result
    }
}

/** 待办 / 待办集深度排行项（附带按时间倒序的完整专注记录供下钻）。 */
@Immutable
data class RankingDrillDownTarget(
    val id: String,
    val title: String,
    val isCollection: Boolean,
    val totalSeconds: Int,
    val completedCount: Int,
    val abandonedCount: Int,
    val avgSeconds: Int,
    val reflectionCount: Int,
    val sessions: List<FocusSession>,
)

fun computeStreakSummary(
    secondsByDate: Map<String, Int>,
    today: LocalDate = LocalDate.now(),
): StreakSummary {
    val activeDates = secondsByDate.entries
        .filter { it.value > 0 }
        .mapNotNull { parseIsoDateOrNull(it.key) }
        .sorted()

    if (activeDates.isEmpty()) {
        return StreakSummary(0, 0, 0, 0)
    }

    val activeSet = activeDates.toSet()
    var cursor = when {
        activeSet.contains(today) -> today
        activeSet.contains(today.minusDays(1)) -> today.minusDays(1)
        else -> null
    }
    var currentStreak = 0
    while (cursor != null && activeSet.contains(cursor)) {
        currentStreak++
        cursor = cursor.minusDays(1)
    }

    var longest = 0
    var run = 0
    var prev: LocalDate? = null
    activeDates.forEach { d ->
        run = if (prev != null && ChronoUnit.DAYS.between(prev, d) == 1L) run + 1 else 1
        if (run > longest) longest = run
        prev = d
    }

    val yearStart = today.minusDays(364)
    var yearActive = 0
    var yearTotal = 0
    activeDates.forEach { d ->
        if (!d.isBefore(yearStart) && !d.isAfter(today)) {
            yearActive++
            yearTotal += secondsByDate[d.toString()] ?: 0
        }
    }

    return StreakSummary(
        currentStreakDays = currentStreak,
        longestStreakDays = longest,
        yearActiveDays = yearActive,
        yearTotalSeconds = yearTotal,
    )
}

fun buildYearHeatmapData(
    secondsByDate: Map<String, Int>,
    today: LocalDate = LocalDate.now(),
): YearHeatmapData {
    val endSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val startMonday = endSunday.minusWeeks(51).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeks = ArrayList<List<LocalDate?>>(52)
    val markers = ArrayList<Pair<Int, String>>()
    var lastMonth = -1
    var maxSec = 0

    for (w in 0 until 52) {
        val weekStart = startMonday.plusWeeks(w.toLong())
        val days = (0..6).map { offset ->
            val d = weekStart.plusDays(offset.toLong())
            if (d.isAfter(today)) {
                null
            } else {
                val sec = secondsByDate[d.toString()] ?: 0
                if (sec > maxSec) maxSec = sec
                d
            }
        }
        val firstValid = days.firstOrNull { it != null }
        if (firstValid != null && firstValid.monthValue != lastMonth) {
            if (firstValid.dayOfMonth <= 10 || markers.isEmpty()) {
                markers.add(w to "${firstValid.monthValue}月")
                lastMonth = firstValid.monthValue
            }
        }
        weeks.add(days)
    }

    val safeMax = maxSec.coerceAtLeast(1)
    val dayLevels = ByteArray(52 * 7) { -1 }
    var todayIdx = -1
    for (w in 0 until weeks.size) {
        val week = weeks[w]
        for (r in 0..6) {
            val d = week[r] ?: continue
            val flat = w * 7 + r
            if (d == today) todayIdx = flat
            val sec = secondsByDate[d.toString()] ?: 0
            dayLevels[flat] = if (sec <= 0) {
                0
            } else {
                val ratio = sec.toFloat() / safeMax.toFloat()
                when {
                    ratio < 0.25f -> 1
                    ratio < 0.50f -> 2
                    ratio < 0.75f -> 3
                    else -> 4
                }
            }
        }
    }

    return YearHeatmapData(
        weeks = weeks,
        maxDaySeconds = safeMax,
        monthMarkers = markers,
        dayLevels = dayLevels,
        todayIndex = todayIdx,
    )
}

fun computePeriodCompare(
    validSessions: List<FocusSession>,
    isMonth: Boolean,
    today: LocalDate = LocalDate.now(),
): PeriodCompareSummary {
    val curStart: LocalDate
    val prevStart: LocalDate
    val prevEnd: LocalDate
    val periodLabel: String
    val prevLabel: String

    if (isMonth) {
        curStart = today.withDayOfMonth(1)
        val prevMonth = today.minusMonths(1)
        prevStart = prevMonth.withDayOfMonth(1)
        prevEnd = prevMonth.withDayOfMonth(prevMonth.lengthOfMonth())
        periodLabel = "本月至今"
        prevLabel = "上月整月"
    } else {
        curStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        prevStart = curStart.minusWeeks(1)
        prevEnd = curStart.minusDays(1)
        periodLabel = "本周至今"
        prevLabel = "上周整周"
    }

    var curSec = 0
    var curCnt = 0
    val curDays = HashSet<String>()
    var prevSec = 0
    var prevCnt = 0
    val prevDays = HashSet<String>()

    validSessions.forEach { s ->
        val d = parseIsoDateOrNull(s.businessDate) ?: return@forEach
        when {
            !d.isBefore(curStart) && !d.isAfter(today) -> {
                curSec += s.durationSeconds
                curCnt++
                curDays.add(s.businessDate)
            }
            !d.isBefore(prevStart) && !d.isAfter(prevEnd) -> {
                prevSec += s.durationSeconds
                prevCnt++
                prevDays.add(s.businessDate)
            }
        }
    }

    val deltaPct = formatDeltaPercent(curSec, prevSec)
    val insight = when {
        curSec == 0 && prevSec == 0 -> "开始一次专注，这里会记录你的节奏变化"
        prevSec == 0 -> "${periodLabel}已开启新记录，保持当下状态"
        curSec > prevSec -> "专注时长较${prevLabel}提升 ${deltaPct.removePrefix("+")}，势头正盛"
        curSec == prevSec -> "与${prevLabel}完全持平，节奏稳定"
        else -> "较${prevLabel}还有追赶空间，稳步积累即可"
    }

    return PeriodCompareSummary(
        periodLabel = periodLabel,
        prevLabel = prevLabel,
        currentSeconds = curSec,
        prevSeconds = prevSec,
        currentCount = curCnt,
        prevCount = prevCnt,
        currentActiveDays = curDays.size,
        prevActiveDays = prevDays.size,
        insightText = insight,
    )
}

fun formatDeltaPercent(current: Int, previous: Int): String {
    if (previous <= 0) {
        return if (current > 0) "新增" else "0%"
    }
    val pct = (((current - previous).toDouble() / previous.toDouble()) * 100.0).roundToInt()
    return when {
        pct > 0 -> "+$pct%"
        pct < 0 -> "$pct%"
        else -> "0%"
    }
}

fun computeHourlyDistribution(
    validSessions: List<FocusSession>,
    rangeDays: Int?,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): HourlyDistributionData {
    val startLimit = rangeDays?.let { today.minusDays((it - 1).toLong()) }
    val buckets = FloatArray(24)

    validSessions.forEach { s ->
        if (startLimit != null) {
            val d = parseIsoDateOrNull(s.businessDate) ?: return@forEach
            if (d.isBefore(startLimit) || d.isAfter(today)) return@forEach
        }
        if (s.endAt <= s.startAt) return@forEach

        var cursor = s.startAt
        val end = s.endAt
        // 按整小时边界精确切分每段跨小时/跨午夜的专注分钟数
        while (cursor < end) {
            val zdt = Instant.ofEpochMilli(cursor).atZone(zone)
            val hour = zdt.hour.coerceIn(0, 23)
            val nextHourStart = zdt.withMinute(0).withSecond(0).withNano(0)
                .plusHours(1)
                .toInstant()
                .toEpochMilli()
            val segEnd = minOf(end, nextHourStart)
            if (segEnd <= cursor) break
            buckets[hour] += (segEnd - cursor) / 60_000f
            cursor = segEnd
        }
    }

    val totalMin = buckets.sum()
    var peakHour = 0
    for (h in 1 until 24) {
        if (buckets[h] > buckets[peakHour]) peakHour = h
    }

    // 连续 2 小时窗口寻找黄金高效时段
    var bestStart = 0
    var bestSum = -1f
    for (h in 0 until 24) {
        val pairSum = buckets[h] + buckets[(h + 1) % 24]
        if (pairSum > bestSum) {
            bestSum = pairSum
            bestStart = h
        }
    }
    val peakRangeLabel = if (totalMin > 0f) {
        "%02d:00–%02d:00".format(bestStart, (bestStart + 2) % 24)
    } else {
        "暂无数据"
    }

    val safeTotal = if (totalMin > 0f) totalMin else 1f
    val night = (0..5).sumOf { buckets[it].toDouble() }.toFloat() / safeTotal
    val morning = (6..11).sumOf { buckets[it].toDouble() }.toFloat() / safeTotal
    val afternoon = (12..17).sumOf { buckets[it].toDouble() }.toFloat() / safeTotal
    val evening = (18..23).sumOf { buckets[it].toDouble() }.toFloat() / safeTotal

    return HourlyDistributionData(
        hourMinutes = buckets,
        peakHour = peakHour,
        peakRangeLabel = peakRangeLabel,
        totalMinutes = totalMin,
        bucketRatios = listOf(
            "凌晨" to night,
            "上午" to morning,
            "下午" to afternoon,
            "晚间" to evening,
        ),
    )
}

fun computeDeepRanking(
    allSessions: List<FocusSession>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    rangeIndex: Int,
    byCollection: Boolean,
    today: LocalDate = LocalDate.now(),
): List<RankingDrillDownTarget> {
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val monthStart = today.withDayOfMonth(1)
    val todoMap = todos.associateBy { it.id }
    val colMap = collections.associateBy { it.id }

    val filtered = allSessions.filter { s ->
        val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
        when (rangeIndex) {
            0 -> !d.isBefore(weekStart) && !d.isAfter(today)
            1 -> !d.isBefore(monthStart) && !d.isAfter(today)
            else -> true
        }
    }

    data class GroupKey(val id: String, val title: String)

    val grouped = filtered.groupBy { s ->
        if (byCollection) {
            val colId = s.todoId?.let { todoMap[it]?.collectionId }
            if (colId != null) {
                GroupKey("col_$colId", colMap[colId]?.name ?: "待办集")
            } else {
                GroupKey("col_none", "独立待办")
            }
        } else {
            val keyId = s.todoId ?: "title_${s.todoTitleSnapshot.ifBlank { "未命名" }}"
            GroupKey(keyId, s.todoTitleSnapshot.ifBlank { "未命名" })
        }
    }

    return grouped.map { (key, list) ->
        val valid = list.filter { it.status != FocusStatus.ABANDONED && it.durationSeconds > 0 }
        val abandoned = list.count { it.status == FocusStatus.ABANDONED }
        val totalSec = valid.sumOf { it.durationSeconds }
        val avgSec = if (valid.isNotEmpty()) totalSec / valid.size else 0
        val reflections = list.count { it.reflection.isNotBlank() }
        RankingDrillDownTarget(
            id = key.id,
            title = key.title,
            isCollection = byCollection,
            totalSeconds = totalSec,
            completedCount = valid.size,
            abandonedCount = abandoned,
            avgSeconds = avgSec,
            reflectionCount = reflections,
            sessions = list.sortedByDescending { it.startAt },
        )
    }.sortedWith(
        compareByDescending<RankingDrillDownTarget> { it.totalSeconds }
            .thenByDescending { it.completedCount },
    )
}
