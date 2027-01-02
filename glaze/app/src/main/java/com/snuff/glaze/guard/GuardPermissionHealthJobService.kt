package com.snuff.glaze.guard

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import java.util.concurrent.TimeUnit

/**
 * 原生 JobScheduler 权限健康周期自检服务（零 WorkManager 依赖）。
 * 存在启用守护规则时每 6 小时静默检查一次；仅当核心权限被系统回收时发出提醒通知。
 */
class GuardPermissionHealthJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        val app = application as? GlazeApplication ?: return false
        val settings = app.container.preferences.cachedSettings.value
        val hasRules = app.container.guardStarRepository.appRules.value.any { it.enabled }
        if (settings?.guardGlobalEnabled != false && hasRules) {
            val st = GuardPermissionHelper.checkStatus(this)
            if (!st.coreGuardReady) {
                postMissingPermissionNotification(st)
            }
        }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    private fun postMissingPermissionNotification(st: GuardPermissionStatus) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "守护权限健康提醒",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
        val missing = buildList {
            if (!st.usageStatsGranted) add("使用统计")
            if (!st.overlayGranted) add("悬浮窗")
        }
        if (missing.isEmpty()) return
        val pi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("守护权限可能已被系统回收")
            .setContentText("请重新开启：${missing.joinToString("、")}，以确保应用限制正常生效")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    companion object {
        private const val JOB_ID = 5201
        private const val NOTIF_ID = 3301
        private const val CHANNEL_ID = "glaze_guard_health"

        fun syncSchedule(context: Context, enabled: Boolean, hasRules: Boolean) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (enabled && hasRules) {
                if (scheduler.getPendingJob(JOB_ID) != null) return
                val cn = ComponentName(context, GuardPermissionHealthJobService::class.java)
                val info = JobInfo.Builder(JOB_ID, cn)
                    .setPeriodic(TimeUnit.HOURS.toMillis(6))
                    .setPersisted(true)
                    .build()
                runCatching { scheduler.schedule(info) }
            } else {
                scheduler.cancel(JOB_ID)
            }
        }
    }
}
