package com.snuff.glaze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.TodoDefaultSegment
import com.snuff.glaze.data.model.TodoGestureMode
import com.snuff.glaze.data.model.TodoSwipeAction
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.RegisterSubPageDialogBackdrop
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick

/**
 * 待办列表偏好设置页（含 V3-M1 快捷手势模式、左右滑动作定制与标签管理入口）。
 */
@Composable
fun TodoPreferencesScreen(
    settings: GlazeSettings,
    tagsCount: Int = 0,
    onSelectDefaultSegment: (TodoDefaultSegment) -> Unit = {},
    onToggleTodayCarryOver: (Boolean) -> Unit = {},
    onToggleDefaultHideNextDay: (Boolean) -> Unit,
    onToggleFixedSortOrder: (Boolean) -> Unit,
    onToggleHideStrikethrough: (Boolean) -> Unit,
    onToggleRememberExpand: (Boolean) -> Unit,
    onSelectGestureMode: (TodoGestureMode) -> Unit = {},
    onSelectLeftSwipeAction: (TodoSwipeAction) -> Unit = {},
    onSelectRightSwipeAction: (TodoSwipeAction) -> Unit = {},
    onOpenTagManager: () -> Unit = {},
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    RegisterSubPageDialogBackdrop(pageBackdrop)
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    val pageRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.defaultHideNextDay,
        settings.fixedSortOrder,
        settings.hideStrikethrough,
        settings.rememberCollectionExpand,
        settings.defaultTodoSegment,
        settings.todayCarryOver,
        settings.todoGestureMode,
        settings.todoLeftSwipeAction,
        settings.todoRightSwipeAction,
        tagsCount,
        settleTick,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
            settings.defaultHideNextDay,
            settings.fixedSortOrder,
            settings.hideStrikethrough,
            settings.rememberCollectionExpand,
            settings.defaultTodoSegment,
            settings.todayCarryOver,
            settings.todoGestureMode,
            settings.todoLeftSwipeAction,
            settings.todoRightSwipeAction,
            tagsCount,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                        item(key = "todo_today_prefs") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("今天 / 聚焦")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    OptionDropdownMenu(
                                        title = "待办页默认落点",
                                        entry = DropdownEntry(
                                            items = TodoDefaultSegment.entries.map { seg ->
                                                DropdownItem(
                                                    text = seg.label,
                                                    selected = settings.defaultTodoSegment == seg,
                                                    onClick = { onSelectDefaultSegment(seg) },
                                                )
                                            },
                                        ),
                                        liquidGlassBackdrop = dialogBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    SwitchPreference(
                                        checked = settings.todayCarryOver,
                                        onCheckedChange = onToggleTodayCarryOver,
                                        title = "跨天未完成自动顺延",
                                        summary = "关闭后「今天」仅展示当日加入的待办",
                                    )
                                }
                            }
                        }

                        item(key = "todo_pref_switches") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("显示与排序")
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
                                    SwitchPreference(
                                        checked = settings.fixedSortOrder,
                                        onCheckedChange = onToggleFixedSortOrder,
                                        title = "固定排序",
                                        summary = "已完成的待办不再自动移动至列表底部",
                                    )
                                    SwitchPreference(
                                        checked = settings.hideStrikethrough,
                                        onCheckedChange = onToggleHideStrikethrough,
                                        title = "不在已完成待办上划横线",
                                        summary = "仅以淡色区分完成状态",
                                    )
                                    SwitchPreference(
                                        checked = settings.rememberCollectionExpand,
                                        onCheckedChange = onToggleRememberExpand,
                                        title = "记住待办集展开状态",
                                        summary = "重启后保持每个待办集的折叠偏好",
                                    )
                                }
                            }
                        }

                        item(key = "todo_gesture_prefs") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("快捷手势")
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .cardContentSize(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    OptionDropdownMenu(
                                        title = "手势模式",
                                        entry = DropdownEntry(
                                            items = TodoGestureMode.entries.map { mode ->
                                                DropdownItem(
                                                    text = mode.label,
                                                    selected = settings.todoGestureMode == mode,
                                                    onClick = { onSelectGestureMode(mode) },
                                                )
                                            },
                                        ),
                                        liquidGlassBackdrop = dialogBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    CardExpand(visible = settings.todoGestureMode == TodoGestureMode.SWIPE) {
                                        Column(Modifier.fillMaxWidth()) {
                                            OptionDropdownMenu(
                                                title = "左滑动作",
                                                entry = DropdownEntry(
                                                    items = TodoSwipeAction.entries.map { action ->
                                                        DropdownItem(
                                                            text = action.label,
                                                            selected = settings.todoLeftSwipeAction == action,
                                                            onClick = { onSelectLeftSwipeAction(action) },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            OptionDropdownMenu(
                                                title = "右滑动作（无动作时留给切页）",
                                                entry = DropdownEntry(
                                                    items = TodoSwipeAction.entries.map { action ->
                                                        DropdownItem(
                                                            text = action.label,
                                                            selected = settings.todoRightSwipeAction == action,
                                                            onClick = { onSelectRightSwipeAction(action) },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "todo_tag_manage") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("分类与标签")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    ArrowPreference(
                                        title = "管理待办标签",
                                        summary = "新建、编辑或删除彩色分类标签",
                                        endActions = {
                                            NexioText(
                                                text = "$tagsCount 个",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = onOpenTagManager,
                                    )
                                }
                            }
                        }
                    }
                }
            }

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
                startAction = if (LocalEmbeddedInSplitPane.current) null else { backdropAlpha, shadowAlpha ->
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
