package com.snuff.glaze.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.softglass.backdrop.GlassBackdrop
import com.snuff.glaze.AppContainer
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeSnackbarState
import com.snuff.glaze.ui.stats.RankingDrillDownDialog
import com.snuff.glaze.ui.stats.RankingDrillDownTarget
import com.snuff.glaze.ui.timeline.ClockOnBackfillDialog
import com.snuff.glaze.ui.timeline.ManualSessionDialog
import com.snuff.glaze.ui.timeline.SessionEditDialog
import com.snuff.glaze.ui.todo.CollectionEditorSheet
import com.snuff.glaze.ui.todo.FutureCountdownEditorSheet
import com.snuff.glaze.ui.todo.MergeTodoDialog
import com.snuff.glaze.ui.todo.QuickClockOnDialog
import com.snuff.glaze.ui.todo.TodoEditorSheet
import com.snuff.glaze.ui.todo.TodoQuickActionDialog
import com.snuff.glaze.ui.todo.TodoTagManagerDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 统一管理主界面 11 个全局弹窗与底部弹层的显隐和草稿态。 */
@Stable
internal class GlazeDialogState {
    var showTodoSheet by mutableStateOf(false)
    var editingTodo by mutableStateOf<TodoItem?>(null)
    var initialCollectionId by mutableStateOf<String?>(null)
    var defaultNewTodoInToday by mutableStateOf(false)

    var showCollectionSheet by mutableStateOf(false)
    var editingCollection by mutableStateOf<TodoCollection?>(null)

    var showCountdownSheet by mutableStateOf(false)
    var editingCountdown by mutableStateOf<FutureCountdown?>(null)

    var showMergeDialog by mutableStateOf(false)
    var mergeSourceTodo by mutableStateOf<TodoItem?>(null)

    var showClockOnDialog by mutableStateOf(false)
    var showManualSessionDialog by mutableStateOf(false)

    var showSessionEditDialog by mutableStateOf(false)
    var editingSession by mutableStateOf<FocusSession?>(null)

    var showClockOnBackfillDialog by mutableStateOf(false)
    var backfillClockOnType by mutableStateOf(ClockOnType.WAKE_UP)
    var editingClockOnRecord by mutableStateOf<ClockOnRecord?>(null)

    var showRankingDrillDown by mutableStateOf(false)
    var activeRankingTarget by mutableStateOf<RankingDrillDownTarget?>(null)

    var showTagManagerDialog by mutableStateOf(false)

    var showQuickActionDialog by mutableStateOf(false)
    var quickActionTodo by mutableStateOf<TodoItem?>(null)

    fun openNewTodo(collectionId: String? = null, defaultInToday: Boolean = false) {
        editingTodo = null
        initialCollectionId = collectionId
        defaultNewTodoInToday = defaultInToday
        showTodoSheet = true
    }

    fun openEditTodo(item: TodoItem) {
        editingTodo = item
        initialCollectionId = item.collectionId
        defaultNewTodoInToday = false
        showTodoSheet = true
    }

    fun openClockOnBackfill(type: ClockOnType, existing: ClockOnRecord? = null) {
        editingClockOnRecord = existing
        backfillClockOnType = type
        showClockOnBackfillDialog = true
    }
}

@Composable
internal fun rememberGlazeDialogState(): GlazeDialogState = remember { GlazeDialogState() }

/** 全局弹窗与响应式底部弹层统一宿主。 */
@Composable
internal fun GlazeMainDialogs(
    state: GlazeDialogState,
    container: AppContainer,
    settings: GlazeSettings,
    todos: List<TodoItem>,
    collections: List<TodoCollection>,
    tags: List<TodoTag>,
    clockOnRecords: List<ClockOnRecord>,
    timelineSelectedDate: LocalDate,
    pageBackdrop: GlassBackdrop,
    snackbarState: GlazeSnackbarState,
    scope: CoroutineScope,
    onPopTodoDetailIfActive: () -> Unit,
    onRequestNotifPermission: () -> Unit,
) {
    TodoEditorSheet(
        show = state.showTodoSheet,
        editing = state.editingTodo,
        initialCollectionId = state.initialCollectionId,
        defaultInToday = state.defaultNewTodoInToday,
        defaultHideNextDay = settings.defaultHideNextDay,
        defaultFocusMinutes = settings.defaultFocusMinutes,
        defaultShortBreakMinutes = settings.defaultShortBreakMinutes,
        defaultLongBreakMinutes = settings.defaultLongBreakMinutes,
        collections = collections,
        tags = tags,
        pageBackdrop = pageBackdrop,
        onOpenTagManager = { state.showTagManagerDialog = true },
        onSave = { item, initialSubtasks ->
            scope.launch {
                val isNew = state.editingTodo == null
                container.repository.upsertTodo(item)
                if (isNew && initialSubtasks.isNotEmpty()) {
                    container.repository.replaceSubtasksForNewTodo(item.id, initialSubtasks)
                }
                state.showTodoSheet = false
                state.editingTodo = null
            }
        },
        onDismiss = {
            state.showTodoSheet = false
            state.editingTodo = null
        },
    )

    CollectionEditorSheet(
        show = state.showCollectionSheet,
        editing = state.editingCollection,
        pageBackdrop = pageBackdrop,
        onSave = { item ->
            scope.launch {
                container.repository.upsertCollection(item)
                state.showCollectionSheet = false
                state.editingCollection = null
            }
        },
        onDismiss = {
            state.showCollectionSheet = false
            state.editingCollection = null
        },
    )

    FutureCountdownEditorSheet(
        show = state.showCountdownSheet,
        editing = state.editingCountdown,
        pageBackdrop = pageBackdrop,
        onSave = { item ->
            scope.launch {
                container.repository.upsertFutureCountdown(item)
                state.showCountdownSheet = false
                state.editingCountdown = null
            }
        },
        onDismiss = {
            state.showCountdownSheet = false
            state.editingCountdown = null
        },
    )

    MergeTodoDialog(
        show = state.showMergeDialog,
        sourceTodo = state.mergeSourceTodo,
        allTodos = todos,
        pageBackdrop = pageBackdrop,
        onConfirmMerge = { targetId, sourceId, mergedTitle ->
            scope.launch {
                container.repository.mergeTodos(targetId, sourceId, mergedTitle)
                state.showMergeDialog = false
                onPopTodoDetailIfActive()
                snackbarState.show("合并完成")
            }
        },
        onDismiss = { state.showMergeDialog = false },
        onDismissFinished = { state.mergeSourceTodo = null },
    )

    QuickClockOnDialog(
        show = state.showClockOnDialog,
        records = clockOnRecords,
        wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
        sleepThresholdMinutes = settings.sleepThresholdMinutes,
        pageBackdrop = pageBackdrop,
        onClockOn = { type ->
            scope.launch {
                container.repository.recordClockOn(
                    type = type,
                    wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
                    sleepThresholdMinutes = settings.sleepThresholdMinutes,
                )
                snackbarState.show("${type.label}打卡已记录")
            }
        },
        onUpdateThresholds = { wakeMin, sleepMin ->
            scope.launch {
                container.preferences.setWakeUpThresholdMinutes(wakeMin)
                container.preferences.setSleepThresholdMinutes(sleepMin)
            }
        },
        onRequestBackfill = {
            state.openClockOnBackfill(ClockOnType.WAKE_UP, null)
        },
        onDismiss = { state.showClockOnDialog = false },
    )

    ManualSessionDialog(
        show = state.showManualSessionDialog,
        initialDate = timelineSelectedDate,
        todos = todos,
        pageBackdrop = pageBackdrop,
        onSave = { todo, customTitle, startAt, durationMin, reflection ->
            scope.launch {
                val res = container.repository.addManualFocusSession(
                    todo = todo,
                    startAt = startAt,
                    durationMinutes = durationMin,
                    reflection = reflection,
                    midnightMode = settings.midnightMode,
                    customTitle = customTitle,
                )
                res.onSuccess {
                    state.showManualSessionDialog = false
                    snackbarState.show("补录已保存")
                }.onFailure { err ->
                    snackbarState.show(err.message ?: "补录失败")
                }
            }
        },
        onDismiss = { state.showManualSessionDialog = false },
    )

    SessionEditDialog(
        show = state.showSessionEditDialog,
        session = state.editingSession,
        todos = todos,
        pageBackdrop = pageBackdrop,
        onSave = { id, newDurationSec, newTodoId, newTitle, reflection ->
            scope.launch {
                container.repository.updateFocusSession(id, newDurationSec, newTodoId, newTitle, reflection)
                state.showSessionEditDialog = false
                snackbarState.show("记录已更新")
            }
        },
        onDelete = { id ->
            scope.launch {
                container.repository.deleteFocusSession(id)
                state.showSessionEditDialog = false
                snackbarState.show("记录已删除")
            }
        },
        onDismiss = { state.showSessionEditDialog = false },
        onDismissFinished = { state.editingSession = null },
    )

    ClockOnBackfillDialog(
        show = state.showClockOnBackfillDialog,
        initialDate = timelineSelectedDate,
        initialType = state.backfillClockOnType,
        existingRecord = state.editingClockOnRecord,
        pageBackdrop = pageBackdrop,
        onSave = { type, date, hour, minute ->
            scope.launch {
                container.repository.upsertClockOnForDate(
                    type = type,
                    date = date,
                    hour = hour,
                    minute = minute,
                    wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
                    sleepThresholdMinutes = settings.sleepThresholdMinutes,
                )
                state.showClockOnBackfillDialog = false
                snackbarState.show("${type.label}打卡已保存")
            }
        },
        onDelete = { id ->
            scope.launch {
                container.repository.deleteClockOnRecord(id)
                state.showClockOnBackfillDialog = false
                snackbarState.show("打卡记录已删除")
            }
        },
        onDismiss = { state.showClockOnBackfillDialog = false },
        onDismissFinished = { state.editingClockOnRecord = null },
    )

    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    RankingDrillDownDialog(
        show = state.showRankingDrillDown,
        target = state.activeRankingTarget,
        dialogBackdrop = dialogBackdrop,
        onDismiss = { state.showRankingDrillDown = false },
        onDismissFinished = { state.activeRankingTarget = null },
    )

    TodoTagManagerDialog(
        show = state.showTagManagerDialog,
        tags = tags,
        dialogBackdrop = dialogBackdrop,
        onUpsertTag = { tag ->
            scope.launch { container.repository.upsertTag(tag) }
        },
        onDeleteTag = { id ->
            scope.launch { container.repository.deleteTag(id) }
        },
        onDismiss = { state.showTagManagerDialog = false },
    )

    val todayStr = LocalDate.now().toString()
    val quickActionInToday = state.quickActionTodo?.isEffectiveInToday(todayStr, settings.todayCarryOver) == true
    TodoQuickActionDialog(
        show = state.showQuickActionDialog,
        item = state.quickActionTodo,
        isInToday = quickActionInToday,
        dialogBackdrop = dialogBackdrop,
        onStartOrComplete = { item ->
            when {
                item.type == TodoType.HABIT && item.timerMode == TimerMode.NO_TIMER ->
                    scope.launch { container.repository.toggleHabitCheckInForDate(item.id) }
                item.timerMode == TimerMode.NO_TIMER ->
                    scope.launch { container.repository.toggleTodoCompleted(item.id) }
                else -> {
                    onRequestNotifPermission()
                    container.timerEngine.startTodo(item, settings)
                }
            }
        },
        onToggleInToday = { item ->
            val next = !item.isEffectiveInToday(todayStr, settings.todayCarryOver)
            scope.launch {
                container.repository.setTodoInToday(item.id, next, todayStr)
                snackbarState.show(if (next) "已加入今天" else "已移出今天")
            }
        },
        onTogglePin = { item ->
            scope.launch { container.repository.toggleTodoPinned(item.id) }
        },
        onEdit = { item ->
            state.openEditTodo(item)
        },
        onMerge = { item ->
            state.mergeSourceTodo = item
            state.showMergeDialog = true
        },
        onDelete = { item ->
            scope.launch { container.repository.deleteTodo(item.id) }
        },
        onDismiss = { state.showQuickActionDialog = false },
        onDismissFinished = { state.quickActionTodo = null },
    )
}
