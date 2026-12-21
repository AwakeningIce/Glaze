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

/**
 * 标准 Android 前台计时通知 + 标准实况通知（POST_PROMOTED_NOTIFICATIONS）。
 * 低版本或不支持实况推广的 ROM 自动退化为常驻进度通知。
 */
class FocusForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private val pendingIntentCache = mutableMapOf<Int, PendingIntent>()
    private var promotedMethodChecked = false
    private var setRequestPromotedOngoingMethod: Method? = null
    private var setShortCriticalTextMethod: Method? = null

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
        }

        if (collectJob == null) {
            collectJob = serviceScope.launch {
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                engine.state
                    .map { Triple(it.phase, it.formattedTime(), it.currentTodo?.id) }
                    .distinctUntilChanged()
                    .collectLatest {
                        val st = engine.state.value
                        if (!st.isActive) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        } else {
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
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TIMER, true)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val phaseLabel = when (st.phase) {
            TimerPhase.FOCUSING -> if (st.isAutoContinuedCountUp) "续时正计时" else "专注中"
            TimerPhase.PAUSED -> "已暂停"
            TimerPhase.SHORT_BREAK -> "短休息"
            TimerPhase.LONG_BREAK -> "长休息"
            else -> "Glaze"
        }
        val title = st.currentTodo?.title ?: "Glaze 专注计时"
        val timeText = st.formattedTime()

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$title · $phaseLabel")
            .setContentText(timeText)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (st.phase == TimerPhase.SHORT_BREAK || st.phase == TimerPhase.LONG_BREAK) {
            builder.setProgress(st.targetSeconds.coerceAtLeast(1), st.elapsedSeconds.coerceIn(0, st.targetSeconds), false)
            val skipPi = servicePendingIntent(ACTION_SKIP_BREAK, 103)
            builder.addAction(0, "跳过休息", skipPi)
        } else {
            if (st.timerMode == com.snuff.glaze.data.model.TimerMode.COUNTDOWN && !st.isAutoContinuedCountUp) {
                builder.setProgress(st.targetSeconds.coerceAtLeast(1), st.elapsedSeconds.coerceIn(0, st.targetSeconds), false)
            }
            val pausePi = servicePendingIntent(ACTION_TOGGLE_PAUSE, 101)
            val finishPi = servicePendingIntent(ACTION_FINISH_EARLY, 102)
            builder.addAction(0, if (st.phase == TimerPhase.PAUSED) "继续" else "暂停", pausePi)
            builder.addAction(0, "提前完成", finishPi)
        }

        // Android 16/17 标准实况通知兼容（缓存反射 Method，杜绝每秒重复查找）
        val notification = builder.build()
        if (!promotedMethodChecked) {
            promotedMethodChecked = true
            runCatching {
                setRequestPromotedOngoingMethod = Notification.Builder::class.java
                    .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                setShortCriticalTextMethod = Notification.Builder::class.java
                    .getMethod("setShortCriticalText", String::class.java)
            }
        }
        val m1 = setRequestPromotedOngoingMethod
        val m2 = setShortCriticalTextMethod
        if (m1 != null && m2 != null) {
            runCatching {
                val promotedBuilder = Notification.Builder.recoverBuilder(this, notification)
                m1.invoke(promotedBuilder, true)
                m2.invoke(promotedBuilder, timeText)
                return promotedBuilder.build()
            }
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
