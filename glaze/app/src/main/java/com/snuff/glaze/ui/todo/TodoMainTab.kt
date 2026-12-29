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
import androidx.compose.ui.draw.rotate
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
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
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
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.HabitPeriod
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
    segmentIndex: Int, // 0=今天, 1=待办, 2=待办集, 3=倒数日
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    checkIns: List<HabitCheckIn>,
    countdowns: List<FutureCountdown>,
    focusSessions: List<FocusSession> = emptyList(),
    clockOnRecords: List<ClockOnRecord> = emptyList(),
    subtasks: List<TodoSubtask> = emptyList(),
    tags: List<TodoTag> = emptyList(),
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    horizontalPadding: Dp,
    startPadding: Dp,
    searchQuery: String,
    pageBackdrop: GlassBackdrop,
    onOpenDetail: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleInToday: (id: String, inToday: Boolean) -> Unit = { _, _ -> },
    onBatchSetInToday: (Set<String>) -> Unit = {},
    onReorderTodayTodos: (List<String>) -> Unit = {},
    onOpenClockOn: () -> Unit = {},
    onNewTodayTodo: () -> Unit = {},
    onRequestMerge: (TodoItem) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onToggleSubtask: (String) -> Unit = {},
    onAddSubtask: (todoId: String, title: String) -> Unit = { _, _ -> },
    onOpenTagManager: () -> Unit = {},
    onLongPressTodo: (TodoItem) -> Unit = {},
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
    todayListState: LazyListState = rememberLazyListState(),
    todoListState: LazyListState = rememberLazyListState(),
    collectionListState: LazyListState = rememberLazyListState(),
    countdownListState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
    dataLoaded: Boolean = true,
) {
    val splitMode = isWide && rightDetailPane != null && segmentIndex in 0..2
    val navRailInset = (startPadding - 16.dp).coerceAtLeast(0.dp)
    val paneStartPadding = if (splitMode) 16.dp else startPadding
    val paneEndPadding = if (splitMode) 10.dp else horizontalPadding

    val leftListContent: @Composable (Modifier) -> Unit = { listModifier ->
        when (segmentIndex) {
            0 -> TodayFocusSection(
                todos = todos,
                collections = collections,
                checkIns = checkIns,
                countdowns = countdowns,
                focusSessions = focusSessions,
                clockOnRecords = clockOnRecords,
                subtasks = subtasks,
                tags = tags,
                settings = settings,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                startPadding = paneStartPadding,
                endPadding = paneEndPadding,
                pageBackdrop = pageBackdrop,
                selectedTodoId = if (splitMode) selectedTodoId else null,
                onOpenDetail = onOpenDetail,
                onEditTodo = onEditTodo,
                onToggleComplete = onToggleComplete,
                onToggleHabitToday = onToggleHabitToday,
                onTogglePin = onTogglePin,
                onToggleInToday = onToggleInToday,
                onBatchSetInToday = onBatchSetInToday,
                onReorderTodayTodos = onReorderTodayTodos,
                onRequestMerge = onRequestMerge,
                onDeleteTodo = onDeleteTodo,
                onToggleSubtask = onToggleSubtask,
                onAddSubtask = onAddSubtask,
                onLongPressTodo = onLongPressTodo,
                onStartTimerHint = onStartTimerHint,
                onEditCountdown = onEditCountdown,
                onOpenClockOn = onOpenClockOn,
                onNewTodayTodo = onNewTodayTodo,
                listState = todayListState,
                scrollBehavior = scrollBehavior,
                dataLoaded = dataLoaded,
                modifier = listModifier,
            )
            1 -> TodoListSection(
                todos = todos,
                collections = collections,
                checkIns = checkIns,
                subtasks = subtasks,
                tags = tags,
                settings = settings,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                startPadding = paneStartPadding,
                endPadding = paneEndPadding,
                searchQuery = searchQuery,
                selectedTodoId = if (splitMode) selectedTodoId else null,
                onOpenDetail = onOpenDetail,
                onEditTodo = onEditTodo,
                onToggleComplete = onToggleComplete,
                onToggleHabitToday = onToggleHabitToday,
                onTogglePin = onTogglePin,
                onToggleInToday = onToggleInToday,
                onRequestMerge = onRequestMerge,
                onDeleteTodo = onDeleteTodo,
                onToggleSubtask = onToggleSubtask,
                onAddSubtask = onAddSubtask,
                onOpenTagManager = onOpenTagManager,
                onLongPressTodo = onLongPressTodo,
                onOpenSort = onOpenSort,
                onStartTimerHint = onStartTimerHint,
                listState = todoListState,
                scrollBehavior = scrollBehavior,
                dataLoaded = dataLoaded,
                modifier = listModifier,
            )
            2 -> CollectionListSection(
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
    subtasks: List<TodoSubtask>,
    tags: List<TodoTag>,
    settings: GlazeSettings,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    searchQuery: String,
    selectedTodoId: String? = null,
    onOpenDetail: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleComplete: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleInToday: (id: String, inToday: Boolean) -> Unit,
    onRequestMerge: (TodoItem) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onAddSubtask: (todoId: String, title: String) -> Unit,
    onOpenTagManager: () -> Unit,
    onLongPressTodo: (TodoItem) -> Unit,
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
    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val collectionMap = remember(collections) { collections.associateBy { it.id } }
    val checkInsByTodo = remember(checkIns) { checkIns.groupBy { it.todoId } }
    val subtasksByTodo = remember(subtasks) { subtasks.groupBy { it.todoId } }
    val tagMap = remember(tags) { tags.associateBy { it.id } }

    val filtered = remember(todos, filterType, selectedTagIds, searchQuery, settings.fixedSortOrder, todayStr) {
        val base = todos.filter { item ->
            // 隐藏「完成后第二天不再显示」且完成于过去的普通待办
            val hiddenNextDay = item.completed && item.hideNextDay &&
                item.completedDate != null && item.completedDate != todayStr
            if (hiddenNextDay) return@filter false
            if (filterType != null && item.type != filterType) return@filter false
            if (selectedTagIds.isNotEmpty() && selectedTagIds.none { it in item.tagIds }) return@filter false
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

    val listItemSpacing = when (settings.todoCardDensity) {
        TodoCardDensity.COMPACT -> 6.dp
        TodoCardDensity.STANDARD -> 10.dp
        TodoCardDensity.COMFORTABLE -> 14.dp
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

        // 轻量多标签筛选栏（仅在已创建标签时展示）
        if (tags.isNotEmpty()) {
            item(key = "tag_filter_row") {
                TodoTagFilterRow(
                    tags = tags,
                    selectedTagIds = selectedTagIds,
                    onToggleTag = { tid ->
                        selectedTagIds = if (tid in selectedTagIds) {
                            selectedTagIds - tid
                        } else {
                            selectedTagIds + tid
                        }
                    },
                    onOpenTagManager = onOpenTagManager,
                )
            }
        }

        if (filtered.isEmpty()) {
            if (dataLoaded) {
                item(key = "empty_todos") {
                    GlazeEmptyCard(
                        icon = NexioIcons.Tasks,
                        title = if (searchQuery.isNotBlank() || selectedTagIds.isNotEmpty()) "没有匹配的待办" else "还没有待办",
                        subtitle = "点击右上角 + 创建普通待办、目标或习惯",
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val itemCheckIns = checkInsByTodo[item.id].orEmpty()
                val itemSubtasks = subtasksByTodo[item.id].orEmpty()
                val itemTags = remember(item.tagIds, tagMap) {
                    item.tagIds.mapNotNull { tagMap[it] }
                }
                val periodProgress = remember(itemCheckIns, item.habitPeriod, todayStr) {
                    if (item.type != TodoType.HABIT) 0.0
                    else computeHabitPeriodProgress(itemCheckIns, item, today)
                }
                val checkedToday = remember(itemCheckIns, todayStr) {
                    itemCheckIns.any { it.businessDate == todayStr }
                }
                val primaryAction = {
                    when {
                        item.type == TodoType.HABIT && item.timerMode == TimerMode.NO_TIMER ->
                            onToggleHabitToday(item.id)
                        item.timerMode == TimerMode.NO_TIMER ->
                            onToggleComplete(item.id)
                        else -> onStartTimerHint(item)
                    }
                }
                TodoSwipeActionContainer(
                    item = item,
                    gestureMode = settings.todoGestureMode,
                    leftSwipeAction = settings.todoLeftSwipeAction,
                    rightSwipeAction = settings.todoRightSwipeAction,
                    onExecuteSwipeAction = { action ->
                        when (action) {
                            TodoSwipeAction.COMPLETE -> {
                                if (item.type == TodoType.HABIT) onToggleHabitToday(item.id)
                                else onToggleComplete(item.id)
                            }
                            TodoSwipeAction.START_FOCUS -> onStartTimerHint(item)
                            TodoSwipeAction.PIN -> onTogglePin(item.id)
                            TodoSwipeAction.TOGGLE_TODAY -> {
                                if (item.type != TodoType.HABIT) {
                                    val currentlyIn = item.isEffectiveInToday(todayStr, settings.todayCarryOver)
                                    onToggleInToday(item.id, !currentlyIn)
                                }
                            }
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
                        habitCheckedToday = checkedToday,
                        habitPeriodProgress = periodProgress,
                        inTodayBadge = item.type != TodoType.HABIT && item.isEffectiveInToday(todayStr, settings.todayCarryOver),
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
                            imageVector = NexioIcons.ChevronForward,
                            contentDescription = if (expanded) "收起" else "展开",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (expanded) -90f else 90f),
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

internal fun computeHabitPeriodProgress(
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
