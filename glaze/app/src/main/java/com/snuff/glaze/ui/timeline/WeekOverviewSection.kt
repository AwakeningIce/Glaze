package com.snuff.glaze.ui.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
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
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val WEEK_TITLE_FMT = DateTimeFormatter.ofPattern("M月d日")
private val WEEKDAY_SHORT = listOf("一", "二", "三", "四", "五", "六", "日")

/** 一周纵览（7 天 × 24 小时可缩放时间块网格 + 单层 Canvas 网格线 + 每日汇总）。 */
@Composable
fun WeekOverviewSection(
    focusSessions: List<FocusSession>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    onEditSession: (FocusSession) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = LocalDate.now()
    var weekOffset by remember { mutableIntStateOf(0) }
    var zoomLevel by remember { mutableIntStateOf(1) }
    val hourHeight = when (zoomLevel) {
        0 -> 22.dp
        2 -> 50.dp
        else -> 34.dp
    }

    val weekStart = remember(weekOffset, today) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(weekOffset.toLong())
    }
    val weekDays = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    val zone = ZoneId.systemDefault()

    val todoColorMap = remember(todos, collections, semantics.chartPalette) {
        val colColors = collections.associate { it.id to Color(it.colorArgb.toInt()) }
        todos.associate { todo ->
            val color = todo.collectionId?.let { colColors[it] }
                ?: semantics.chartPalette[(todo.id.hashCode() and 0x7FFFFFFF) % semantics.chartPalette.size]
            todo.id to color
        }
    }

    val sessionsByDay = remember(focusSessions, weekDays) {
        val dayKeys = weekDays.map { it.toString() }.toSet()
        focusSessions
            .filter { it.businessDate in dayKeys && it.durationSeconds > 0 }
            .groupBy { it.businessDate }
    }

    val weekTotalSeconds = remember(sessionsByDay) {
        sessionsByDay.values.flatten()
            .filter { it.status != FocusStatus.ABANDONED }
            .sumOf { it.durationSeconds }
    }
    val weekTotalCount = remember(sessionsByDay) {
        sessionsByDay.values.flatten().size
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
        // 周切换与缩放控制栏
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
                    FlatTextButton(
                        text = "上一周",
                        onClick = { weekOffset-- },
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NexioText(
                            text = "${weekStart.format(WEEK_TITLE_FMT)} – ${weekStart.plusDays(6).format(WEEK_TITLE_FMT)}",
                            style = NexioTheme.textStyles.headline2,
                            color = scheme.onSurface,
                        )
                        NexioText(
                            text = "有效专注 ${formatDurationShort(weekTotalSeconds)} · 共 $weekTotalCount 条",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    FlatTextButton(
                        text = "下一周",
                        onClick = { if (weekOffset < 0) weekOffset++ },
                        enabled = weekOffset < 0,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("紧凑", "标准", "展开").forEachIndexed { idx, label ->
                            GlazeChoiceChip(
                                label = label,
                                selected = zoomLevel == idx,
                                onClick = { zoomLevel = idx },
                            )
                        }
                    }
                    if (weekOffset != 0) {
                        FlatTextButton(
                            text = "回本周",
                            onClick = { weekOffset = 0 },
                            textColor = scheme.primary,
                        )
                    }
                }
            }
        }

        // 7 × 24 小时时间块网格
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(34.dp))
                    weekDays.forEachIndexed { idx, day ->
                        val isToday = day == today
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .continuousBackground(
                                    if (isToday) scheme.tertiaryContainer else Color.Transparent,
                                    8.dp,
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = WEEKDAY_SHORT[idx],
                                style = NexioTheme.textStyles.footnote2,
                                color = if (isToday) scheme.primary else scheme.onSurfaceVariant,
                            )
                            NexioText(
                                text = day.dayOfMonth.toString(),
                                style = NexioTheme.textStyles.footnote1,
                                color = if (isToday) scheme.primary else scheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                val totalHeight = hourHeight * 24
                val dividerColor = scheme.dividerLine
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalHeight),
                ) {
                    Column(modifier = Modifier.width(34.dp)) {
                        for (h in 0..23) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(hourHeight),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                if (h % 2 == 0 || zoomLevel == 2) {
                                    NexioText(
                                        text = "%02d".format(h),
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }

                    // 单层 Canvas 统一绘制 7×24 网格背景线（避免 168 个 Box.background）
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(totalHeight),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithCache {
                                    val rowH = size.height / 24f
                                    val majorColor = dividerColor.copy(alpha = 0.9f)
                                    val minorColor = dividerColor.copy(alpha = 0.45f)
                                    val majorStroke = 1.dp.toPx()
                                    val minorStroke = 0.6.dp.toPx()
                                    onDrawBehind {
                                        for (h in 0..23) {
                                            val y = rowH * h
                                            val isMajor = h % 6 == 0
                                            drawLine(
                                                color = if (isMajor) majorColor else minorColor,
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = if (isMajor) majorStroke else minorStroke,
                                            )
                                        }
                                    }
                                },
                        )

                        Row(modifier = Modifier.fillMaxSize()) {
                            weekDays.forEach { day ->
                                val dayKey = day.toString()
                                val daySessions = sessionsByDay[dayKey].orEmpty()
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(totalHeight)
                                        .padding(horizontal = 1.dp),
                                ) {
                                    daySessions.forEach { session ->
                                        val startZdt = Instant.ofEpochMilli(session.startAt).atZone(zone)
                                        val startMinutes = (startZdt.hour * 60 + startZdt.minute).coerceIn(0, 1439)
                                        val durMinutes = (session.durationSeconds / 60f).coerceAtLeast(10f)
                                        val topDp = hourHeight * (startMinutes / 60f)
                                        val heightDp = (hourHeight * (durMinutes / 60f)).coerceAtLeast(14.dp)
                                        val blockColor = when {
                                            session.status == FocusStatus.ABANDONED -> scheme.error.copy(alpha = 0.55f)
                                            session.todoId != null -> todoColorMap[session.todoId] ?: scheme.primary
                                            else -> scheme.primary
                                        }
                                        val blockShape = remember { ContinuousRoundedRectangle(6.dp) }
                                        val interactionSource = remember { MutableInteractionSource() }
                                        val sink = remember { SinkFeedback() }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 1.dp)
                                                .offset(y = topDp)
                                                .height(heightDp.coerceAtMost(totalHeight - topDp))
                                                .clip(blockShape)
                                                .continuousBackground(blockColor.copy(alpha = 0.85f), 6.dp)
                                                .glazeContinuousBorder(0.5.dp, semantics.onAccentSurface.copy(alpha = 0.35f), 6.dp)
                                                .clickable(
                                                    interactionSource = interactionSource,
                                                    indication = sink,
                                                ) { onEditSession(session) }
                                                .padding(horizontal = 2.dp, vertical = 1.dp),
                                        ) {
                                            if (heightDp >= 20.dp) {
                                                NexioText(
                                                    text = session.todoTitleSnapshot.take(3),
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = semantics.onAccentSurface,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 本周每日汇总
        item {
            Column(Modifier.fillMaxWidth()) {
                SmallTitle("本周每日汇总")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    val maxDaySec = weekDays.maxOfOrNull { day ->
                        sessionsByDay[day.toString()].orEmpty()
                            .filter { it.status != FocusStatus.ABANDONED }
                            .sumOf { it.durationSeconds }
                    }?.coerceAtLeast(1) ?: 1

                    weekDays.forEachIndexed { idx, day ->
                        val daySec = sessionsByDay[day.toString()].orEmpty()
                            .filter { it.status != FocusStatus.ABANDONED }
                            .sumOf { it.durationSeconds }
                        val ratio = (daySec.toFloat() / maxDaySec.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = "周${WEEKDAY_SHORT[idx]} ${day.dayOfMonth}",
                                style = NexioTheme.textStyles.footnote1,
                                color = if (day == today) scheme.primary else scheme.onSurface,
                                modifier = Modifier.width(56.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .continuousBackground(semantics.nestedSurface, 4.dp),
                            ) {
                                if (ratio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio.coerceAtLeast(0.04f))
                                            .height(8.dp)
                                            .continuousBackground(scheme.primary, 4.dp),
                                    )
                                }
                            }
                            NexioText(
                                text = if (daySec > 0) formatDurationShort(daySec) else "—",
                                style = NexioTheme.textStyles.footnote1,
                                color = if (daySec > 0) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.width(54.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun formatDurationShort(seconds: Int): String {
    val totalMin = (seconds / 60).coerceAtLeast(0)
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h${m}m"
        h > 0 -> "${h}小时"
        totalMin > 0 -> "${totalMin}分钟"
        seconds > 0 -> "${seconds}秒"
        else -> "0分钟"
    }
}
