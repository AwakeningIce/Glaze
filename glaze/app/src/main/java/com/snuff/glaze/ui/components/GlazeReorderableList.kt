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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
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

/** 拖拽排序行作用域，提供状态标识与两类手势修饰符。 */
class GlazeReorderableItemScope(
    val isDragging: Boolean,
    val dragHandleModifier: Modifier,
    val longPressDragModifier: Modifier,
)

private val reorderScaleSpring = folmeSpring<Float>(damping = 0.88f, response = 0.26f)
private val reorderElevationSpring = folmeSpring<Dp>(damping = 0.90f, response = 0.26f)
private val reorderNeighborSpring = folmeSpring<Float>(damping = 0.92f, response = 0.28f)
private val reorderSettleSpring = folmeSpring<Float>(damping = 0.95f, response = 0.22f)

/**
 * 通用跟手拖拽排序容器（零第三方依赖，基于 folmeSpring + SoftGlass G2 圆角）。
 *
 * - 支持按住 [GlazeReorderableItemScope.dragHandleModifier] 直接上下拖动（立即消费手势，与外层 LazyColumn 零冲突）
 * - 支持整行/整卡 [GlazeReorderableItemScope.longPressDragModifier] 长按浮起拖动
 * - 越过邻居高度中线时实时让位并触发系统刻度震动；仅在松手归槽后回调 [onReorderFinished]，拖动全程零磁盘 IO
 * - 传入 [parentListState] 后支持靠近屏幕顶/底边缘时平滑自动滚屏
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
    itemContent: @Composable GlazeReorderableItemScope.(index: Int, item: T) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val spacingPx = with(density) { itemSpacing.toPx() }
    val autoScrollEdgePx = with(density) { 140.dp.toPx() }
    val autoScrollMaxStepPx = with(density) { 14.dp.toPx() }
    val dragShape = remember(dragCornerRadius) { ContinuousRoundedRectangle(dragCornerRadius) }

    val workingItems = remember { mutableStateListOf<T>() }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var settlingKey by remember { mutableStateOf<Any?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var settleAnim by remember { mutableStateOf<Animatable<Float, AnimationVector1D>?>(null) }
    var pendingCommittedKeys by remember { mutableStateOf<List<Any>?>(null) }
    var startKeysSnapshot by remember { mutableStateOf<List<Any>>(emptyList()) }
    var lastPointerRootY by remember { mutableFloatStateOf(0f) }
    var isFingerDown by remember { mutableStateOf(false) }

    val itemCoords = remember { mutableMapOf<Any, LayoutCoordinates>() }
    val handleCoords = remember { mutableMapOf<Any, LayoutCoordinates>() }
    val longPressCoords = remember { mutableMapOf<Any, LayoutCoordinates>() }
    val itemHeights = remember { mutableMapOf<Any, Float>() }
    val neighborOffsets = remember { mutableStateMapOf<Any, Animatable<Float, AnimationVector1D>>() }

    val latestKey by rememberUpdatedState(key)
    val latestOnReorderFinished by rememberUpdatedState(onReorderFinished)

    // 异步持久化回流超时兜底，防止外部修正或拒绝新顺序后永久锁住同步
    LaunchedEffect(pendingCommittedKeys) {
        if (pendingCommittedKeys != null) {
            delay(600L)
            pendingCommittedKeys = null
        }
    }

    // 仅在空闲时同步外部数据；提交后等待 DataStore/DB 回流目标顺序，杜绝松手闪回旧顺序
    val externalKeys = items.map(key)
    LaunchedEffect(externalKeys, items, draggingKey, settlingKey, pendingCommittedKeys) {
        if (draggingKey != null || settlingKey != null) return@LaunchedEffect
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

    fun swapNeighborAnimated(neighborKey: Any, signedStep: Float) {
        // 同步初始化为「残留偏移 + 步长」，确保换位当帧邻居视觉位置纹丝不动
        val prev = neighborOffsets[neighborKey]?.value ?: 0f
        val anim = Animatable(prev + signedStep)
        neighborOffsets[neighborKey] = anim
        scope.launch {
            anim.animateTo(0f, reorderNeighborSpring)
        }
    }

    fun checkAndSwapIfNeeded(activeKey: Any) {
        var guard = 0
        while (guard < 8) {
            guard++
            val currentIdx = workingItems.indexOfFirst { latestKey(it) == activeKey }
            if (currentIdx < 0) return

            var swapped = false
            // 向下检查
            if (currentIdx < workingItems.lastIndex) {
                val belowItem = workingItems[currentIdx + 1]
                val belowKey = latestKey(belowItem)
                val belowH = itemHeights[belowKey] ?: 0f
                val threshold = belowH * 0.5f + spacingPx * 0.5f
                if (belowH > 1f && dragOffsetY > threshold) {
                    val step = belowH + spacingPx
                    workingItems.removeAt(currentIdx + 1)
                    workingItems.add(currentIdx, belowItem)
                    dragOffsetY -= step
                    swapNeighborAnimated(belowKey, step)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    swapped = true
                }
            }
            // 向上检查
            if (!swapped && currentIdx > 0) {
                val aboveItem = workingItems[currentIdx - 1]
                val aboveKey = latestKey(aboveItem)
                val aboveH = itemHeights[aboveKey] ?: 0f
                val threshold = aboveH * 0.5f + spacingPx * 0.5f
                if (aboveH > 1f && dragOffsetY < -threshold) {
                    val step = aboveH + spacingPx
                    workingItems.removeAt(currentIdx - 1)
                    workingItems.add(currentIdx, aboveItem)
                    dragOffsetY += step
                    swapNeighborAnimated(aboveKey, -step)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    swapped = true
                }
            }
            if (!swapped) break
        }
    }

    fun startDrag(itemKey: Any, initialRootY: Float) {
        if (workingItems.size <= 1 || draggingKey != null || settlingKey != null) return
        draggingKey = itemKey
        dragOffsetY = 0f
        lastPointerRootY = initialRootY
        isFingerDown = true
        startKeysSnapshot = workingItems.map(latestKey)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun moveDragToRootY(rootY: Float) {
        val activeKey = draggingKey ?: return
        val deltaY = rootY - lastPointerRootY
        lastPointerRootY = rootY
        dragOffsetY += deltaY
        checkAndSwapIfNeeded(activeKey)
    }

    fun endDrag() {
        val activeKey = draggingKey ?: return
        isFingerDown = false
        val startOffset = dragOffsetY
        val changed = workingItems.map(latestKey) != startKeysSnapshot
        val resultList = workingItems.toList()
        if (changed) {
            pendingCommittedKeys = resultList.map(latestKey)
        }
        // 同步切换至同起点 settleAnim，确保松手第 1 帧零回跳闪烁
        val anim = Animatable(startOffset)
        settleAnim = anim
        settlingKey = activeKey
        draggingKey = null
        dragOffsetY = 0f
        scope.launch {
            if (kotlin.math.abs(startOffset) > 0.5f) {
                anim.animateTo(0f, reorderSettleSpring)
            }
            settlingKey = null
            settleAnim = null
            if (changed) {
                latestOnReorderFinished(resultList)
            }
        }
    }

    // 跨屏边缘自动平滑滚屏
    LaunchedEffect(draggingKey, parentListState) {
        val activeKey = draggingKey ?: return@LaunchedEffect
        val listState = parentListState ?: return@LaunchedEffect
        while (isActive && draggingKey == activeKey && isFingerDown) {
            val windowH = view.height.toFloat()
            val pointerY = lastPointerRootY
            val rawSpeed = when {
                windowH <= 0f -> 0f
                pointerY < autoScrollEdgePx -> {
                    val ratio = ((autoScrollEdgePx - pointerY) / autoScrollEdgePx).coerceIn(0f, 1f)
                    -autoScrollMaxStepPx * ratio
                }
                pointerY > windowH - autoScrollEdgePx -> {
                    val ratio = ((pointerY - (windowH - autoScrollEdgePx)) / autoScrollEdgePx).coerceIn(0f, 1f)
                    autoScrollMaxStepPx * ratio
                }
                else -> 0f
            }
            if (rawSpeed != 0f) {
                val consumed = listState.scrollBy(rawSpeed)
                if (kotlin.math.abs(consumed) > 0.1f) {
                    dragOffsetY += consumed
                    checkAndSwapIfNeeded(activeKey)
                }
            }
            delay(16L)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        workingItems.forEachIndexed { index, item ->
            val itemKey = key(item)
            composeKey(itemKey) {
                val isDragging = draggingKey == itemKey
                val isSettling = settlingKey == itemKey
                val scale by animateFloatAsState(
                    targetValue = if (isDragging) 1.02f else 1f,
                    animationSpec = reorderScaleSpring,
                    label = "ReorderScale",
                )
                val elevation by animateDpAsState(
                    targetValue = if (isDragging) 12.dp else 0.dp,
                    animationSpec = reorderElevationSpring,
                    label = "ReorderElevation",
                )
                val highlightAlpha by animateFloatAsState(
                    targetValue = if (elevateOnDrag && isDragging) 0.96f else 0f,
                    animationSpec = reorderScaleSpring,
                    label = "ReorderHighlightAlpha",
                )
                val neighborAnim = neighborOffsets[itemKey]

                val dragHandleMod = Modifier
                    .onGloballyPositioned { coords -> handleCoords[itemKey] = coords }
                    .pointerInput(itemKey, workingItems.size) {
                        if (workingItems.size <= 1) return@pointerInput
                        awaitEachGesture {
                            // Initial pass 抢在父级 LazyColumn 滚动前锁定手柄按下事件
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            val coords = handleCoords[itemKey]
                            if (coords == null || !coords.isAttached) return@awaitEachGesture
                            down.consume()
                            val startRootY = coords.localToRoot(down.position).y
                            startDrag(itemKey, startRootY)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val currentCoords = handleCoords[itemKey]
                                    if (currentCoords != null && currentCoords.isAttached) {
                                        val rootY = currentCoords.localToRoot(change.position).y
                                        moveDragToRootY(rootY)
                                    }
                                    change.consume()
                                }
                            } finally {
                                endDrag()
                            }
                        }
                    }

                val longPressDragMod = Modifier
                    .onGloballyPositioned { coords -> longPressCoords[itemKey] = coords }
                    .pointerInput(itemKey, workingItems.size) {
                        if (workingItems.size <= 1) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val coords = longPressCoords[itemKey]
                                if (coords != null && coords.isAttached) {
                                    startDrag(itemKey, coords.localToRoot(startOffset).y)
                                }
                            },
                            onDrag = { change, _ ->
                                val coords = longPressCoords[itemKey]
                                if (coords != null && coords.isAttached) {
                                    moveDragToRootY(coords.localToRoot(change.position).y)
                                }
                                change.consume()
                            },
                            onDragEnd = { endDrag() },
                            onDragCancel = { endDrag() },
                        )
                    }

                val rowScope = remember(isDragging, dragHandleMod, longPressDragMod) {
                    GlazeReorderableItemScope(
                        isDragging = isDragging,
                        dragHandleModifier = dragHandleMod,
                        longPressDragModifier = longPressDragMod,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else if (isSettling) 5f else 0f)
                        .onGloballyPositioned { coords ->
                            itemCoords[itemKey] = coords
                            itemHeights[itemKey] = coords.size.height.toFloat()
                        }
                        .graphicsLayer {
                            translationY = when {
                                isDragging -> dragOffsetY
                                isSettling -> settleAnim?.value ?: 0f
                                else -> neighborAnim?.value ?: 0f
                            }
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = elevation.toPx()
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
