package com.snuff.glaze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentColors
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Reset
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.TimerGestureAction
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeDragHandle
import com.snuff.glaze.ui.components.GlazeReorderableColumn
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.todo.TodoSwipeCardBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 界面与交互自定义设置页（极简四栏布局）：
 * 导航 / 统计 / 待办（含实时卡片预览） / 计时，顶部统一提供重置入口弹窗。
 */
@Composable
fun InterfaceCustomizationScreen(
    settings: GlazeSettings,
    prefs: GlazePreferences,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val snackbar = LocalGlazeSnackbar.current
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    var activeSection by remember { mutableIntStateOf(0) }
    var showResetDialog by remember { mutableStateOf(false) }

    val visibleTabs = remember(settings.mainTabOrder, settings.hiddenMainTabs) { settings.visibleMainTabs }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarTotalHeight = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 52.dp

    LaunchedEffect(activeSection) {
        listState.scrollToItem(0)
    }

    // 只读示例待办数据，用于「待办」分栏实时预览密度与元素显隐
    val previewTodo = remember {
        TodoItem(
            id = "__preview_todo__",
            title = "复习高数第 3 章",
            note = "重点整理积分变换例题",
            timerMode = TimerMode.COUNTDOWN,
            durationMinutes = 35,
            tagIds = listOf("__preview_tag__"),
        )
    }
    val previewTags = remember {
        listOf(TodoTag(id = "__preview_tag__", name = "学习", colorArgb = 0xFF3482FF))
    }
    val previewSubtasks = remember {
        listOf(
            TodoSubtask(id = "__preview_st_1__", todoId = "__preview_todo__", title = "回顾概念", completed = true, sortOrder = 0),
            TodoSubtask(id = "__preview_st_2__", todoId = "__preview_todo__", title = "完成课后习题", completed = false, sortOrder = 1),
        )
    }

    val pageRecordKey = remember(
        activeSection,
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.mainTabOrder,
        settings.hiddenMainTabs,
        settings.startupTab,
        settings.statsModuleOrder,
        settings.hiddenStatsModules,
        settings.todoCardDensity,
        settings.todoCardShowNote,
        settings.todoCardShowTags,
        settings.todoCardShowSubtasks,
        settings.todoCardShowQuickActions,
        settings.timerShowSubtasksBtn,
        settings.timerShowClockStyleBtn,
        settings.timerShowBgmBtn,
        settings.timerShowOrientationBtn,
        settings.timerShowFloatingBtn,
        settings.timerSingleTapAction,
        settings.timerDoubleTapAction,
        settleTick,
    ) {
        listOf(
            activeSection,
            isDark,
            settings.useDynamicBg,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
            settings.mainTabOrder,
            settings.hiddenMainTabs,
            settings.startupTab,
            settings.statsModuleOrder,
            settings.hiddenStatsModules,
            settings.todoCardDensity,
            settings.todoCardShowNote,
            settings.todoCardShowTags,
            settings.todoCardShowSubtasks,
            settings.todoCardShowQuickActions,
            settings.timerShowSubtasksBtn,
            settings.timerShowClockStyleBtn,
            settings.timerShowBgmBtn,
            settings.timerShowOrientationBtn,
            settings.timerShowFloatingBtn,
            settings.timerSingleTapAction,
            settings.timerDoubleTapAction,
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
            // 1. 背景采样层（严格与顶部玻璃分段导航分离，防止自采样）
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
                            top = topBarTotalHeight + 12.dp,
                            start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                            end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                            bottom = 36.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (activeSection) {
                            // 0 · 导航
                            0 -> {
                                item(key = "nav_startup") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SmallTitle("启动设置")
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            OptionDropdownMenu(
                                                title = "冷启动默认页",
                                                entry = DropdownEntry(
                                                    items = visibleTabs.map { tab ->
                                                        DropdownItem(
                                                            text = tab.label,
                                                            selected = settings.effectiveStartupTab == tab,
                                                            onClick = { scope.launch { prefs.setStartupTab(tab) } },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                                item(key = "nav_tabs") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SectionHeaderWithHint(
                                            title = "底栏与侧栏",
                                            hint = "按住手柄拖动排序",
                                        )
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            GlazeReorderableColumn(
                                                items = settings.mainTabOrder,
                                                key = { it.name },
                                                parentListState = listState,
                                                dragCornerRadius = 14.dp,
                                                onReorderFinished = { newOrder ->
                                                    scope.launch { prefs.setMainTabOrder(newOrder) }
                                                },
                                            ) { _, tab ->
                                                val isHidden = !tab.required && tab in settings.hiddenMainTabs
                                                DraggableToggleRow(
                                                    title = tab.label,
                                                    summary = if (tab.required) "核心页面" else null,
                                                    checked = !isHidden,
                                                    switchEnabled = !tab.required,
                                                    isDragging = isDragging,
                                                    dragHandleModifier = dragHandleModifier,
                                                    onCheckedChange = { checked ->
                                                        scope.launch { prefs.setMainTabHidden(tab, !checked) }
                                                    },
                                                )
                                            }
                                            BasicComponent(
                                                title = "恢复默认导航",
                                                titleColor = BasicComponentColors(
                                                    color = scheme.primary,
                                                    disabledColor = scheme.primary.copy(alpha = 0.4f),
                                                ),
                                                onClick = {
                                                    scope.launch { prefs.resetMainTabCustomization() }
                                                    snackbar?.show("已恢复默认导航")
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            // 1 · 统计
                            1 -> {
                                item(key = "stats_modules") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SectionHeaderWithHint(
                                            title = "图表模块",
                                            hint = "已启用 ${settings.visibleStatsModules.size}/${settings.statsModuleOrder.size} · 拖动排序",
                                        )
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            GlazeReorderableColumn(
                                                items = settings.statsModuleOrder,
                                                key = { it.name },
                                                parentListState = listState,
                                                dragCornerRadius = 14.dp,
                                                onReorderFinished = { newOrder ->
                                                    scope.launch { prefs.setStatsModuleOrder(newOrder) }
                                                },
                                            ) { _, module ->
                                                val visible = module !in settings.hiddenStatsModules
                                                DraggableToggleRow(
                                                    title = module.label,
                                                    summary = null,
                                                    checked = visible,
                                                    switchEnabled = true,
                                                    isDragging = isDragging,
                                                    dragHandleModifier = dragHandleModifier,
                                                    onCheckedChange = { checked ->
                                                        scope.launch { prefs.setStatsModuleHidden(module, !checked) }
                                                    },
                                                )
                                            }
                                            BasicComponent(
                                                title = "恢复默认图表",
                                                titleColor = BasicComponentColors(
                                                    color = scheme.primary,
                                                    disabledColor = scheme.primary.copy(alpha = 0.4f),
                                                ),
                                                onClick = {
                                                    scope.launch { prefs.resetStatsModules() }
                                                    snackbar?.show("已恢复默认统计图表")
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            // 2 · 待办（含实时卡片预览）
                            2 -> {
                                item(key = "todo_live_preview") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SmallTitle("实时预览")
                                        TodoSwipeCardBody(
                                            item = previewTodo,
                                            collectionName = "日常计划",
                                            tags = previewTags,
                                            subtasks = previewSubtasks,
                                            hideStrikethrough = settings.hideStrikethrough,
                                            habitCheckedToday = false,
                                            habitPeriodProgress = 0.0,
                                            density = settings.todoCardDensity,
                                            showNote = settings.todoCardShowNote,
                                            showTags = settings.todoCardShowTags,
                                            showSubtasks = settings.todoCardShowSubtasks,
                                            showQuickActions = settings.todoCardShowQuickActions,
                                            onClick = {},
                                            onPrimaryAction = {},
                                            onTogglePin = {},
                                            onMerge = {},
                                            onToggleSubtask = {},
                                            onAddSubtask = {},
                                        )
                                    }
                                }
                                item(key = "todo_density_elements") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SmallTitle("密度与元素")
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            OptionDropdownMenu(
                                                title = "卡片显示密度",
                                                summary = settings.todoCardDensity.summary,
                                                entry = DropdownEntry(
                                                    items = TodoCardDensity.entries.map { d ->
                                                        DropdownItem(
                                                            text = d.label,
                                                            selected = settings.todoCardDensity == d,
                                                            onClick = { scope.launch { prefs.setTodoCardDensity(d) } },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            SwitchPreference(
                                                checked = settings.todoCardShowNote,
                                                onCheckedChange = { scope.launch { prefs.setTodoCardShowNote(it) } },
                                                title = "显示备注预览",
                                            )
                                            SwitchPreference(
                                                checked = settings.todoCardShowTags,
                                                onCheckedChange = { scope.launch { prefs.setTodoCardShowTags(it) } },
                                                title = "显示彩色标签",
                                            )
                                            SwitchPreference(
                                                checked = settings.todoCardShowSubtasks,
                                                onCheckedChange = { scope.launch { prefs.setTodoCardShowSubtasks(it) } },
                                                title = "显示子步骤进度",
                                            )
                                            SwitchPreference(
                                                checked = settings.todoCardShowQuickActions,
                                                onCheckedChange = { scope.launch { prefs.setTodoCardShowQuickActions(it) } },
                                                title = "显示右侧快捷按钮",
                                                summary = "隐藏后可点详情或左滑操作",
                                            )
                                        }
                                    }
                                }
                            }

                            // 3 · 计时
                            else -> {
                                item(key = "timer_toolbar_btns") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SmallTitle("顶栏工具按钮")
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            SwitchPreference(
                                                checked = settings.timerShowSubtasksBtn,
                                                onCheckedChange = { scope.launch { prefs.setTimerShowSubtasksBtn(it) } },
                                                title = "子步骤进度",
                                                summary = "有子步骤时显示",
                                            )
                                            SwitchPreference(
                                                checked = settings.timerShowClockStyleBtn,
                                                onCheckedChange = { scope.launch { prefs.setTimerShowClockStyleBtn(it) } },
                                                title = "切换时钟风格",
                                            )
                                            SwitchPreference(
                                                checked = settings.timerShowBgmBtn,
                                                onCheckedChange = { scope.launch { prefs.setTimerShowBgmBtn(it) } },
                                                title = "白噪音静音",
                                            )
                                            SwitchPreference(
                                                checked = settings.timerShowOrientationBtn,
                                                onCheckedChange = { scope.launch { prefs.setTimerShowOrientationBtn(it) } },
                                                title = "横竖屏切换",
                                            )
                                            SwitchPreference(
                                                checked = settings.timerShowFloatingBtn,
                                                onCheckedChange = { scope.launch { prefs.setTimerShowFloatingBtn(it) } },
                                                title = "迷你悬浮窗",
                                            )
                                        }
                                    }
                                }
                                item(key = "timer_gestures") {
                                    Column(Modifier.fillMaxWidth()) {
                                        SmallTitle("时钟区域手势")
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            insideMargin = PaddingValues(0.dp),
                                        ) {
                                            OptionDropdownMenu(
                                                title = "单击时钟区域",
                                                entry = DropdownEntry(
                                                    items = TimerGestureAction.entries.map { action ->
                                                        DropdownItem(
                                                            text = action.label,
                                                            selected = settings.timerSingleTapAction == action,
                                                            onClick = { scope.launch { prefs.setTimerSingleTapAction(action) } },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            OptionDropdownMenu(
                                                title = "双击时钟区域",
                                                entry = DropdownEntry(
                                                    items = TimerGestureAction.entries.map { action ->
                                                        DropdownItem(
                                                            text = action.label,
                                                            selected = settings.timerDoubleTapAction == action,
                                                            onClick = { scope.launch { prefs.setTimerDoubleTapAction(action) } },
                                                        )
                                                    },
                                                ),
                                                liquidGlassBackdrop = dialogBackdrop,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            NexioText(
                                                text = "全黑沉浸时，首次轻触始终优先退出沉浸",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 顶部固定渐进模糊 + 标题栏 + 玻璃分段 4 栏（兄弟节点，零自采样）
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                height = topBarTotalHeight + 8.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {}

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                CollapsibleTopAppBar(
                    title = "界面与交互自定义",
                    showLargeTitle = false,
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
                    endAction = { backdropAlpha, shadowAlpha ->
                        IconButton(
                            onClick = { showResetDialog = true },
                            backdrop = pageBackdrop,
                            icon = NexioIcons.Reset,
                            contentDescription = "恢复全部默认",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    SegmentedControl(
                        options = listOf("导航", "统计", "待办", "计时"),
                        selectedIndex = activeSection,
                        onSelect = { activeSection = it },
                        backdrop = pageBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 3. 顶栏一键重置确认弹窗
            OverlayDialog(
                show = showResetDialog,
                title = "恢复默认设置",
                summary = "将导航顺序、统计图表、待办密度与计时手势全部还原为默认配置。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showResetDialog = false },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatTextButton(
                        text = "取消",
                        onClick = { showResetDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "恢复默认",
                        onClick = {
                            showResetDialog = false
                            scope.launch {
                                prefs.resetAllInterfaceCustomization()
                                snackbar?.show("已恢复默认界面与交互设置")
                            }
                        },
                        textColor = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderWithHint(
    title: String,
    hint: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SmallTitle(title)
        NexioText(
            text = hint,
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(end = 16.dp),
        )
    }
}

@Composable
private fun DraggableToggleRow(
    title: String,
    summary: String?,
    checked: Boolean,
    switchEnabled: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlazeDragHandle(
            modifier = dragHandleModifier,
            active = isDragging,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                color = if (checked) scheme.onSurface else scheme.onSurfaceVariant,
            )
            if (!summary.isNullOrBlank()) {
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
        }
        Switch(
            checked = checked,
            enabled = switchEnabled,
            onCheckedChange = if (switchEnabled) onCheckedChange else null,
        )
    }
}
