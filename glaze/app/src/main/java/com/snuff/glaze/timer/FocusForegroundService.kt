package com.snuff.glaze.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.diag.GlazeDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.lang.reflect.Method

/** 通知刷新触发键：运行态按分钟分桶，避免每秒 IPC 刷新；每秒走字交由系统原生 Chronometer 完成。 */
private data class NotifTriggerKey(
    val phase: TimerPhase,
    val todoId: String?,
    val isAutoContinuedCountUp: Boolean,
    val minuteBucket: Int,
    val targetSeconds: Int,
)

/**
 * 标准 Android 前台计时通知 + 标准实况通知（POST_PROMOTED_NOTIFICATIONS）。
 * 使用系统原生 Chronometer 计时内核，仅在阶段变更或分钟进度切换时刷新，大幅降低后台 CPU 唤醒与 IPC。
 */
class FocusForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private val pendingIntentCache = mutableMapOf<Int, PendingIntent>()
    private var promotedMethodChecked = false
    private var setRequestPromotedOngoingMethod: Method? = null
    private var setShortCriticalTextMethod: Method? = null
    private var notifyCount = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = (application as GlazeApplication).container.timerEngine
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                if (engine.state.value.phase == TimerPhase.PAUSED) engine.resume() else engine.pause()
            }
            ACTION_FINISH_EARLY -> {
                engine.finishEarly()
                return START_NOT_STICKY
            }
            ACTION_SKIP_BREAK -> {
                engine.skipBreak()
            }
        }

        val initial = buildNotification(engine.state.value)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    initial,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, initial)
            }
        }.getOrNull()

        if (collectJob == null) {
            collectJob = serviceScope.launch {
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                engine.state
                    .map { st ->
                        NotifTriggerKey(
                            phase = st.phase,
                            todoId = st.currentTodo?.id,
                            isAutoContinuedCountUp = st.isAutoContinuedCountUp,
                            minuteBucket = if (st.phase == TimerPhase.PAUSED) {
                                // 暂停态仅冻结显示当前暂停秒数，无需每分钟刷屏
                                st.elapsedSeconds
                            } else {
                                st.displaySeconds() / 60
                            },
                            targetSeconds = st.targetSeconds,
                        )
                    }
                    .distinctUntilChanged()
                    .collectLatest { key ->
                        val st = engine.state.value
                        if (!st.isActive) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        } else {
                            notifyCount++
                            GlazeDiagnostics.log("NOTIF", "notify#$notifyCount phase=${key.phase} min=${key.minuteBucket}")
                            nm.notify(NOTIFICATION_ID, buildNotification(st))
                        }
                    }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(st: FocusTimerState): Notification {
        val contentPi = pendingIntentCache.getOrPut(100) {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TIMER, true)
            }
            PendingIntent.getActivity(
                this,
                100,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val phaseLabel = when (st.phase) {
            TimerPhase.FOCUSING -> if (st.isAutoContinuedCountUp) "续时正计时" else "专注中"
            TimerPhase.PAUSED -> "已暂停"
            TimerPhase.SHORT_BREAK -> "短休息"
            TimerPhase.LONG_BREAK -> "长休息"
            else -> "Glaze"
        }
        val title = st.currentTodo?.title ?: "Glaze 专注计时"
        val isBreak = st.phase == TimerPhase.SHORT_BREAK || st.phase == TimerPhase.LONG_BREAK
        val isCountdown = isBreak || (st.timerMode == TimerMode.COUNTDOWN && !st.isAutoContinuedCountUp)
        val displaySec = st.displaySeconds()
        val shortCriticalText = when {
            st.phase == TimerPhase.PAUSED -> "暂停"
            displaySec < 60 -> "<1m"
            else -> "${(displaySec + 59) / 60}m"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$title · $phaseLabel")
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val nowEpochMs = System.currentTimeMillis()
        when (st.phase) {
            TimerPhase.PAUSED -> {
                builder
                    .setUsesChronometer(false)
                    .setShowWhen(false)
                    .setContentText("已暂停 · ${st.formattedTime()}")
            }
            else -> {
                builder
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(isCountdown)
                    .setWhen(
                        if (isCountdown) nowEpochMs + displaySec * 1000L
                        else nowEpochMs - st.elapsedSeconds * 1000L,
                    )
                    .setContentText(if (isCountdown) "进行中 · 倒计时" else "进行中 · 正计时")
            }
        }

        if (isBreak) {
            builder.setProgress(st.targetSeconds.coerceAtLeast(1), st.elapsedSeconds.coerceIn(0, st.targetSeconds), false)
            val skipPi = servicePendingIntent(ACTION_SKIP_BREAK, 103)
            builder.addAction(0, "跳过休息", skipPi)
        } else {
            if (st.timerMode == TimerMode.COUNTDOWN && !st.isAutoContinuedCountUp) {
                builder.setProgress(st.targetSeconds.coerceAtLeast(1), st.elapsedSeconds.coerceIn(0, st.targetSeconds), false)
            }
            val pausePi = servicePendingIntent(ACTION_TOGGLE_PAUSE, 101)
            val finishPi = servicePendingIntent(ACTION_FINISH_EARLY, 102)
            builder.addAction(0, if (st.phase == TimerPhase.PAUSED) "继续" else "暂停", pausePi)
            builder.addAction(0, "提前完成", finishPi)
        }

        // Android 16/17 标准实况通知兼容（缓存反射 Method，杜绝重复查找）
        val notification = builder.build()
        if (!promotedMethodChecked) {
            promotedMethodChecked = true
            runCatching {
                setRequestPromotedOngoingMethod = Notification.Builder::class.java
                    .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                setShortCriticalTextMethod = Notification.Builder::class.java
                    .getMethod("setShortCriticalText", String::class.java)
            }.getOrNull()
        }
        val m1 = setRequestPromotedOngoingMethod
        val m2 = setShortCriticalTextMethod
        if (m1 != null && m2 != null) {
            runCatching {
                val promotedBuilder = Notification.Builder.recoverBuilder(this, notification)
                m1.invoke(promotedBuilder, true)
                m2.invoke(promotedBuilder, shortCriticalText)
                return promotedBuilder.build()
            }.getOrNull()
        }
        return notification
    }

    private fun servicePendingIntent(action: String, reqCode: Int): PendingIntent {
        return pendingIntentCache.getOrPut(reqCode) {
            val intent = Intent(this, FocusForegroundService::class.java).apply { this.action = action }
            PendingIntent.getService(
                this,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "专注计时实况通知",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "显示正在进行的专注倒计时与快捷控制"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        const val CHANNEL_ID = "glaze_focus_live"
        const val NOTIFICATION_ID = 2001
        const val ACTION_TOGGLE_PAUSE = "com.snuff.glaze.action.TOGGLE_PAUSE"
        const val ACTION_FINISH_EARLY = "com.snuff.glaze.action.FINISH_EARLY"
        const val ACTION_SKIP_BREAK = "com.snuff.glaze.action.SKIP_BREAK"
        const val EXTRA_OPEN_TIMER = "extra_open_timer"
    }
}
