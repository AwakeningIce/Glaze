package com.snuff.glaze.ui.todo

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Favorites
import com.haooz.nexioui.icon.extended.FavoritesFill
import com.haooz.nexioui.icon.extended.Merge
import com.haooz.nexioui.icon.extended.Pin
import com.haooz.nexioui.icon.extended.Play
import com.haooz.nexioui.icon.extended.Unpin
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.model.TodoGestureMode
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoSwipeAction
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val swipeSpring = folmeSpring<Float>(damping = 0.92f, response = 0.30f)

/**
 * 防手势冲突的待办卡片容器：
 * - [TodoGestureMode.SWIPE]：右滑动作设为 [TodoSwipeAction.NONE] 且处于收起态时，绝不消费右滑事件，
 *   100% 放行给外层 `HorizontalPager` 切换主页 Tab；左滑展开 G2 圆角操作按钮栏或执行自选单动作。
 * - [TodoGestureMode.LONG_PRESS]：不拦截横滑，长按弹出液态玻璃快捷菜单。
 */
@Composable
fun TodoSwipeActionContainer(
    item: TodoItem,
    gestureMode: TodoGestureMode,
    leftSwipeAction: TodoSwipeAction,
    rightSwipeAction: TodoSwipeAction,
    onExecuteSwipeAction: (TodoSwipeAction) -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLongPress: () -> Unit,
    content: @Composable (onCardClickOverride: (() -> Unit)?, onCardLongPress: (() -> Unit)?) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val revealWidthDp = 156.dp
    val revealWidthPx = with(density) { revealWidthDp.toPx() }
    val triggerThresholdPx = with(density) { 84.dp.toPx() }
    val offsetX = remember(item.id) { Animatable(0f) }
    var cardHeightPx by remember(item.id) { mutableIntStateOf(0) }
    val showMenuBar by remember(offsetX) { derivedStateOf { offsetX.value < -2f } }
    val showSingleHint by remember(offsetX) { derivedStateOf { offsetX.value < -8f || offsetX.value > 8f } }
    val singleHintIsLeft by remember(offsetX) { derivedStateOf { offsetX.value < 0f } }
    val menuOpenForTap by remember(offsetX) { derivedStateOf { offsetX.value < -12f } }

    val swipeEnabled = gestureMode == TodoGestureMode.SWIPE &&
        (leftSwipeAction != TodoSwipeAction.NONE || rightSwipeAction != TodoSwipeAction.NONE)
    val leftIsMenu = leftSwipeAction == TodoSwipeAction.ACTION_MENU
    val rightIsMenu = rightSwipeAction == TodoSwipeAction.ACTION_MENU

    fun closeMenu() {
        scope.launch { offsetX.animateTo(0f, swipeSpring) }
    }

    if (!swipeEnabled) {
        val longPressCb = if (gestureMode == TodoGestureMode.LONG_PRESS) onLongPress else null
        content(null, longPressCb)
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(item.id, leftSwipeAction, rightSwipeAction, revealWidthPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var draggingHorizontally = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!draggingHorizontally) {
                            if (abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)) {
                                // 纵向滚动让给 LazyColumn
                                break
                            }
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                val currentlyOpen = abs(offsetX.value) > 4f
                                val allowRight = currentlyOpen || rightSwipeAction != TodoSwipeAction.NONE
                                val allowLeft = currentlyOpen || leftSwipeAction != TodoSwipeAction.NONE
                                if ((totalDx > 0f && !allowRight) || (totalDx < 0f && !allowLeft)) {
                                    // 关键防冲突：右滑且未启用右滑动作时，直接放行给 HorizontalPager
                                    break
                                }
                                draggingHorizontally = true
                            }
                        }

                        if (draggingHorizontally) {
                            change.consume()
                            val minBound = if (leftSwipeAction != TodoSwipeAction.NONE) -revealWidthPx else 0f
                            val maxBound = if (rightSwipeAction != TodoSwipeAction.NONE) triggerThresholdPx * 1.2f else 0f
                            val next = (offsetX.value + delta.x).coerceIn(minBound, maxBound)
                            scope.launch { offsetX.snapTo(next) }
                        }
                    }

                    if (draggingHorizontally) {
                        val current = offsetX.value
                        scope.launch {
                            when {
                                current <= -revealWidthPx * 0.45f && leftIsMenu -> {
                                    offsetX.animateTo(-revealWidthPx, swipeSpring)
                                }
                                current <= -triggerThresholdPx && !leftIsMenu && leftSwipeAction != TodoSwipeAction.NONE -> {
                                    offsetX.animateTo(0f, swipeSpring)
                                    onExecuteSwipeAction(leftSwipeAction)
                                }
                                current >= triggerThresholdPx && rightIsMenu -> {
                                    offsetX.animateTo(-revealWidthPx, swipeSpring)
                                }
                                current >= triggerThresholdPx && !rightIsMenu && rightSwipeAction != TodoSwipeAction.NONE -> {
                                    offsetX.animateTo(0f, swipeSpring)
                                    onExecuteSwipeAction(rightSwipeAction)
                                }
                                else -> {
                                    offsetX.animateTo(0f, swipeSpring)
                                }
                            }
                        }
                    }
                }
            },
    ) {
        // 底层动作栏（移除 IntrinsicSize.Min 双倍测量，改用缓存卡片高度 + derivedStateOf，仅左滑展开时渲染）
        val actionBarHeight = with(density) { cardHeightPx.toDp() }
        if ((leftIsMenu || rightIsMenu) && showMenuBar && cardHeightPx > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(revealWidthDp)
                    .height(actionBarHeight)
                    .padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                    .graphicsLayer {
                        alpha = ((-offsetX.value) / (revealWidthPx * 0.35f)).coerceIn(0f, 1f)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                SwipeActionPill(
                    icon = if (item.pinned) NexioIcons.Unpin else NexioIcons.Pin,
                    contentDescription = if (item.pinned) "取消置顶" else "置顶",
                    containerColor = scheme.tertiaryContainer,
                    contentColor = scheme.primary,
                    onClick = {
                        closeMenu()
                        onTogglePin()
                    },
                    modifier = Modifier.weight(1f),
                )
                SwipeActionPill(
                    icon = NexioIcons.Edit,
                    contentDescription = "编辑",
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSurfaceSecondary,
                    onClick = {
                        closeMenu()
                        onEdit()
                    },
                    modifier = Modifier.weight(1f),
                )
                SwipeActionPill(
                    icon = NexioIcons.Delete,
                    contentDescription = "删除",
                    containerColor = scheme.error.copy(alpha = 0.14f),
                    contentColor = scheme.error,
                    onClick = {
                        closeMenu()
                        onDelete()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (showSingleHint && cardHeightPx > 0) {
            val action = if (singleHintIsLeft) leftSwipeAction else rightSwipeAction
            val align = if (singleHintIsLeft) Alignment.CenterEnd else Alignment.CenterStart
            Box(
                modifier = Modifier
                    .align(align)
                    .height(actionBarHeight)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = action.label,
                    style = NexioTheme.textStyles.footnote1,
                    color = if (action == TodoSwipeAction.DELETE) scheme.error else scheme.primary,
                )
            }
        }

        // 前景待办卡片
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { if (it.height != cardHeightPx) cardHeightPx = it.height }
                .offset { IntOffset(offsetX.value.roundToInt(), 0) },
        ) {
            val tapOverride: (() -> Unit)? = if (menuOpenForTap) {
                { closeMenu() }
            } else null
            content(tapOverride, null)
        }
    }
}

@Composable
private fun SwipeActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(18.dp) }
    val interaction = remember { MutableInteractionSource() }
    val sink = remember { SinkFeedback() }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .continuousBackground(containerColor, 18.dp)
            .clickable(
                interactionSource = interaction,
                indication = sink,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 增强版待办卡片主体（支持标签胶囊 + 子步骤进度徽标原地 [CardExpand] 展开勾选）。 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TodoSwipeCardBody(
    item: TodoItem,
    collectionName: String?,
    tags: List<TodoTag>,
    subtasks: List<TodoSubtask>,
    hideStrikethrough: Boolean,
    habitCheckedToday: Boolean,
    habitPeriodProgress: Double,
    inTodayBadge: Boolean = false,
    selected: Boolean = false,
    density: TodoCardDensity = TodoCardDensity.STANDARD,
    showNote: Boolean = true,
    showTags: Boolean = true,
    showSubtasks: Boolean = true,
    showQuickActions: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPrimaryAction: () -> Unit,
    onTogglePin: () -> Unit,
    onMerge: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onAddSubtask: (String) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDone = if (item.type == TodoType.HABIT) habitCheckedToday else item.completed
    var subtasksExpanded by remember(item.id) { mutableStateOf(false) }
    val subtaskDone = subtasks.count { it.completed }
    val shape = remember { ContinuousRoundedRectangle(18.dp) }
    val cardMargin = when (density) {
        TodoCardDensity.COMPACT -> PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        TodoCardDensity.STANDARD -> PaddingValues(16.dp)
        TodoCardDensity.COMFORTABLE -> PaddingValues(horizontal = 18.dp, vertical = 20.dp)
    }
    val titleBottomGap = when (density) {
        TodoCardDensity.COMPACT -> 3.dp
        TodoCardDensity.STANDARD -> 5.dp
        TodoCardDensity.COMFORTABLE -> 7.dp
    }

    Card(
        onClick = if (onLongClick == null) onClick else null,
        pressFeedbackType = if (onLongClick == null) PressFeedbackType.Sink else PressFeedbackType.None,
        insideMargin = cardMargin,
        colors = if (selected) {
            CardDefaults.defaultColors(color = scheme.tertiaryContainer)
        } else {
            CardDefaults.defaultColors()
        },
        modifier = Modifier
            .fillMaxWidth()
            .cardContentSize()
            .then(
                if (onLongClick != null) {
                    Modifier
                        .clip(shape)
                        .combinedClickable(
                            onClick = onClick,
                            onLongClick = onLongClick,
                        )
                } else Modifier,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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

                Spacer(Modifier.height(titleBottomGap))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                    if (inTodayBadge) {
                        GlazeTag(
                            text = "今天",
                            containerColor = scheme.primary.copy(alpha = 0.14f),
                            contentColor = scheme.primary,
                        )
                    }
                    if (collectionName != null) {
                        GlazeTag(
                            text = collectionName,
                            containerColor = scheme.secondaryContainer.copy(alpha = 0.7f),
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                    if (showTags) {
                        tags.forEach { tag ->
                            TodoTagPill(tag = tag, compact = true)
                        }
                    }
                    if (showSubtasks && subtasks.isNotEmpty()) {
                        val badgeInteraction = remember { MutableInteractionSource() }
                        val badgeSink = remember { SinkFeedback() }
                        val allSubDone = subtaskDone == subtasks.size
                        Row(
                            modifier = Modifier
                                .clip(ContinuousCapsule())
                                .continuousBackground(
                                    if (allSubDone) scheme.tertiaryContainer else scheme.secondaryContainer.copy(alpha = 0.85f),
                                    12.dp,
                                )
                                .clickable(
                                    interactionSource = badgeInteraction,
                                    indication = badgeSink,
                                ) { subtasksExpanded = !subtasksExpanded }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NexioText(
                                text = "子步骤 $subtaskDone/${subtasks.size}",
                                style = NexioTheme.textStyles.footnote2,
                                color = if (allSubDone) scheme.primary else scheme.onSurfaceSecondary,
                            )
                            Icon(
                                imageVector = NexioIcons.ChevronForward,
                                contentDescription = if (subtasksExpanded) "收起子步骤" else "展开子步骤",
                                tint = if (allSubDone) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(12.dp)
                                    .rotate(if (subtasksExpanded) -90f else 90f),
                            )
                        }
                    }
                }

                if (item.type == TodoType.GOAL && item.goalTarget > 0.0) {
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(progress = item.goalRatio())
                }

                if (showNote && item.note.isNotBlank()) {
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

            if (showQuickActions) {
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

        CardExpand(visible = showSubtasks && subtasksExpanded && subtasks.isNotEmpty()) {
            TodoSubtaskInlineExpand(
                subtasks = subtasks,
                onToggleSubtask = onToggleSubtask,
                onAddSubtask = onAddSubtask,
            )
        }
    }
}

/** 长按待办卡片液态玻璃快捷操作菜单。 */
@Composable
fun TodoQuickActionDialog(
    show: Boolean,
    item: TodoItem?,
    isInToday: Boolean = false,
    dialogBackdrop: GlassBackdrop,
    onStartOrComplete: (TodoItem) -> Unit,
    onToggleInToday: (TodoItem) -> Unit = {},
    onTogglePin: (TodoItem) -> Unit,
    onEdit: (TodoItem) -> Unit,
    onMerge: (TodoItem) -> Unit,
    onDelete: (TodoItem) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    OverlayDialog(
        show = show,
        title = item?.title ?: "快捷操作",
        summary = item?.let { "${it.type.label} · ${it.timerMode.label}" },
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        if (item != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicComponent(
                    title = if (item.timerMode != TimerMode.NO_TIMER) "开始专注" else if (item.completed) "标为未完成" else "标记完成",
                    startAction = {
                        Icon(
                            imageVector = NexioIcons.Play,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onStartOrComplete(item)
                    },
                )
                if (item.type != TodoType.HABIT) {
                    BasicComponent(
                        title = if (isInToday) "移出今天" else "加入今天",
                        startAction = {
                            Icon(
                                imageVector = if (isInToday) NexioIcons.FavoritesFill else NexioIcons.Favorites,
                                contentDescription = null,
                                tint = if (isInToday) scheme.primary else scheme.onSurfaceSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            onDismiss()
                            onToggleInToday(item)
                        },
                    )
                }
                BasicComponent(
                    title = if (item.pinned) "取消置顶" else "置顶待办",
                    startAction = {
                        Icon(
                            imageVector = if (item.pinned) NexioIcons.Unpin else NexioIcons.Pin,
                            contentDescription = null,
                            tint = scheme.onSurfaceSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onTogglePin(item)
                    },
                )
                BasicComponent(
                    title = "编辑待办",
                    startAction = {
                        Icon(
                            imageVector = NexioIcons.Edit,
                            contentDescription = null,
                            tint = scheme.onSurfaceSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onEdit(item)
                    },
                )
                BasicComponent(
                    title = "合并至其他待办",
                    startAction = {
                        Icon(
                            imageVector = NexioIcons.Merge,
                            contentDescription = null,
                            tint = semantics.warning,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onMerge(item)
                    },
                )
                BasicComponent(
                    title = "删除待办",
                    titleColor = com.haooz.nexioui.basiccomponent.BasicComponentColors(
                        color = scheme.error,
                        disabledColor = scheme.error.copy(alpha = 0.4f),
                    ),
                    startAction = {
                        Icon(
                            imageVector = NexioIcons.Delete,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onDismiss()
                        onDelete(item)
                    },
                )
            }
        }
    }
}
