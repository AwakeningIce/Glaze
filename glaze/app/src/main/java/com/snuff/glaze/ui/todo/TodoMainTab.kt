package com.snuff.glaze.ui.todo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Folder
import com.haooz.nexioui.icon.extended.Merge
import com.haooz.nexioui.icon.extended.Pin
import com.haooz.nexioui.icon.extended.Play
import com.haooz.nexioui.icon.extended.Sort
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.HabitPeriod
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.model.parseIsoDateOrNull
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import androidx.compose.ui.state.ToggleableState

@Composable
fun TodoMainTabContent(
    segmentIndex: Int, // 0=待办, 1=待办集, 2=倒数日
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    checkIns: List<HabitCheckIn>,
    countdowns: List<FutureCountdown>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    horizontalPadding: Dp,
    startPadding: Dp,
    searchQuery: String,
    onOpenDetail: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRequestMerge: (TodoItem) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onOpenSort: () -> Unit,
    onStartTimerHint: (TodoItem) -> Unit,
    onStartCollectionFocus: (TodoCollection, List<TodoItem>) -> Unit,
    onAddTodoInCollection: (String) -> Unit,
    onToggleCollectionExpand: (String, Boolean) -> Unit,
    onEditCollection: (TodoCollection) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onEditCountdown: (FutureCountdown) -> Unit,
    onToggleCountdownShowOnTimer: (String) -> Unit,
    onToggleCountdownDone: (String) -> Unit,
    onDeleteCountdown: (String) -> Unit,
    isWide: Boolean = false,
    selectedTodoId: String? = null,
    rightDetailPane: (@Composable () -> Unit)? = null,
    todoListState: LazyListState = rememberLazyListState(),
    collectionListState: LazyListState = rememberLazyListState(),
    countdownListState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
    dataLoaded: Boolean = true,
) {
    val splitMode = isWide && rightDetailPane != null && segmentIndex != 2
    val navRailInset = (startPadding - 16.dp).coerceAtLeast(0.dp)
    val paneStartPadding = if (splitMode) 16.dp else startPadding
    val paneEndPadding = if (splitMode) 10.dp else horizontalPadding

    val leftListContent: @Composable (Modifier) -> Unit = { listModifier ->
        when (segmentIndex) {
            0 -> TodoListSection(
                todos = todos,
                collections = collections,
                checkIns = checkIns,
                settings = settings,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                startPadding = paneStartPadding,
                endPadding = paneEndPadding,
                searchQuery = searchQuery,
                selectedTodoId = if (splitMode) selectedTodoId else null,
                onOpenDetail = onOpenDetail,
                onToggleComplete = onToggleComplete,
                onToggleHabitToday = onToggleHabitToday,
                onTogglePin = onTogglePin,
                onRequestMerge = onRequestMerge,
                onOpenSort = onOpenSort,
                onStartTimerHint = onStartTimerHint,
                listState = todoListState,
                scrollBehavior = scrollBehavior,
                dataLoaded = dataLoaded,
                modifier = listModifier,
            )
            1 -> CollectionListSection(
                collections = collections,
                todos = todos,
                settings = settings,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                startPadding = paneStartPadding,
                endPadding = paneEndPadding,
                selectedTodoId = if (splitMode) selectedTodoId else null,
                onOpenDetail = onOpenDetail,
                onStartCollectionFocus = onStartCollectionFocus,
                onAddTodoInCollection = onAddTodoInCollection,
                onToggleExpand = onToggleCollectionExpand,
                onEditCollection = onEditCollection,
                onDeleteCollection = onDeleteCollection,
                listState = collectionListState,
                scrollBehavior = scrollBehavior,
                dataLoaded = dataLoaded,
                modifier = listModifier,
            )
            else -> FutureCountdownSection(
                countdowns = countdowns,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                startPadding = startPadding,
                endPadding = horizontalPadding,
                isWide = isWide,
                onEdit = onEditCountdown,
                onToggleShowOnTimer = onToggleCountdownShowOnTimer,
                onToggleDone = onToggleCountdownDone,
                onDelete = onDeleteCountdown,
                listState = countdownListState,
                scrollBehavior = scrollBehavior,
                dataLoaded = dataLoaded,
            )
        }
    }

    if (splitMode) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = navRailInset),
        ) {
            leftListContent(
                Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
            )
            Box(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight(),
            ) {
                rightDetailPane()
            }
        }
    } else {
        leftListContent(Modifier.fillMaxSize())
    }
}

@Composable
private fun TodoListSection(
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    checkIns: List<HabitCheckIn>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    searchQuery: String,
    selectedTodoId: String? = null,
    onOpenDetail: (TodoItem) -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRequestMerge: (TodoItem) -> Unit,
    onOpenSort: () -> Unit,
    onStartTimerHint: (TodoItem) -> Unit,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dataLoaded: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val scheme = NexioTheme.colorScheme
    val today = LocalDate.now()
    val todayStr = today.toString()
    var filterType by remember { mutableStateOf<TodoType?>(null) }

    val collectionMap = remember(collections) { collections.associateBy { it.id } }
    val checkInsByTodo = remember(checkIns) { checkIns.groupBy { it.todoId } }

    val filtered = remember(todos, filterType, searchQuery, settings.fixedSortOrder, todayStr) {
        val base = todos.filter { item ->
            // 隐藏「完成后第二天不再显示」且完成于过去的普通待办
            val hiddenNextDay = item.completed && item.hideNextDay &&
                item.completedDate != null && item.completedDate != todayStr
            if (hiddenNextDay) return@filter false
            if (filterType != null && item.type != filterType) return@filter false
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                item.title.lowercase().contains(q) || item.note.lowercase().contains(q)
            } else true
        }
        if (settings.fixedSortOrder) {
            base.sortedWith(compareByDescending<TodoItem> { it.pinned }.thenBy { it.sortOrder })
        } else {
            base.sortedWith(
                compareBy<TodoItem> { it.completed }
                    .thenByDescending { it.pinned }
                    .thenBy { it.sortOrder },
            )
        }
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 类型筛选栏 + 排序入口
        item(key = "filter_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlazeChoiceChip(
                        label = "全部",
                        selected = filterType == null,
                        onClick = { filterType = null },
                        elevated = true,
                    )
                    TodoType.entries.forEach { t ->
                        GlazeChoiceChip(
                            label = t.label,
                            selected = filterType == t,
                            onClick = { filterType = if (filterType == t) null else t },
                            elevated = true,
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                FlatIconButton(
                    onClick = onOpenSort,
                    backgroundColor = scheme.surfaceContainer,
                ) {
                    Icon(
                        imageVector = NexioIcons.Sort,
                        contentDescription = "编辑排序",
                        tint = scheme.onSurfaceSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            if (dataLoaded) {
                item(key = "empty_todos") {
                    GlazeEmptyCard(
                        icon = NexioIcons.Tasks,
                        title = if (searchQuery.isNotBlank()) "没有匹配的待办" else "还没有待办",
                        subtitle = "点击右上角 + 创建普通待办、目标或习惯",
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val itemCheckIns = checkInsByTodo[item.id].orEmpty()
                val periodProgress = remember(itemCheckIns, item.habitPeriod, todayStr) {
                    if (item.type != TodoType.HABIT) 0.0
                    else computeHabitPeriodProgress(itemCheckIns, item, today)
                }
                val checkedToday = remember(itemCheckIns, todayStr) {
                    itemCheckIns.any { it.businessDate == todayStr }
                }
                TodoItemCard(
                    item = item,
                    collectionName = item.collectionId?.let { collectionMap[it]?.name },
                    hideStrikethrough = settings.hideStrikethrough,
                    habitCheckedToday = checkedToday,
                    habitPeriodProgress = periodProgress,
                    selected = selectedTodoId == item.id,
                    onClick = { onOpenDetail(item) },
                    onPrimaryAction = {
                        when {
                            item.type == TodoType.HABIT && item.timerMode == TimerMode.NO_TIMER ->
                                onToggleHabitToday(item.id)
                            item.timerMode == TimerMode.NO_TIMER ->
                                onToggleComplete(item.id)
                            else -> onStartTimerHint(item)
                        }
                    },
                    onTogglePin = { onTogglePin(item.id) },
                    onMerge = { onRequestMerge(item) },
                )
            }
        }
    }
}

@Composable
private fun TodoItemCard(
    item: TodoItem,
    collectionName: String?,
    hideStrikethrough: Boolean,
    habitCheckedToday: Boolean,
    habitPeriodProgress: Double,
    selected: Boolean = false,
    onClick: () -> Unit,
    onPrimaryAction: () -> Unit,
    onTogglePin: () -> Unit,
    onMerge: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDone = if (item.type == TodoType.HABIT) habitCheckedToday else item.completed

    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(16.dp),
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
            // 左侧完成勾选框（不计时待办 / 习惯）
            if (item.timerMode == TimerMode.NO_TIMER) {
                Checkbox(
                    state = if (isDone) ToggleableState.On else ToggleableState.Off,
                    onClick = onPrimaryAction,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.pinned) {
                        Icon(
                            imageVector = NexioIcons.Pin,
                            contentDescription = "已置顶",
                            tint = scheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    NexioText(
                        text = item.title,
                        style = NexioTheme.textStyles.headline2.copy(
                            textDecoration = if (isDone && !hideStrikethrough) {
                                TextDecoration.LineThrough
                            } else TextDecoration.None,
                        ),
                        color = if (isDone) scheme.onSurfaceVariant else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(5.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlazeTag(
                        text = when (item.type) {
                            TodoType.NORMAL -> if (item.timerMode == TimerMode.COUNTDOWN) {
                                "${item.durationMinutes} 分钟"
                            } else item.timerMode.label
                            TodoType.GOAL -> "目标 · ${formatNumber(item.goalProgress)}/${formatNumber(item.goalTarget)}${item.displayUnit()}"
                            TodoType.HABIT -> "${item.habitPeriod.label} · ${formatNumber(habitPeriodProgress)}/${item.habitTargetValue}${item.displayUnit()}"
                        },
                        containerColor = if (item.type == TodoType.NORMAL) {
                            scheme.secondaryContainer
                        } else scheme.tertiaryContainer,
                        contentColor = if (item.type == TodoType.NORMAL) {
                            scheme.onSurfaceSecondary
                        } else scheme.onTertiaryContainer,
                    )
                    if (collectionName != null) {
                        GlazeTag(
                            text = collectionName,
                            containerColor = scheme.secondaryContainer.copy(alpha = 0.7f),
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                }

                if (item.type == TodoType.GOAL && item.goalTarget > 0.0) {
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(progress = item.goalRatio())
                }

                if (item.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    NexioText(
                        text = item.note,
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 右侧快捷操作：开始 / 打卡
            if (item.timerMode != TimerMode.NO_TIMER) {
                FlatIconButton(
                    onClick = onPrimaryAction,
                    backgroundColor = scheme.tertiaryContainer,
                ) {
                    Icon(
                        imageVector = NexioIcons.Play,
                        contentDescription = "开始专注",
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlatIconButton(
                        onClick = onTogglePin,
                        backgroundColor = scheme.secondaryContainer.copy(alpha = 0.6f),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Pin,
                            contentDescription = "置顶",
                            tint = if (item.pinned) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    FlatIconButton(
                        onClick = onMerge,
                        backgroundColor = scheme.secondaryContainer.copy(alpha = 0.6f),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Merge,
                            contentDescription = "合并",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionListSection(
    collections: List<TodoCollection>,
    todos: List<TodoItem>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    selectedTodoId: String? = null,
    onOpenDetail: (TodoItem) -> Unit,
    onStartCollectionFocus: (TodoCollection, List<TodoItem>) -> Unit,
    onAddTodoInCollection: (String) -> Unit,
    onToggleExpand: (String, Boolean) -> Unit,
    onEditCollection: (TodoCollection) -> Unit,
    onDeleteCollection: (String) -> Unit,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dataLoaded: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val localExpanded = remember { mutableStateOf(mapOf<String, Boolean>()) }
    val todosByCollection = remember(todos) { todos.groupBy { it.collectionId } }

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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (collections.isEmpty()) {
            if (dataLoaded) {
                item(key = "empty_collections") {
                    GlazeEmptyCard(
                        icon = NexioIcons.Folder,
                        title = "还没有待办集",
                        subtitle = "把相关待办分组管理，支持顺序连续执行",
                    )
                }
            }
        } else {
            items(collections, key = { it.id }) { col ->
                val children = todosByCollection[col.id].orEmpty()
                val expanded = if (settings.rememberCollectionExpand) {
                    col.expanded
                } else {
                    localExpanded.value[col.id] ?: true
                }
                val accent = Color(col.colorArgb.toInt())

                Card(
                    insideMargin = PaddingValues(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .cardContentSize(),
                ) {
                    val headerInteraction = remember { MutableInteractionSource() }
                    val headerSink = remember { SinkFeedback() }
                    val headerShape = remember { ContinuousRoundedRectangle(12.dp) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(headerShape)
                            .clickable(
                                interactionSource = headerInteraction,
                                indication = headerSink,
                            ) {
                                if (settings.rememberCollectionExpand) {
                                    onToggleExpand(col.id, !col.expanded)
                                } else {
                                    localExpanded.value = localExpanded.value + (col.id to !expanded)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .continuousBackground(accent, 6.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = col.name,
                                    style = NexioTheme.textStyles.headline2,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                                if (col.sequentialExecution) {
                                    GlazeTag(text = "顺序执行")
                                }
                            }
                            NexioText(
                                text = "${children.size} 项子待办 · 已完成 ${children.count { it.completed }} 项",
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        FlatIconButton(
                            onClick = { onStartCollectionFocus(col, children) },
                            enabled = children.any { it.timerMode != TimerMode.NO_TIMER },
                            backgroundColor = scheme.tertiaryContainer,
                        ) {
                            Icon(
                                imageVector = NexioIcons.Play,
                                contentDescription = "顺序专注",
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        FlatIconButton(
                            onClick = { onAddTodoInCollection(col.id) },
                            backgroundColor = semantics.nestedSurface,
                        ) {
                            Icon(
                                imageVector = NexioIcons.Add,
                                contentDescription = "添加子待办",
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FlatIconButton(
                            onClick = { onEditCollection(col) },
                            backgroundColor = semantics.nestedSurface,
                        ) {
                            Icon(
                                imageVector = NexioIcons.Edit,
                                contentDescription = "编辑待办集",
                                tint = scheme.onSurfaceSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Icon(
                            imageVector = if (expanded) NexioIcons.ExpandLess else NexioIcons.ExpandMore,
                            contentDescription = if (expanded) "收起" else "展开",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    CardExpand(visible = expanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (children.isEmpty()) {
                                NexioText(
                                    text = "暂无子待办，点击右上角 + 添加",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            } else {
                                children.forEach { child ->
                                    val childSelected = selectedTodoId == child.id
                                    val childModifier = if (childSelected) {
                                        Modifier
                                            .fillMaxWidth()
                                            .continuousBackground(scheme.tertiaryContainer, 10.dp)
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }
                                    Box(modifier = childModifier) {
                                        BasicComponent(
                                            title = child.title,
                                            insideMargin = PaddingValues(
                                                horizontal = if (childSelected) 8.dp else 4.dp,
                                                vertical = 10.dp,
                                            ),
                                            onClick = { onOpenDetail(child) },
                                            endActions = {
                                                NexioText(
                                                    text = if (child.timerMode == TimerMode.COUNTDOWN) {
                                                        "${child.durationMinutes}m"
                                                    } else child.timerMode.label,
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = if (childSelected) scheme.primary else scheme.onSurfaceVariantActions,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                FlatIconButton(
                                    onClick = { onDeleteCollection(col.id) },
                                    backgroundColor = semantics.nestedSurface,
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Delete,
                                        contentDescription = "删除待办集",
                                        tint = scheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FutureCountdownSection(
    countdowns: List<FutureCountdown>,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    isWide: Boolean = false,
    onEdit: (FutureCountdown) -> Unit,
    onToggleShowOnTimer: (String) -> Unit,
    onToggleDone: (String) -> Unit,
    onDelete: (String) -> Unit,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dataLoaded: Boolean = true,
) {
    val today = LocalDate.now()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .scrollEdge(listState, scrollBehavior)
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            top = topPadding,
            start = startPadding,
            end = endPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (countdowns.isEmpty()) {
            if (dataLoaded) {
                item(key = "empty_countdowns") {
                    GlazeEmptyCard(
                        icon = NexioIcons.Alarm,
                        title = "还没有未来倒计时",
                        subtitle = "记录考试、旅行或重要纪念日，可挂在计时页下方",
                    )
                }
            }
        } else {
            item { SmallTitle("重要日子") }
            if (isWide) {
                items(
                    items = countdowns.chunked(2),
                    key = { row -> row.joinToString("_") { it.id } },
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                CountdownCardItem(
                                    item = item,
                                    today = today,
                                    onEdit = onEdit,
                                    onToggleShowOnTimer = onToggleShowOnTimer,
                                    onToggleDone = onToggleDone,
                                    onDelete = onDelete,
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(countdowns, key = { it.id }) { item ->
                    CountdownCardItem(
                        item = item,
                        today = today,
                        onEdit = onEdit,
                        onToggleShowOnTimer = onToggleShowOnTimer,
                        onToggleDone = onToggleDone,
                        onDelete = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownCardItem(
    item: FutureCountdown,
    today: LocalDate,
    onEdit: (FutureCountdown) -> Unit,
    onToggleShowOnTimer: (String) -> Unit,
    onToggleDone: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val target = parseIsoDateOrNull(item.targetDate)
    val diff = if (target != null) ChronoUnit.DAYS.between(today, target) else 0L
    val statusText = when {
        item.completed -> "已完成"
        diff > 0 -> "还剩 $diff 天"
        diff == 0L -> "就是今天"
        else -> "已过去 ${-diff} 天"
    }

    Card(
        onClick = { onEdit(item) },
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = item.title,
                    style = NexioTheme.textStyles.headline2,
                    color = if (item.completed) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                NexioText(
                    text = item.targetDate + if (item.description.isNotBlank()) " · ${item.description}" else "",
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            GlazeTag(
                text = statusText,
                containerColor = if (diff in 0..7 && !item.completed) {
                    scheme.primary
                } else scheme.tertiaryContainer,
                contentColor = if (diff in 0..7 && !item.completed) {
                    scheme.onPrimary
                } else scheme.onTertiaryContainer,
            )
        }

        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = "显示于计时页",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariant,
                )
                Switch(
                    checked = item.showOnTimer,
                    onCheckedChange = { onToggleShowOnTimer(item.id) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FlatIconButton(
                    onClick = { onToggleDone(item.id) },
                    backgroundColor = semantics.nestedSurface,
                ) {
                    Icon(
                        imageVector = NexioIcons.Basic.Check,
                        contentDescription = if (item.completed) "重新激活" else "标记完成",
                        tint = if (item.completed) scheme.primary else scheme.onSurfaceSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                FlatIconButton(
                    onClick = { onDelete(item.id) },
                    backgroundColor = semantics.nestedSurface,
                ) {
                    Icon(
                        imageVector = NexioIcons.Delete,
                        contentDescription = "删除",
                        tint = scheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun computeHabitPeriodProgress(
    itemCheckIns: List<HabitCheckIn>,
    item: TodoItem,
    today: LocalDate,
): Double {
    if (itemCheckIns.isEmpty()) return 0.0
    return when (item.habitPeriod) {
        HabitPeriod.DAILY -> {
            val key = today.toString()
            itemCheckIns.filter { it.businessDate == key }.sumOf { it.value }
        }
        HabitPeriod.WEEKLY -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val end = start.plusDays(6)
            itemCheckIns.filter {
                val d = parseIsoDateOrNull(it.businessDate) ?: return@filter false
                !d.isBefore(start) && !d.isAfter(end)
            }.sumOf { it.value }
        }
        HabitPeriod.MONTHLY -> {
            val prefix = today.toString().substring(0, 7)
            itemCheckIns.filter { it.businessDate.startsWith(prefix) }.sumOf { it.value }
        }
    }
}
