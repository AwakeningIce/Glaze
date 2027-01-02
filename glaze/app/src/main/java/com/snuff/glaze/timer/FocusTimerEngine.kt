package com.snuff.glaze.timer

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.snuff.glaze.audio.GlazeAudioManager
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.nowMillis
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.overlay.FloatingTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class TimerPhase {
    IDLE,
    FOCUSING,
    PAUSED,
    SHORT_BREAK,
    LONG_BREAK,
    SUMMARY,
}

data class FocusTimerState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val currentTodo: TodoItem? = null,
    val queue: List<TodoItem> = emptyList(),
    val queueIndex: Int = 0,
    val collectionName: String? = null,
    val currentCycle: Int = 1,
    val totalCycles: Int = 1,
    val timerMode: TimerMode = TimerMode.COUNTDOWN,
    val isAutoContinuedCountUp: Boolean = false,
    val elapsedSeconds: Int = 0,
    val targetSeconds: Int = 25 * 60,
    val pausedSeconds: Int = 0,
    val pauseLimitMinutes: Int = 10,
    val sessionStartAt: Long = 0L,
    val lastSavedSessionId: String? = null,
    val lastSavedDurationSeconds: Int = 0,
    val lastSavedTodo: TodoItem? = null,
    val lastStatus: FocusStatus = FocusStatus.COMPLETED,
    val isFullscreenVisible: Boolean = false,
    val bgmMutedTemp: Boolean = false,
    val floatingActive: Boolean = false,
) {
    val isActive: Boolean get() = phase != TimerPhase.IDLE && phase != TimerPhase.SUMMARY

    fun displaySeconds(): Int {
        return when {
            phase == TimerPhase.SHORT_BREAK || phase == TimerPhase.LONG_BREAK ->
                (targetSeconds - elapsedSeconds).coerceAtLeast(0)
            timerMode == TimerMode.COUNTDOWN && !isAutoContinuedCountUp ->
                (targetSeconds - elapsedSeconds).coerceAtLeast(0)
            else -> elapsedSeconds
        }
    }

    fun progressFraction(): Float {
        if (timerMode != TimerMode.COUNTDOWN || isAutoContinuedCountUp) return 0f
        if (targetSeconds <= 0) return 0f
        return (elapsedSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
    }

    fun formattedTime(): String {
        val sec = displaySeconds()
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}

class FocusTimerEngine(
    private val context: Context,
    private val repository: GlazeRepository,
    private val audioManager: GlazeAudioManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var phaseAnchorRealtimeMs: Long = 0L
    private var baseElapsedSeconds: Int = 0
    private var pauseAnchorRealtimeMs: Long = 0L
    private var latestSettings: GlazeSettings = GlazeSettings()
    @Volatile
    private var appInForeground: Boolean = true

    /** V5 星星联动回调：专注完成（>= 60 秒）时点亮星星。 */
    var onFocusCompletedStarHook: ((title: String, durationSeconds: Int) -> Unit)? = null

    fun updateSettings(settings: GlazeSettings) {
        latestSettings = settings
        audioManager.setBgmVolume(settings.bgmVolume)
        val st = _state.value
        if (st.phase == TimerPhase.FOCUSING && !st.bgmMutedTemp) {
            audioManager.startBgm(settings.selectedBgmKey, settings.customBgmUri, settings.bgmVolume)
        }
    }

    fun startTodo(todo: TodoItem, settings: GlazeSettings) {
        latestSettings = settings
        if (todo.timerMode == TimerMode.NO_TIMER) return
        beginFocus(
            todo = todo,
            queue = listOf(todo),
            queueIndex = 0,
            collectionName = null,
            cycle = 1,
        )
    }

    fun startCollection(collection: TodoCollection, items: List<TodoItem>, settings: GlazeSettings) {
        latestSettings = settings
        val playable = items.filter { !it.completed && it.timerMode != TimerMode.NO_TIMER }
            .ifEmpty { items.filter { it.timerMode != TimerMode.NO_TIMER } }
        val first = playable.firstOrNull() ?: return
        beginFocus(
            todo = first,
            queue = playable,
            queueIndex = 0,
            collectionName = collection.name,
            cycle = 1,
        )
    }

    private fun beginFocus(
        todo: TodoItem,
        queue: List<TodoItem>,
        queueIndex: Int,
        collectionName: String?,
        cycle: Int,
    ) {
        tickerJob?.cancel()
        val now = nowMillis()
        val targetSec = if (todo.timerMode == TimerMode.COUNTDOWN) {
            (todo.durationMinutes * 60).coerceAtLeast(60)
        } else 0
        baseElapsedSeconds = 0
        phaseAnchorRealtimeMs = SystemClock.elapsedRealtime()
        _state.value = FocusTimerState(
            phase = TimerPhase.FOCUSING,
            currentTodo = todo,
            queue = queue,
            queueIndex = queueIndex,
            collectionName = collectionName,
            currentCycle = cycle,
            totalCycles = todo.cycleCount.coerceAtLeast(1),
            timerMode = todo.timerMode,
            isAutoContinuedCountUp = false,
            elapsedSeconds = 0,
            targetSeconds = targetSec,
            pausedSeconds = 0,
            pauseLimitMinutes = latestSettings.pauseLimitMinutes,
            sessionStartAt = now,
            isFullscreenVisible = true,
            bgmMutedTemp = false,
            floatingActive = _state.value.floatingActive,
        )
        startForegroundService()
        if (latestSettings.selectedBgmKey != "none") {
            audioManager.startBgm(
                latestSettings.selectedBgmKey,
                latestSettings.customBgmUri,
                latestSettings.bgmVolume,
            )
        }
        startTicker()
    }

    fun showFullscreen() {
        _state.update { it.copy(isFullscreenVisible = true) }
    }

    fun minimizeFullscreen() {
        _state.update { it.copy(isFullscreenVisible = false) }
    }

    fun toggleBgmTempMute() {
        val nextMuted = !_state.value.bgmMutedTemp
        _state.update { it.copy(bgmMutedTemp = nextMuted) }
        if (nextMuted) {
            audioManager.pauseBgm()
        } else if (_state.value.phase == TimerPhase.FOCUSING) {
            audioManager.startBgm(
                latestSettings.selectedBgmKey,
                latestSettings.customBgmUri,
                latestSettings.bgmVolume,
            )
        }
    }

    fun setFloatingActive(active: Boolean) {
        val prev = _state.value.floatingActive
        _state.update { it.copy(floatingActive = active) }
        if (active && !prev && _state.value.isActive) {
            syncNow()
            startTicker()
        } else if (!active && prev && !appInForeground && _state.value.isActive) {
            startTicker()
        }
    }

    /** 通知计时引擎宿主 Activity 前后台切换，控制唤醒策略且保证回到前台瞬间零误差同步。 */
    fun onAppForegroundChanged(inForeground: Boolean) {
        val changed = appInForeground != inForeground
        appInForeground = inForeground
        if (_state.value.isActive) {
            if (inForeground) {
                syncNow()
            }
            if (changed) {
                startTicker()
            }
        }
    }

    /** 依据单调时钟立即同步当前秒数并检查是否触发阶段转换。 */
    fun syncNow() {
        if (!_state.value.isActive) return
        syncElapsedAndCheckTransitions()
    }

    fun pause() {
        val st = _state.value
        if (st.phase != TimerPhase.FOCUSING) return
        val elapsedNow = computeElapsedSeconds()
        baseElapsedSeconds = elapsedNow
        pauseAnchorRealtimeMs = SystemClock.elapsedRealtime()
        audioManager.pauseBgm()
        _state.update {
            it.copy(
                phase = TimerPhase.PAUSED,
                elapsedSeconds = elapsedNow,
                pausedSeconds = 0,
            )
        }
        startTicker()
    }

    fun resume() {
        val st = _state.value
        if (st.phase != TimerPhase.PAUSED) return
        phaseAnchorRealtimeMs = SystemClock.elapsedRealtime()
        if (!st.bgmMutedTemp) audioManager.resumeBgm()
        _state.update {
            it.copy(
                phase = TimerPhase.FOCUSING,
                pausedSeconds = 0,
            )
        }
        startTicker()
    }

    fun finishEarly() {
        val st = _state.value
        if (st.phase != TimerPhase.FOCUSING && st.phase != TimerPhase.PAUSED) return
        val finalSec = if (st.phase == TimerPhase.FOCUSING) computeElapsedSeconds() else st.elapsedSeconds
        completeFocusPhase(finalSec, FocusStatus.EARLY_COMPLETED, enterBreakIfAny = false)
    }

    fun abandon(reason: String) {
        val st = _state.value
        if (st.phase != TimerPhase.FOCUSING && st.phase != TimerPhase.PAUSED) return
        val finalSec = if (st.phase == TimerPhase.FOCUSING) computeElapsedSeconds() else st.elapsedSeconds
        tickerJob?.cancel()
        audioManager.stopBgm()
        stopServices()
        val todo = st.currentTodo
        val startAt = st.sessionStartAt.takeIf { it > 0 } ?: (nowMillis() - finalSec * 1000L)
        scope.launch {
            if (todo != null && finalSec >= 5) {
                repository.saveFocusSession(
                    FocusSession(
                        todoId = todo.id,
                        todoTitleSnapshot = todo.title,
                        startAt = startAt,
                        endAt = nowMillis(),
                        durationSeconds = finalSec,
                        businessDate = LocalDate.now().toString(),
                        status = FocusStatus.ABANDONED,
                        abandonReason = reason.trim().ifEmpty { "主动放弃" },
                    ),
                    midnightMode = latestSettings.midnightMode,
                )
            }
        }
        _state.value = FocusTimerState()
    }

    fun skipBreak() {
        val st = _state.value
        if (st.phase != TimerPhase.SHORT_BREAK && st.phase != TimerPhase.LONG_BREAK) return
        val todo = st.currentTodo
        if (st.phase == TimerPhase.SHORT_BREAK && todo != null && st.currentCycle < st.totalCycles) {
            beginFocus(
                todo = todo,
                queue = st.queue,
                queueIndex = st.queueIndex,
                collectionName = st.collectionName,
                cycle = st.currentCycle + 1,
            )
        } else if (st.queueIndex + 1 < st.queue.size) {
            val nextIdx = st.queueIndex + 1
            beginFocus(
                todo = st.queue[nextIdx],
                queue = st.queue,
                queueIndex = nextIdx,
                collectionName = st.collectionName,
                cycle = 1,
            )
        } else {
            dismissSummary()
        }
    }

    fun dismissSummary() {
        tickerJob?.cancel()
        audioManager.stopBgm()
        stopServices()
        _state.value = FocusTimerState()
    }

    /**
     * 依据单调时钟同步状态。
     * @return true 表示仍处于活跃计时阶段，false 表示阶段已结束无需继续轮询。
     */
    private fun syncElapsedAndCheckTransitions(): Boolean {
        val st = _state.value
        return when (st.phase) {
            TimerPhase.FOCUSING -> {
                val elapsed = computeElapsedSeconds()
                if (st.timerMode == TimerMode.COUNTDOWN && !st.isAutoContinuedCountUp && elapsed >= st.targetSeconds) {
                    if (latestSettings.autoContinueCountUp) {
                        // 到点提示后自动转续正计时
                        audioManager.playFinishAlert(
                            latestSettings.selectedRingKey,
                            latestSettings.customRingUri,
                            latestSettings.vibrateOnFinish,
                        )
                        _state.update {
                            it.copy(
                                isAutoContinuedCountUp = true,
                                elapsedSeconds = elapsed,
                            )
                        }
                        true
                    } else {
                        completeFocusPhase(st.targetSeconds, FocusStatus.COMPLETED, enterBreakIfAny = true)
                        false
                    }
                } else {
                    if (elapsed != st.elapsedSeconds) {
                        _state.update { it.copy(elapsedSeconds = elapsed) }
                    }
                    true
                }
            }
            TimerPhase.PAUSED -> {
                val pausedSec = ((SystemClock.elapsedRealtime() - pauseAnchorRealtimeMs) / 1000L).toInt().coerceAtLeast(0)
                if (st.pauseLimitMinutes > 0 && pausedSec >= st.pauseLimitMinutes * 60) {
                    resume()
                    false
                } else {
                    if (pausedSec != st.pausedSeconds) {
                        _state.update { it.copy(pausedSeconds = pausedSec) }
                    }
                    true
                }
            }
            TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> {
                val elapsed = computeElapsedSeconds()
                if (elapsed >= st.targetSeconds) {
                    audioManager.playFinishAlert(
                        latestSettings.selectedRingKey,
                        latestSettings.customRingUri,
                        latestSettings.vibrateOnFinish,
                    )
                    skipBreak()
                    false
                } else {
                    if (elapsed != st.elapsedSeconds) {
                        _state.update { it.copy(elapsedSeconds = elapsed) }
                    }
                    true
                }
            }
            else -> false
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val keepGoing = syncElapsedAndCheckTransitions()
                if (!keepGoing) break

                val st = _state.value
                val highPrecisionVisible = appInForeground || st.floatingActive
                val delayMs = if (highPrecisionVisible) {
                    // 前台/悬浮窗可见态：严格对齐整秒边界，消除多余半秒轮询
                    val anchor = if (st.phase == TimerPhase.PAUSED) pauseAnchorRealtimeMs else phaseAnchorRealtimeMs
                    val msIntoSec = ((SystemClock.elapsedRealtime() - anchor) % 1000L).coerceAtLeast(0L)
                    (1000L - msIntoSec).coerceIn(150L, 1000L)
                } else {
                    // 纯后台静默态：事件对齐低功耗唤醒（通知栏交由系统原生 Chronometer 走字）
                    val nowRt = SystemClock.elapsedRealtime()
                    val msToDeadline = when (st.phase) {
                        TimerPhase.FOCUSING -> {
                            if (st.timerMode == TimerMode.COUNTDOWN && !st.isAutoContinuedCountUp) {
                                val targetMs = (st.targetSeconds - baseElapsedSeconds).coerceAtLeast(0) * 1000L
                                (phaseAnchorRealtimeMs + targetMs - nowRt).coerceAtLeast(250L)
                            } else {
                                60_000L
                            }
                        }
                        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> {
                            val targetMs = (st.targetSeconds - baseElapsedSeconds).coerceAtLeast(0) * 1000L
                            (phaseAnchorRealtimeMs + targetMs - nowRt).coerceAtLeast(250L)
                        }
                        TimerPhase.PAUSED -> {
                            if (st.pauseLimitMinutes > 0) {
                                val limitMs = st.pauseLimitMinutes * 60_000L
                                (pauseAnchorRealtimeMs + limitMs - nowRt).coerceAtLeast(250L)
                            } else {
                                60_000L
                            }
                        }
                        else -> break
                    }
                    // 每 60 秒最多轻刷一次进度条与实况短文本
                    val msToNextMinute = 60_000L - ((nowRt - phaseAnchorRealtimeMs) % 60_000L).coerceAtLeast(0L)
                    val wakeWindow = if (st.phase == TimerPhase.PAUSED) {
                        msToDeadline.coerceAtMost(60_000L)
                    } else {
                        minOf(msToDeadline, msToNextMinute)
                    }
                    wakeWindow.coerceIn(250L, 60_000L)
                }
                delay(delayMs)
            }
        }
    }

    private fun completeFocusPhase(
        durationSeconds: Int,
        status: FocusStatus,
        enterBreakIfAny: Boolean,
    ) {
        val st = _state.value
        val todo = st.currentTodo ?: return
        tickerJob?.cancel()
        audioManager.stopBgm()
        audioManager.playFinishAlert(
            latestSettings.selectedRingKey,
            latestSettings.customRingUri,
            latestSettings.vibrateOnFinish,
        )
        val startAt = st.sessionStartAt.takeIf { it > 0 } ?: (nowMillis() - durationSeconds * 1000L)
        val endAt = nowMillis()

        val moreCycles = enterBreakIfAny && st.currentCycle < st.totalCycles
        val moreQueue = enterBreakIfAny && st.queueIndex + 1 < st.queue.size

        scope.launch {
            val savedId = if (durationSeconds >= 1) {
                repository.saveFocusSession(
                    FocusSession(
                        todoId = todo.id,
                        todoTitleSnapshot = todo.title,
                        startAt = startAt,
                        endAt = endAt,
                        durationSeconds = durationSeconds,
                        businessDate = LocalDate.now().toString(),
                        status = status,
                    ),
                    midnightMode = latestSettings.midnightMode,
                )
            } else null
            if (durationSeconds >= 60 && status == FocusStatus.COMPLETED) {
                onFocusCompletedStarHook?.invoke(todo.title, durationSeconds)
            }

            if (moreCycles) {
                val breakSec = (todo.shortBreakMinutes * 60).coerceAtLeast(60)
                baseElapsedSeconds = 0
                phaseAnchorRealtimeMs = SystemClock.elapsedRealtime()
                _state.update {
                    it.copy(
                        phase = TimerPhase.SHORT_BREAK,
                        elapsedSeconds = 0,
                        targetSeconds = breakSec,
                        lastSavedSessionId = savedId,
                        lastSavedDurationSeconds = durationSeconds,
                        lastSavedTodo = todo,
                        lastStatus = status,
                    )
                }
                startTicker()
            } else if (moreQueue) {
                val breakSec = (todo.longBreakMinutes * 60).coerceAtLeast(60)
                baseElapsedSeconds = 0
                phaseAnchorRealtimeMs = SystemClock.elapsedRealtime()
                _state.update {
                    it.copy(
                        phase = TimerPhase.LONG_BREAK,
                        elapsedSeconds = 0,
                        targetSeconds = breakSec,
                        lastSavedSessionId = savedId,
                        lastSavedDurationSeconds = durationSeconds,
                        lastSavedTodo = todo,
                        lastStatus = status,
                    )
                }
                startTicker()
            } else {
                stopServices()
                _state.update {
                    it.copy(
                        phase = TimerPhase.SUMMARY,
                        elapsedSeconds = durationSeconds,
                        lastSavedSessionId = savedId,
                        lastSavedDurationSeconds = durationSeconds,
                        lastSavedTodo = todo,
                        lastStatus = status,
                        isFullscreenVisible = true,
                        floatingActive = false,
                    )
                }
            }
        }
    }

    private fun computeElapsedSeconds(): Int {
        val delta = ((SystemClock.elapsedRealtime() - phaseAnchorRealtimeMs) / 1000L).toInt().coerceAtLeast(0)
        return baseElapsedSeconds + delta
    }

    private fun startForegroundService() {
        runCatching {
            val intent = Intent(context, FocusForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }.getOrNull()
    }

    private fun stopServices() {
        runCatching {
            context.stopService(Intent(context, FocusForegroundService::class.java))
        }.getOrNull()
        runCatching {
            context.stopService(Intent(context, FloatingTimerService::class.java))
        }.getOrNull()
    }
}
