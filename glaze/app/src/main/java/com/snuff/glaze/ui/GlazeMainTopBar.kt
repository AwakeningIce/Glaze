package com.snuff.glaze.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Reset
import com.haooz.nexioui.icon.extended.ScreenMirroring
import com.haooz.nexioui.icon.extended.Search
import com.haooz.nexioui.icon.extended.Sort
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.searchbar.SearchBar
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.TodoItem
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 主界面顶栏与渐进模糊宿主（beta-0.44：按 pagerState 实时偏移量与下方页面 100% 像素级同步平移）。
 *
 * 严格保持在 `pageBackdrop` 录制层的外部兄弟层，确保零采样环路。
 */
@Composable
internal fun BoxScope.GlazeMainTopBar(
    visibleTabs: List<GlazeMainTab>,
    pagerState: PagerState,
    wide: Boolean,
    topBarMode: Boolean,
    statusBarTop: Dp,
    baseTopInset: Dp,
    animatedTodoExtraTop: Dp,
    startPadding: Dp,
    endPadding: Dp,
    navRailInset: Dp,
    pageBackdrop: GlassBackdrop,
    navSampleTrack: () -> Float,
    todoScrollBehavior: SharedScrollBehavior,
    timelineScrollBehavior: SharedScrollBehavior,
    statsScrollBehavior: SharedScrollBehavior,
    meScrollBehavior: SharedScrollBehavior,
    todoSegment: Int,
    onTodoSegmentChange: (Int) -> Unit,
    guardSegment: Int,
    onGuardSegmentChange: (Int) -> Unit,
    statsSegment: Int,
    onStatsSegmentChange: (Int) -> Unit,
    guardScrollBehavior: SharedScrollBehavior,
    starScrollBehavior: SharedScrollBehavior,
    onToggleTimelineReverse: () -> Unit,
    onTimelineToday: (LocalDate) -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onOpenShieldSettings: () -> Unit,
    onAddGuardItem: () -> Unit,
    onOpenStarArchive: () -> Unit,
    starHideChrome: Boolean,
    onOpenStarControlSheet: () -> Unit,
    onToggleStarHideChrome: () -> Unit,
    searchVisible: Boolean,
    onSearchVisibleChange: (Boolean) -> Unit,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    todos: List<TodoItem>,
    onOpenTodoDetail: (TodoItem) -> Unit,
    onOpenBreathe: () -> Unit,
    onOpenClockOn: () -> Unit,
    onAddPrimary: () -> Unit,
    onOpenManualSession: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme

    BoxWithConstraints(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxSize()
            .clipToBounds(),
    ) {
        val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        visibleTabs.forEachIndexed { index, tab ->
            key(tab.name) {
                val isVisibleForBar by remember(pagerState, index) {
                    derivedStateOf {
                        index == pagerState.currentPage ||
                            index == pagerState.targetPage ||
                            (pagerState.isScrollInProgress && abs(index - pagerState.currentPage) <= 1)
                    }
                }
                if (isVisibleForBar) {
                    val tabScrollBehavior = when (tab) {
                        GlazeMainTab.TODO -> todoScrollBehavior
                        GlazeMainTab.GUARD -> guardScrollBehavior
                        GlazeMainTab.STAR -> starScrollBehavior
                        GlazeMainTab.STATS -> if (statsSegment == 1 || statsSegment == 2) timelineScrollBehavior else statsScrollBehavior
                        GlazeMainTab.ME -> meScrollBehavior
                    }
                    val tabSplitLeftFraction = when {
                        wide && tab == GlazeMainTab.TODO && todoSegment in 0..2 -> 0.45f
                        wide && tab == GlazeMainTab.ME -> 0.38f
                        else -> 1f
                    }
                    val tabHasLargeTitle = tab == GlazeMainTab.ME && !wide
                    val tabBarHeight = when {
                        tabHasLargeTitle -> 96.dp
                        else -> CollapsibleTopAppBarDefaults.CollapsedHeight
                    }
                    val tabExtraTop = when (tab) {
                        GlazeMainTab.TODO -> animatedTodoExtraTop
                        GlazeMainTab.GUARD -> 56.dp
                        GlazeMainTab.STATS -> 56.dp
                        else -> 0.dp
                    }
                    val isFixedHeaderTab = tab != GlazeMainTab.ME
                    val targetTopBlurHeight = statusBarTop + tabBarHeight + baseTopInset + tabExtraTop +
                        if (isFixedHeaderTab) 8.dp else 0.dp
                    val animatedTopBlurHeight by animateDpAsState(
                        targetValue = targetTopBlurHeight,
                        animationSpec = tween(durationMillis = 180),
                        label = "TopBlurHeight_${tab.name}",
                    )
                    val topBlurHeight = if (isFixedHeaderTab) animatedTopBlurHeight else targetTopBlurHeight
                    val topBarMaterial = rememberTopBarMaterialState(tabScrollBehavior)
                    val showTopSearch = tab == GlazeMainTab.TODO && todoSegment == 1 && searchVisible
                    val topBarStartPad = if (wide && tabSplitLeftFraction < 1f) 16.dp else startPadding
                    val topBarEndPad = if (wide && tabSplitLeftFraction < 1f) 10.dp else endPadding

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset {
                                val currentPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                IntOffset(((index - currentPos) * pageWidthPx).roundToInt(), 0)
                            },
                    ) {
                        // 每页独立渐进模糊条，随顶栏与页面同步平移（星空主舞台保持完全通透）
                        if (tab == GlazeMainTab.STAR) {
                            // 全屏星空不叠加厚重模糊底条
                        } else if (wide && tabSplitLeftFraction < 1f) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(start = navRailInset),
                            ) {
                                ProgressiveBlurTopBar(
                                    backdrop = pageBackdrop,
                                    height = topBlurHeight,
                                    sampleTrack = navSampleTrack,
                                    modifier = Modifier.weight(tabSplitLeftFraction),
                                ) {}
                                Spacer(Modifier.weight(1f - tabSplitLeftFraction))
                            }
                        } else {
                            ProgressiveBlurTopBar(
                                backdrop = pageBackdrop,
                                height = topBlurHeight,
                                sampleTrack = navSampleTrack,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(),
                            ) {}
                        }

                        val topBarContainerModifier = if (wide && tabSplitLeftFraction < 1f) {
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = baseTopInset, start = navRailInset)
                        } else {
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = baseTopInset)
                        }

                        Box(modifier = topBarContainerModifier) {
                            val topBarContent: @Composable () -> Unit = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    when (tab) {
                                        GlazeMainTab.TODO -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                    .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                    .padding(start = topBarStartPad, end = topBarEndPad),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                NexioText(
                                                    text = "Glaze",
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                TodoTopBarActions(
                                                    wideSplit = wide && tabSplitLeftFraction < 1f,
                                                    showSearchToggle = todoSegment == 1,
                                                    pageBackdrop = pageBackdrop,
                                                    alphaProvider = topBarMaterial.alpha,
                                                    onToggleSearch = {
                                                        val next = !searchVisible
                                                        onSearchVisibleChange(next)
                                                        if (!next) {
                                                            onSearchExpandedChange(false)
                                                            onSearchQueryChange("")
                                                        }
                                                    },
                                                    onOpenBreathe = onOpenBreathe,
                                                    onOpenClockOn = onOpenClockOn,
                                                    onAddPrimary = onAddPrimary,
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = topBarStartPad, end = topBarEndPad, top = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                SegmentedControl(
                                                    options = listOf("今天", "待办", "待办集", "倒数日"),
                                                    selectedIndex = todoSegment,
                                                    onSelect = onTodoSegmentChange,
                                                    backdrop = pageBackdrop,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                if (showTopSearch) {
                                                    val searchMatches = remember(todos, searchQuery) {
                                                        val q = searchQuery.trim()
                                                        if (q.isEmpty()) emptyList()
                                                        else todos.filter {
                                                            it.title.contains(q, ignoreCase = true) ||
                                                                it.note.contains(q, ignoreCase = true)
                                                        }.take(6)
                                                    }
                                                    SearchBar(
                                                        inputField = {
                                                            InputField(
                                                                query = searchQuery,
                                                                onQueryChange = onSearchQueryChange,
                                                                onSearch = { onSearchExpandedChange(false) },
                                                                expanded = searchExpanded,
                                                                onExpandedChange = onSearchExpandedChange,
                                                                label = "搜索待办名称或备注",
                                                                backdrop = pageBackdrop,
                                                                backdropAlpha = 1f,
                                                            )
                                                        },
                                                        expanded = searchExpanded,
                                                        onExpandedChange = onSearchExpandedChange,
                                                        actionIcon = NexioIcons.Basic.Close,
                                                        onActionClick = {
                                                            onSearchExpandedChange(false)
                                                            onSearchVisibleChange(false)
                                                            onSearchQueryChange("")
                                                        },
                                                        backdrop = pageBackdrop,
                                                        backdropAlpha = 1f,
                                                        insideMargin = DpSize(0.dp, 0.dp),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        if (searchQuery.isNotBlank()) {
                                                            Card(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(top = 8.dp),
                                                                insideMargin = PaddingValues(0.dp),
                                                            ) {
                                                                if (searchMatches.isEmpty()) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .padding(vertical = 18.dp),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        NexioText(
                                                                            text = "未找到匹配待办",
                                                                            style = NexioTheme.textStyles.footnote1,
                                                                            color = scheme.onSurfaceVariantSummary,
                                                                        )
                                                                    }
                                                                } else {
                                                                    searchMatches.forEach { item ->
                                                                        BasicComponent(
                                                                            title = item.title,
                                                                            summary = item.note.ifBlank { item.type.label },
                                                                            onClick = {
                                                                                onSearchExpandedChange(false)
                                                                                onOpenTodoDetail(item)
                                                                            },
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        GlazeMainTab.GUARD -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                    .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                    .padding(start = startPadding, end = endPadding),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                NexioText(
                                                    text = "守护",
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                GuardTopBarActions(
                                                    pageBackdrop = pageBackdrop,
                                                    alphaProvider = topBarMaterial.alpha,
                                                    onOpenPermissionCenter = onOpenPermissionCenter,
                                                    onOpenShieldSettings = onOpenShieldSettings,
                                                    onAddGuardItem = onAddGuardItem,
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = startPadding, end = endPadding, top = 4.dp),
                                            ) {
                                                SegmentedControl(
                                                    options = listOf("想少用", "网址", "想多用", "定时"),
                                                    selectedIndex = guardSegment,
                                                    onSelect = onGuardSegmentChange,
                                                    backdrop = pageBackdrop,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }

                                        GlazeMainTab.STAR -> {
                                            NexioTheme(
                                                isDark = true,
                                                colorScheme = NexioDarkColorScheme.copy(primary = scheme.primary),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                        .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                        .padding(start = startPadding, end = endPadding),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    if (starHideChrome) {
                                                        Spacer(Modifier.height(1.dp))
                                                        IconButton(
                                                            onClick = onToggleStarHideChrome,
                                                            backdrop = pageBackdrop,
                                                            icon = NexioIcons.ScreenMirroring,
                                                            contentDescription = "退出纯享模式",
                                                            backdropAlpha = 1f,
                                                            shadowAlpha = 0.6f,
                                                        )
                                                    } else {
                                                        NexioText(
                                                            text = "星空",
                                                            fontSize = 30.sp,
                                                            fontWeight = FontWeight.Normal,
                                                            color = androidx.compose.ui.graphics.Color.White,
                                                            maxLines = 1,
                                                        )
                                                        StarTopBarActions(
                                                            pageBackdrop = pageBackdrop,
                                                            onOpenStarControlSheet = onOpenStarControlSheet,
                                                            onOpenStarArchive = onOpenStarArchive,
                                                            onToggleStarHideChrome = onToggleStarHideChrome,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        GlazeMainTab.STATS -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                    .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                    .padding(start = startPadding, end = endPadding),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                NexioText(
                                                    text = "统计",
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                if (statsSegment == 1) {
                                                    TimelineTopBarActions(
                                                        showTimelineControls = true,
                                                        pageBackdrop = pageBackdrop,
                                                        alphaProvider = topBarMaterial.alpha,
                                                        onTimelineToday = { onTimelineToday(LocalDate.now()) },
                                                        onToggleTimelineReverse = onToggleTimelineReverse,
                                                        onOpenManualSession = onOpenManualSession,
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = startPadding, end = endPadding, top = 4.dp),
                                            ) {
                                                SegmentedControl(
                                                    options = listOf("概览", "时间轴", "周纵览", "屏幕趋势"),
                                                    selectedIndex = statsSegment,
                                                    onSelect = onStatsSegmentChange,
                                                    backdrop = pageBackdrop,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }

                                        GlazeMainTab.ME -> {
                                            CollapsibleTopAppBar(
                                                title = "我的",
                                                largeTitle = "我的",
                                                showLargeTitle = !wide,
                                                titleStartAligned = wide,
                                                titleModifier = if (wide && tabSplitLeftFraction < 1f) {
                                                    Modifier
                                                } else if (wide && !topBarMode) {
                                                    Modifier.padding(start = navRailInset)
                                                } else {
                                                    Modifier
                                                },
                                                scrollBehavior = meScrollBehavior,
                                            )
                                        }
                                    }
                                }
                            }
                            if (wide && tabSplitLeftFraction < 1f) {
                                Row(Modifier.fillMaxWidth()) {
                                    Box(Modifier.weight(tabSplitLeftFraction)) {
                                        topBarContent()
                                    }
                                    Spacer(Modifier.weight(1f - tabSplitLeftFraction))
                                }
                            } else {
                                topBarContent()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 局部下沉 topBarMaterial.alpha() 读取，滚动折叠期间仅重组按钮组自身。 */
@Composable
private fun TodoTopBarActions(
    wideSplit: Boolean,
    showSearchToggle: Boolean,
    pageBackdrop: GlassBackdrop,
    alphaProvider: () -> Float,
    onToggleSearch: () -> Unit,
    onOpenBreathe: () -> Unit,
    onOpenClockOn: () -> Unit,
    onAddPrimary: () -> Unit,
) {
    val btnAlpha = alphaProvider()
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (wideSplit) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showSearchToggle) {
            IconButton(
                onClick = onToggleSearch,
                backdrop = pageBackdrop,
                icon = NexioIcons.Search,
                contentDescription = "搜索待办",
                backdropAlpha = btnAlpha,
                shadowAlpha = btnAlpha,
            )
        }
        IconButton(
            onClick = onOpenBreathe,
            backdrop = pageBackdrop,
            icon = NexioIcons.Stopwatch,
            contentDescription = "小憩呼吸",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
        IconButton(
            onClick = onOpenClockOn,
            backdrop = pageBackdrop,
            icon = NexioIcons.Alarm,
            contentDescription = "作息打卡",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
        IconButton(
            onClick = onAddPrimary,
            backdrop = pageBackdrop,
            icon = NexioIcons.Add,
            contentDescription = "新建",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
    }
}

/** 局部下沉 topBarMaterial.alpha() 读取，滚动折叠期间仅重组时间轴按钮组自身。 */
@Composable
private fun TimelineTopBarActions(
    showTimelineControls: Boolean,
    pageBackdrop: GlassBackdrop,
    alphaProvider: () -> Float,
    onTimelineToday: () -> Unit,
    onToggleTimelineReverse: () -> Unit,
    onOpenManualSession: () -> Unit,
) {
    val btnAlpha = alphaProvider()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTimelineControls) {
            IconButton(
                onClick = onTimelineToday,
                backdrop = pageBackdrop,
                icon = NexioIcons.Reset,
                contentDescription = "回到今日",
                backdropAlpha = btnAlpha,
                shadowAlpha = btnAlpha,
            )
            IconButton(
                onClick = onToggleTimelineReverse,
                backdrop = pageBackdrop,
                icon = NexioIcons.Sort,
                contentDescription = "切换正倒序",
                backdropAlpha = btnAlpha,
                shadowAlpha = btnAlpha,
            )
        }
        IconButton(
            onClick = onOpenManualSession,
            backdrop = pageBackdrop,
            icon = NexioIcons.Add,
            contentDescription = "补录专注",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
    }
}

@Composable
private fun GuardTopBarActions(
    pageBackdrop: GlassBackdrop,
    alphaProvider: () -> Float,
    onOpenPermissionCenter: () -> Unit,
    onOpenShieldSettings: () -> Unit,
    onAddGuardItem: () -> Unit,
) {
    val btnAlpha = alphaProvider()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onOpenPermissionCenter,
            backdrop = pageBackdrop,
            icon = NexioIcons.Alarm,
            contentDescription = "权限中心",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
        IconButton(
            onClick = onOpenShieldSettings,
            backdrop = pageBackdrop,
            icon = NexioIcons.Sort,
            contentDescription = "盾牌设置",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
        IconButton(
            onClick = onAddGuardItem,
            backdrop = pageBackdrop,
            icon = NexioIcons.Add,
            contentDescription = "添加规则",
            backdropAlpha = btnAlpha,
            shadowAlpha = btnAlpha,
        )
    }
}

@Composable
private fun StarTopBarActions(
    pageBackdrop: GlassBackdrop,
    onOpenStarControlSheet: () -> Unit,
    onOpenStarArchive: () -> Unit,
    onToggleStarHideChrome: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onOpenStarControlSheet,
            backdrop = pageBackdrop,
            icon = NexioIcons.Tune,
            contentDescription = "星海控制台",
            backdropAlpha = 1f,
            shadowAlpha = 0.6f,
        )
        IconButton(
            onClick = onOpenStarArchive,
            backdrop = pageBackdrop,
            icon = NexioIcons.Sort,
            contentDescription = "88 星座档案",
            backdropAlpha = 1f,
            shadowAlpha = 0.6f,
        )
        IconButton(
            onClick = onToggleStarHideChrome,
            backdrop = pageBackdrop,
            icon = NexioIcons.ScreenMirroring,
            contentDescription = "纯享模式",
            backdropAlpha = 1f,
            shadowAlpha = 0.6f,
        )
    }
}
