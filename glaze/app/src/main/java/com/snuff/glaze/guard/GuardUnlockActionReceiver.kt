package com.snuff.glaze.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.snuff.glaze.GlazeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 响应放行实况胶囊的「立即上锁」按钮广播。 */
class GuardUnlockActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != GuardUnlockLiveNotification.ACTION_FORCE_RELOCK) return
        val pkg = intent.getStringExtra(GuardUnlockLiveNotification.EXTRA_PACKAGE_NAME) ?: return
        val label = intent.getStringExtra(GuardUnlockLiveNotification.EXTRA_APP_LABEL).orEmpty().ifBlank { pkg }
        GuardUnlockLiveNotification.cancel(context, pkg)
        val app = context.applicationContext as? GlazeApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.guardStarRepository.forceRelockApp(pkg, label)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
