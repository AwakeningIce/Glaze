package com.snuff.glaze.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.collapsibleTopInset
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.StatsModuleId
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timeline.formatDurationShort
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private val WEEK_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

/** Tab 3 主体：全量统计计算下沉 Dispatchers.Default 异步快照 + collapsibleTopInset 零重组折叠。 */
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
    onOpenInterfaceCustomization: () -> Unit = {},
    isWide: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = remember { LocalDate.now() }
    val zone = remember { ZoneId.systemDefault() }

    var donutRange by remember { mutableIntStateOf(1) }
    var groupByCollection by remember { mutableStateOf(false) }
    var heatmapMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var compareIsMonth by remember { mutableStateOf(false) }
    var hourlyRangeIdx by remember { mutableIntStateOf(1) }
    var rankingRangeIdx by remember { mutableIntStateOf(1) }
    var rankingByCollection by remember { mutableStateOf(false) }
    val trendRangeDays = if (settings.statsTrendRangeDays == 30) 30 else 7

    val queryParams = remember(
        donutRange,
        groupByCollection,
        heatmapMonth,
        trendRangeDays,
        compareIsMonth,
        hourlyRangeIdx,
        rankingRangeIdx,
        rankingByCollection,
    ) {
        StatsQueryParams(
            donutRange = donutRange,
            groupByCollection = groupByCollection,
            heatmapMonth = heatmapMonth,
            trendRangeDays = trendRangeDays,
            compareIsMonth = compareIsMonth,
            hourlyRangeIdx = hourlyRangeIdx,
            rankingRangeIdx = rankingRangeIdx,
            rankingByCollection = rankingByCollection,
        )
    }

    // 保留上一帧快照并在后台 Dispatchers.Default 异步刷新，切入与切换筛选主线程计算 0ms 且无白屏闪烁
    val snapshot by produceState(
        initialValue = StatsDashboardSnapshot.Empty,
        key1 = Triple(focusSessions, clockOnRecords, todos),
        key2 = Triple(collections, queryParams, semantics.chartPalette),
        key3 = today,
    ) {
        value = computeStatsDashboardSnapshot(
            focusSessions = focusSessions,
            clockOnRecords = clockOnRecords,
            todos = todos,
            collections = collections,
            params = queryParams,
            chartPalette = semantics.chartPalette,
            today = today,
            zone = zone,
        )
    }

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
                        value = formatDurationShort(snapshot.todaySeconds),
                        sub = "${snapshot.todayCount} 次",
                        accent = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatHighlightTile(
                        label = "累计专注",
                        value = formatDurationShort(snapshot.totalAllSeconds),
                        sub = "${snapshot.totalAllCount} 次",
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
                        value = "${snapshot.activeDaysCount}天",
                        sub = "坚持记录",
                        accent = semantics.sleepAccent,
                        modifier = Modifier.weight(1f),
                    )
                    StatHighlightTile(
                        label = "日均专注",
                        value = formatDurationShort(snapshot.avgDailySeconds),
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
            PeriodCompareCard(
                summary = snapshot.periodCompare,
                isMonth = compareIsMonth,
                onToggleMonth = { compareIsMonth = it },
            )
        }
    }

    val heatmapCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("热力图")
            StreakAndYearHeatmapCard(
                month = heatmapMonth,
                secondsByDate = snapshot.secondsByDate,
                streak = snapshot.streakSummary,
                yearHeatmapData = snapshot.yearHeatmapData,
                today = snapshot.today,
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
            HourlyDistributionCard(
                dist = snapshot.hourlyDistribution,
                rangeIdx = hourlyRangeIdx,
                onSelectRange = { hourlyRangeIdx = it },
            )
        }
    }

    val rankingCard: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SmallTitle("专注排行")
            DeepRankingCard(
                items = snapshot.rankingItems,
                rangeIdx = rankingRangeIdx,
                byCollection = rankingByCollection,
                onSelectRange = { rankingRangeIdx = it },
                onToggleByCollection = { rankingByCollection = !rankingByCollection },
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
                FocusDonutChart(slices = snapshot.donutSlices, totalSeconds = snapshot.donutTotalSeconds)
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
                    points = snapshot.trendPoints,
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
                AbandonReasonChart(reasons = snapshot.abandonReasons)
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
                    points = snapshot.wakePoints,
                    thresholdMinutes = settings.wakeUpThresholdMinutes,
                    accentColor = semantics.positive,
                    minMinute = 5 * 60,
                    maxMinute = 11 * 60,
                )
                Spacer(Modifier.height(14.dp))
                SleepWakeTrendChart(
                    title = "睡眠时间",
                    points = snapshot.sleepPoints,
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
                labels = WEEK_LABELS,
                daySeconds = snapshot.weekDaySeconds,
                todayIndex = snapshot.todayIndexInWeek,
                onJumpWeekOverview = onJumpWeekOverview,
            )
        }
    }

    val visibleModules = remember(settings.statsModuleOrder, settings.hiddenStatsModules) {
        settings.visibleStatsModules
    }
    val renderModule: @Composable (StatsModuleId) -> Unit = { moduleId ->
        when (moduleId) {
            StatsModuleId.OVERVIEW -> overviewCard()
            StatsModuleId.COMPARE -> compareCard()
            StatsModuleId.HEATMAP -> heatmapCard()
            StatsModuleId.HOURLY -> hourlyCard()
            StatsModuleId.RANKING -> rankingCard()
            StatsModuleId.DONUT -> donutCard()
            StatsModuleId.TREND -> trendCard()
            StatsModuleId.ABANDON -> abandonCard()
            StatsModuleId.SLEEP_WAKE -> sleepWakeCard()
            StatsModuleId.WEEK_BAR -> weekBarCard()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .collapsibleTopInset(scrollBehavior)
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
        if (visibleModules.isEmpty()) {
            item(key = "stats_empty_hidden") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlazeEmptyCard(
                        icon = NexioIcons.GridView,
                        title = "已隐藏全部统计模块",
                        subtitle = "可在「界面与交互自定义」中重新开启需要的图表",
                    )
                    FlatTextButton(
                        text = "前往自定义图表",
                        onClick = onOpenInterfaceCustomization,
                    )
                }
            }
        } else if (isWide) {
            // 平板/横屏宽屏：按可见模块顺序动态双列配对渲染
            val pairs = visibleModules.chunked(2)
            items(
                items = pairs,
                key = { pair -> "wide_" + pair.joinToString("_") { it.name } },
            ) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(Modifier.weight(1f)) { renderModule(pair[0]) }
                    if (pair.size > 1) {
                        Box(Modifier.weight(1f)) { renderModule(pair[1]) }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(visibleModules, key = { it.name }) { moduleId ->
                renderModule(moduleId)
            }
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
