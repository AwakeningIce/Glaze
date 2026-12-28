package com.snuff.glaze.ui.stats

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.parseIsoDateOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * 统计页完整预计算快照（由 [computeStatsDashboardSnapshot] 在 `Dispatchers.Default` 后台产出）。
 * 主线程组合期零遍历、零分组、零日期解析，直接渲染不可变数据。
 */
@Immutable
data class StatsDashboardSnapshot(
    val isReady: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val secondsByDate: Map<String, Int> = emptyMap(),
    val totalAllSeconds: Int = 0,
    val totalAllCount: Int = 0,
    val todaySeconds: Int = 0,
    val todayCount: Int = 0,
    val activeDaysCount: Int = 0,
    val avgDailySeconds: Int = 0,
    val streakSummary: StreakSummary = StreakSummary(0, 0, 0, 0),
    val yearHeatmapData: YearHeatmapData = YearHeatmapData(emptyList(), 1, emptyList()),
    val periodCompare: PeriodCompareSummary = PeriodCompareSummary("本周至今", "上周整周", 0, 0, 0, 0, 0, 0, "正在计算统计数据..."),
    val hourlyDistribution: HourlyDistributionData = HourlyDistributionData(FloatArray(24), 0, "暂无数据", 0f, emptyList()),
    val rankingItems: List<RankingDrillDownTarget> = emptyList(),
    val donutSlices: List<DonutSlice> = emptyList(),
    val donutTotalSeconds: Int = 0,
    val trendPoints: List<TrendPoint> = emptyList(),
    val abandonReasons: List<ReasonStat> = emptyList(),
    val wakePoints: List<SleepWakePoint> = emptyList(),
    val sleepPoints: List<SleepWakePoint> = emptyList(),
    val weekDaySeconds: List<Int> = List(7) { 0 },
    val todayIndexInWeek: Int = 0,
) {
    companion object {
        val Empty = StatsDashboardSnapshot()
    }
}

/** 统计页查询参数集（用于 `produceState` 键精确触发后台重算）。 */
@Immutable
data class StatsQueryParams(
    val donutRange: Int = 1,
    val groupByCollection: Boolean = false,
    val heatmapMonth: YearMonth = YearMonth.now(),
    val trendRangeDays: Int = 7,
    val compareIsMonth: Boolean = false,
    val hourlyRangeIdx: Int = 1,
    val rankingRangeIdx: Int = 1,
    val rankingByCollection: Boolean = false,
)

/** 在后台线程一次性完成统计页 10 大模块的全部聚合、排序与热力图色阶预计算。 */
suspend fun computeStatsDashboardSnapshot(
    focusSessions: List<FocusSession>,
    clockOnRecords: List<ClockOnRecord>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    params: StatsQueryParams,
    chartPalette: List<Color>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): StatsDashboardSnapshot = withContext(Dispatchers.Default) {
    val todayKey = today.toString()
    val validSessions = focusSessions.filter { it.status != FocusStatus.ABANDONED && it.durationSeconds > 0 }
    val secondsByDate = HashMap<String, Int>()
    var totalAllSeconds = 0
    var todayCount = 0

    for (s in validSessions) {
        totalAllSeconds += s.durationSeconds
        secondsByDate[s.businessDate] = (secondsByDate[s.businessDate] ?: 0) + s.durationSeconds
        if (s.businessDate == todayKey) todayCount++
    }

    val totalAllCount = validSessions.size
    val todaySeconds = secondsByDate[todayKey] ?: 0
    val activeDaysCount = secondsByDate.count { it.value > 0 }
    val avgDailySeconds = if (activeDaysCount > 0) totalAllSeconds / activeDaysCount else 0

    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val monthStart = today.withDayOfMonth(1)

    val donutFiltered = validSessions.filter { s ->
        val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
        when (params.donutRange) {
            0 -> d == today
            1 -> !d.isBefore(weekStart) && !d.isAfter(today)
            2 -> !d.isBefore(monthStart) && !d.isAfter(today)
            else -> true
        }
    }
    val donutTotalSeconds = donutFiltered.sumOf { it.durationSeconds }
    val todoMap = todos.associateBy { it.id }
    val collectionMap = collections.associateBy { it.id }
    val donutGrouped = donutFiltered.groupBy { s ->
        if (params.groupByCollection) {
            val colId = s.todoId?.let { todoMap[it]?.collectionId }
            colId?.let { collectionMap[it]?.name } ?: "独立待办"
        } else {
            s.todoTitleSnapshot.ifBlank { "未命名" }
        }
    }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        .entries
        .sortedByDescending { it.value }

    val safePalette = chartPalette.ifEmpty { listOf(Color(0xFF3482FF)) }
    val topSlices = donutGrouped.take(6).mapIndexed { idx, (label, sec) ->
        DonutSlice(label = label, seconds = sec, color = safePalette[idx % safePalette.size])
    }
    val restSec = donutGrouped.drop(6).sumOf { it.value }
    val donutSlices = if (restSec > 0) {
        topSlices + DonutSlice("其他", restSec, safePalette.last())
    } else {
        topSlices
    }

    val trendDays = if (params.trendRangeDays == 30) 30 else 7
    val trendPoints = (trendDays - 1 downTo 0).map { offset ->
        val d = today.minusDays(offset.toLong())
        val label = if (trendDays == 7) "${d.monthValue}/${d.dayOfMonth}" else "${d.dayOfMonth}"
        TrendPoint(label = label, valueSeconds = secondsByDate[d.toString()] ?: 0)
    }

    val abandonReasons = focusSessions.filter { s ->
        if (s.status != FocusStatus.ABANDONED) return@filter false
        val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
        when (params.donutRange) {
            0 -> d == today
            1 -> !d.isBefore(weekStart) && !d.isAfter(today)
            2 -> !d.isBefore(monthStart) && !d.isAfter(today)
            else -> true
        }
    }.groupBy { it.abandonReason.ifBlank { "未填写原因" } }
        .map { (reason, list) -> ReasonStat(reason, list.size) }
        .sortedByDescending { it.count }

    val last14Days = (13 downTo 0).map { today.minusDays(it.toLong()) }
    val wakeByDate = HashMap<String, ClockOnRecord>()
    val sleepByDate = HashMap<String, ClockOnRecord>()
    for (r in clockOnRecords) {
        if (r.type == ClockOnType.WAKE_UP) wakeByDate[r.businessDate] = r
        else sleepByDate[r.businessDate] = r
    }
    val wakePoints = last14Days.map { d ->
        val r = wakeByDate[d.toString()]
        val min = r?.let {
            val zdt = Instant.ofEpochMilli(it.timestamp).atZone(zone)
            zdt.hour * 60 + zdt.minute
        }
        SleepWakePoint(date = d, minutesOfDay = min, isEarly = r?.isEarly ?: false)
    }
    val sleepPoints = last14Days.map { d ->
        val r = sleepByDate[d.toString()]
        val min = r?.let {
            val zdt = Instant.ofEpochMilli(it.timestamp).atZone(zone)
            val raw = zdt.hour * 60 + zdt.minute
            if (raw < 6 * 60) raw + 24 * 60 else raw
        }
        SleepWakePoint(date = d, minutesOfDay = min, isEarly = r?.isEarly ?: false)
    }

    val weekDaySeconds = (0..6).map { offset ->
        secondsByDate[weekStart.plusDays(offset.toLong()).toString()] ?: 0
    }
    val todayIndexInWeek = (today.dayOfWeek.value - 1).coerceIn(0, 6)

    val hourlyRangeDays = when (params.hourlyRangeIdx) {
        0 -> 7
        1 -> 30
        else -> null
    }

    val streakSummary = computeStreakSummary(secondsByDate, today)
    val yearHeatmapData = buildYearHeatmapData(secondsByDate, today)
    val periodCompare = computePeriodCompare(validSessions, params.compareIsMonth, today)
    val hourlyDistribution = computeHourlyDistribution(validSessions, hourlyRangeDays, today, zone)
    val rankingItems = computeDeepRanking(
        allSessions = focusSessions,
        todos = todos,
        collections = collections,
        rangeIndex = params.rankingRangeIdx,
        byCollection = params.rankingByCollection,
        today = today,
    )

    StatsDashboardSnapshot(
        isReady = true,
        today = today,
        secondsByDate = secondsByDate,
        totalAllSeconds = totalAllSeconds,
        totalAllCount = totalAllCount,
        todaySeconds = todaySeconds,
        todayCount = todayCount,
        activeDaysCount = activeDaysCount,
        avgDailySeconds = avgDailySeconds,
        streakSummary = streakSummary,
        yearHeatmapData = yearHeatmapData,
        periodCompare = periodCompare,
        hourlyDistribution = hourlyDistribution,
        rankingItems = rankingItems,
        donutSlices = donutSlices,
        donutTotalSeconds = donutTotalSeconds,
        trendPoints = trendPoints,
        abandonReasons = abandonReasons,
        wakePoints = wakePoints,
        sleepPoints = sleepPoints,
        weekDaySeconds = weekDaySeconds,
        todayIndexInWeek = todayIndexInWeek,
    )
}
