package com.snuff.glaze.ui.todo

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Play
import com.haooz.nexioui.icon.extended.Sort
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoSwipeAction
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.model.parseIsoDateOrNull
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeDragHandle
import com.snuff.glaze.ui.components.GlazeReorderableColumn
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val todayTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun DayOfWeek.shortChinese(): String = when (this) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun formatFocusDurationCompact(totalSeconds: Int): String {
    if (totalSeconds <= 0) return "0 分钟"
    val totalMinutes = totalSeconds / 60
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        totalMinutes == 0 -> "< 1 分钟"
        hours == 0 -> "$mins 分钟"
        mins == 0 -> "$hours 小时"
        else -> "$hours 小时 $mins 分"
    }
}

private fun formatClockTimestamp(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalTime().format(todayTimeFormatter)

/**
 * 「今天 / 聚焦」核心视图（V4-M3 独立文件）。
 *
 * 包含：顶部轻量今日进度概览卡 + 三分区（今日必做 / 今日习惯 / 7 天内临近倒数）
 * + 「从待办挑选」多选弹窗（基于 OverlayDialog 采样全屏 `pageBackdrop`）。
 */
@Composable
fun TodayFocusSection(
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    checkIns: List<HabitCheckIn>,
    countdowns: List<FutureCountdown>,
    focusSessions: List<FocusSession>,
    clockOnRecords: List<ClockOnRecord>,
    subtasks: List<TodoSubtask>,
    tags: List<TodoTag>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    pageBackdrop: GlassBackdrop,
    selectedTodoId: String? = null,
    onOpenDetail: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleInToday: (id: String, inToday: Boolean) -> Unit,
    onBatchSetInToday: (Set<String>) -> Unit,
    onReorderTodayTodos: (List<String>) -> Unit,
    onRequestMerge: (TodoItem) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onAddSubtask: (todoId: String, title: String) -> Unit,
    onLongPressTodo: (TodoItem) -> Unit,
    onStartTimerHint: (TodoItem) -> Unit,
    onEditCountdown: (FutureCountdown) -> Unit,
    onOpenClockOn: () -> Unit,
    onNewTodayTodo: () -> Unit,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dataLoaded: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val scheme = NexioTheme.colorScheme
    val today = LocalDate.now()
    val todayStr = today.toString()

    var showPickerDialog by remember { mutableStateOf(false) }
    var isSortingToday by remember { mutableStateOf(false) }

    val collectionMap = remember(collections) { collections.associateBy { it.id } }
    val checkInsByTodo = remember(checkIns) { checkIns.groupBy { it.todoId } }
    val subtasksByTodo = remember(subtasks) { subtasks.groupBy { it.todoId } }
    val tagMap = remember(tags) { tags.associateBy { it.id } }

    // 1. 今日必做（手动标记，支持跨天顺延或仅当日展示，按独立 todaySortOrder 排序）
    val todayMustDos = remember(todos, todayStr, settings.todayCarryOver, settings.fixedSortOrder) {
        val base = todos.filter { item ->
            item.type != TodoType.HABIT && item.isEffectiveInToday(todayStr, settings.todayCarryOver)
        }
        if (settings.fixedSortOrder) {
            base.sortedWith(compareBy<TodoItem> { it.todaySortOrder }.thenBy { it.createdAt })
        } else {
            base.sortedWith(
                compareBy<TodoItem> { it.completed }
                    .thenBy { it.todaySortOrder }
                    .thenBy { it.createdAt },
            )
        }
    }

    // 拖拽排序列表包含全部有效今日必做（项数 < 2 时自动退出排序态）
    LaunchedEffect(todayMustDos.size) {
        if (todayMustDos.size < 2 && isSortingToday) isSortingToday = false
    }

    // 2. 今日习惯（自动收拢全部活跃习惯，未完成优先）
    val todayHabits = remember(todos, checkInsByTodo, todayStr) {
        todos.asSequence()
            .filter { it.type == TodoType.HABIT }
            .map { habit ->
                val list = checkInsByTodo[habit.id].orEmpty()
                val checkedToday = list.any { it.businessDate == todayStr }
                val periodProgress = computeHabitPeriodProgress(list, habit, today)
                val targetDone = checkedToday || periodProgress >= habit.habitTargetValue
                Triple(habit, checkedToday, periodProgress) to targetDone
            }
            .sortedWith(compareBy<Pair<Triple<TodoItem, Boolean, Double>, Boolean>> { it.second }.thenBy { it.first.first.sortOrder })
            .map { it.first }
            .toList()
    }

    // 3. 临近倒数（自动收拢未来 7 天内未完成倒数日）
    val upcomingCountdowns = remember(countdowns, todayStr) {
        countdowns.asSequence()
            .filter { !it.completed }
            .mapNotNull { cd ->
                val target = parseIsoDateOrNull(cd.targetDate) ?: return@mapNotNull null
                val diff = ChronoUnit.DAYS.between(today, target)
                if (diff in 0L..7L) cd to diff else null
            }
            .sortedBy { it.second }
            .toList()
    }

    // 今日已专注时长与作息状态
    val todayFocusSeconds = remember(focusSessions, todayStr) {
        focusSessions.asSequence()
            .filter { it.businessDate == todayStr && it.status != FocusStatus.ABANDONED }
            .sumOf { it.durationSeconds }
    }
    val wakeRecord = remember(clockOnRecords, todayStr) {
        clockOnRecords.firstOrNull { it.businessDate == todayStr && it.type == ClockOnType.WAKE_UP }
    }
    val sleepRecord = remember(clockOnRecords, todayStr) {
        clockOnRecords.firstOrNull { it.businessDate == todayStr && it.type == ClockOnType.SLEEP }
    }

    val mustDoDoneCount = todayMustDos.count { it.completed }
    val habitDoneCount = todayHabits.count { it.second }
    val totalTrackCount = todayMustDos.size + todayHabits.size
    val totalDoneCount = mustDoDoneCount + habitDoneCount
    val completionRatio = if (totalTrackCount > 0) {
        (totalDoneCount.toFloat() / totalTrackCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val listItemSpacing = when (settings.todoCardDensity) {
        TodoCardDensity.COMPACT -> 6.dp
        TodoCardDensity.STANDARD -> 10.dp
        TodoCardDensity.COMFORTABLE -> 14.dp
    }

    // 供「从待办挑选」弹窗展示的候选列表（已加入今天的优先排前）
    val pickerCandidates = remember(todos, todayStr, settings.todayCarryOver) {
        todos.filter { item ->
            item.type != TodoType.HABIT &&
                (!item.completed || item.isEffectiveInToday(todayStr, settings.todayCarryOver))
        }.sortedWith(
            compareByDescending<TodoItem> { it.isEffectiveInToday(todayStr, settings.todayCarryOver) }
                .thenBy { it.completed }
                .thenByDescending { it.pinned }
                .thenBy { it.sortOrder },
        )
    }
    val initialPickerSelection = remember(todayMustDos) {
        todayMustDos.map { it.id }.toSet()
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .scrollEdge(listState, scrollBehavior)
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            top = topPadding,
            start = startPadding,
            end = endPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(listItemSpacing),
    ) {
        // 顶部轻量今日进度概览卡
        item(key = "today_overview_card") {
            TodayOverviewCard(
                today = today,
                todayFocusSeconds = todayFocusSeconds,
                doneCount = totalDoneCount,
                totalCount = totalTrackCount,
                completionRatio = completionRatio,
                wakeRecord = wakeRecord,
                sleepRecord = sleepRecord,
                onOpenClockOn = onOpenClockOn,
            )
        }

        // 分区一：今日必做
        item(key = "today_must_do_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SmallTitle(
                    text = if (todayMustDos.isNotEmpty()) {
                        "今日必做 · $mustDoDoneCount/${todayMustDos.size}"
                    } else {
                        "今日必做"
                    },
                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (todayMustDos.size >= 2) {
                        GlazeChoiceChip(
                            label = if (isSortingToday) "完成" else "排序",
                            selected = isSortingToday,
                            onClick = { isSortingToday = !isSortingToday },
                            elevated = true,
                        )
                    }
                    GlazeChoiceChip(
                        label = "挑选",
                        selected = false,
                        onClick = { showPickerDialog = true },
                        elevated = true,
                    )
                }
            }
        }

        if (todayMustDos.isEmpty()) {
            if (dataLoaded) {
                item(key = "today_must_do_empty") {
                    TodayEmptyMustDoCard(
                        onPickExisting = { showPickerDialog = true },
                        onCreateNew = onNewTodayTodo,
                    )
                }
            }
        } else if (isSortingToday) {
            item(key = "today_reorder_list") {
                GlazeReorderableColumn(
                    items = todayMustDos,
                    key = { it.id },
                    onReorderFinished = { reordered ->
                        onReorderTodayTodos(reordered.map { it.id })
                    },
                    itemSpacing = 8.dp,
                    parentListState = listState,
                    elevateOnDrag = true,
                    dragCornerRadius = 18.dp,
                    enableLongPress = true,
                    modifier = Modifier.fillMaxWidth(),
                ) { _, item ->
                    Card(
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlazeDragHandle(
                                active = isDragging,
                                modifier = dragHandleModifier,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = item.title,
                                    style = NexioTheme.textStyles.headline2.copy(
                                        textDecoration = if (item.completed && !settings.hideStrikethrough) {
                                            TextDecoration.LineThrough
                                        } else TextDecoration.None,
                                    ),
                                    color = if (item.completed) scheme.onSurfaceVariant else scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                NexioText(
                                    text = if (item.timerMode == TimerMode.COUNTDOWN) {
                                        "${item.type.label} · ${item.durationMinutes} 分钟"
                                    } else {
                                        "${item.type.label} · ${item.timerMode.label}"
                                    },
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (isDragging) {
                                GlazeTag(text = "移动中")
                            }
                        }
                    }
                }
            }
        } else {
            items(todayMustDos, key = { "today_${it.id}" }) { item ->
                val itemSubtasks = subtasksByTodo[item.id].orEmpty()
                val itemTags = remember(item.tagIds, tagMap) {
                    item.tagIds.mapNotNull { tagMap[it] }
                }
                val primaryAction = {
                    if (item.timerMode == TimerMode.NO_TIMER) {
                        onToggleComplete(item.id)
                    } else {
                        onStartTimerHint(item)
                    }
                }
                TodoSwipeActionContainer(
                    item = item,
                    gestureMode = settings.todoGestureMode,
                    leftSwipeAction = settings.todoLeftSwipeAction,
                    rightSwipeAction = settings.todoRightSwipeAction,
                    onExecuteSwipeAction = { action ->
                        when (action) {
                            TodoSwipeAction.COMPLETE -> onToggleComplete(item.id)
                            TodoSwipeAction.START_FOCUS -> onStartTimerHint(item)
                            TodoSwipeAction.PIN -> onTogglePin(item.id)
                            TodoSwipeAction.TOGGLE_TODAY -> onToggleInToday(item.id, false)
                            TodoSwipeAction.EDIT -> onEditTodo(item)
                            TodoSwipeAction.DELETE -> onDeleteTodo(item.id)
                            else -> Unit
                        }
                    },
                    onTogglePin = { onTogglePin(item.id) },
                    onEdit = { onEditTodo(item) },
                    onDelete = { onDeleteTodo(item.id) },
                    onLongPress = { onLongPressTodo(item) },
                ) { onCardClickOverride, onCardLongPress ->
                    TodoSwipeCardBody(
                        item = item,
                        collectionName = item.collectionId?.let { collectionMap[it]?.name },
                        tags = itemTags,
                        subtasks = itemSubtasks,
                        hideStrikethrough = settings.hideStrikethrough,
                        habitCheckedToday = false,
                        habitPeriodProgress = 0.0,
                        inTodayBadge = false,
                        selected = selectedTodoId == item.id,
                        density = settings.todoCardDensity,
                        showNote = settings.todoCardShowNote,
                        showTags = settings.todoCardShowTags,
                        showSubtasks = settings.todoCardShowSubtasks,
                        showQuickActions = settings.todoCardShowQuickActions,
                        onClick = onCardClickOverride ?: { onOpenDetail(item) },
                        onLongClick = onCardLongPress,
                        onPrimaryAction = primaryAction,
                        onTogglePin = { onTogglePin(item.id) },
                        onMerge = { onRequestMerge(item) },
                        onToggleSubtask = onToggleSubtask,
                        onAddSubtask = { title -> onAddSubtask(item.id, title) },
                    )
                }
            }
        }

        // 分区二：今日习惯（自动收拢）
        if (todayHabits.isNotEmpty()) {
            item(key = "today_habits_header") {
                SmallTitle(
                    text = "今日习惯 · $habitDoneCount/${todayHabits.size}",
                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                )
            }
            items(todayHabits, key = { "today_habit_${it.first.id}" }) { (habit, checkedToday, periodProgress) ->
                TodayHabitCard(
                    habit = habit,
                    checkedToday = checkedToday,
                    periodProgress = periodProgress,
                    hideStrikethrough = settings.hideStrikethrough,
                    selected = selectedTodoId == habit.id,
                    onClick = { onOpenDetail(habit) },
                    onToggleCheckIn = { onToggleHabitToday(habit.id) },
                    onStartFocus = { onStartTimerHint(habit) },
                )
            }
        }

        // 分区三：临近倒数（7 天内自动收拢）
        if (upcomingCountdowns.isNotEmpty()) {
            item(key = "today_countdowns_header") {
                SmallTitle(
                    text = "临近倒数 · 7 天内",
                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                )
            }
            items(upcomingCountdowns, key = { "today_cd_${it.first.id}" }) { (cd, diffDays) ->
                TodayCountdownCard(
                    item = cd,
                    diffDays = diffDays,
                    onClick = { onEditCountdown(cd) },
                )
            }
        }
    }

    TodayTodoPickerDialog(
        show = showPickerDialog,
        candidates = pickerCandidates,
        initialSelectedIds = initialPickerSelection,
        dialogBackdrop = overlayDialogBackdrop(pageBackdrop),
        onConfirm = { selected ->
            showPickerDialog = false
            onBatchSetInToday(selected)
        },
        onDismiss = { showPickerDialog = false },
    )
}

@Composable
private fun TodayOverviewCard(
    today: LocalDate,
    todayFocusSeconds: Int,
    doneCount: Int,
    totalCount: Int,
    completionRatio: Float,
    wakeRecord: ClockOnRecord?,
    sleepRecord: ClockOnRecord?,
    onOpenClockOn: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val statusBadge = when {
        totalCount == 0 -> "待安排"
        doneCount >= totalCount -> "全部完成"
        else -> "已完成 $doneCount/$totalCount"
    }
    val wakeText = wakeRecord?.let { "起床 ${formatClockTimestamp(it.timestamp)}" } ?: "起床未打卡"
    val sleepText = sleepRecord?.let { "睡眠 ${formatClockTimestamp(it.timestamp)}" } ?: "睡眠未打卡"
    val barShape = remember { ContinuousRoundedRectangle(14.dp) }
    val barInteraction = remember { MutableInteractionSource() }
    val barSink = remember { SinkFeedback() }

    Card(
        insideMargin = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = "${today.monthValue}月${today.dayOfMonth}日 · ${today.dayOfWeek.shortChinese()}",
                style = NexioTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
            )
            GlazeTag(
                text = statusBadge,
                containerColor = if (totalCount > 0 && doneCount >= totalCount) {
                    scheme.primary
                } else scheme.tertiaryContainer,
                contentColor = if (totalCount > 0 && doneCount >= totalCount) {
                    scheme.onPrimary
                } else scheme.onTertiaryContainer,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = "今日已专注",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariant,
                )
                NexioText(
                    text = formatFocusDurationCompact(todayFocusSeconds),
                    style = NexioTheme.textStyles.title3,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = "今日完成度",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariant,
                )
                NexioText(
                    text = "${(completionRatio * 100f).toInt()}%",
                    style = NexioTheme.textStyles.title3,
                    color = scheme.primary,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        ProgressBar(progress = completionRatio)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .continuousBackground(semantics.nestedSurface, 14.dp)
                .clickable(
                    interactionSource = barInteraction,
                    indication = barSink,
                    onClick = onOpenClockOn,
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = NexioIcons.Alarm,
                    contentDescription = "作息打卡",
                    tint = scheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                NexioText(
                    text = "$wakeText · $sleepText",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = "打卡",
                style = NexioTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                color = scheme.primary,
            )
        }
    }
}

@Composable
private fun TodayEmptyMustDoCard(
    onPickExisting: () -> Unit,
    onCreateNew: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 22.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = NexioIcons.Tasks,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(30.dp),
            )
            NexioText(
                text = "今天还没有安排必做事项",
                style = NexioTheme.textStyles.headline2,
                color = scheme.onSurface,
            )
            NexioText(
                text = "从现有待办勾选几项最重要任务，或新建今日待办",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPickExisting,
                    colors = ButtonDefaults.buttonColors(),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    NexioText(
                        text = "从待办挑选",
                        style = NexioTheme.textStyles.button,
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = onCreateNew,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    NexioText(
                        text = "新建今日待办",
                        style = NexioTheme.textStyles.button,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayHabitCard(
    habit: TodoItem,
    checkedToday: Boolean,
    periodProgress: Double,
    hideStrikethrough: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
    onToggleCheckIn: () -> Unit,
    onStartFocus: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = if (selected) {
            CardDefaults.defaultColors(color = scheme.tertiaryContainer)
        } else {
            CardDefaults.defaultColors()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                state = if (checkedToday) ToggleableState.On else ToggleableState.Off,
                onClick = onToggleCheckIn,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = habit.title,
                    style = NexioTheme.textStyles.headline2.copy(
                        textDecoration = if (checkedToday && !hideStrikethrough) {
                            TextDecoration.LineThrough
                        } else TextDecoration.None,
                    ),
                    color = if (checkedToday) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = "${habit.habitPeriod.label} · ${formatNumber(periodProgress)}/${habit.habitTargetValue}${habit.displayUnit()}",
                    style = NexioTheme.textStyles.footnote2,
                    color = if (checkedToday) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (habit.timerMode != TimerMode.NO_TIMER) {
                FlatIconButton(
                    onClick = onStartFocus,
                    backgroundColor = scheme.tertiaryContainer,
                ) {
                    Icon(
                        imageVector = NexioIcons.Play,
                        contentDescription = "开始习惯专注",
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                GlazeTag(
                    text = if (checkedToday) "已打卡" else "打卡",
                    containerColor = if (checkedToday) scheme.tertiaryContainer else scheme.secondaryContainer,
                    contentColor = if (checkedToday) scheme.primary else scheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
private fun TodayCountdownCard(
    item: FutureCountdown,
    diffDays: Long,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val statusText = if (diffDays == 0L) "就是今天" else "还剩 $diffDays 天"
    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = item.title,
                    style = NexioTheme.textStyles.headline2,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = item.targetDate + if (item.description.isNotBlank()) " · ${item.description}" else "",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(10.dp))
            GlazeTag(
                text = statusText,
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
            )
        }
    }
}

/** 从现有待办一键勾选加入 / 移出「今天」弹窗（严格采样全屏 `dialogBackdrop`）。 */
@Composable
fun TodayTodoPickerDialog(
    show: Boolean,
    candidates: List<TodoItem>,
    initialSelectedIds: Set<String>,
    dialogBackdrop: GlassBackdrop,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    var selectedIds by remember { mutableStateOf(initialSelectedIds) }

    LaunchedEffect(show, initialSelectedIds) {
        if (show) {
            selectedIds = initialSelectedIds
        }
    }

    OverlayDialog(
        show = show,
        title = "挑选今日必做",
        summary = "勾选需要聚焦完成的待办，已选 ${selectedIds.size} 项",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "暂无可选待办，请先在「待办」中添加",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    candidates.forEach { item ->
                        val checked = item.id in selectedIds
                        val rowShape = remember { ContinuousRoundedRectangle(14.dp) }
                        val rowInteraction = remember { MutableInteractionSource() }
                        val rowSink = remember { SinkFeedback() }
                        val toggle = {
                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                        }
                        val isDark = NexioTheme.isDark
                        val rowBg = when {
                            checked -> scheme.tertiaryContainer
                            isDark -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)
                            else -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .continuousBackground(rowBg, 14.dp)
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = rowSink,
                                    onClick = toggle,
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                state = if (checked) ToggleableState.On else ToggleableState.Off,
                                onClick = toggle,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = item.title,
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                NexioText(
                                    text = if (item.timerMode == TimerMode.COUNTDOWN) {
                                        "${item.type.label} · ${item.durationMinutes} 分钟"
                                    } else {
                                        "${item.type.label} · ${item.timerMode.label}"
                                    },
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "确认（${selectedIds.size}）",
                    onClick = { onConfirm(selectedIds) },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
