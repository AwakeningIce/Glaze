package com.snuff.glaze.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val todoId = intent.getStringExtra(EXTRA_TODO_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TODO_TITLE) ?: "待办提醒"

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_START_TODO_ID, todoId)
        }
        val pi = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("该开始专注啦")
            .setContentText(title)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { nm.notify(reminderId.hashCode(), notification) }.getOrNull()

        // 自动安排下一次周期提醒
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as GlazeApplication).container.repository
                repo.reloadAll()
                val rem = repo.reminders.value.firstOrNull { it.id == reminderId }
                if (rem != null && rem.enabled) {
                    ReminderScheduler.schedule(context, rem, title)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "待办定时提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "待办设定的定时提醒通知，点击直接开始专注"
            }
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        const val CHANNEL_ID = "glaze_todo_reminders"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TODO_ID = "extra_todo_id"
        const val EXTRA_TODO_TITLE = "extra_todo_title"
        const val EXTRA_START_TODO_ID = "extra_start_todo_id"
    }
}
