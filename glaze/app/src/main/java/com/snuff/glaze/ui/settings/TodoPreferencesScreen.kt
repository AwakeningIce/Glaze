package com.snuff.glaze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick

/**
 * 待办列表偏好设置页（由「我的」页内联开关独立而来，对齐清晰分组结构）。
 */
@Composable
fun TodoPreferencesScreen(
    settings: GlazeSettings,
    onToggleDefaultHideNextDay: (Boolean) -> Unit,
    onToggleFixedSortOrder: (Boolean) -> Unit,
    onToggleHideStrikethrough: (Boolean) -> Unit,
    onToggleRememberExpand: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)

    val pageRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.defaultHideNextDay,
        settings.fixedSortOrder,
        settings.hideStrikethrough,
        settings.rememberCollectionExpand,
        settleTick,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
            settings.defaultHideNextDay,
            settings.fixedSortOrder,
            settings.hideStrikethrough,
            settings.rememberCollectionExpand,
            settleTick,
        )
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 统一静态极光背景 + 列表内容采样层（0.5x 离屏录制，静止零重录）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = pageRecordKey,
                        mustRecord = pageMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .scrollEdge(listState, scrollBehavior)
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            top = topBarContentTopPadding(scrollBehavior),
                            start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                            end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                            bottom = 36.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "todo_pref_switches") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                SwitchPreference(
                                    checked = settings.defaultHideNextDay,
                                    onCheckedChange = onToggleDefaultHideNextDay,
                                    title = "默认勾选「完成后次日不显示」",
                                    summary = "仅作用于新建的普通待办",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.fixedSortOrder,
                                    onCheckedChange = onToggleFixedSortOrder,
                                    title = "固定排序",
                                    summary = "已完成的待办不再自动移动至列表底部",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.hideStrikethrough,
                                    onCheckedChange = onToggleHideStrikethrough,
                                    title = "不在已完成待办上划横线",
                                    summary = "仅以淡色区分完成状态",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.rememberCollectionExpand,
                                    onCheckedChange = onToggleRememberExpand,
                                    title = "记住待办集展开状态",
                                    summary = "重启后保持每个待办集的折叠偏好",
                                )
                            }
                        }
                    }
                }
            }

            // 顶栏（兄弟节点，采样 pageBackdrop）
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "待办列表偏好",
                largeTitle = "待办列表偏好",
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )
        }
    }
}
