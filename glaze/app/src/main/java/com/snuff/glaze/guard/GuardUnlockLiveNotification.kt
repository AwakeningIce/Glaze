package com.snuff.glaze.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import java.lang.reflect.Method

/**
 * 临时放行实况通知胶囊（复用系统原生 Chronometer + Android 16/17 实况 API 反射）。
 * 支持一键「立即上锁」提前结束放行窗口。
 */
object GuardUnlockLiveNotification {
    const val CHANNEL_ID = "glaze_guard_unlock_live"
    const val NOTIFICATION_ID_BASE = 3200
    const val ACTION_FORCE_RELOCK = "com.snuff.glaze.guard.ACTION_FORCE_RELOCK"
    const val EXTRA_PACKAGE_NAME = "extra_pkg"
    const val EXTRA_APP_LABEL = "extra_label"

    private var methodChecked = false
    private var setPromotedMethod: Method? = null
    private var setShortCriticalMethod: Method? = null

    fun show(
        context: Context,
        packageName: String,
        appLabel: String,
        expireAtEpochMs: Long,
        openedCount: Int,
        maxOpens: Int,
        usedMinutes: Int,
        maxMinutes: Int,
    ) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = notifIdFor(packageName)
        val remainingSec = ((expireAtEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(1L)
        val shortText = if (remainingSec < 60) "<1m" else "${(remainingSec + 59) / 60}m"

        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val lockIntent = Intent(context, GuardUnlockActionReceiver::class.java).apply {
            action = ACTION_FORCE_RELOCK
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_APP_LABEL, appLabel)
        }
        val lockPi = PendingIntent.getBroadcast(
            context,
            notifId + 1000,
            lockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val countPart = if (maxOpens > 0) "次数 $openedCount/$maxOpens" else "已打开 $openedCount 次"
        val minPart = if (maxMinutes > 0) "时长 $usedMinutes/$maxMinutes 分钟" else "已放行 $usedMinutes 分钟"

        val base = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("正在临时使用 · $appLabel")
            .setContentText("$countPart · $minPart")
            .setContentIntent(openPi)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(expireAtEpochMs)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "立即上锁", lockPi)
            .build()

        val finalNotif = tryPromote(context, base, shortText)
        runCatching { nm.notify(notifId, finalNotif) }
    }

    fun cancel(context: Context, packageName: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notifIdFor(packageName))
    }

    private fun notifIdFor(pkg: String): Int = NOTIFICATION_ID_BASE + (pkg.hashCode() and 0x1FF)

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "临时放行实况提醒",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "在临时使用受限应用时展示倒计时胶囊与立即上锁按钮"
                    setShowBadge(false)
                },
            )
        }
    }

    private fun tryPromote(context: Context, notif: Notification, shortText: String): Notification {
        if (!methodChecked) {
            methodChecked = true
            runCatching {
                setPromotedMethod = Notification.Builder::class.java
                    .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                setShortCriticalMethod = Notification.Builder::class.java
                    .getMethod("setShortCriticalText", String::class.java)
            }.getOrNull()
        }
        val m1 = setPromotedMethod
        val m2 = setShortCriticalMethod
        if (m1 != null && m2 != null) {
            runCatching {
                val rb = Notification.Builder.recoverBuilder(context, notif)
                m1.invoke(rb, true)
                m2.invoke(rb, shortText)
                return rb.build()
            }.getOrNull()
        }
        return notif
    }
}
