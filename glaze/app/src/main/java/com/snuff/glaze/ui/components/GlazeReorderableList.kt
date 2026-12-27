package com.snuff.glaze.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key as composeKey
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 极简两道杠拖动手柄（40dp 舒适隐形触控区，对齐 NexioUI 克制审美）。 */
@Composable
fun GlazeDragHandle(
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val scheme = NexioTheme.colorScheme
    val color = if (active) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.42f)
    Box(modifier = modifier.size(width = 34.dp, height = 40.dp)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val lineHalfW = 7.5.dp.toPx()
            val gapHalf = 3.dp.toPx()
            val strokePx = 2.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(
                color = color,
                start = Offset(cx - lineHalfW, cy - gapHalf),
                end = Offset(cx + lineHalfW, cy - gapHalf),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(cx - lineHalfW, cy + gapHalf),
                end = Offset(cx + lineHalfW, cy + gapHalf),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 拖拽排序行作用域（保留签名向后兼容；手势已上移至静止外层容器避免坐标系帧差）。 */
class GlazeReorderableItemScope(
    val isDragging: Boolean,
    val dragHandleModifier: Modifier = Modifier,
    val longPressDragModifier: Modifier = Modifier,
)

private val reorderScaleSpring = folmeSpring<Float>(damping = 0.90f, response = 0.24f)
private val reorderElevationSpring = folmeSpring<Dp>(damping = 0.92f, response = 0.24f)
private val reorderNeighborSpring = folmeSpring<Float>(damping = 0.94f, response = 0.26f)
private val reorderSettleSpring = folmeSpring<Float>(damping = 0.96f, response = 0.20f)

/**
 * 零重排纯位移跟手拖拽排序容器（彻底根治 120Hz 闪烁与坐标系震荡）。
 *
 * 设计原理：
 * 1. 拖动与落位全程绝不修改 `workingItems`，`Column` 子节点零增删零重排；
 * 2. 手柄直拖与整行长按全部挂载在**静止外层 Box**（100% 脱离 `graphicsLayer` 平移缩放矩阵），
 *    直接累加 `positionChange().y` 获取亚像素精确位移；
 * 3. 位于 `Card` 离屏遮罩内部时（`elevateOnDrag = true`）不叠加硬件 `shadowElevation`，
 *    改为常驻 `continuousBackground` 柔光高亮平滑淡入淡出；
 * 4. 松手先弹性归槽至精确 `finalDeltaY`，动画落地后同一同步帧原子提交新顺序并归零位移。
 */
@Composable
fun <T> GlazeReorderableColumn(
    items: List<T>,
    key: (T) -> Any,
    onReorderFinished: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 0.dp,
    parentListState: LazyListState? = null,
    elevateOnDrag: Boolean = true,
    dragCornerRadius: Dp = 16.dp,
    enableLongPress: Boolean = false,
    handleHitWidth: Dp = 46.dp,
    itemContent: @Composable GlazeReorderableItemScope.(index: Int, item: T) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val spacingPx = with(density) { itemSpacing.toPx() }
    val handleHitWidthPx = with(density) { handleHitWidth.toPx() }
    val autoScrollEdgePx = with(density) { 130.dp.toPx() }
    val autoScrollMaxStepPx = with(density) { 12.dp.toPx() }
    val dragShape = remember(dragCornerRadius) { ContinuousRoundedRectangle(dragCornerRadius) }

    val workingItems = remember { mutableStateListOf<T>() }
    var fromIndex by remember { mutableIntStateOf(-1) }
    var targetIndex by remember { mutableIntStateOf(-1) }
    var isSettling by remember { mutableStateOf(false) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var settleAnim by remember { mutableStateOf<Animatable<Float, AnimationVector1D>?>(null) }
    var pendingCommittedKeys by remember { mutableStateOf<List<Any>?>(null) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val itemHeights = remember { mutableStateMapOf<Int, Float>() }
    val itemTops = remember { mutableStateMapOf<Int, Float>() }
    val neighborAnims = remember { mutableMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val neighborTargets = remember { mutableMapOf<Int, Float>() }

    val latestKey by rememberUpdatedState(key)
    val latestOnReorderFinished by rememberUpdatedState(onReorderFinished)

    fun getOrCreateNeighborAnim(index: Int): Animatable<Float, AnimationVector1D> =
        neighborAnims.getOrPut(index) { Animatable(0f) }

    // 异步持久化回流超时兜底，防止外部拒绝或修正顺序后永久锁住同步
    LaunchedEffect(pendingCommittedKeys) {
        if (pendingCommittedKeys != null) {
            delay(600L)
            pendingCommittedKeys = null
        }
    }

    // 仅在空闲态同步外部列表；提交后等待 DataStore/DB 回流目标顺序，绝不闪回旧顺序
    val externalKeys = items.map(key)
    LaunchedEffect(externalKeys, items, fromIndex, isSettling, pendingCommittedKeys) {
        if (fromIndex != -1 || isSettling) return@LaunchedEffect
        val pending = pendingCommittedKeys
        if (pending != null) {
            if (externalKeys == pending) {
                pendingCommittedKeys = null
                if (workingItems.toList() != items) {
                    workingItems.clear()
                    workingItems.addAll(items)
                }
            }
            return@LaunchedEffect
        }
        if (workingItems.toList() != items) {
            workingItems.clear()
            workingItems.addAll(items)
        }
    }

    fun updateNeighborTargets(activeFrom: Int, activeTarget: Int, draggedH: Float) {
        val shift = draggedH + spacingPx
        for (i in workingItems.indices) {
            if (i == activeFrom) continue
            val desired = when {
                activeFrom < activeTarget && i in (activeFrom + 1)..activeTarget -> -shift
                activeFrom > activeTarget && i in activeTarget until activeFrom -> shift
                else -> 0f
            }
            val prev = neighborTargets[i]
            if (prev == null || abs(prev - desired) > 0.5f) {
                neighborTargets[i] = desired
                val anim = getOrCreateNeighborAnim(i)
                scope.launch {
                    anim.animateTo(desired, reorderNeighborSpring)
                }
            }
        }
    }

    fun computeNewTarget(activeFrom: Int, activeTarget: Int, deltaY: Float): Int {
        val draggedH = itemHeights[activeFrom] ?: return activeTarget
        val originTop = itemTops[activeFrom] ?: return activeTarget
        val centerY = originTop + draggedH * 0.5f + deltaY
        val hysteresis = (draggedH * 0.08f)

        var newTarget = activeFrom
        if (deltaY > 0f) {
            for (j in (activeFrom + 1)..workingItems.lastIndex) {
                val jTop = itemTops[j] ?: continue
                val jH = itemHeights[j] ?: continue
                val mid = jTop + jH * 0.5f + if (j > activeTarget) hysteresis else -hysteresis
                if (centerY > mid) newTarget = j else break
            }
        } else if (deltaY < 0f) {
            for (j in (activeFrom - 1) downTo 0) {
                val jTop = itemTops[j] ?: continue
                val jH = itemHeights[j] ?: continue
                val mid = jTop + jH * 0.5f + if (j < activeTarget) -hysteresis else hysteresis
                if (centerY < mid) newTarget = j else break
            }
        }
        return newTarget
    }

    fun updateTargetIndex() {
        val activeFrom = fromIndex
        if (activeFrom !in workingItems.indices) return
        val draggedH = itemHeights[activeFrom] ?: return
        val newTarget = computeNewTarget(activeFrom, targetIndex, dragDeltaY)
        if (newTarget != targetIndex) {
            targetIndex = newTarget
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            updateNeighborTargets(activeFrom, newTarget, draggedH)
        }
    }

    fun beginSession(index: Int) {
        if (workingItems.size <= 1 || fromIndex != -1 || isSettling) return
        neighborTargets.clear()
        neighborAnims.values.forEach { anim ->
            scope.launch { anim.snapTo(0f) }
        }
        fromIndex = index
        targetIndex = index
        dragDeltaY = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun addDragDelta(dy: Float) {
        if (fromIndex == -1 || isSettling) return
        dragDeltaY += dy
        updateTargetIndex()
    }

    fun computeFinalDeltaY(activeFrom: Int, activeTarget: Int): Float {
        if (activeFrom == activeTarget) return 0f
        return if (activeTarget > activeFrom) {
            var acc = 0f
            for (i in (activeFrom + 1)..activeTarget) {
                acc += (itemHeights[i] ?: 0f) + spacingPx
            }
            acc
        } else {
            var acc = 0f
            for (i in activeTarget until activeFrom) {
                acc += (itemHeights[i] ?: 0f) + spacingPx
            }
            -acc
        }
    }

    fun finishSession() {
        val activeFrom = fromIndex
        if (activeFrom == -1 || isSettling) return
        val activeTarget = targetIndex.coerceIn(0, workingItems.lastIndex.coerceAtLeast(0))
        val finalDelta = computeFinalDeltaY(activeFrom, activeTarget)
        val startDelta = dragDeltaY
        val changed = activeFrom != activeTarget

        // 同步创建同起点 settleAnim，确保松手第 1 帧零回跳
        val anim = Animatable(startDelta)
        settleAnim = anim
        isSettling = true

        scope.launch {
            if (abs(startDelta - finalDelta) > 0.5f) {
                anim.animateTo(finalDelta, reorderSettleSpring)
            }
            val reordered = if (changed) {
                workingItems.toMutableList().apply {
                    val moved = removeAt(activeFrom)
                    add(activeTarget, moved)
                }
            } else null

            // 同一同步帧内原子切换列表顺序并归零所有位移，屏幕像素 100% 连续无闪
            if (reordered != null) {
                pendingCommittedKeys = reordered.map(latestKey)
                workingItems.clear()
                workingItems.addAll(reordered)
            }
            fromIndex = -1
            targetIndex = -1
            isSettling = false
            settleAnim = null
            dragDeltaY = 0f
            neighborTargets.clear()
            neighborAnims.values.forEach { it.snapTo(0f) }

            if (reordered != null) {
                latestOnReorderFinished(reordered)
            }
        }
    }

    // 跨屏边缘自动平滑滚屏
    LaunchedEffect(fromIndex, isSettling, parentListState) {
        val activeFrom = fromIndex
        if (activeFrom == -1 || isSettling) return@LaunchedEffect
        val listState = parentListState ?: return@LaunchedEffect
        while (isActive && fromIndex == activeFrom && !isSettling) {
            val coords = containerCoords
            val windowH = view.height.toFloat()
            val originTop = itemTops[activeFrom]
            val draggedH = itemHeights[activeFrom]
            if (coords != null && coords.isAttached && windowH > 0f && originTop != null && draggedH != null) {
                val fingerRootY = coords.positionInRoot().y + originTop + draggedH * 0.5f + dragDeltaY
                val rawSpeed = when {
                    fingerRootY < autoScrollEdgePx -> {
                        val ratio = ((autoScrollEdgePx - fingerRootY) / autoScrollEdgePx).coerceIn(0f, 1f)
                        -autoScrollMaxStepPx * ratio
                    }
                    fingerRootY > windowH - autoScrollEdgePx -> {
                        val ratio = ((fingerRootY - (windowH - autoScrollEdgePx)) / autoScrollEdgePx).coerceIn(0f, 1f)
                        autoScrollMaxStepPx * ratio
                    }
                    else -> 0f
                }
                if (rawSpeed != 0f) {
                    val consumed = listState.scrollBy(rawSpeed)
                    if (abs(consumed) > 0.1f) {
                        dragDeltaY += consumed
                        updateTargetIndex()
                    }
                }
            }
            delay(16L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> containerCoords = coords },
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        workingItems.forEachIndexed { index, item ->
            val itemKey = key(item)
            composeKey(itemKey) {
                val isActive = fromIndex == index
                val isDragging = isActive && !isSettling
                val scale by animateFloatAsState(
                    targetValue = when {
                        !isDragging -> 1f
                        elevateOnDrag -> 1.008f
                        else -> 1.015f
                    },
                    animationSpec = reorderScaleSpring,
                    label = "ReorderScale",
                )
                val elevation by animateDpAsState(
                    targetValue = if (!elevateOnDrag && isDragging) 8.dp else 0.dp,
                    animationSpec = reorderElevationSpring,
                    label = "ReorderElevation",
                )
                val highlightAlpha by animateFloatAsState(
                    targetValue = if (elevateOnDrag && isDragging) 0.92f else 0f,
                    animationSpec = reorderScaleSpring,
                    label = "ReorderHighlightAlpha",
                )

                val rowScope = remember(isDragging) {
                    GlazeReorderableItemScope(isDragging = isDragging)
                }

                // 静止外层 Box：始终不移动、不缩放、不重排，作为唯一手势坐标系，零帧差零震荡
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isActive) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            itemHeights[index] = coords.size.height.toFloat()
                            itemTops[index] = coords.positionInParent().y
                        }
                        .pointerInput(itemKey, index, workingItems.size, handleHitWidthPx) {
                            if (workingItems.size <= 1) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                                if (down.position.x > handleHitWidthPx) return@awaitEachGesture
                                if (fromIndex != -1 || isSettling) return@awaitEachGesture
                                down.consume()
                                beginSession(index)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val dy = change.positionChange().y
                                        if (dy != 0f) {
                                            addDragDelta(dy)
                                        }
                                        change.consume()
                                    }
                                } finally {
                                    finishSession()
                                }
                            }
                        }
                        .then(
                            if (enableLongPress) {
                                Modifier.pointerInput(itemKey, index, workingItems.size) {
                                    if (workingItems.size <= 1) return@pointerInput
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { beginSession(index) },
                                        onDrag = { change, dragAmount ->
                                            addDragDelta(dragAmount.y)
                                            change.consume()
                                        },
                                        onDragEnd = { finishSession() },
                                        onDragCancel = { finishSession() },
                                    )
                                }
                            } else Modifier,
                        ),
                ) {
                    // 内层视觉 Box：仅承载平移、微缩放与常驻柔光底色，绝不参与手势测量
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = when {
                                    fromIndex == -1 -> 0f
                                    isActive && isSettling -> settleAnim?.value ?: 0f
                                    isActive -> dragDeltaY
                                    else -> neighborAnims[index]?.value ?: 0f
                                }
                                scaleX = scale
                                scaleY = scale
                                shadowElevation = if (elevateOnDrag) 0f else elevation.toPx()
                                shape = dragShape
                                clip = false
                            }
                            .then(
                                if (elevateOnDrag) {
                                    Modifier.continuousBackground(
                                        color = scheme.surfaceContainerHigh.copy(alpha = highlightAlpha),
                                        cornerRadius = dragCornerRadius,
                                    )
                                } else Modifier,
                            ),
                    ) {
                        rowScope.itemContent(index, item)
                    }
                }
            }
        }
    }
}
