package com.snuff.glaze.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.components.GlazeCalendarHeader
import com.snuff.glaze.ui.components.GlazeCalendarWeekRow
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timeline.formatDurationShort
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DonutSlice(
    val label: String,
    val seconds: Int,
    val color: Color,
)

data class TrendPoint(
    val label: String,
    val valueSeconds: Int,
)

data class ReasonStat(
    val reason: String,
    val count: Int,
)

data class SleepWakePoint(
    val date: LocalDate,
    val minutesOfDay: Int?,
    val isEarly: Boolean,
)

/** ② 环形分布图 + 中心总量 + 图例。 */
@Composable
fun FocusDonutChart(
    slices: List<DonutSlice>,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val trackColor = glazeSemanticColors().nestedSurface

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (totalSeconds <= 0 || slices.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .drawWithCache {
                            val strokeStyle = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round)
                            onDrawBehind {
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = strokeStyle,
                                )
                            }
                        },
                )
                NexioText("暂无数据", style = NexioTheme.textStyles.body2, color = scheme.onSurfaceVariantSummary)
            }
            return
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(148.dp)
                    .drawWithCache {
                        val strokeWidth = 22.dp.toPx()
                        val strokeStyle = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        val safeTotal = totalSeconds.coerceAtLeast(1).toFloat()
                        val gap = if (slices.size > 1) 2.5f else 0f
                        val startAngles = FloatArray(slices.size)
                        val sweepAngles = FloatArray(slices.size)
                        var cursor = -90f
                        for (i in slices.indices) {
                            val sweep = (slices[i].seconds / safeTotal) * 360f
                            startAngles[i] = cursor
                            sweepAngles[i] = (sweep - gap).coerceAtLeast(1.5f)
                            cursor += sweep
                        }
                        onDrawBehind {
                            for (i in slices.indices) {
                                drawArc(
                                    color = slices[i].color,
                                    startAngle = startAngles[i],
                                    sweepAngle = sweepAngles[i],
                                    useCenter = false,
                                    style = strokeStyle,
                                )
                            }
                        }
                    },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NexioText(
                    text = formatDurationShort(totalSeconds),
                    style = NexioTheme.textStyles.headline1,
                    color = scheme.onSurface,
                )
                NexioText(
                    text = "有效专注",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEach { slice ->
                val pct = ((slice.seconds.toDouble() / totalSeconds.coerceAtLeast(1)) * 100.0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .continuousBackground(slice.color, 3.dp),
                    )
                    NexioText(
                        text = slice.label,
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    NexioText(
                        text = "${String.format(Locale.US, "%.0f", pct)}%",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                    )
                    NexioText(
                        text = formatDurationShort(slice.seconds),
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurface,
                        modifier = Modifier.width(62.dp),
                    )
                }
            }
        }
    }
}

/** ③ 面积趋势图（支持 7 天 / 整月、平滑曲线 / 折线、小时 / 分钟）。 */
@Composable
fun FocusTrendChart(
    points: List<TrendPoint>,
    curved: Boolean,
    useHours: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val primary = scheme.primary
    val gridColor = scheme.dividerLine.copy(alpha = 0.7f)

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText("暂无趋势数据", style = NexioTheme.textStyles.body2, color = scheme.onSurfaceVariantSummary)
        }
        return
    }

    val values = points.map {
        if (useHours) it.valueSeconds / 3600f else it.valueSeconds / 60f
    }
    val maxVal = (values.maxOrNull() ?: 0f).let { raw ->
        when {
            raw <= 0f -> if (useHours) 1f else 30f
            else -> raw * 1.18f
        }
    }
    val avgVal = if (values.isNotEmpty()) values.average().toFloat() else 0f
    val unitLabel = if (useHours) "小时" else "分钟"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = "峰值 ${String.format(Locale.US, "%.1f", values.maxOrNull() ?: 0f)} $unitLabel",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = "日均 ${String.format(Locale.US, "%.1f", avgVal)} $unitLabel",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.primary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .drawWithCache {
                    val leftPad = 6.dp.toPx()
                    val rightPad = 6.dp.toPx()
                    val topPad = 10.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    val strokeStyle = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    val dotOuterRadius = 4.dp.toPx()
                    val dotInnerRadius = 2.8.dp.toPx()

                    val stepX = if (points.size > 1) chartW / (points.size - 1) else 0f
                    val coords = values.mapIndexed { idx, v ->
                        val x = if (points.size > 1) leftPad + idx * stepX else leftPad + chartW / 2f
                        val ratio = (v / maxVal).coerceIn(0f, 1f)
                        val y = topPad + chartH * (1f - ratio)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        if (curved && coords.size > 2) {
                            for (i in 1 until coords.size) {
                                val prev = coords[i - 1]
                                val curr = coords[i]
                                val cx = (prev.x + curr.x) / 2f
                                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                            }
                        } else {
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                    }

                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, topPad + chartH)
                        lineTo(coords.first().x, topPad + chartH)
                        close()
                    }

                    val areaBrush = Brush.verticalGradient(
                        colors = listOf(primary.copy(alpha = 0.28f), primary.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = topPad + chartH,
                    )

                    onDrawBehind {
                        for (i in 0..2) {
                            val y = topPad + chartH * (i / 2f)
                            drawLine(
                                color = gridColor,
                                start = Offset(leftPad, y),
                                end = Offset(size.width - rightPad, y),
                                strokeWidth = 1f,
                                pathEffect = if (i == 2) null else dashEffect,
                            )
                        }
                        drawPath(path = areaPath, brush = areaBrush)
                        drawPath(path = linePath, color = primary, style = strokeStyle)
                        if (points.size <= 12) {
                            coords.forEach { pt ->
                                drawCircle(color = semantics.onAccentSurface, radius = dotOuterRadius, center = pt)
                                drawCircle(color = primary, radius = dotInnerRadius, center = pt)
                            }
                        }
                    }
                },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (points.size <= 7) {
                points.forEach { pt ->
                    NexioText(
                        text = pt.label,
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                val sampleIdx = listOf(0, points.size / 3, (points.size * 2) / 3, points.lastIndex).distinct()
                sampleIdx.forEach { idx ->
                    NexioText(
                        text = points[idx].label,
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** ④ 紧凑精致 5 阶主题色月度热力图（与全站日历统一头部 + 24.dp 紧凑方阵 + 点击看当日明细）。 */
@Composable
fun MonthHeatmapGrid(
    month: YearMonth,
    secondsByDate: Map<String, Int>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val today = LocalDate.now()
    val currentYm = remember(today) { YearMonth.from(today) }
    var inspectedDate by remember(month) { mutableStateOf<LocalDate?>(null) }

    val monthPrefix = month.toString()
    val maxDaySeconds = remember(secondsByDate, monthPrefix) {
        secondsByDate.entries
            .filter { it.key.startsWith(monthPrefix) }
            .maxOfOrNull { it.value }
            ?.coerceAtLeast(1) ?: 1
    }
    val monthTotalSeconds = remember(secondsByDate, monthPrefix) {
        secondsByDate.entries
            .filter { it.key.startsWith(monthPrefix) }
            .sumOf { it.value }
    }

    val firstDay = month.atDay(1)
    val leading = firstDay.dayOfWeek.value - 1
    val daysCount = month.lengthOfMonth()
    val rows = (leading + daysCount + 6) / 7
    val activeDays = remember(secondsByDate, month) {
        (1..daysCount).count { (secondsByDate[month.atDay(it).toString()] ?: 0) > 0 }
    }

    fun cellColor(sec: Int): Color {
        if (sec <= 0) return semantics.nestedSurface
        val r = sec.toFloat() / maxDaySeconds.toFloat()
        return when {
            r < 0.25f -> scheme.primary.copy(alpha = 0.24f)
            r < 0.50f -> scheme.primary.copy(alpha = 0.46f)
            r < 0.75f -> scheme.primary.copy(alpha = 0.72f)
            else -> scheme.primary
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlazeCalendarHeader(
            title = month.format(DateTimeFormatter.ofPattern("yyyy年M月")),
            onPrev = onPrevMonth,
            onNext = onNextMonth,
            nextEnabled = month.isBefore(currentYm),
            trailing = {
                NexioText(
                    text = "活跃 $activeDays 天 · ${formatDurationShort(monthTotalSeconds)}",
                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariantActions,
                )
            },
        )

        // 限制矩阵最大宽度并居中，保持 24.dp 高密度精致方块比例
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 260.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            GlazeCalendarWeekRow()

            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (c in 0..6) {
                        val dayNum = r * 7 + c - leading + 1
                        if (dayNum in 1..daysCount) {
                            val date = month.atDay(dayNum)
                            val sec = secondsByDate[date.toString()] ?: 0
                            val bg = cellColor(sec)
                            val isSelected = inspectedDate == date
                            val isToday = date == today
                            val fg = when {
                                sec > 0 && sec.toFloat() / maxDaySeconds >= 0.5f -> semantics.onAccentSurface
                                isToday -> scheme.primary
                                else -> scheme.onSurfaceSecondary.copy(alpha = 0.75f)
                            }
                            val cellShape = remember { ContinuousRoundedRectangle(6.dp) }
                            val borderMod = when {
                                isSelected -> Modifier.glazeContinuousBorder(1.5.dp, scheme.primary, 6.dp)
                                isToday -> Modifier.glazeContinuousBorder(1.dp, scheme.primary.copy(alpha = 0.55f), 6.dp)
                                else -> Modifier
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .clip(cellShape)
                                    .then(borderMod)
                                    .continuousBackground(bg, 6.dp)
                                    .clickable {
                                        inspectedDate = if (isSelected) null else date
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = dayNum.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fg,
                                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f).height(24.dp))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val selected = inspectedDate
            NexioText(
                text = if (selected != null) {
                    val sec = secondsByDate[selected.toString()] ?: 0
                    if (sec > 0) "${selected.monthValue}月${selected.dayOfMonth}日 · ${formatDurationShort(sec)}"
                    else "${selected.monthValue}月${selected.dayOfMonth}日 · 无专注"
                } else {
                    "点击方格查看当日专注"
                },
                style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                color = if (selected != null) scheme.primary else scheme.onSurfaceVariantActions,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                NexioText("少", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
                listOf(
                    semantics.nestedSurface,
                    scheme.primary.copy(alpha = 0.24f),
                    scheme.primary.copy(alpha = 0.46f),
                    scheme.primary.copy(alpha = 0.72f),
                    scheme.primary,
                ).forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .continuousBackground(col, 3.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Spacer(Modifier.width(2.dp))
                NexioText("多", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** ⑤ 打断原因横向 G2 进度条排行。 */
@Composable
fun AbandonReasonChart(
    reasons: List<ReasonStat>,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    if (reasons.isEmpty()) {
        NexioText(
            text = "太棒了，当前范围内没有中途放弃记录",
            style = NexioTheme.textStyles.body2,
            color = scheme.onSurfaceVariantSummary,
            modifier = modifier.padding(vertical = 8.dp),
        )
        return
    }
    val total = reasons.sumOf { it.count }.coerceAtLeast(1)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        reasons.forEachIndexed { idx, stat ->
            val ratio = (stat.count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NexioText(stat.reason, style = NexioTheme.textStyles.body2, color = scheme.onSurface)
                    NexioText(
                        text = "${stat.count} 次 · ${((ratio * 100)).toInt()}%",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .continuousBackground(semantics.nestedSurface, 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio.coerceAtLeast(0.05f))
                            .height(8.dp)
                            .continuousBackground(semantics.chartPalette[idx % semantics.chartPalette.size], 4.dp),
                    )
                }
            }
        }
    }
}

/** ⑥ 近 14 天起床 / 睡眠双趋势图 + 目标参考虚线。 */
@Composable
fun SleepWakeTrendChart(
    title: String,
    points: List<SleepWakePoint>,
    thresholdMinutes: Int,
    accentColor: Color,
    minMinute: Int,
    maxMinute: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val validPoints = points.mapNotNull { it.minutesOfDay }
    val avgMinutes = if (validPoints.isNotEmpty()) validPoints.average().toInt() else null
    val range = (maxMinute - minMinute).coerceAtLeast(60).toFloat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(title, style = NexioTheme.textStyles.body2, color = scheme.onSurface)
            NexioText(
                text = if (avgMinutes != null) {
                    "平均 ${"%02d:%02d".format(avgMinutes / 60, avgMinutes % 60)} · 目标 ${"%02d:%02d".format(thresholdMinutes / 60, thresholdMinutes % 60)}"
                } else {
                    "目标 ${"%02d:%02d".format(thresholdMinutes / 60, thresholdMinutes % 60)} · 暂无记录"
                },
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .drawWithCache {
                    val leftPad = 6.dp.toPx()
                    val rightPad = 6.dp.toPx()
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val w = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val h = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val threshY = topPad + h * ((thresholdMinutes - minMinute) / range).coerceIn(0f, 1f)
                    val threshColor = accentColor.copy(alpha = 0.5f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    val lineStrokeW = 2.2.dp.toPx()
                    val dotRadius = 3.6.dp.toPx()
                    val stepX = if (points.size > 1) w / (points.size - 1) else 0f

                    val linePath = Path()
                    val dotCenters = ArrayList<Offset>(points.size)
                    val dotColors = ArrayList<Color>(points.size)
                    var connected = false
                    points.forEachIndexed { idx, pt ->
                        val m = pt.minutesOfDay
                        if (m != null) {
                            val x = leftPad + idx * stepX
                            val y = topPad + h * ((m - minMinute) / range).coerceIn(0f, 1f)
                            if (!connected) {
                                linePath.moveTo(x, y)
                                connected = true
                            } else {
                                linePath.lineTo(x, y)
                            }
                            dotCenters.add(Offset(x, y))
                            dotColors.add(if (pt.isEarly) semantics.positive else semantics.warning)
                        } else {
                            connected = false
                        }
                    }
                    val lineStroke = Stroke(width = lineStrokeW, cap = StrokeCap.Round)

                    onDrawBehind {
                        drawLine(
                            color = threshColor,
                            start = Offset(leftPad, threshY),
                            end = Offset(size.width - rightPad, threshY),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect,
                        )
                        if (dotCenters.size > 1) {
                            drawPath(path = linePath, color = accentColor, style = lineStroke)
                        }
                        for (i in dotCenters.indices) {
                            drawCircle(color = dotColors[i], radius = dotRadius, center = dotCenters[i])
                        }
                    }
                },
        )
    }
}

/** ⑦ 本周 7 天迷你柱状图（全 G2 连续圆角，零 drawRoundRect）+ 跳转周纵览入口。 */
@Composable
fun WeekMiniBarCard(
    labels: List<String>,
    daySeconds: List<Int>,
    todayIndex: Int,
    onJumpWeekOverview: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val maxSec = (daySeconds.maxOrNull() ?: 0).coerceAtLeast(1)
    val weekTotal = daySeconds.sum()

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexioText("本周节奏速览", style = NexioTheme.textStyles.headline2, color = scheme.onSurface)
                NexioText(
                    text = "本周有效专注 ${formatDurationShort(weekTotal)}",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            FlatTextButton(
                text = "周纵览",
                onClick = onJumpWeekOverview,
                textColor = scheme.primary,
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                minWidth = 68.dp,
                minHeight = 34.dp,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            daySeconds.forEachIndexed { idx, sec ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .fillMaxHeight()
                            .continuousBackground(semantics.nestedSurface, 6.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (sec > 0) {
                            val ratio = (sec.toFloat() / maxSec.toFloat()).coerceIn(0.08f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(ratio)
                                    .continuousBackground(
                                        if (idx == todayIndex) scheme.primary else scheme.primary.copy(alpha = 0.65f),
                                        6.dp,
                                    ),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { idx, label ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.footnote2,
                        color = if (idx == todayIndex) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
