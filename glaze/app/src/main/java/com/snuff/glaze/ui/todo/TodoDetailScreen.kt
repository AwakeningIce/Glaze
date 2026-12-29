package com.snuff.glaze.ui.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.ui.components.GlazeCalendarDayCell
import com.snuff.glaze.ui.components.GlazeCalendarHeader
import com.snuff.glaze.ui.components.GlazeCalendarWeekRow
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.GlazeTimeWheelPicker
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.RegisterSubPageDialogBackdrop
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TodoDetailScreen(
    todo: TodoItem,
    collections: List<TodoCollection>,
    checkIns: List<HabitCheckIn>,
    reminders: List<TodoReminder>,
    subtasks: List<TodoSubtask> = emptyList(),
    tags: List<TodoTag> = emptyList(),
    useDynamicBg: Boolean,
    isInToday: Boolean = false,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onStartFocus: () -> Unit,
    onToggleComplete: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleInToday: () -> Unit = {},
    onAddGoalProgress: (Double) -> Unit,
    onToggleHabitDate: (LocalDate) -> Unit,
    onAddSubtask: (String) -> Unit = {},
    onToggleSubtask: (String) -> Unit = {},
    onDeleteSubtask: (String) -> Unit = {},
    onReorderSubtasks: (List<String>) -> Unit = {},
    onAddReminder: (hour: Int, minute: Int, weekdayMask: Int) -> Unit,
    onToggleReminder: (id: String, enabled: Boolean) -> Unit,
    onDeleteReminder: (id: String) -> Unit,
    onOpenMerge: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    RegisterSubPageDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current && useDynamicBg

    var showProgressDialog by remember { mutableStateOf(false) }
    var deltaText by remember { mutableStateOf("10") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var remHour by remember { mutableIntStateOf(9) }
    var remMinute by remember { mutableIntStateOf(0) }
    var remMask by remember { mutableIntStateOf(0b1111111) }

    val collectionName = collections.firstOrNull { it.id == todo.collectionId }?.name ?: "独立待办"
    val today = LocalDate.now()
    val checkInDates = remember(checkIns, todo.id) {
        checkIns.asSequence()
            .filter { it.todoId == todo.id }
            .mapNotNull { runCatching { LocalDate.parse(it.businessDate) }.getOrNull() }
            .toSet()
    }
    val streak = remember(checkInDates) {
        var cursor = if (checkInDates.contains(today)) today else today.minusDays(1)
        var s = 0
        while (checkInDates.contains(cursor)) {
            s++
            cursor = cursor.minusDays(1)
        }
        s
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            // 统一背景与列表内容采样层（0.5x 离屏录制）
            val settleTick = rememberScrollSettleTick(listState)
            val auroraVersion = rememberGlazeAuroraVersion()
            val pageRecordKey = listOf(
                isDark,
                useDynamicBg,
                auroraVersion,
                todo,
                collections.size,
                checkIns.size,
                reminders,
                settleTick,
            )
            val pageMustRecord = remember(listState, scrollBehavior) {
                { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
            }
            Box(
                Modifier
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
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}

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
                    // 头部概览卡片
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlazeTag(text = todo.type.label)
                                GlazeTag(
                                    text = todo.timerMode.label,
                                    containerColor = semantics.nestedSurface,
                                    contentColor = scheme.onSurfaceSecondary,
                                )
                                if (isInToday && todo.type != TodoType.HABIT) {
                                    GlazeTag(
                                        text = "今天",
                                        containerColor = scheme.primary.copy(alpha = 0.14f),
                                        contentColor = scheme.primary,
                                    )
                                }
                                if (todo.pinned) {
                                    GlazeTag(
                                        text = "已置顶",
                                        containerColor = semantics.nestedSurface,
                                        contentColor = scheme.primary,
                                    )
                                }
                                val todoTags = remember(todo.tagIds, tags) {
                                    val map = tags.associateBy { it.id }
                                    todo.tagIds.mapNotNull { map[it] }
                                }
                                todoTags.forEach { tag ->
                                    TodoTagPill(tag = tag, compact = true)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            NexioText(
                                text = todo.title,
                                style = NexioTheme.textStyles.title3,
                                color = scheme.onSurface,
                            )
                            if (todo.note.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                NexioText(
                                    text = todo.note,
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    // 目标进度卡片
                    if (todo.type == TodoType.GOAL) {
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
                                    NexioText("目标进度", style = NexioTheme.textStyles.headline2)
                                    NexioText(
                                        "${formatNumber(todo.goalProgress)} / ${formatNumber(todo.goalTarget)} ${todo.displayUnit()}",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.primary,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                ProgressBar(progress = todo.goalRatio())
                                if (todo.goalDeadlineDate != null) {
                                    Spacer(Modifier.height(8.dp))
                                    NexioText(
                                        "截止日期：${todo.goalDeadlineDate}",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = { showProgressDialog = true },
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    NexioText(
                                        text = "累加完成量",
                                        style = NexioTheme.textStyles.button,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    // 习惯打卡日历
                    if (todo.type == TodoType.HABIT) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        NexioText("连续坚持", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                                        NexioText("$streak 天", style = NexioTheme.textStyles.title3, color = scheme.primary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        NexioText("总打卡天数", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                                        NexioText("${checkInDates.size} 天", style = NexioTheme.textStyles.title3, color = scheme.onSurface)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                HabitMonthCalendarGrid(
                                    yearMonth = YearMonth.from(today),
                                    checkedDates = checkInDates,
                                    today = today,
                                    onToggleDate = onToggleHabitDate,
                                )
                                Spacer(Modifier.height(12.dp))
                                val checkedToday = checkInDates.contains(today)
                                Button(
                                    onClick = { onToggleHabitDate(today) },
                                    colors = if (!checkedToday) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    NexioText(
                                        text = if (checkedToday) "取消今日打卡" else "今日打卡",
                                        style = NexioTheme.textStyles.button,
                                    )
                                }
                            }
                        }
                    }

                    // 子步骤 Checklist 管理卡片
                    item(key = "subtasks_card") {
                        TodoSubtaskCardSection(
                            subtasks = subtasks,
                            onAddSubtask = onAddSubtask,
                            onToggleSubtask = onToggleSubtask,
                            onDeleteSubtask = onDeleteSubtask,
                            onReorderSubtasks = onReorderSubtasks,
                        )
                    }

                    // 属性信息（官方 BasicComponent 分组卡）
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("详细属性")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                DetailAttrRow("所属待办集", collectionName)
                                DetailAttrRow(
                                    "单次时长",
                                    if (todo.timerMode == TimerMode.COUNTDOWN) "${todo.durationMinutes} 分钟" else todo.timerMode.label,
                                )
                                DetailAttrRow("休息时长", "短休 ${todo.shortBreakMinutes} 分钟 · 长休 ${todo.longBreakMinutes} 分钟")
                                DetailAttrRow("预期循环", "${todo.cycleCount} 次")
                                DetailAttrRow("当前状态", if (todo.completed) "已完成" else "进行中")
                            }
                        }
                    }

                    // 定时提醒管理
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("定时提醒")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                if (reminders.isEmpty()) {
                                    NexioText(
                                        text = "暂无定时提醒，到点通知后点击即可直接开始专注",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    )
                                } else {
                                    reminders.forEachIndexed { idx, rem ->
                                        BasicComponent(
                                            title = "%02d:%02d".format(rem.hour, rem.minute),
                                            summary = formatWeekdayMask(rem.weekdayMask),
                                            endActions = {
                                                Switch(
                                                    checked = rem.enabled,
                                                    onCheckedChange = { onToggleReminder(rem.id, it) },
                                                )
                                                Spacer(Modifier.size(8.dp))
                                                FlatIconButton(
                                                    onClick = { onDeleteReminder(rem.id) },
                                                    backgroundColor = semantics.nestedSurface,
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = NexioIcons.Delete,
                                                        contentDescription = "删除提醒",
                                                        tint = scheme.error,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    FlatTextButton(
                                        text = "添加定时提醒",
                                        onClick = {
                                            remHour = 9
                                            remMinute = 0
                                            remMask = 0b1111111
                                            showAddReminderDialog = true
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // 主操作 + 分组菜单操作
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (todo.timerMode != TimerMode.NO_TIMER) {
                                Button(
                                    onClick = onStartFocus,
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                ) {
                                    NexioText(
                                        text = "开始专注计时",
                                        style = NexioTheme.textStyles.button,
                                    )
                                }
                            }
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("更多操作")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    ArrowPreference(
                                        title = if (todo.completed) "标为未完成" else "标为已完成",
                                        onClick = onToggleComplete,
                                    )
                                    if (todo.type != TodoType.HABIT) {
                                        ArrowPreference(
                                            title = if (isInToday) "移出今天" else "加入今天",
                                            onClick = onToggleInToday,
                                        )
                                    }
                                    ArrowPreference(
                                        title = if (todo.pinned) "取消置顶" else "置顶待办",
                                        onClick = onTogglePin,
                                    )
                                    ArrowPreference(
                                        title = "合并到其他待办",
                                        onClick = onOpenMerge,
                                    )
                                    BasicComponent(
                                        title = "删除待办",
                                        onClick = { showDeleteConfirm = true },
                                        endActions = {
                                            Icon(
                                                imageVector = NexioIcons.Delete,
                                                contentDescription = null,
                                                tint = scheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "待办详情",
                largeTitle = "待办详情",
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
                        onClick = onEdit,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.Edit,
                        contentDescription = "编辑",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )

            // 累加目标进度弹窗
            val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
            OverlayDialog(
                show = showProgressDialog,
                title = "累加目标进度",
                summary = "单位：${todo.displayUnit()}",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showProgressDialog = false },
                onDismissFinished = { deltaText = "10" },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = deltaText,
                        onValueChange = { deltaText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        label = "本次增加量",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showProgressDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        FlatTextButton(
                            text = "确认累加",
                            onClick = {
                                val delta = deltaText.toDoubleOrNull() ?: 0.0
                                if (delta > 0.0) onAddGoalProgress(delta)
                                showProgressDialog = false
                            },
                            textColor = scheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 添加定时提醒弹窗（使用官方 NumberPicker 滚轮选择器）
            OverlayDialog(
                show = showAddReminderDialog,
                title = "添加定时提醒",
                summary = "滚动选择时间与重复日期",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showAddReminderDialog = false },
                onDismissFinished = {
                    remHour = 9
                    remMinute = 0
                    remMask = 0b1111111
                },
            ) {
                val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlazeTimeWheelPicker(
                        hour = remHour,
                        minute = remMinute,
                        onHourChange = { remHour = it },
                        onMinuteChange = { remMinute = it },
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dayLabels.forEachIndexed { idx, lbl ->
                            val bit = 1 shl idx
                            val selected = (remMask and bit) != 0
                            GlazeChoiceChip(
                                label = lbl,
                                selected = selected,
                                onClick = {
                                    remMask = if (selected) (remMask and bit.inv()) else (remMask or bit)
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showAddReminderDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        FlatTextButton(
                            text = "保存提醒",
                            onClick = {
                                val finalMask = if (remMask == 0) 0b1111111 else remMask
                                onAddReminder(remHour, remMinute, finalMask)
                                showAddReminderDialog = false
                            },
                            textColor = scheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 删除确认弹窗
            OverlayDialog(
                show = showDeleteConfirm,
                title = "删除待办？",
                summary = "确定删除「${todo.title}」吗？",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showDeleteConfirm = false },
                onDismissFinished = {},
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatTextButton(
                        text = "取消",
                        onClick = { showDeleteConfirm = false },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "删除",
                        onClick = {
                            showDeleteConfirm = false
                            onDelete()
                        },
                        textColor = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailAttrRow(label: String, value: String) {
    val scheme = NexioTheme.colorScheme
    BasicComponent(
        title = label,
        endActions = {
            NexioText(
                text = value,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantActions,
                textAlign = TextAlign.End,
            )
        },
    )
}

@Composable
private fun HabitMonthCalendarGrid(
    yearMonth: YearMonth,
    checkedDates: Set<LocalDate>,
    today: LocalDate,
    onToggleDate: (LocalDate) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    var displayMonth by remember(yearMonth) { mutableStateOf(yearMonth) }
    val currentYm = remember(today) { YearMonth.from(today) }
    val firstDay = displayMonth.atDay(1)
    val leadingBlanks = (firstDay.dayOfWeek.value - 1).coerceIn(0, 6)
    val totalDays = displayMonth.lengthOfMonth()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlazeCalendarHeader(
            title = "${displayMonth.year}年${displayMonth.monthValue}月",
            onPrev = { displayMonth = displayMonth.minusMonths(1) },
            onNext = {
                val next = displayMonth.plusMonths(1)
                if (!next.isAfter(currentYm)) displayMonth = next
            },
            nextEnabled = displayMonth.isBefore(currentYm),
            trailing = {
                NexioText(
                    text = "点击补卡",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantActions,
                )
            },
        )
        GlazeCalendarWeekRow()
        val cellCount = leadingBlanks + totalDays
        val rows = (cellCount + 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0..6) {
                        val idx = r * 7 + c
                        val dayNum = idx - leadingBlanks + 1
                        if (dayNum < 1 || dayNum > totalDays) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val date = displayMonth.atDay(dayNum)
                            val checked = checkedDates.contains(date)
                            val isToday = date == today
                            GlazeCalendarDayCell(
                                dayNumber = dayNum,
                                isSelected = checked,
                                isToday = isToday,
                                hasIndicator = checked,
                                enabled = !date.isAfter(today),
                                accentColor = semantics.positive,
                                onClick = { onToggleDate(date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)

private fun formatWeekdayMask(mask: Int): String {
    if (mask == 0 || mask == 0b1111111) return "每天"
    if (mask == 0b0011111) return "工作日"
    if (mask == 0b1100000) return "周末"
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return labels.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }.joinToString("、")
}
