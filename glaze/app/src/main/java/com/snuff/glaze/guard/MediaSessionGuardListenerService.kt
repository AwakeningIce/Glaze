package com.snuff.glaze.guard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.widget.Toast
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.ui.intercept.PipDisplaceActivity
import java.lang.ref.WeakReference

/**
 * 通知与媒体会话监听服务：
 * 用于检测受限应用的小窗 / 画中画 / 后台媒体播放，触发暂停与温和驱离。
 */
class MediaSessionGuardListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instanceRef = WeakReference(this)
    }

    override fun onListenerDisconnected() {
        if (instanceRef?.get() === this) instanceRef = null
        super.onListenerDisconnected()
    }

    companion object {
        private var instanceRef: WeakReference<MediaSessionGuardListenerService>? = null
        private var lastDisplaceAtMs: Long = 0L

        /** 若 [restrictedPackage] 当前正在活跃播放媒体，则发送暂停指令并驱离小窗/PiP。 */
        fun enforcePauseIfRestricted(
            context: Context,
            restrictedPackage: String,
            appLabel: String,
        ): Boolean {
            val svc = instanceRef?.get() ?: return false
            val app = context.applicationContext as? GlazeApplication ?: return false
            if (restrictedPackage == context.packageName) return false
            val stats = app.container.guardStarRepository.getTodayStatsForApp(restrictedPackage)
            if (stats.isTempUnlocked()) return false

            return runCatching {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val cn = ComponentName(svc, MediaSessionGuardListenerService::class.java)
                val sessions = msm.getActiveSessions(cn)
                var pausedAny = false
                sessions.forEach { controller ->
                    if (controller.packageName == restrictedPackage) {
                        val st = controller.playbackState?.state
                        if (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING) {
                            controller.transportControls.pause()
                            pausedAny = true
                        }
                    }
                }
                if (pausedAny) {
                    val now = System.currentTimeMillis()
                    if (now - lastDisplaceAtMs > 4000L) {
                        lastDisplaceAtMs = now
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                context.applicationContext,
                                "「$appLabel」受限中，已暂停它的小窗/后台播放",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        val displace = Intent(context, PipDisplaceActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(displace) }
                    }
                }
                pausedAny
            }.getOrDefault(false)
        }
    }
}
