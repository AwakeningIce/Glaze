package com.snuff.glaze.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.widget.GlazeWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 开机 / 修改时间或时区后重新调度所有启用的待办定时提醒，并刷新桌面小组件。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as GlazeApplication).container.repository
                repo.reloadAll()
                val todoMap = repo.todos.value.associateBy { it.id }
                repo.reminders.value.filter { it.enabled }.forEach { rem ->
                    val title = todoMap[rem.todoId]?.title ?: "待办提醒"
                    ReminderScheduler.schedule(context, rem, title)
                }
                runCatching { GlazeWidgetUpdater.updateAllWidgets(context.applicationContext) }.getOrNull()
            } finally {
                pending.finish()
            }
        }
    }
}
