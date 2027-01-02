package com.snuff.glaze.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import com.snuff.glaze.ui.intercept.InterceptActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 轻量级前台应用守护监测服务：
 * - 亮屏时每 800ms 通过 UsageStatsManager.queryEvents 检测前台应用切换；
 * - 息屏立刻暂停轮询（0 后台唤醒）；
 * - 若全局开关关闭或无启用规则则自动 stopSelf()。
 */
class AppMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var screenInteractive = true
    private var lastForegroundPkg: String = ""
    private var lastInterceptAtMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    screenInteractive = true
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        screenInteractive = pm.isInteractive
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildServiceNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        startMonitorLoop()
        return START_STICKY
    }

    private fun startMonitorLoop() {
        if (monitorJob?.isActive == true) return
        val app = application as GlazeApplication
        monitorJob = scope.launch {
            while (isActive) {
                val settings = app.container.preferences.cachedSettings.value
                val globalEnabled = settings?.guardGlobalEnabled ?: true
                val focusAutoLimited = settings?.focusAutoShieldLimited ?: true
                val focusExtra = settings?.focusExtraShieldPackages ?: emptySet()
                val isFocusing = app.container.timerEngine.state.value.isActive
                val rules = app.container.guardStarRepository.appRules.value
                val needFocusShield = isFocusing && (focusExtra.isNotEmpty() || (focusAutoLimited && rules.any { it.enabled }))
                if ((!globalEnabled || rules.none { it.enabled }) && !needFocusShield) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                if (!screenInteractive || !GuardPermissionHelper.hasUsageStatsPermission(this@AppMonitorService)) {
                    delay(2000L)
                    continue
                }
                val fgPkg = queryLatestForegroundPackage()
                if (!fgPkg.isNullOrBlank() && fgPkg != packageName) {
                    val now = System.currentTimeMillis()
                    val isNewSwitch = fgPkg != lastForegroundPkg
                    lastForegroundPkg = fgPkg
                    val stats = app.container.guardStarRepository.getTodayStatsForApp(fgPkg)
                    val decision = GuardRuleEngine.evaluate(
                        packageName = fgPkg,
                        globalEnabled = globalEnabled,
                        isFocusing = isFocusing,
                        focusAutoShieldLimited = focusAutoLimited,
                        focusExtraShieldPackages = focusExtra,
                        rules = rules,
                        schedules = app.container.guardStarRepository.timedSchedules.value,
                        stats = stats,
                        nowEpochMs = now,
                    )
                    if (decision.shouldBlock && decision.rule != null &&
                        (isNewSwitch || now - lastInterceptAtMs > 2500L) &&
                        Settings.canDrawOverlays(this@AppMonitorService)
                    ) {
                        lastInterceptAtMs = now
                        // 若受限应用同时在后台/小窗播放媒体，温和暂停并驱离
                        MediaSessionGuardListenerService.enforcePauseIfRestricted(
                            context = this@AppMonitorService,
                            restrictedPackage = fgPkg,
                            appLabel = decision.rule.appLabel,
                        )
                        val launch = Intent(this@AppMonitorService, InterceptActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(InterceptActivity.EXTRA_PACKAGE_NAME, fgPkg)
                            putExtra(InterceptActivity.EXTRA_APP_LABEL, decision.rule.appLabel)
                            putExtra(InterceptActivity.EXTRA_REASON, decision.reason.name)
                            putExtra(InterceptActivity.EXTRA_SCHEDULE_NAME, decision.scheduleName.orEmpty())
                        }
                        runCatching { startActivity(launch) }
                    }
                    // 若刚放行的通知过期则自动清除
                    if (!stats.isTempUnlocked(now) && stats.openedCount > 0) {
                        GuardUnlockLiveNotification.cancel(this@AppMonitorService, fgPkg)
                    }
                }
                delay(800L)
            }
        }
    }

    private fun queryLatestForegroundPackage(): String? {
        return runCatching {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 5000L, now)
            val ev = UsageEvents.Event()
            var latest: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                @Suppress("DEPRECATION")
                val resumed = ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    ev.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (resumed && ev.timeStamp >= latestTs && !ev.packageName.isNullOrBlank()) {
                    latestTs = ev.timeStamp
                    latest = ev.packageName
                }
            }
            latest
        }.getOrNull()
    }

    private fun buildServiceNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            3100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Glaze 应用守护运行中")
            .setContentText("息屏自动休眠，仅在你打开受限应用时轻柔提醒")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "应用守护后台服务",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "维持应用限制规则的实时检测（息屏自动休眠）"
                    setShowBadge(false)
                },
            )
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "glaze_guard_monitor"
        const val NOTIFICATION_ID = 3101

        fun syncState(
            context: Context,
            enabled: Boolean,
            hasEnabledRules: Boolean,
            forceActiveForFocus: Boolean = false,
        ) {
            val shouldRun = (forceActiveForFocus || (enabled && hasEnabledRules)) &&
                GuardPermissionHelper.hasUsageStatsPermission(context)
            val intent = Intent(context, AppMonitorService::class.java)
            if (shouldRun) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            } else {
                runCatching { context.stopService(intent) }
            }
        }
    }
}
