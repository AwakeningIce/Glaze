package com.snuff.glaze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentColors
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.StatsModuleId
import com.snuff.glaze.data.model.TimerGestureAction
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 界面与交互自定义设置页（V3-M2）：
 * 1. 导航顺序、显隐与冷启动默认 Tab（保留核心待办与我的页）
 * 2. 统计页 10 个图表模块动态排序与显隐
 * 3. 待办卡片三档密度与元素显隐
 * 4. 专注计时页顶栏工具按钮显隐与单击/双击手势定制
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

    val visibleTabs = remember(settings.mainTabOrder, settings.hiddenMainTabs) { settings.visibleMainTabs }

    val pageRecordKey = remember(
        isDark,
        settings.useDynamicBg,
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
            isDark,
            settings.useDynamicBg,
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
                        // 1. 导航与启动页
                        item(key = "section_nav_tabs") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("导航与启动页")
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
                                    settings.mainTabOrder.forEachIndexed { idx, tab ->
                                        val isHidden = !tab.required && tab in settings.hiddenMainTabs
                                        val summary = when {
                                            tab.required -> "核心页面，始终保留"
                                            isHidden -> "已隐藏"
                                            else -> "已显示"
                                        }
                                        ReorderToggleRow(
                                            title = tab.label,
                                            summary = summary,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < settings.mainTabOrder.lastIndex,
                                            checked = !isHidden,
                                            switchEnabled = !tab.required,
                                            onMoveUp = {
                                                scope.launch {
                                                    prefs.setMainTabOrder(swapItems(settings.mainTabOrder, idx, idx - 1))
                                                }
                                            },
                                            onMoveDown = {
                                                scope.launch {
                                                    prefs.setMainTabOrder(swapItems(settings.mainTabOrder, idx, idx + 1))
                                                }
                                            },
                                            onCheckedChange = { checked ->
                                                scope.launch { prefs.setMainTabHidden(tab, !checked) }
                                            },
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        FlatTextButton(
                                            text = "恢复默认导航",
                                            onClick = {
                                                scope.launch { prefs.resetMainTabCustomization() }
                                                snackbar?.show("已恢复默认导航")
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // 2. 统计页图表模块
                        item(key = "section_stats_modules") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("统计页图表模块")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    settings.statsModuleOrder.forEachIndexed { idx, module ->
                                        val visible = module !in settings.hiddenStatsModules
                                        ReorderToggleRow(
                                            title = module.label,
                                            summary = module.summary,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < settings.statsModuleOrder.lastIndex,
                                            checked = visible,
                                            switchEnabled = true,
                                            onMoveUp = {
                                                scope.launch {
                                                    prefs.setStatsModuleOrder(swapItems(settings.statsModuleOrder, idx, idx - 1))
                                                }
                                            },
                                            onMoveDown = {
                                                scope.launch {
                                                    prefs.setStatsModuleOrder(swapItems(settings.statsModuleOrder, idx, idx + 1))
                                                }
                                            },
                                            onCheckedChange = { checked ->
                                                scope.launch { prefs.setStatsModuleHidden(module, !checked) }
                                            },
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        FlatTextButton(
                                            text = "恢复默认图表",
                                            onClick = {
                                                scope.launch { prefs.resetStatsModules() }
                                                snackbar?.show("已恢复默认统计图表")
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // 3. 待办卡片密度与元素
                        item(key = "section_todo_density") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("待办卡片密度与元素")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    OptionDropdownMenu(
                                        title = "卡片显示密度",
                                        entry = DropdownEntry(
                                            items = TodoCardDensity.entries.map { d ->
                                                DropdownItem(
                                                    text = "${d.label} · ${d.summary}",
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
                                        summary = "在卡片底部展示单行备注文字",
                                    )
                                    SwitchPreference(
                                        checked = settings.todoCardShowTags,
                                        onCheckedChange = { scope.launch { prefs.setTodoCardShowTags(it) } },
                                        title = "显示彩色标签",
                                        summary = "在卡片中展示已绑定的分类标签胶囊",
                                    )
                                    SwitchPreference(
                                        checked = settings.todoCardShowSubtasks,
                                        onCheckedChange = { scope.launch { prefs.setTodoCardShowSubtasks(it) } },
                                        title = "显示子步骤进度与展开入口",
                                        summary = "关闭后仍可在待办详情与计时页查看子步骤",
                                    )
                                    SwitchPreference(
                                        checked = settings.todoCardShowQuickActions,
                                        onCheckedChange = { scope.launch { prefs.setTodoCardShowQuickActions(it) } },
                                        title = "显示右侧快捷按钮",
                                        summary = "隐藏后仍可点击卡片查看详情或通过左滑快捷操作",
                                    )
                                }
                            }
                        }

                        // 4. 专注计时页工具栏与手势
                        item(key = "section_timer_interaction") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("专注计时页工具栏与手势")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    SwitchPreference(
                                        checked = settings.timerShowSubtasksBtn,
                                        onCheckedChange = { scope.launch { prefs.setTimerShowSubtasksBtn(it) } },
                                        title = "子步骤进度按钮",
                                        summary = "仅在当前待办包含子步骤时显示",
                                    )
                                    SwitchPreference(
                                        checked = settings.timerShowClockStyleBtn,
                                        onCheckedChange = { scope.launch { prefs.setTimerShowClockStyleBtn(it) } },
                                        title = "切换时钟风格按钮",
                                        summary = "在计时页顶栏快速循环切换预设时钟",
                                    )
                                    SwitchPreference(
                                        checked = settings.timerShowBgmBtn,
                                        onCheckedChange = { scope.launch { prefs.setTimerShowBgmBtn(it) } },
                                        title = "白噪音静音按钮",
                                        summary = "临时静音或恢复当前白噪音",
                                    )
                                    SwitchPreference(
                                        checked = settings.timerShowOrientationBtn,
                                        onCheckedChange = { scope.launch { prefs.setTimerShowOrientationBtn(it) } },
                                        title = "横竖屏切换按钮",
                                        summary = "一键切换横屏时钟桌面模式",
                                    )
                                    SwitchPreference(
                                        checked = settings.timerShowFloatingBtn,
                                        onCheckedChange = { scope.launch { prefs.setTimerShowFloatingBtn(it) } },
                                        title = "迷你悬浮窗按钮",
                                        summary = "将当前计时挂起至桌面小窗",
                                    )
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
                                        text = "提示：全黑沉浸状态下，首次轻触屏幕始终优先退出沉浸，避免误触控制。",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }

                        // 5. 一键重置
                        item(key = "section_reset_all") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "恢复全部界面与交互默认设置",
                                    titleColor = BasicComponentColors(
                                        color = scheme.error,
                                        disabledColor = scheme.error.copy(alpha = 0.4f),
                                    ),
                                    onClick = {
                                        scope.launch {
                                            prefs.resetAllInterfaceCustomization()
                                            snackbar?.show("已恢复默认界面与交互设置")
                                        }
                                    },
                                )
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
                title = "界面与交互自定义",
                largeTitle = "界面与交互自定义",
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

@Composable
private fun ReorderToggleRow(
    title: String,
    summary: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    checked: Boolean,
    switchEnabled: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                color = if (checked) scheme.onSurface else scheme.onSurfaceVariant,
            )
            NexioText(
                text = summary,
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
            )
        }
        FlatIconButton(
            onClick = { if (canMoveUp) onMoveUp() },
            enabled = canMoveUp,
            backgroundColor = scheme.secondaryContainer.copy(alpha = if (canMoveUp) 0.7f else 0.25f),
        ) {
            Icon(
                imageVector = NexioIcons.ExpandLess,
                contentDescription = "上移",
                tint = if (canMoveUp) scheme.onSurfaceSecondary else scheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp),
            )
        }
        FlatIconButton(
            onClick = { if (canMoveDown) onMoveDown() },
            enabled = canMoveDown,
            backgroundColor = scheme.secondaryContainer.copy(alpha = if (canMoveDown) 0.7f else 0.25f),
        ) {
            Icon(
                imageVector = NexioIcons.ExpandMore,
                contentDescription = "下移",
                tint = if (canMoveDown) scheme.onSurfaceSecondary else scheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp),
            )
        }
        Switch(
            checked = checked,
            enabled = switchEnabled,
            onCheckedChange = if (switchEnabled) onCheckedChange else null,
        )
    }
}

private fun <T> swapItems(list: List<T>, from: Int, to: Int): List<T> {
    if (from !in list.indices || to !in list.indices || from == to) return list
    val copy = list.toMutableList()
    val tmp = copy[from]
    copy[from] = copy[to]
    copy[to] = tmp
    return copy
}
