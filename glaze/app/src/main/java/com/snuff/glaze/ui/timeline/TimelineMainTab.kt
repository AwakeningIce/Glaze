package com.snuff.glaze.ui.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val ENTRY_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val MONTH_TITLE_FMT = DateTimeFormatter.ofPattern("yyyy年M月")
private val SELECTED_DATE_FMT = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
private val CAL_WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")

private sealed interface TimelineEntry {
    val sortTimestamp: Long
    val key: String

    data class Session(val data: FocusSession) : TimelineEntry {
        override val sortTimestamp: Long = data.startAt
        override val key: String = "s_${data.id}"
    }

    data class ClockOn(val data: ClockOnRecord) : TimelineEntry {
        override val sortTimestamp: Long = data.timestamp
        override val key: String = "c_${data.id}"
    }
}

/** Tab 2 主体：分段 0 为「历史时间轴」，分段 1 为「一周纵览」。 */
@Composable
fun TimelineMainTab(
    segmentIndex: Int,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    reverseOrder: Boolean,
    focusSessions: List<FocusSession>,
    clockOnRecords: List<ClockOnRecord>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    onOpenManualAdd: () -> Unit,
    onEditSession: (FocusSession) -> Unit,
    onEditClockOn: (ClockOnRecord) -> Unit,
    onBackfillClockOn: (ClockOnType) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    weekListState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
) {
    if (segmentIndex == 1) {
        WeekOverviewSection(
            focusSessions = focusSessions,
            todos = todos,
            collections = collections,
            topPadding = topPadding,
            bottomPadding = bottomPadding,
            startPadding = startPadding,
            endPadding = endPadding,
            onEditSession = onEditSession,
            listState = weekListState,
            scrollBehavior = scrollBehavior,
        )
        return
    }

    val scheme = NexioTheme.colorScheme
    val today = LocalDate.now()
    var displayMonth by remember(selectedDate.year, selectedDate.monthValue) {
        mutableStateOf(YearMonth.from(selectedDate))
    }
    var monthExpanded by remember { mutableStateOf(false) }

    val datesWithRecords = remember(focusSessions, clockOnRecords) {
        buildSet {
            focusSessions.forEach { s -> runCatching { LocalDate.parse(s.businessDate) }.getOrNull()?.let(::add) }
            clockOnRecords.forEach { c -> runCatching { LocalDate.parse(c.businessDate) }.getOrNull()?.let(::add) }
        }
    }

    val selectedKey = selectedDate.toString()
    val daySessions = remember(focusSessions, selectedKey) {
        focusSessions.filter { it.businessDate == selectedKey }
    }
    val dayClockOns = remember(clockOnRecords, selectedKey) {
        clockOnRecords.filter { it.businessDate == selectedKey }
    }

    val timelineEntries = remember(daySessions, dayClockOns, reverseOrder) {
        val merged = buildList<TimelineEntry> {
            daySessions.forEach { add(TimelineEntry.Session(it)) }
            dayClockOns.forEach { add(TimelineEntry.ClockOn(it)) }
        }
        if (reverseOrder) merged.sortedByDescending { it.sortTimestamp }
        else merged.sortedBy { it.sortTimestamp }
    }

    val validSeconds = remember(daySessions) {
        daySessions.filter { it.status != FocusStatus.ABANDONED }.sumOf { it.durationSeconds }
    }
    val abandonedCount = remember(daySessions) {
        daySessions.count { it.status == FocusStatus.ABANDONED }
    }
    val wakeRecord = dayClockOns.firstOrNull { it.type == ClockOnType.WAKE_UP }
    val sleepRecord = dayClockOns.firstOrNull { it.type == ClockOnType.SLEEP }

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
        // 可折叠月历 / 周历卡片
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlatIconButton(
                            onClick = {
                                if (monthExpanded) {
                                    displayMonth = displayMonth.minusMonths(1)
                                } else {
                                    onSelectDate(selectedDate.minusWeeks(1))
                                }
                            },
                            backgroundColor = glazeSemanticColors().nestedSurface,
                        ) {
                            Icon(
                                imageVector = NexioIcons.ChevronBackward,
                                contentDescription = "上一月或上一周",
                                tint = scheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        NexioText(
                            text = displayMonth.format(MONTH_TITLE_FMT),
                            style = NexioTheme.textStyles.headline2,
                            color = scheme.onSurface,
                        )
                        FlatIconButton(
                            onClick = {
                                if (monthExpanded) {
                                    displayMonth = displayMonth.plusMonths(1)
                                } else {
                                    onSelectDate(selectedDate.plusWeeks(1))
                                }
                            },
                            backgroundColor = glazeSemanticColors().nestedSurface,
                        ) {
                            Icon(
                                imageVector = NexioIcons.ChevronForward,
                                contentDescription = "下一月或下一周",
                                tint = scheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    FlatTextButton(
                        text = if (monthExpanded) "仅看本周" else "展开全月",
                        onClick = { monthExpanded = !monthExpanded },
                        textColor = if (monthExpanded) scheme.primary else scheme.onSurfaceSecondary,
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    CAL_WEEKDAYS.forEach { wd ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = wd,
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))

                if (monthExpanded) {
                    val firstDay = displayMonth.atDay(1)
                    val leadingEmpty = firstDay.dayOfWeek.value - 1
                    val daysInMonth = displayMonth.lengthOfMonth()
                    val rows = (leadingEmpty + daysInMonth + 6) / 7
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0..6) {
                                val index = r * 7 + c - leadingEmpty + 1
                                if (index in 1..daysInMonth) {
                                    val date = displayMonth.atDay(index)
                                    CalendarDayCell(
                                        date = date,
                                        isSelected = date == selectedDate,
                                        isToday = date == today,
                                        hasRecord = date in datesWithRecords,
                                        onClick = { onSelectDate(date) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    val weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (d in 0..6) {
                            val date = weekStart.plusDays(d.toLong())
                            CalendarDayCell(
                                date = date,
                                isSelected = date == selectedDate,
                                isToday = date == today,
                                hasRecord = date in datesWithRecords,
                                onClick = {
                                    onSelectDate(date)
                                    displayMonth = YearMonth.from(date)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 当日摘要卡（嵌套子块使用语义 nestedSurface，对比清晰）
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = selectedDate.format(SELECTED_DATE_FMT),
                        style = NexioTheme.textStyles.headline2,
                        color = scheme.onSurface,
                    )
                    if (selectedDate == today) {
                        GlazeTag(text = "今天")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetric(
                        label = "有效专注",
                        value = formatDurationShort(validSeconds),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetric(
                        label = "完成/中断",
                        value = "${daySessions.size - abandonedCount} / $abandonedCount",
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetric(
                        label = "作息打卡",
                        value = "${if (wakeRecord != null) "起" else "—"}/${if (sleepRecord != null) "睡" else "—"}",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 统一复用库官方 FlatTextButton（对齐统计页补录按钮写法）
                    FlatTextButton(
                        text = if (wakeRecord == null) "补录起床" else "修改起床",
                        onClick = {
                            if (wakeRecord != null) onEditClockOn(wakeRecord)
                            else onBackfillClockOn(ClockOnType.WAKE_UP)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = if (sleepRecord == null) "补录睡眠" else "修改睡眠",
                        onClick = {
                            if (sleepRecord != null) onEditClockOn(sleepRecord)
                            else onBackfillClockOn(ClockOnType.SLEEP)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "补录专注",
                        onClick = onOpenManualAdd,
                        textColor = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 混排时间轴
        item {
            SmallTitle(if (reverseOrder) "时间轴（最新在前）" else "时间轴（正序）")
        }

        if (timelineEntries.isEmpty()) {
            item {
                GlazeEmptyCard(
                    icon = NexioIcons.Recent,
                    title = "当日暂无记录",
                    subtitle = "完成一次专注计时，或点击上方「补录专注」添加记录",
                )
            }
        } else {
            items(timelineEntries, key = { it.key }) { entry ->
                when (entry) {
                    is TimelineEntry.Session -> SessionTimelineCard(
                        session = entry.data,
                        onClick = { onEditSession(entry.data) },
                    )
                    is TimelineEntry.ClockOn -> ClockOnTimelineCard(
                        record = entry.data,
                        onClick = { onEditClockOn(entry.data) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    hasRecord: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val bg = when {
        isSelected -> scheme.primary
        isToday -> scheme.tertiaryContainer
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> scheme.onPrimary
        isToday -> scheme.primary
        else -> scheme.onSurface
    }
    val cellShape = remember { ContinuousRoundedRectangle(12.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val sink = remember { SinkFeedback() }
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(cellShape)
            .continuousBackground(bg, 12.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = sink,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NexioText(
            text = date.dayOfMonth.toString(),
            style = NexioTheme.textStyles.footnote1,
            color = fg,
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .continuousBackground(
                    when {
                        hasRecord && isSelected -> scheme.onPrimary
                        hasRecord -> scheme.primary
                        else -> Color.Transparent
                    },
                    2.dp,
                ),
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Column(
        modifier = modifier
            .continuousBackground(semantics.nestedSurface, 12.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(text = value, style = NexioTheme.textStyles.headline2, color = scheme.onSurface, maxLines = 1)
        NexioText(text = label, style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariantSummary, maxLines = 1)
    }
}

@Composable
private fun SessionTimelineCard(
    session: FocusSession,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val zone = ZoneId.systemDefault()
    val startStr = Instant.ofEpochMilli(session.startAt).atZone(zone).toLocalTime().format(ENTRY_TIME_FMT)
    val endStr = Instant.ofEpochMilli(session.endAt).atZone(zone).toLocalTime().format(ENTRY_TIME_FMT)
    val isAbandoned = session.status == FocusStatus.ABANDONED

    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 统一等宽数字与字号，仅以柔和色阶区分开始/结束时间
            val timeStyle = NexioTheme.textStyles.body2.copy(fontFeatureSettings = "tnum")
            Column(
                modifier = Modifier.widthIn(min = 48.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = startStr,
                    style = timeStyle,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                NexioText(
                    text = endStr,
                    style = timeStyle,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(38.dp)
                    .continuousBackground(
                        if (isAbandoned) scheme.error else scheme.primary,
                        2.dp,
                    ),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = session.todoTitleSnapshot,
                        style = NexioTheme.textStyles.body1,
                        color = scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    NexioText(
                        text = formatDurationShort(session.durationSeconds),
                        style = NexioTheme.textStyles.headline2,
                        color = if (isAbandoned) scheme.error else scheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlazeTag(
                        text = session.status.label,
                        containerColor = if (isAbandoned) scheme.error.copy(alpha = 0.14f) else scheme.tertiaryContainer,
                        contentColor = if (isAbandoned) scheme.error else scheme.primary,
                    )
                    if (session.isManual) {
                        GlazeTag(
                            text = "补录",
                            containerColor = semantics.nestedSurface,
                            contentColor = scheme.onSurfaceSecondary,
                        )
                    }
                    if (session.abandonReason.isNotBlank()) {
                        GlazeTag(
                            text = session.abandonReason,
                            containerColor = semantics.nestedSurface,
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                }
                if (session.reflection.isNotBlank()) {
                    NexioText(
                        text = session.reflection,
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockOnTimelineCard(
    record: ClockOnRecord,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val timeStr = Instant.ofEpochMilli(record.timestamp).atZone(ZoneId.systemDefault()).toLocalTime().format(ENTRY_TIME_FMT)
    val badgeText = when (record.type) {
        ClockOnType.WAKE_UP -> if (record.isEarly) "早起" else "晚起"
        ClockOnType.SLEEP -> if (record.isEarly) "早睡" else "晚睡"
    }
    val stateColor = if (record.isEarly) semantics.positive else semantics.warning

    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NexioText(
                text = timeStr,
                style = NexioTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp),
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .continuousBackground(stateColor, 2.dp),
            )
            NexioText(
                text = "${record.type.label}打卡",
                style = NexioTheme.textStyles.body1,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .glazeContinuousBorder(0.8.dp, stateColor.copy(alpha = 0.45f), 8.dp)
                    .continuousBackground(stateColor.copy(alpha = 0.14f), 8.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                NexioText(
                    text = badgeText,
                    style = NexioTheme.textStyles.footnote2,
                    color = stateColor,
                )
            }
        }
    }
}
