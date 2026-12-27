package com.snuff.glaze.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.parseIsoDateOrNull
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timeline.formatDurationShort
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Tab 3 主体：7 项图表（全 G2 圆角、语义嵌套底色与弹簧滚动触感）。 */
@Composable
fun StatsMainTab(
    focusSessions: List<FocusSession>,
    clockOnRecords: List<ClockOnRecord>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    onChangeTrendRange: (Int) -> Unit,
    onToggleTrendCurved: (Boolean) -> Unit,
    onToggleStatsUnitHours: (Boolean) -> Unit,
    onOpenClockOnBackfill: (ClockOnType) -> Unit,
    onJumpWeekOverview: () -> Unit,
    onOpenRankingDrillDown: (RankingDrillDownTarget) -> Unit = {},
    isWide: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = LocalDate.now()
    val todayKey = today.toString()
    val zone = ZoneId.systemDefault()

    var donutRange by remember { mutableIntStateOf(1) }
    var groupByCollection by remember { mutableStateOf(false) }
    var heatmapMonth by remember { mutableStateOf(YearMonth.from(today)) }

    val validSessions = remember(focusSessions) {
        focusSessions.filter { it.status != FocusStatus.ABANDONED && it.durationSeconds > 0 }
    }
    val secondsByDate = remember(validSessions) {
        validSessions.groupBy { it.businessDate }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
    }

    val totalAllSeconds = remember(validSessions) { validSessions.sumOf { it.durationSeconds } }
    val totalAllCount = validSessions.size
    val todaySeconds = secondsByDate[todayKey] ?: 0
    val todayCount = remember(validSessions, todayKey) { validSessions.count { it.businessDate == todayKey } }
    val activeDaysCount = remember(secondsByDate) { secondsByDate.count { it.value > 0 } }
    val avgDailySeconds = if (activeDaysCount > 0) totalAllSeconds / activeDaysCount else 0

    val weekStart = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val monthStart = remember(today) { today.withDayOfMonth(1) }
    val donutFiltered = remember(validSessions, donutRange, today, weekStart, monthStart) {
        validSessions.filter { s ->
            val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
            when (donutRange) {
                0 -> d == today
                1 -> !d.isBefore(weekStart) && !d.isAfter(today)
                2 -> !d.isBefore(monthStart) && !d.isAfter(today)
                else -> true
            }
        }
    }
    val donutTotalSeconds = remember(donutFiltered) { donutFiltered.sumOf { it.durationSeconds } }
    val todoMap = remember(todos) { todos.associateBy { it.id } }
    val collectionMap = remember(collections) { collections.associateBy { it.id } }
    val donutSlices = remember(donutFiltered, groupByCollection, todoMap, collectionMap, semantics.chartPalette) {
        val grouped = donutFiltered.groupBy { s ->
            if (groupByCollection) {
                val colId = s.todoId?.let { todoMap[it]?.collectionId }
                colId?.let { collectionMap[it]?.name } ?: "独立待办"
            } else {
                s.todoTitleSnapshot.ifBlank { "未命名" }
            }
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
            .entries
            .sortedByDescending { it.value }

        val top = grouped.take(6).mapIndexed { idx, (label, sec) ->
            DonutSlice(label = label, seconds = sec, color = semantics.chartPalette[idx % semantics.chartPalette.size])
        }
        val restSec = grouped.drop(6).sumOf { it.value }
        if (restSec > 0) top + DonutSlice("其他", restSec, semantics.chartPalette.last()) else top
    }

    val trendRangeDays = if (settings.statsTrendRangeDays == 30) 30 else 7
    val trendPoints = remember(secondsByDate, trendRangeDays, today) {
        (trendRangeDays - 1 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val label = if (trendRangeDays == 7) "${d.monthValue}/${d.dayOfMonth}" else "${d.dayOfMonth}"
            TrendPoint(label = label, valueSeconds = secondsByDate[d.toString()] ?: 0)
        }
    }

    val abandonReasons = remember(focusSessions, donutRange, today, weekStart, monthStart) {
        focusSessions.filter { s ->
            if (s.status != FocusStatus.ABANDONED) return@filter false
            val d = parseIsoDateOrNull(s.businessDate) ?: return@filter false
            when (donutRange) {
                0 -> d == today
                1 -> !d.isBefore(weekStart) && !d.isAfter(today)
                2 -> !d.isBefore(monthStart) && !d.isAfter(today)
                else -> true
            }
        }.groupBy { it.abandonReason.ifBlank { "未填写原因" } }
            .map { (reason, list) -> ReasonStat(reason, list.size) }
            .sortedByDescending { it.count }
    }

    val last14Days = remember(today) { (13 downTo 0).map { today.minusDays(it.toLong()) } }
    val wakePoints = remember(clockOnRecords, last14Days, zone) {
        val byDate = clockOnRecords.filter { it.type == ClockOnType.WAKE_UP }.associateBy { it.businessDate }
        last14Days.map { d ->
            val r = byDate[d.toString()]
            val min = r?.let {
                val zdt = Instant.ofEpochMilli(it.timestamp).atZone(zone)
                zdt.hour * 60 + zdt.minute
            }
            SleepWakePoint(date = d, minutesOfDay = min, isEarly = r?.isEarly ?: false)
        }
    }
    val sleepPoints = remember(clockOnRecords, last14Days, zone) {
        val byDate = clockOnRecords.filter { it.type == ClockOnType.SLEEP }.associateBy { it.businessDate }
        last14Days.map { d ->
            val r = byDate[d.toString()]
            val min = r?.let {
                val zdt = Instant.ofEpochMilli(it.timestamp).atZone(zone)
                val raw = zdt.hour * 60 + zdt.minute
                if (raw < 6 * 60) raw + 24 * 60 else raw
            }
            SleepWakePoint(date = d, minutesOfDay = min, isEarly = r?.isEarly ?: false)
        }
    }

    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val weekDaySeconds = remember(secondsByDate, weekStart) {
        (0..6).map { offset -> secondsByDate[weekStart.plusDays(offset.toLong()).toString()] ?: 0 }
    }
    val todayIndexInWeek = (today.dayOfWeek.value - 1).coerceIn(0, 6)

    val overviewCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("专注总览")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatHighlightTile(
                        label = "今日专注",
                        value = formatDurationShort(todaySeconds),
                        sub = "$todayCount 次",
                        accent = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatHighlightTile(
                        label = "累计专注",
                        value = formatDurationShort(totalAllSeconds),
                        sub = "$totalAllCount 次",
                        accent = semantics.positive,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatHighlightTile(
                        label = "活跃天数",
                        value = "${activeDaysCount}天",
                        sub = "坚持记录",
                        accent = semantics.sleepAccent,
                        modifier = Modifier.weight(1f),
                    )
                    StatHighlightTile(
                        label = "日均专注",
                        value = formatDurationShort(avgDailySeconds),
                        sub = "活跃日均值",
                        accent = semantics.warning,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    val compareCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("节奏对比")
            PeriodCompareCard(validSessions = validSessions)
        }
    }

    val heatmapCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("热力图")
            StreakAndYearHeatmapCard(
                month = heatmapMonth,
                secondsByDate = secondsByDate,
                onPrevMonth = { heatmapMonth = heatmapMonth.minusMonths(1) },
                onNextMonth = {
                    val next = heatmapMonth.plusMonths(1)
                    if (!next.isAfter(YearMonth.from(today))) heatmapMonth = next
                },
            )
        }
    }

    val hourlyCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("时段分析")
            HourlyDistributionCard(validSessions = validSessions)
        }
    }

    val rankingCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("专注排行")
            DeepRankingCard(
                allSessions = focusSessions,
                todos = todos,
                collections = collections,
                onSelectDrillDown = onOpenRankingDrillDown,
            )
        }
    }

    val donutCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("时间分布")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("日", "周", "月", "全").forEachIndexed { idx, label ->
                            GlazeChoiceChip(
                                label = label,
                                selected = donutRange == idx,
                                onClick = { donutRange = idx },
                            )
                        }
                    }
                    GlazeChoiceChip(
                        label = if (groupByCollection) "按待办集" else "按待办",
                        selected = true,
                        onClick = { groupByCollection = !groupByCollection },
                    )
                }
                Spacer(Modifier.height(14.dp))
                FocusDonutChart(slices = donutSlices, totalSeconds = donutTotalSeconds)
            }
        }
    }

    val trendCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("专注趋势")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlazeChoiceChip(
                            label = "7天",
                            selected = trendRangeDays == 7,
                            onClick = { onChangeTrendRange(7) },
                        )
                        GlazeChoiceChip(
                            label = "30天",
                            selected = trendRangeDays == 30,
                            onClick = { onChangeTrendRange(30) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlazeChoiceChip(
                            label = if (settings.statsTrendCurved) "曲线" else "折线",
                            selected = settings.statsTrendCurved,
                            onClick = { onToggleTrendCurved(!settings.statsTrendCurved) },
                        )
                        GlazeChoiceChip(
                            label = if (settings.statsUnitHours) "小时" else "分钟",
                            selected = settings.statsUnitHours,
                            onClick = { onToggleStatsUnitHours(!settings.statsUnitHours) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FocusTrendChart(
                    points = trendPoints,
                    curved = settings.statsTrendCurved,
                    useHours = settings.statsUnitHours,
                )
            }
        }
    }

    val abandonCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("打断原因分布")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                AbandonReasonChart(reasons = abandonReasons)
            }
        }
    }

    val sleepWakeCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("近 14 天作息趋势")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                SleepWakeTrendChart(
                    title = "起床时间",
                    points = wakePoints,
                    thresholdMinutes = settings.wakeUpThresholdMinutes,
                    accentColor = semantics.positive,
                    minMinute = 5 * 60,
                    maxMinute = 11 * 60,
                )
                Spacer(Modifier.height(14.dp))
                SleepWakeTrendChart(
                    title = "睡眠时间",
                    points = sleepPoints,
                    thresholdMinutes = settings.sleepThresholdMinutes,
                    accentColor = semantics.sleepAccent,
                    minMinute = 21 * 60,
                    maxMinute = 27 * 60,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatTextButton(
                        text = "补录起床",
                        onClick = { onOpenClockOnBackfill(ClockOnType.WAKE_UP) },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "补录睡眠",
                        onClick = { onOpenClockOnBackfill(ClockOnType.SLEEP) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    val weekBarCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (isWide) SmallTitle("本周节奏")
            WeekMiniBarCard(
                labels = weekLabels,
                daySeconds = weekDaySeconds,
                todayIndex = todayIndexInWeek,
                onJumpWeekOverview = onJumpWeekOverview,
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .scrollEdge(listState, scrollBehavior)
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            top = topPadding,
            start = startPadding,
            end = endPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isWide) {
            // 平板/横屏宽屏：双列仪表盘网格
            item(key = "wide_row_1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { overviewCard() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { compareCard() }
                }
            }
            item(key = "wide_row_2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { heatmapCard() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { hourlyCard() }
                }
            }
            item(key = "wide_row_3") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { rankingCard() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { donutCard() }
                }
            }
            item(key = "wide_row_4") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { trendCard() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { abandonCard() }
                }
            }
            item(key = "wide_row_5") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { sleepWakeCard() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { weekBarCard() }
                }
            }
        } else {
            item(key = "overview") { overviewCard() }
            item(key = "compare") { compareCard() }
            item(key = "heatmap") { heatmapCard() }
            item(key = "hourly") { hourlyCard() }
            item(key = "ranking") { rankingCard() }
            item(key = "donut") { donutCard() }
            item(key = "trend") { trendCard() }
            item(key = "abandon") { abandonCard() }
            item(key = "sleep_wake") { sleepWakeCard() }
            item(key = "week_bar") { weekBarCard() }
        }
    }
}

@Composable
private fun StatHighlightTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Column(
        modifier = modifier
            .continuousBackground(semantics.nestedSurface, 14.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NexioText(label, style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
        NexioText(value, style = NexioTheme.textStyles.headline1, color = accent, maxLines = 1)
        NexioText(sub, style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariant)
    }
}
