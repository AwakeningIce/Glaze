package com.snuff.glaze.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.GuardActionType
import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardUnlockLog
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarSourceType
import com.snuff.glaze.ui.components.GlazeEmptyCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 统计页第 4 分段「屏幕趋势」（V5-M5 完整版）：
 * 1. 今日守护与克制概览
 * 2. 近 7 日 24 小时易刷手机时段分布柱状图（Canvas）
 * 3. 近 4 周（28 天）星光点亮平滑趋势面积图（Canvas）
 * 4. 星星获取来源占比可视化进度条
 * 5. 受限应用近 7 日克制率排行明细
 */
@Composable
fun ScreenTrendSection(
    rules: List<GuardAppRule>,
    unlockLogs: List<GuardUnlockLog>,
    starRecords: List<StarCollectionRecord>,
    todaySettlement: String,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
) {
    val scheme = NexioTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    val todayDate = remember(todaySettlement) {
        runCatching { LocalDate.parse(todaySettlement) }.getOrDefault(LocalDate.now())
    }
    val sevenDaysAgoStr = remember(todayDate) { todayDate.minusDays(6).toString() }

    val todayLogs = remember(unlockLogs, todaySettlement) {
        unlockLogs.filter { it.businessDate == todaySettlement }
    }
    val last7Logs = remember(unlockLogs, sevenDaysAgoStr) {
        unlockLogs.filter { it.businessDate >= sevenDaysAgoStr }
    }

    val interceptedCount = remember(todayLogs) {
        todayLogs.count { it.actionType == GuardActionType.INTERCEPTED }
    }
    val exitCount = remember(todayLogs) {
        todayLogs.count {
            it.actionType == GuardActionType.RESTRAINED_EXIT || it.actionType == GuardActionType.JUMPED_SUGGESTED
        }
    }
    val unlockCount = remember(todayLogs) {
        todayLogs.count {
            it.actionType == GuardActionType.TEMP_UNLOCK || it.actionType == GuardActionType.EXTRA_GRANT
        }
    }
    val restrainRateToday = remember(exitCount, unlockCount) {
        val total = exitCount + unlockCount
        if (total == 0) 100 else (exitCount * 100 / total).coerceIn(0, 100)
    }

    // 近 7 日 24 小时易刷手机高发分布（拦截/放行/缓冲均计入冲动触达）
    val hourlyBuckets = remember(last7Logs, zone) {
        val arr = IntArray(24)
        last7Logs.forEach { log ->
            if (log.actionType == GuardActionType.INTERCEPTED ||
                log.actionType == GuardActionType.TEMP_UNLOCK ||
                log.actionType == GuardActionType.EXTRA_GRANT
            ) {
                val h = Instant.ofEpochMilli(log.createdAt).atZone(zone).hour.coerceIn(0, 23)
                arr[h]++
            }
        }
        arr
    }
    val peakHour = remember(hourlyBuckets) {
        val maxVal = hourlyBuckets.maxOrNull() ?: 0
        if (maxVal == 0) -1 else hourlyBuckets.indexOfFirst { it == maxVal }
    }

    // 近 28 天星光点亮曲线
    val dailyStars28 = remember(starRecords, todayDate) {
        val byDate = starRecords.groupingBy { it.businessDate }.eachCount()
        IntArray(28) { idx ->
            val d = todayDate.minusDays((27 - idx).toLong()).toString()
            byDate[d] ?: 0
        }
    }
    val totalStars28 = remember(dailyStars28) { dailyStars28.sum() }
    val avgStars28 = remember(totalStars28) { totalStars28 / 28f }

    val starSourceCounts = remember(starRecords) {
        StarSourceType.entries.map { src -> src to starRecords.count { it.sourceType == src } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
    }
    val totalStarCount = remember(starRecords) { starRecords.size.coerceAtLeast(1) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            top = topPadding,
            start = startPadding,
            end = endPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 今日克制概览
        item(key = "trend_today_card") {
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "今日守护与克制概览",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .continuousBackground(scheme.primary.copy(alpha = 0.14f), 999.dp)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            NexioText(
                                text = "克制率 $restrainRateToday%",
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.primary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TrendStatColumn("触发拦截", "$interceptedCount 次")
                        TrendStatColumn("克制退出/跳转", "$exitCount 次")
                        TrendStatColumn("申请放行", "$unlockCount 次")
                    }
                }
            }
        }

        // 2. 近 7 日 24h 易刷手机时段分布图
        item(key = "trend_hourly_chart") {
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "近 7 日易刷手机时段分布",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        NexioText(
                            text = if (peakHour >= 0) "高峰 ${"%02d".format(peakHour)}:00" else "暂无高发时段",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    HourlyImpulseBarChart(
                        buckets = hourlyBuckets,
                        peakHour = peakHour,
                        accentColor = scheme.primary,
                        trackColor = scheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf("00h", "06h", "12h", "18h", "23h").forEach { lbl ->
                            NexioText(
                                text = lbl,
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }

        // 3. 近 4 周星光点亮趋势折线面积图
        item(key = "trend_stars_28d") {
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "近 4 周星光点亮趋势",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        NexioText(
                            text = "共 $totalStars28 颗 · 日均 ${"%.1f".format(avgStars28)}",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    StarTrendAreaChart(
                        values = dailyStars28,
                        accentColor = Color(0xFF4AA3F0),
                        lineSubtle = scheme.onSurfaceVariantSummary.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp),
                    )
                }
            }
        }

        // 4. 星星来源占比分布
        item(key = "trend_source_header") {
            SmallTitle("星星获取来源分布")
        }
        if (starSourceCounts.isEmpty()) {
            item(key = "trend_source_empty") {
                GlazeEmptyCard(
                    icon = NexioIcons.Tasks,
                    title = "暂无星星来源记录",
                    subtitle = "完成专注、待办打卡或克制退出受限应用后，这里会自动统计你的自律星光来源。",
                )
            }
        } else {
            item(key = "trend_source_list") {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        starSourceCounts.forEach { (src, count) ->
                            val ratio = (count.toFloat() / totalStarCount).coerceIn(0.03f, 1f)
                            val barColor = when (src) {
                                StarSourceType.FOCUS -> Color(0xFF4A90FF)
                                StarSourceType.EXIT -> Color(0xFF3FD09A)
                                StarSourceType.JUMP -> Color(0xFF4FD8C4)
                                StarSourceType.TODO -> Color(0xFFFFB36B)
                                StarSourceType.HABIT -> Color(0xFF9E8CFF)
                                StarSourceType.STREAK -> Color(0xFFF28CB1)
                                StarSourceType.TUTORIAL -> Color(0xFF9AA8C7)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NexioText(
                                        text = src.label,
                                        style = NexioTheme.textStyles.body2,
                                        color = scheme.onSurface,
                                    )
                                    NexioText(
                                        text = "$count 颗 · ${(count * 100 / totalStarCount)}%",
                                        style = NexioTheme.textStyles.footnote2,
                                        fontWeight = FontWeight.Medium,
                                        color = barColor,
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                ) {
                                    drawRoundRect(
                                        color = scheme.surfaceContainerHigh,
                                        size = size,
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                    )
                                    drawRoundRect(
                                        color = barColor,
                                        size = Size(size.width * ratio, size.height),
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. 受限应用近 7 日表现排行
        item(key = "trend_apps_header") {
            SmallTitle("受限应用近 7 日克制表现")
        }
        if (rules.isEmpty()) {
            item(key = "trend_apps_empty") {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    NexioText(
                        text = "尚未添加想少用应用规则。前往「守护」Tab 添加后即可在此追踪趋势。",
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val appLogs = last7Logs.filter { it.packageName == rule.packageName }
                val opens = appLogs.count {
                    it.actionType == GuardActionType.TEMP_UNLOCK || it.actionType == GuardActionType.EXTRA_GRANT
                }
                val exits = appLogs.count {
                    it.actionType == GuardActionType.RESTRAINED_EXIT || it.actionType == GuardActionType.JUMPED_SUGGESTED
                }
                val rate = if (exits + opens == 0) 100 else (exits * 100 / (exits + opens))
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                NexioText(
                                    text = rule.appLabel,
                                    style = NexioTheme.textStyles.body1,
                                    color = scheme.onSurface,
                                )
                                NexioText(
                                    text = "7 日克制 $exits 次 · 放行 $opens 次 · 克制率 $rate%",
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                            NexioText(
                                text = "连胜 ${rule.streakDays} 天",
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.primary,
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp),
                        ) {
                            drawRoundRect(
                                color = scheme.surfaceContainerHigh,
                                size = size,
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            )
                            drawRoundRect(
                                color = if (rate >= 70) Color(0xFF3FD09A) else scheme.primary,
                                size = Size(size.width * (rate / 100f).coerceIn(0.03f, 1f), size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyImpulseBarChart(
    buckets: IntArray,
    peakHour: Int,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val maxVal = (buckets.maxOrNull() ?: 0).coerceAtLeast(1)
        val count = buckets.size
        val gap = 3.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val radius = CornerRadius(barW * 0.45f, barW * 0.45f)

        for (i in 0 until count) {
            val x = i * (barW + gap)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(x, 0f),
                size = Size(barW, size.height),
                cornerRadius = radius,
            )
            val v = buckets[i]
            if (v > 0) {
                val h = (size.height * (v.toFloat() / maxVal)).coerceAtLeast(6.dp.toPx())
                val color = if (i == peakHour) Color(0xFFFF8C6B) else accentColor.copy(alpha = 0.78f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun StarTrendAreaChart(
    values: IntArray,
    accentColor: Color,
    lineSubtle: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val n = values.size
        if (n < 2) return@Canvas
        val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(1).toFloat()
        val avg = values.average().toFloat()
        val padTop = 8.dp.toPx()
        val padBot = 6.dp.toPx()
        val chartH = (size.height - padTop - padBot).coerceAtLeast(1f)
        val stepX = size.width / (n - 1)

        // 均值虚参考线
        val avgY = padTop + chartH * (1f - (avg / maxVal).coerceIn(0f, 1f))
        drawLine(
            color = lineSubtle,
            start = Offset(0f, avgY),
            end = Offset(size.width, avgY),
            strokeWidth = 1.dp.toPx(),
        )

        val pts = List(n) { i ->
            val x = i * stepX
            val y = padTop + chartH * (1f - (values[i] / maxVal).coerceIn(0f, 1f))
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val cur = pts[i]
                val cx = (prev.x + cur.x) / 2f
                cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                startY = padTop,
                endY = size.height,
            ),
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
        pts.last().let { last ->
            drawCircle(color = accentColor, radius = 4.dp.toPx(), center = last)
            drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = last)
        }
    }
}

@Composable
private fun TrendStatColumn(label: String, value: String) {
    val scheme = NexioTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        NexioText(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
        )
    }
}
