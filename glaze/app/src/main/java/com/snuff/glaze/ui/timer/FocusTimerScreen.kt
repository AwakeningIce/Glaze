package com.snuff.glaze.ui.timer

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.anim.folmeSpring
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.star.engine.StarryGlSurface
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Layers
import com.haooz.nexioui.icon.extended.ScreenMirroring
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.VolumeOff
import com.haooz.nexioui.icon.extended.VolumeUp
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousCapsule
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.GoalUnitType
import com.snuff.glaze.data.model.MottoItem
import com.snuff.glaze.data.model.TimerGestureAction
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.ui.todo.FocusTimerSubtaskDialog
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.overlay.FloatingTimerService
import com.snuff.glaze.timer.FocusTimerState
import com.snuff.glaze.timer.TimerPhase
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 专注页壳层状态：排除每秒变化的 elapsedSeconds / pausedSeconds，实现跳秒零全页重组。 */
@Immutable
private data class TimerScreenShellState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val currentTodoId: String? = null,
    val currentTodoTitle: String? = null,
    val queueSize: Int = 0,
    val queueIndex: Int = 0,
    val collectionName: String? = null,
    val currentCycle: Int = 1,
    val totalCycles: Int = 1,
    val isAutoContinuedCountUp: Boolean = false,
    val pauseLimitMinutes: Int = 10,
    val sessionStartAt: Long = 0L,
    val lastSavedSessionId: String? = null,
    val lastSavedDurationSeconds: Int = 0,
    val lastSavedTodo: com.snuff.glaze.data.model.TodoItem? = null,
    val lastStatus: com.snuff.glaze.data.model.FocusStatus = com.snuff.glaze.data.model.FocusStatus.COMPLETED,
    val bgmMutedTemp: Boolean = false,
    val floatingActive: Boolean = false,
)

private fun FocusTimerState.toShellState(): TimerScreenShellState = TimerScreenShellState(
    phase = phase,
    currentTodoId = currentTodo?.id,
    currentTodoTitle = currentTodo?.title,
    queueSize = queue.size,
    queueIndex = queueIndex,
    collectionName = collectionName,
    currentCycle = currentCycle,
    totalCycles = totalCycles,
    isAutoContinuedCountUp = isAutoContinuedCountUp,
    pauseLimitMinutes = pauseLimitMinutes,
    sessionStartAt = sessionStartAt,
    lastSavedSessionId = lastSavedSessionId,
    lastSavedDurationSeconds = lastSavedDurationSeconds,
    lastSavedTodo = lastSavedTodo,
    lastStatus = lastStatus,
    bgmMutedTemp = bgmMutedTemp,
    floatingActive = floatingActive,
)

private data class ClockTickState(
    val displaySeconds: Int,
    val progressFraction: Float,
)

/** 仅订阅秒数与进度的隔离时钟槽位，跳秒只重组时钟自身。 */
@Composable
private fun LiveClockFaceSlot(
    timerStateFlow: StateFlow<FocusTimerState>,
    style: ClockStyle,
    flipFreqSeconds: Int,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    diyConfig: com.snuff.glaze.data.model.ClockDiyConfig,
    backdrop: com.haooz.softglass.backdrop.GlassBackdrop?,
) {
    val frozen = LocalContentFrozen.current
    val initial = remember(timerStateFlow) {
        val st = timerStateFlow.value
        ClockTickState(st.displaySeconds(), st.progressFraction())
    }
    var displayedTick by remember(timerStateFlow) { mutableStateOf(initial) }
    LaunchedEffect(timerStateFlow, frozen) {
        if (!frozen) {
            timerStateFlow
                .map { ClockTickState(it.displaySeconds(), it.progressFraction()) }
                .distinctUntilChanged()
                .collect { displayedTick = it }
        }
    }

    ClockFaceDisplay(
        style = style,
        seconds = displayedTick.displaySeconds,
        progress = displayedTick.progressFraction,
        flipFreqSeconds = flipFreqSeconds,
        accentColor = accentColor,
        textColor = textColor,
        subtleColor = subtleColor,
        isDark = isDark,
        compact = compact,
        diyConfig = diyConfig,
        backdrop = backdrop,
    )
}

/** 仅订阅暂停已用秒数的提示文本。 */
@Composable
private fun LivePausedLimitHint(
    timerStateFlow: StateFlow<FocusTimerState>,
    pauseLimitMinutes: Int,
    color: Color,
) {
    val frozen = LocalContentFrozen.current
    var pausedSec by remember(timerStateFlow) { mutableIntStateOf(timerStateFlow.value.pausedSeconds) }
    LaunchedEffect(timerStateFlow, frozen) {
        if (!frozen) {
            timerStateFlow
                .map { it.pausedSeconds }
                .distinctUntilChanged()
                .collect { pausedSec = it }
        }
    }
    val left = (pauseLimitMinutes * 60 - pausedSec).coerceAtLeast(0)
    NexioText(
        text = "剩余暂停时长 %02d:%02d".format(left / 60, left % 60),
        style = NexioTheme.textStyles.footnote1,
        color = color,
    )
}

private val ABANDON_REASONS = listOf("临时有事", "走神分心", "身体疲惫", "任务调整", "计划被打断")

@Composable
fun FocusTimerScreen(
    timerStateFlow: StateFlow<FocusTimerState>,
    settings: GlazeSettings,
    mottos: List<MottoItem>,
    countdowns: List<FutureCountdown>,
    onMinimize: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishEarly: () -> Unit,
    onAbandon: (String) -> Unit,
    onSkipBreak: () -> Unit,
    onOpenBreathe: () -> Unit,
    onToggleBgmMute: () -> Unit,
    onNextBgm: () -> Unit = {},
    onCycleBgmPlayMode: () -> Unit = {},
    sampleSpectrumBands: ((FloatArray) -> Boolean)? = null,
    isBgmPlayingFlow: StateFlow<Boolean>? = null,
    onCycleClockStyle: () -> Unit,
    onSaveReflection: (sessionId: String, reflection: String) -> Unit,
    onAddCustomGoalProgress: (todoId: String, delta: Double) -> Unit,
    onDismissSummary: () -> Unit,
    currentTodoSubtasks: List<TodoSubtask> = emptyList(),
    onToggleSubtask: (String) -> Unit = {},
    handleSystemBack: Boolean = true,
) {
    val timerState by remember(timerStateFlow) {
        timerStateFlow.map { it.toShellState() }.distinctUntilChanged()
    }.collectAsState(initial = remember(timerStateFlow) { timerStateFlow.value.toShellState() })
    val context = LocalContext.current
    val activity = context as? Activity
    val hostView = LocalView.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    // 背景模糊层经高半径高斯糊化，0.35f 采样较 0.5f 减少 51% 离屏像素填充与带宽，视觉无损
    val timerBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)

    var isLandscape by remember { mutableStateOf(false) }
    var lastTouchAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var immersed by remember { mutableStateOf(false) }
    var manualImmerse by remember { mutableStateOf(false) }
    var lastWakeFromImmerseAt by remember { mutableLongStateOf(0L) }
    var oledShiftStep by remember { mutableIntStateOf(0) }

    var showAbandonDialog by remember { mutableStateOf(false) }
    var abandonReason by remember { mutableStateOf("") }
    var showOverlayPermDialog by remember { mutableStateOf(false) }
    var showSubtaskDialog by remember { mutableStateOf(false) }
    var reflectionDraft by remember(timerState.lastSavedSessionId) { mutableStateOf("") }
    var customDeltaDraft by remember(timerState.lastSavedSessionId) { mutableStateOf("") }

    // 保持屏幕常亮 + 退出时恢复竖屏方向
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // 沉浸模式隐藏系统状态栏与导航条，退出或离开页面时立即恢复（默认非沉浸态不触发无意义的 insets show 重排）
    var hasHiddenSystemBars by remember { mutableStateOf(false) }
    DisposableEffect(immersed, activity, hostView) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, hostView) }
        if (immersed) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars(),
            )
            hasHiddenSystemBars = true
        } else if (hasHiddenSystemBars) {
            controller?.show(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars(),
            )
            hasHiddenSystemBars = false
        }
        onDispose {
            if (hasHiddenSystemBars) {
                controller?.show(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars(),
                )
                hasHiddenSystemBars = false
            }
        }
    }

    // 3 秒无操作自动全黑沉浸（同时支持手势主动进入全黑沉浸）
    LaunchedEffect(settings.autoImmerseEnabled, lastTouchAt, timerState.phase, manualImmerse) {
        if (timerState.phase != TimerPhase.FOCUSING) {
            immersed = false
            manualImmerse = false
            return@LaunchedEffect
        }
        if (manualImmerse) {
            immersed = true
            return@LaunchedEffect
        }
        if (!settings.autoImmerseEnabled) {
            immersed = false
            return@LaunchedEffect
        }
        immersed = false
        delay(3000L)
        immersed = true
    }

    fun executeTimerGesture(action: TimerGestureAction) {
        if (action == TimerGestureAction.NONE) return
        if (System.currentTimeMillis() - lastWakeFromImmerseAt < 350L) return
        when (action) {
            TimerGestureAction.NONE -> Unit
            TimerGestureAction.TOGGLE_PAUSE -> {
                if (timerState.phase == TimerPhase.FOCUSING) onPause()
                else if (timerState.phase == TimerPhase.PAUSED) onResume()
            }
            TimerGestureAction.ENTER_IMMERSE -> {
                if (timerState.phase == TimerPhase.FOCUSING) {
                    manualImmerse = true
                    immersed = true
                }
            }
            TimerGestureAction.CYCLE_CLOCK_STYLE -> onCycleClockStyle()
            TimerGestureAction.TOGGLE_BGM_MUTE -> onToggleBgmMute()
        }
    }

    val isBgmPlaying by (isBgmPlayingFlow?.collectAsState() ?: remember { mutableStateOf(false) })
    val spectrumVisible = settings.showFocusSpectrum &&
        sampleSpectrumBands != null &&
        isBgmPlaying &&
        !timerState.bgmMutedTemp &&
        !immersed &&
        timerState.phase == TimerPhase.FOCUSING

    val clockStageTapModifier = if (
        settings.timerSingleTapAction == TimerGestureAction.NONE &&
        settings.timerDoubleTapAction == TimerGestureAction.NONE
    ) {
        Modifier
    } else {
        Modifier.pointerInput(
            settings.timerSingleTapAction,
            settings.timerDoubleTapAction,
            timerState.phase,
            immersed,
        ) {
            detectTapGestures(
                onTap = if (settings.timerSingleTapAction != TimerGestureAction.NONE) {
                    { if (!immersed) executeTimerGesture(settings.timerSingleTapAction) }
                } else null,
                onDoubleTap = if (settings.timerDoubleTapAction != TimerGestureAction.NONE) {
                    { if (!immersed) executeTimerGesture(settings.timerDoubleTapAction) }
                } else null,
            )
        }
    }

    // 8 点安全防烧屏平滑微移（沉浸模式范围更大且 25s 移一格；标题与时钟整体受保护）
    LaunchedEffect(settings.oledShiftEnabled, immersed, timerState.phase) {
        if ((!settings.oledShiftEnabled && !immersed) || timerState.phase != TimerPhase.FOCUSING) {
            oledShiftStep = 0
            return@LaunchedEffect
        }
        val intervalMs = if (immersed) 25_000L else 35_000L
        while (true) {
            delay(intervalMs)
            oledShiftStep = (oledShiftStep + 1) % 8
        }
    }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val targetShiftOffset = remember(oledShiftStep, immersed, density) {
        val ampX = with(density) { (if (immersed) 16.dp else 6.dp).roundToPx() }
        val ampY = with(density) { (if (immersed) 20.dp else 6.dp).roundToPx() }
        when (oledShiftStep) {
            1 -> IntOffset(ampX, -ampY / 2)
            2 -> IntOffset(ampX / 2, ampY)
            3 -> IntOffset(-ampX, ampY / 2)
            4 -> IntOffset(-ampX / 2, -ampY)
            5 -> IntOffset(ampX, ampY)
            6 -> IntOffset(-ampX, -ampY)
            7 -> IntOffset(0, ampY / 2)
            else -> IntOffset.Zero
        }
    }
    val shiftOffset by animateIntOffsetAsState(
        targetValue = targetShiftOffset,
        animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
        label = "OledAntiBurnShift",
    )
    // 记忆化放弃按钮交互实例，避免每秒倒计时重组重建 ClickableNode 吞掉点击
    val abandonInteraction = remember { MutableInteractionSource() }
    val abandonIndication = remember { SinkFeedback() }

    // 加载相册背景图
    var photoBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(settings.timerBgMode, settings.timerBgPhotoUri) {
        if (settings.timerBgMode == TimerBgMode.PHOTO && settings.timerBgPhotoUri.isNotBlank()) {
            photoBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(settings.timerBgPhotoUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else {
            photoBitmap = null
        }
    }

    // 随机选一条格言
    val selectedMotto = remember(timerState.sessionStartAt, mottos.size) {
        if (mottos.isEmpty()) null else mottos[(timerState.sessionStartAt % mottos.size).toInt().coerceIn(0, mottos.lastIndex)]
    }
    val pinnedCountdown = remember(countdowns) {
        countdowns.firstOrNull { it.showOnTimer && !it.completed }
    }

    val isPhoto = settings.timerBgMode == TimerBgMode.PHOTO && photoBitmap != null
    val isStarryTrail = settings.timerBgMode == TimerBgMode.STARRY_TRAIL
    val contentTextColor = if (immersed) {
        semantics.immersiveText.copy(alpha = 0.72f)
    } else if (isPhoto || isStarryTrail) {
        semantics.immersiveText
    } else {
        scheme.onSurface
    }
    val contentSubtleColor = if (immersed || isPhoto || isStarryTrail) semantics.immersiveText.copy(alpha = 0.55f) else scheme.onSurfaceVariant

    NavigationBackHandlerFor(
        enabled = handleSystemBack && !showAbandonDialog && !showOverlayPermDialog,
        onBackCompleted = {
            if (timerState.phase == TimerPhase.SUMMARY) onDismissSummary() else onMinimize()
        },
        onBackCancelled = {},
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { scaffoldPadding ->
        val safeInsets = WindowInsets.safeDrawing.asPaddingValues()
        val safeTop by animateDpAsState(
            targetValue = if (immersed) 0.dp else safeInsets.calculateTopPadding(),
            animationSpec = tween(durationMillis = 220),
            label = "TimerSafeTop",
        )
        val safeBottom by animateDpAsState(
            targetValue = if (immersed) 0.dp else safeInsets.calculateBottomPadding(),
            animationSpec = tween(durationMillis = 220),
            label = "TimerSafeBottom",
        )
        val safeStart = safeInsets.calculateStartPadding(layoutDirection)
        val safeEnd = safeInsets.calculateEndPadding(layoutDirection)
        var bgTransitionActive by remember { mutableStateOf(false) }
        var bgInitDone by remember { mutableStateOf(false) }
        LaunchedEffect(immersed, settings.timerBgMode, isDark, settings.accentPresetId, settings.customAccentArgb) {
            if (!bgInitDone) {
                bgInitDone = true
                return@LaunchedEffect
            }
            bgTransitionActive = true
            delay(480L)
            bgTransitionActive = false
        }
        val bgMustRecord: () -> Boolean = remember { { bgTransitionActive } }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        if (immersed) {
                            lastWakeFromImmerseAt = System.currentTimeMillis()
                            immersed = false
                            manualImmerse = false
                        }
                        lastTouchAt = System.currentTimeMillis()
                    }
                },
        ) {
            // === 1. 单层背景录制层（无任何嵌套子层，0.5x 离屏录制） ===
            val auroraVersion = rememberGlazeAuroraVersion()
            val bgRecordKey = remember(
                immersed,
                settings.timerBgMode,
                photoBitmap,
                isDark,
                settings.accentPresetId,
                settings.customAccentArgb,
                auroraVersion,
            ) {
                listOf(
                    immersed,
                    settings.timerBgMode,
                    photoBitmap != null,
                    settings.timerBgPhotoUri,
                    isDark,
                    settings.accentPresetId,
                    settings.customAccentArgb,
                    auroraVersion,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (immersed) semantics.immersiveBackground else scheme.surface)
                    .layerBackdrop(
                        backdrop = timerBackdrop,
                        recordKey = bgRecordKey,
                        mustRecord = bgMustRecord,
                    ),
            ) {
                when {
                    immersed -> Box(Modifier.fillMaxSize().background(semantics.immersiveBackground))
                    isPhoto && photoBitmap != null -> {
                        Image(
                            bitmap = photoBitmap!!,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(Modifier.fillMaxSize().background(semantics.immersiveScrim))
                    }
                settings.timerBgMode == TimerBgMode.STARRY_TRAIL -> {
                    StarryGlSurface(
                        modifier = Modifier.fillMaxSize(),
                        isActive = !immersed,
                        interactive = false,
                        qualityLevel = settings.starQualityLevel,
                        syncRealLocation = settings.starSyncRealLocation,
                        focusTrailMode = true,
                    )
                }
                settings.timerBgMode == TimerBgMode.DYNAMIC -> {
                    GlazeStaticAuroraBackground(
                        isFullSize = true,
                        isDark = isDark,
                        effectBackground = true,
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                }
                else -> Box(Modifier.fillMaxSize().background(scheme.surface))
            }
        }

        // === 2. 主内容层（兄弟节点；关闭融球组并禁用父层 graphicsLayer alpha，根治顶部按钮白弧下巴） ===
        GlassMeltGroup(
            modifier = Modifier.fillMaxSize(),
            config = remember { GlassMeltConfig(enabled = false) },
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = safeTop, bottom = safeBottom, start = safeStart, end = safeEnd),
            ) {
                val isLandscapeLayout = maxWidth > maxHeight
                val isLandscapeCompact = maxHeight < 460.dp
                val isLandscapeClockCompact = maxHeight < 420.dp
                if (timerState.phase == TimerPhase.SUMMARY) {
                // 完成总结视图
                val savedTodo = timerState.lastSavedTodo
                val mins = (timerState.lastSavedDurationSeconds / 60).coerceAtLeast(0)
                val secs = timerState.lastSavedDurationSeconds % 60
                val isCustomGoal = savedTodo?.type == TodoType.GOAL && savedTodo.goalUnitType == GoalUnitType.CUSTOM

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    GlazeTag(text = timerState.lastStatus.label)
                    NexioText(
                        text = savedTodo?.title ?: "专注完成",
                        style = NexioTheme.textStyles.title2,
                        color = contentTextColor,
                    )
                    NexioText(
                        text = if (mins > 0) "本次专注 ${mins}分${secs}秒" else "本次专注 ${secs}秒",
                        style = NexioTheme.textStyles.headline1,
                        color = scheme.primary,
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (isCustomGoal) {
                                TextField(
                                    value = customDeltaDraft,
                                    onValueChange = { customDeltaDraft = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                    label = "本次完成量（${savedTodo.displayUnit()}）",
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            TextField(
                                value = reflectionDraft,
                                onValueChange = { reflectionDraft = it },
                                label = "记一条专注心得（选填）",
                                maxLines = 3,
                                maxLength = 200,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    TextButton(
                        text = "完成并返回",
                        backdrop = timerBackdrop,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val sid = timerState.lastSavedSessionId
                            if (sid != null && reflectionDraft.isNotBlank()) {
                                onSaveReflection(sid, reflectionDraft)
                            }
                            val delta = customDeltaDraft.toDoubleOrNull() ?: 0.0
                            if (isCustomGoal && delta > 0.0) {
                                onAddCustomGoalProgress(savedTodo.id, delta)
                            }
                            onDismissSummary()
                        },
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 顶部玻璃工具栏（直接随 immersed 显隐，不包裹 graphicsLayer 避免 drawBackdrop 合成错位）
                    if (!immersed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = if (isLandscapeCompact) 8.dp else 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(
                                    onClick = onMinimize,
                                    backdrop = timerBackdrop,
                                    icon = NexioIcons.ChevronBackward,
                                    contentDescription = "后台运行",
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (settings.timerShowSubtasksBtn && currentTodoSubtasks.isNotEmpty()) {
                                        IconButton(
                                            onClick = { showSubtaskDialog = true },
                                            backdrop = timerBackdrop,
                                            icon = NexioIcons.Tasks,
                                            contentDescription = "子步骤进度",
                                        )
                                    }
                                    if (settings.timerShowClockStyleBtn) {
                                        IconButton(
                                            onClick = onCycleClockStyle,
                                            backdrop = timerBackdrop,
                                            icon = NexioIcons.Theme,
                                            contentDescription = "切换时钟风格",
                                        )
                                    }
                                    if (settings.timerShowBgmBtn) {
                                        IconButton(
                                            onClick = onToggleBgmMute,
                                            backdrop = timerBackdrop,
                                            icon = if (timerState.bgmMutedTemp) NexioIcons.VolumeOff else NexioIcons.VolumeUp,
                                            contentDescription = if (timerState.bgmMutedTemp) "取消静音" else "静音白噪音",
                                        )
                                    }
                                    if (settings.timerShowOrientationBtn) {
                                        IconButton(
                                            onClick = {
                                                isLandscape = !isLandscape
                                                activity?.requestedOrientation = if (isLandscape) {
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                                } else {
                                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                                }
                                            },
                                            backdrop = timerBackdrop,
                                            icon = NexioIcons.ScreenMirroring,
                                            contentDescription = "横竖屏切换",
                                        )
                                    }
                                    if (settings.timerShowFloatingBtn) {
                                        IconButton(
                                            onClick = {
                                                if (!Settings.canDrawOverlays(context)) {
                                                    showOverlayPermDialog = true
                                                } else {
                                                    val intent = Intent(context, FloatingTimerService::class.java)
                                                    if (timerState.floatingActive) {
                                                        context.stopService(intent)
                                                    } else {
                                                        context.startService(intent)
                                                        onMinimize()
                                                    }
                                                }
                                            },
                                            backdrop = timerBackdrop,
                                            icon = NexioIcons.Layers,
                                            contentDescription = "迷你悬浮窗",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isLandscapeLayout && !immersed) {
                        // === 横屏黄金左右双栏布局：左栏舒展时钟，右栏信息与控制按钮（均避让挖孔） ===
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1.08f)
                                    .fillMaxHeight()
                                    .offset { shiftOffset }
                                    .then(clockStageTapModifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                LiveClockFaceSlot(
                                    timerStateFlow = timerStateFlow,
                                    style = settings.clockStyle,
                                    flipFreqSeconds = settings.flipClockFreqSeconds,
                                    accentColor = scheme.primary,
                                    textColor = contentTextColor,
                                    subtleColor = contentSubtleColor,
                                    isDark = isDark || isPhoto,
                                    compact = isLandscapeClockCompact,
                                    diyConfig = settings.clockDiy,
                                    backdrop = if (isPhoto) null else timerBackdrop,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.92f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { shiftOffset },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlazeTag(
                                            text = when (timerState.phase) {
                                                TimerPhase.FOCUSING -> if (timerState.isAutoContinuedCountUp) "续时正计时" else "专注中"
                                                TimerPhase.PAUSED -> "已暂停"
                                                TimerPhase.SHORT_BREAK -> "短休息"
                                                TimerPhase.LONG_BREAK -> "长休息"
                                                else -> ""
                                            },
                                        )
                                        if (timerState.totalCycles > 1) {
                                            GlazeTag(
                                                text = "第 ${timerState.currentCycle}/${timerState.totalCycles} 轮",
                                                containerColor = scheme.secondaryContainer,
                                                contentColor = scheme.onSurfaceSecondary,
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = timerState.currentTodoTitle ?: "专注计时",
                                        style = NexioTheme.textStyles.title2,
                                        color = contentTextColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (settings.showMottoOnTimer && selectedMotto != null) {
                                        NexioText(
                                            text = selectedMotto.content,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = contentSubtleColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (pinnedCountdown != null) {
                                        val days = runCatching {
                                            ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(pinnedCountdown.targetDate))
                                        }.getOrDefault(0L)
                                        val hint = if (days >= 0) "${pinnedCountdown.title} · 还剩 $days 天" else "${pinnedCountdown.title} · 已过去 ${-days} 天"
                                        NexioText(
                                            text = hint,
                                            style = NexioTheme.textStyles.footnote2,
                                            color = if (isPhoto) semantics.immersiveText.copy(alpha = 0.8f) else scheme.primary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (timerState.phase == TimerPhase.PAUSED && timerState.pauseLimitMinutes > 0) {
                                        LivePausedLimitHint(
                                            timerStateFlow = timerStateFlow,
                                            pauseLimitMinutes = timerState.pauseLimitMinutes,
                                            color = contentSubtleColor,
                                        )
                                    }
                                }

                                if (timerState.phase == TimerPhase.SHORT_BREAK || timerState.phase == TimerPhase.LONG_BREAK) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlazeSecondaryGlassButton(
                                            text = "1分钟小憩",
                                            onClick = onOpenBreathe,
                                            backdrop = timerBackdrop,
                                            modifier = Modifier.widthIn(min = 120.dp, max = 148.dp),
                                        )
                                        GlazeSecondaryGlassButton(
                                            text = "跳过休息",
                                            onClick = onSkipBreak,
                                            backdrop = timerBackdrop,
                                            textColor = scheme.primary,
                                            modifier = Modifier.widthIn(min = 120.dp, max = 148.dp),
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            GlazeSecondaryGlassButton(
                                                text = if (timerState.phase == TimerPhase.PAUSED) "继续专注" else "暂停",
                                                onClick = if (timerState.phase == TimerPhase.PAUSED) onResume else onPause,
                                                backdrop = timerBackdrop,
                                                textColor = scheme.primary,
                                                modifier = Modifier.widthIn(min = 120.dp, max = 148.dp),
                                            )
                                            GlazeSecondaryGlassButton(
                                                text = "提前完成",
                                                onClick = onFinishEarly,
                                                backdrop = timerBackdrop,
                                                modifier = Modifier.widthIn(min = 120.dp, max = 148.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousCapsule())
                                                .clickable(
                                                    interactionSource = abandonInteraction,
                                                    indication = abandonIndication,
                                                ) { showAbandonDialog = true }
                                                .padding(horizontal = 20.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NexioText(
                                                text = "放弃本次计时",
                                                style = NexioTheme.textStyles.button,
                                                color = scheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    // === 竖屏居中布局 & 横屏全黑沉浸布局（标题与时钟均在 shiftOffset 防烧屏保护下） ===
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .offset { shiftOffset }
                            .padding(horizontal = 24.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = if (isLandscapeCompact) 4.dp else 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!immersed) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlazeTag(
                                        text = when (timerState.phase) {
                                            TimerPhase.FOCUSING -> if (timerState.isAutoContinuedCountUp) "续时正计时" else "专注中"
                                            TimerPhase.PAUSED -> "已暂停"
                                            TimerPhase.SHORT_BREAK -> "短休息"
                                            TimerPhase.LONG_BREAK -> "长休息"
                                            else -> ""
                                        },
                                    )
                                    if (timerState.totalCycles > 1) {
                                        GlazeTag(
                                            text = "第 ${timerState.currentCycle}/${timerState.totalCycles} 轮",
                                            containerColor = scheme.secondaryContainer,
                                            contentColor = scheme.onSurfaceSecondary,
                                        )
                                    }
                                    if (timerState.collectionName != null && timerState.queueSize > 1) {
                                        GlazeTag(
                                            text = "${timerState.collectionName} ${timerState.queueIndex + 1}/${timerState.queueSize}",
                                            containerColor = scheme.secondaryContainer,
                                            contentColor = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            }

                            NexioText(
                                text = timerState.currentTodoTitle ?: "专注计时",
                                style = NexioTheme.textStyles.title3,
                                color = contentTextColor,
                            )

                            if (!immersed && settings.showMottoOnTimer && selectedMotto != null) {
                                NexioText(
                                    text = selectedMotto.content,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = contentSubtleColor,
                                )
                            }

                            if (!immersed && pinnedCountdown != null) {
                                val days = runCatching {
                                    ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(pinnedCountdown.targetDate))
                                }.getOrDefault(0L)
                                val hint = if (days >= 0) "${pinnedCountdown.title} · 还剩 $days 天" else "${pinnedCountdown.title} · 已过去 ${-days} 天"
                                NexioText(
                                    text = hint,
                                    style = NexioTheme.textStyles.footnote2,
                                    color = if (isPhoto) semantics.immersiveText.copy(alpha = 0.8f) else scheme.primary,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .then(clockStageTapModifier),
                        ) {
                            LiveClockFaceSlot(
                                timerStateFlow = timerStateFlow,
                                style = settings.clockStyle,
                                flipFreqSeconds = settings.flipClockFreqSeconds,
                                accentColor = if (immersed) semantics.immersiveText else scheme.primary,
                                textColor = contentTextColor,
                                subtleColor = contentSubtleColor,
                                isDark = isDark || immersed || isPhoto,
                                compact = isLandscapeCompact,
                                diyConfig = settings.clockDiy,
                                backdrop = if (immersed || isPhoto) null else timerBackdrop,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (immersed) 28.dp else 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (spectrumVisible && sampleSpectrumBands != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FocusSpectrumVisualizer(
                                        isActive = true,
                                        accentColor = if (isPhoto) semantics.immersiveText else scheme.primary,
                                        sampleBands = sampleSpectrumBands,
                                    )
                                    GlazeChoiceChip(
                                        label = settings.bgmPlayMode.label,
                                        selected = false,
                                        onClick = onCycleBgmPlayMode,
                                    )
                                    GlazeChoiceChip(
                                        label = "切歌",
                                        selected = false,
                                        onClick = onNextBgm,
                                    )
                                }
                            }
                            if (timerState.phase == TimerPhase.PAUSED && timerState.pauseLimitMinutes > 0) {
                                LivePausedLimitHint(
                                    timerStateFlow = timerStateFlow,
                                    pauseLimitMinutes = timerState.pauseLimitMinutes,
                                    color = contentSubtleColor,
                                )
                            }

                            if (immersed) {
                                NexioText(
                                    text = "轻触屏幕退出沉浸",
                                    style = NexioTheme.textStyles.footnote2,
                                    color = semantics.immersiveText.copy(alpha = 0.35f),
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { immersed = false },
                                )
                            }
                        }
                    }

                    // 底部玻璃控制栏（双主要玻璃胶囊 + 轻量次要文字操作，消除三胶囊堆叠的沉重投影）
                    if (!immersed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = if (isLandscapeCompact) 10.dp else 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (timerState.phase == TimerPhase.SHORT_BREAK || timerState.phase == TimerPhase.LONG_BREAK) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlazeSecondaryGlassButton(
                                        text = "1分钟小憩",
                                        onClick = onOpenBreathe,
                                        backdrop = timerBackdrop,
                                        modifier = Modifier.widthIn(min = 132.dp, max = 160.dp),
                                    )
                                    GlazeSecondaryGlassButton(
                                        text = "跳过休息",
                                        onClick = onSkipBreak,
                                        backdrop = timerBackdrop,
                                        textColor = scheme.primary,
                                        modifier = Modifier.widthIn(min = 132.dp, max = 160.dp),
                                    )
                                }
                            } else if (isLandscapeCompact) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlazeSecondaryGlassButton(
                                        text = if (timerState.phase == TimerPhase.PAUSED) "继续专注" else "暂停",
                                        onClick = if (timerState.phase == TimerPhase.PAUSED) onResume else onPause,
                                        backdrop = timerBackdrop,
                                        textColor = scheme.primary,
                                        modifier = Modifier.widthIn(min = 120.dp, max = 152.dp),
                                    )
                                    GlazeSecondaryGlassButton(
                                        text = "提前完成",
                                        onClick = onFinishEarly,
                                        backdrop = timerBackdrop,
                                        modifier = Modifier.widthIn(min = 120.dp, max = 152.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousCapsule())
                                            .clickable(
                                                interactionSource = abandonInteraction,
                                                indication = abandonIndication,
                                            ) { showAbandonDialog = true }
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = "放弃计时",
                                            style = NexioTheme.textStyles.button,
                                            color = scheme.error,
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlazeSecondaryGlassButton(
                                            text = if (timerState.phase == TimerPhase.PAUSED) "继续专注" else "暂停",
                                            onClick = if (timerState.phase == TimerPhase.PAUSED) onResume else onPause,
                                            backdrop = timerBackdrop,
                                            textColor = scheme.primary,
                                            modifier = Modifier.widthIn(min = 128.dp, max = 152.dp),
                                        )
                                        GlazeSecondaryGlassButton(
                                            text = "提前完成",
                                            onClick = onFinishEarly,
                                            backdrop = timerBackdrop,
                                            modifier = Modifier.widthIn(min = 128.dp, max = 152.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousCapsule())
                                            .clickable(
                                                interactionSource = abandonInteraction,
                                                indication = abandonIndication,
                                            ) { showAbandonDialog = true }
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = "放弃本次计时",
                                            style = NexioTheme.textStyles.button,
                                            color = scheme.error,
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
        }

        // 放弃原因弹窗
        val dialogBackdrop = overlayDialogBackdrop(timerBackdrop)
        FocusTimerSubtaskDialog(
            show = showSubtaskDialog,
            todoTitle = timerState.currentTodoTitle.orEmpty(),
            subtasks = currentTodoSubtasks,
            dialogBackdrop = dialogBackdrop,
            onToggleSubtask = onToggleSubtask,
            onDismiss = { showSubtaskDialog = false },
        )
        OverlayDialog(
            show = showAbandonDialog,
            title = "放弃本次专注？",
            summary = "可选择或输入原因，便于后续复盘",
            liquidGlassBackdrop = dialogBackdrop,
            onDismissRequest = { showAbandonDialog = false },
            onDismissFinished = { abandonReason = "" },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ABANDON_REASONS.forEach { reason ->
                        GlazeChoiceChip(
                            label = reason,
                            selected = abandonReason == reason,
                            onClick = { abandonReason = reason },
                        )
                    }
                }
                TextField(
                    value = abandonReason,
                    onValueChange = { abandonReason = it },
                    label = "或手动填写打断原因",
                    singleLine = true,
                    maxLength = 40,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatTextButton(
                        text = "继续专注",
                        onClick = { showAbandonDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "确定放弃",
                        onClick = {
                            showAbandonDialog = false
                            onAbandon(abandonReason)
                        },
                        textColor = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 悬浮窗权限引导
        OverlayDialog(
            show = showOverlayPermDialog,
            title = "开启悬浮窗权限",
            summary = "用于在桌面显示可拖动的迷你专注倒计时胶囊",
            liquidGlassBackdrop = dialogBackdrop,
            onDismissRequest = { showOverlayPermDialog = false },
            onDismissFinished = {},
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlatTextButton(
                    text = "暂不开启",
                    onClick = { showOverlayPermDialog = false },
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "前往授权",
                    onClick = {
                        showOverlayPermDialog = false
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                            context.startActivity(intent)
                        }.getOrNull()
                    },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    }
}
