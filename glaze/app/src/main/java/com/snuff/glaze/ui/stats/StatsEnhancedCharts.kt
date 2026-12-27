package com.snuff.glaze.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timeline.formatDurationShort
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val SESSION_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** V2-M3 ①：连续专注连胜统计 + 月度 / 年度 52 周热力图切换卡片。 */
@Composable
fun StreakAndYearHeatmapCard(
    month: YearMonth,
    secondsByDate: Map<String, Int>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = remember { LocalDate.now() }
    var yearMode by remember { mutableStateOf(false) }

    val streak = remember(secondsByDate, today) {
        computeStreakSummary(secondsByDate, today)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = "专注连胜与热力",
                style = NexioTheme.textStyles.headline2,
                color = scheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlazeChoiceChip(
                    label = "月度",
                    selected = !yearMode,
                    onClick = { yearMode = false },
                )
                GlazeChoiceChip(
                    label = "年度",
                    selected = yearMode,
                    onClick = { yearMode = true },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 三列紧凑连胜指标条
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactMetricChip(
                label = "当前连胜",
                value = "${streak.currentStreakDays}天",
                accent = scheme.primary,
                modifier = Modifier.weight(1f),
            )
            CompactMetricChip(
                label = "最长连胜",
                value = "${streak.longestStreakDays}天",
                accent = semantics.positive,
                modifier = Modifier.weight(1f),
            )
            CompactMetricChip(
                label = "近一年活跃",
                value = "${streak.yearActiveDays}天",
                accent = semantics.sleepAccent,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(14.dp))

        if (!yearMode) {
            MonthHeatmapGrid(
                month = month,
                secondsByDate = secondsByDate,
                onPrevMonth = onPrevMonth,
                onNextMonth = onNextMonth,
            )
        } else {
            YearHeatmapCanvas(
                secondsByDate = secondsByDate,
                today = today,
                yearTotalSeconds = streak.yearTotalSeconds,
            )
        }
    }
}

@Composable
private fun CompactMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Column(
        modifier = modifier
            .continuousBackground(semantics.nestedSurface, 12.dp)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = value,
            style = NexioTheme.textStyles.headline2.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

/** 单 Canvas 可横向滚动 52 周热力图（零 364 节点分配，流畅支持点击查看当日时长）。 */
@Composable
private fun YearHeatmapCanvas(
    secondsByDate: Map<String, Int>,
    today: LocalDate,
    yearTotalSeconds: Int,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val data = remember(secondsByDate, today) { buildYearHeatmapData(secondsByDate, today) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }

    val scrollState = rememberScrollState()
    LaunchedEffect(data) {
        // 默认定位到最右侧今天所在周
        scrollState.scrollTo(scrollState.maxValue)
    }

    val cellSize = 11.dp
    val cellGap = 3.dp
    val step = cellSize + cellGap
    val weekCount = data.weeks.size
    val totalCanvasWidth = step * weekCount - cellGap
    val totalCanvasHeight = step * 7 - cellGap
    val density = LocalDensity.current
    val cellPx = with(density) { cellSize.toPx() }
    val stepPx = with(density) { step.toPx() }
    val cornerPx = with(density) { 3.dp.toPx() }

    val emptyColor = semantics.nestedSurface
    val level1 = scheme.primary.copy(alpha = 0.24f)
    val level2 = scheme.primary.copy(alpha = 0.46f)
    val level3 = scheme.primary.copy(alpha = 0.72f)
    val level4 = scheme.primary
    val primaryColor = scheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            // 左侧固定星期列标
            Column(
                modifier = Modifier
                    .padding(top = 18.dp, end = 6.dp)
                    .height(totalCanvasHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("一", "三", "五", "日").forEach { lbl ->
                    NexioText(
                        text = lbl,
                        style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
            ) {
                Column {
                    // 月份首列标签行
                    Box(
                        modifier = Modifier
                            .width(totalCanvasWidth)
                            .height(16.dp),
                    ) {
                        data.monthMarkers.forEach { (colIdx, label) ->
                            NexioText(
                                text = label,
                                style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                                color = scheme.onSurfaceVariantActions,
                                modifier = Modifier.padding(start = step * colIdx),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Canvas(
                        modifier = Modifier
                            .width(totalCanvasWidth)
                            .height(totalCanvasHeight)
                            .pointerInput(data) {
                                detectTapGestures { offset ->
                                    val col = (offset.x / stepPx).toInt().coerceIn(0, data.weeks.lastIndex)
                                    val row = (offset.y / stepPx).toInt().coerceIn(0, 6)
                                    val tapped = data.weeks[col][row]
                                    selectedDate = if (tapped == selectedDate) null else tapped
                                }
                            },
                    ) {
                        for (w in 0 until weekCount) {
                            val week = data.weeks[w]
                            for (r in 0..6) {
                                val d = week[r] ?: continue
                                val sec = secondsByDate[d.toString()] ?: 0
                                val fill = if (sec <= 0) {
                                    emptyColor
                                } else {
                                    val ratio = sec.toFloat() / data.maxDaySeconds.toFloat()
                                    when {
                                        ratio < 0.25f -> level1
                                        ratio < 0.50f -> level2
                                        ratio < 0.75f -> level3
                                        else -> level4
                                    }
                                }
                                val left = w * stepPx
                                val top = r * stepPx
                                drawRoundRect(
                                    color = fill,
                                    topLeft = Offset(left, top),
                                    size = Size(cellPx, cellPx),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                                )
                                if (d == selectedDate || d == today) {
                                    drawRoundRect(
                                        color = primaryColor,
                                        topLeft = Offset(left, top),
                                        size = Size(cellPx, cellPx),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                                        style = Stroke(width = if (d == selectedDate) 1.8.dp.toPx() else 1.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sel = selectedDate
            NexioText(
                text = if (sel != null) {
                    val sec = secondsByDate[sel.toString()] ?: 0
                    if (sec > 0) "${sel.year}/${sel.monthValue}/${sel.dayOfMonth} · ${formatDurationShort(sec)}"
                    else "${sel.year}/${sel.monthValue}/${sel.dayOfMonth} · 无专注"
                } else {
                    "近一年累计 ${formatDurationShort(yearTotalSeconds)}"
                },
                style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                color = if (sel != null) scheme.primary else scheme.onSurfaceVariantActions,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexioText("少", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                listOf(emptyColor, level1, level2, level3, level4).forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .continuousBackground(col, 2.5.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                NexioText("多", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** V2-M3 ②：周 / 月环比对比卡片。 */
@Composable
fun PeriodCompareCard(
    validSessions: List<FocusSession>,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = remember { LocalDate.now() }
    var isMonth by remember { mutableStateOf(false) }

    val summary = remember(validSessions, isMonth, today) {
        computePeriodCompare(validSessions, isMonth, today)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                NexioText(
                    text = "环比对比",
                    style = NexioTheme.textStyles.headline2,
                    color = scheme.onSurface,
                )
                NexioText(
                    text = "${summary.periodLabel} vs ${summary.prevLabel}",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlazeChoiceChip(
                    label = "本周",
                    selected = !isMonth,
                    onClick = { isMonth = false },
                )
                GlazeChoiceChip(
                    label = "本月",
                    selected = isMonth,
                    onClick = { isMonth = true },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CompareBarRow(
                label = "专注时长",
                currentDisplay = formatDurationShort(summary.currentSeconds),
                prevDisplay = formatDurationShort(summary.prevSeconds),
                currentVal = summary.currentSeconds,
                prevVal = summary.prevSeconds,
                accentColor = scheme.primary,
            )
            CompareBarRow(
                label = "专注次数",
                currentDisplay = "${summary.currentCount} 次",
                prevDisplay = "${summary.prevCount} 次",
                currentVal = summary.currentCount,
                prevVal = summary.prevCount,
                accentColor = semantics.positive,
            )
            CompareBarRow(
                label = "活跃天数",
                currentDisplay = "${summary.currentActiveDays} 天",
                prevDisplay = "${summary.prevActiveDays} 天",
                currentVal = summary.currentActiveDays,
                prevVal = summary.prevActiveDays,
                accentColor = semantics.sleepAccent,
            )
        }

        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .continuousBackground(semantics.nestedSurface, 12.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            NexioText(
                text = summary.insightText,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceSecondary,
            )
        }
    }
}

@Composable
private fun CompareBarRow(
    label: String,
    currentDisplay: String,
    prevDisplay: String,
    currentVal: Int,
    prevVal: Int,
    accentColor: Color,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val maxVal = maxOf(currentVal, prevVal, 1).toFloat()
    val deltaText = formatDeltaPercent(currentVal, prevVal)
    val deltaBg = when {
        currentVal > prevVal -> semantics.positive.copy(alpha = 0.14f)
        currentVal < prevVal -> semantics.warning.copy(alpha = 0.16f)
        else -> semantics.nestedSurface
    }
    val deltaFg = when {
        currentVal > prevVal -> semantics.positive
        currentVal < prevVal -> semantics.warning
        else -> scheme.onSurfaceVariantSummary
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            NexioText(
                text = currentDisplay,
                style = NexioTheme.textStyles.body2.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurface,
            )
            Spacer(Modifier.width(6.dp))
            NexioText(
                text = "/ $prevDisplay",
                style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariantActions,
            )
            Spacer(Modifier.width(8.dp))
            GlazeTag(
                text = deltaText,
                containerColor = deltaBg,
                contentColor = deltaFg,
                cornerRadius = 8.dp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .continuousBackground(semantics.nestedSurface, 3.dp),
            ) {
                if (currentVal > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((currentVal / maxVal).coerceIn(0.05f, 1f))
                            .continuousBackground(accentColor, 3.dp),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .continuousBackground(Color.Transparent, 2.dp),
        ) {
            if (prevVal > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((prevVal / maxVal).coerceIn(0.04f, 1f))
                        .continuousBackground(scheme.onSurfaceVariantActions.copy(alpha = 0.28f), 2.dp),
                )
            }
        }
    }
}

/** V2-M3 ②：24 小时高效时段分布卡片。 */
@Composable
fun HourlyDistributionCard(
    validSessions: List<FocusSession>,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = remember { LocalDate.now() }
    val zone = remember { ZoneId.systemDefault() }
    var rangeIdx by remember { mutableIntStateOf(1) } // 0=7天, 1=30天, 2=全部
    var selectedHour by remember(rangeIdx) { mutableStateOf<Int?>(null) }

    val rangeDays = when (rangeIdx) {
        0 -> 7
        1 -> 30
        else -> null
    }
    val dist = remember(validSessions, rangeDays, today, zone) {
        computeHourlyDistribution(validSessions, rangeDays, today, zone)
    }
    val maxHourMin = remember(dist) { (dist.hourMinutes.maxOrNull() ?: 0f).coerceAtLeast(1f) }
    val primaryColor = scheme.primary
    val softBarColor = scheme.primary.copy(alpha = 0.34f)
    val trackColor = semantics.nestedSurface

    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = "高效时段分布",
                style = NexioTheme.textStyles.headline2,
                color = scheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("7天", "30天", "全部").forEachIndexed { idx, lbl ->
                    GlazeChoiceChip(
                        label = lbl,
                        selected = rangeIdx == idx,
                        onClick = { rangeIdx = idx },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activeH = selectedHour
            if (activeH != null) {
                val mins = dist.hourMinutes[activeH].roundToInt()
                GlazeTag(
                    text = "%02d:00–%02d:00 · %d 分钟".format(activeH, (activeH + 1) % 24, mins),
                    cornerRadius = 10.dp,
                )
            } else {
                GlazeTag(
                    text = "黄金时段 ${dist.peakRangeLabel}",
                    cornerRadius = 10.dp,
                )
            }
            NexioText(
                text = if (dist.totalMinutes > 0f) "点击柱体查看明细" else "暂无数据",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantActions,
            )
        }

        Spacer(Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .pointerInput(dist) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val hour = ((offset.x / w) * 24f).toInt().coerceIn(0, 23)
                        selectedHour = if (selectedHour == hour) null else hour
                    }
                },
        ) {
            val count = 24
            val gap = 2.5.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val corner = CornerRadius(barW * 0.4f, barW * 0.4f)

            for (h in 0 until count) {
                val left = h * (barW + gap)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = corner,
                )
                val v = dist.hourMinutes[h]
                if (v > 0f) {
                    val ratio = (v / maxHourMin).coerceIn(0.06f, 1f)
                    val barH = size.height * ratio
                    val highlight = h == selectedHour || (selectedHour == null && h == dist.peakHour)
                    drawRoundRect(
                        color = if (highlight) primaryColor else softBarColor,
                        topLeft = Offset(left, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = corner,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00", "06", "12", "18", "23").forEach { tick ->
                NexioText(
                    text = tick,
                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dist.bucketRatios.forEach { (label, ratio) ->
                val pct = (ratio * 100f).roundToInt()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .continuousBackground(semantics.nestedSurface, 10.dp)
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = if (dist.totalMinutes > 0f) "$pct%" else "0%",
                        style = NexioTheme.textStyles.footnote1.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = scheme.onSurface,
                    )
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

/** V2-M3 ③：按待办 / 待办集深度排行卡片（点击任意行弹出历史心得下钻）。 */
@Composable
fun DeepRankingCard(
    allSessions: List<FocusSession>,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    onSelectDrillDown: (RankingDrillDownTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = remember { LocalDate.now() }
    var rangeIdx by remember { mutableIntStateOf(1) } // 0=本周, 1=本月, 2=全部
    var byCollection by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    val items = remember(allSessions, todos, collections, rangeIdx, byCollection, today) {
        computeDeepRanking(allSessions, todos, collections, rangeIdx, byCollection, today)
    }
    val maxSec = remember(items) { items.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1) ?: 1 }
    val visibleItems = if (expanded || items.size <= 6) items else items.take(6)

    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("本周", "本月", "全部").forEachIndexed { idx, lbl ->
                    GlazeChoiceChip(
                        label = lbl,
                        selected = rangeIdx == idx,
                        onClick = { rangeIdx = idx },
                    )
                }
            }
            GlazeChoiceChip(
                label = if (byCollection) "待办集" else "单待办",
                selected = true,
                onClick = { byCollection = !byCollection },
            )
        }

        Spacer(Modifier.height(14.dp))

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = "当前范围暂无专注排行记录",
                    style = NexioTheme.textStyles.body2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleItems.forEachIndexed { idx, target ->
                    val ratio = (target.totalSeconds.toFloat() / maxSec.toFloat()).coerceIn(0.05f, 1f)
                    val accent = semantics.chartPalette[idx % semantics.chartPalette.size]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(14.dp))
                            .continuousBackground(semantics.nestedSurface, 14.dp)
                            .clickable { onSelectDrillDown(target) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(ContinuousCapsule)
                                    .background(
                                        if (idx < 3) accent.copy(alpha = 0.16f) else scheme.secondaryVariant,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "${idx + 1}",
                                    style = NexioTheme.textStyles.footnote2.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (idx < 3) accent else scheme.onSurfaceVariantSummary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = target.title,
                                    style = NexioTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = buildString {
                                    append("${target.completedCount} 次")
                                    if (target.avgSeconds > 0) append(" · 均 ${formatDurationShort(target.avgSeconds)}")
                                    if (target.reflectionCount > 0) append(" · ${target.reflectionCount} 条心得")
                                }
                                NexioText(
                                    text = meta,
                                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                            NexioText(
                                text = formatDurationShort(target.totalSeconds),
                                style = NexioTheme.textStyles.body2.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = scheme.onSurface,
                            )
                            Icon(
                                imageVector = NexioIcons.ChevronForward,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariantActions,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .continuousBackground(scheme.surfaceContainer.copy(alpha = 0.6f), 3.dp),
                        ) {
                            if (target.totalSeconds > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(ratio)
                                        .continuousBackground(accent, 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (items.size > 6) {
                Spacer(Modifier.height(6.dp))
                FlatTextButton(
                    text = if (expanded) "收起" else "展开全部 ${items.size} 项",
                    onClick = { expanded = !expanded },
                    textColor = scheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 深度排行历史记录与心得下钻液态玻璃弹窗（挂载于 GlazeApp 顶层）。 */
@Composable
fun RankingDrillDownDialog(
    show: Boolean,
    target: RankingDrillDownTarget?,
    dialogBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val zone = remember { ZoneId.systemDefault() }
    var onlyReflections by remember(target?.id) { mutableStateOf(false) }

    val displaySessions = remember(target, onlyReflections) {
        val list = target?.sessions.orEmpty()
        if (onlyReflections) list.filter { it.reflection.isNotBlank() } else list
    }

    OverlayDialog(
        show = show && target != null,
        title = target?.title.orEmpty(),
        summary = if (target?.isCollection == true) "待办集历史专注与复盘心得" else "待办历史专注与复盘心得",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        if (target != null) {
            val totalAttempts = target.completedCount + target.abandonedCount
            val finishRate = if (totalAttempts > 0) {
                ((target.completedCount.toFloat() / totalAttempts.toFloat()) * 100f).roundToInt()
            } else 100

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactMetricChip(
                        label = "累计时长",
                        value = formatDurationShort(target.totalSeconds),
                        accent = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    CompactMetricChip(
                        label = "单次均长",
                        value = formatDurationShort(target.avgSeconds),
                        accent = semantics.sleepAccent,
                        modifier = Modifier.weight(1f),
                    )
                    CompactMetricChip(
                        label = "完成率",
                        value = "$finishRate%",
                        accent = semantics.positive,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlazeChoiceChip(
                        label = "全部记录 (${target.sessions.size})",
                        selected = !onlyReflections,
                        onClick = { onlyReflections = false },
                    )
                    GlazeChoiceChip(
                        label = "仅看心得 (${target.reflectionCount})",
                        selected = onlyReflections,
                        onClick = { onlyReflections = true },
                    )
                }

                if (displaySessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = if (onlyReflections) "还没有写下专注心得" else "暂无专注记录",
                            style = NexioTheme.textStyles.body2,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(displaySessions, key = { it.id }) { session ->
                            val startStr = remember(session.startAt, zone) {
                                Instant.ofEpochMilli(session.startAt).atZone(zone).format(SESSION_TIME_FMT)
                            }
                            val endStr = remember(session.endAt, zone) {
                                Instant.ofEpochMilli(session.endAt).atZone(zone).format(SESSION_TIME_FMT)
                            }
                            val isAbandoned = session.status == FocusStatus.ABANDONED
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .continuousBackground(semantics.nestedSurface, 12.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NexioText(
                                        text = "${session.businessDate}  $startStr–$endStr",
                                        style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceSecondary,
                                    )
                                    GlazeTag(
                                        text = if (isAbandoned) "已放弃" else formatDurationShort(session.durationSeconds),
                                        containerColor = if (isAbandoned) {
                                            scheme.error.copy(alpha = 0.14f)
                                        } else {
                                            scheme.tertiaryContainer
                                        },
                                        contentColor = if (isAbandoned) scheme.error else scheme.primary,
                                        cornerRadius = 8.dp,
                                    )
                                }
                                if (session.reflection.isNotBlank()) {
                                    NexioText(
                                        text = session.reflection,
                                        style = NexioTheme.textStyles.body2,
                                        color = scheme.onSurface,
                                    )
                                } else if (isAbandoned && session.abandonReason.isNotBlank()) {
                                    NexioText(
                                        text = "原因：${session.abandonReason}",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NexioText(
                        text = "关闭",
                        style = NexioTheme.textStyles.button,
                        color = scheme.onPrimary,
                    )
                }
            }
        }
    }
}
