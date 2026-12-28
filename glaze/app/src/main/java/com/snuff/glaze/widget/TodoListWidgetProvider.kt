package com.snuff.glaze.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.reminder.ReminderReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 今日待办清单 4×2 桌面小组件（支持勾选、习惯打卡、直达专注与 HyperOS 曝光刷新）。 */
class TodoListWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlazeWidgetUpdater.updateTodoWidgetsOnly(context, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlazeWidgetUpdater.updateTodoWidgetsOnly(context, intArrayOf(appWidgetId))
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            GlazeWidgetConstants.ACTION_MIUI_WIDGET_UPDATE,
            GlazeWidgetConstants.ACTION_REFRESH_ALL,
            -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        GlazeWidgetUpdater.updateAllWidgets(context)
                    } finally {
                        pending.finish()
                    }
                }
            }

            GlazeWidgetConstants.ACTION_ITEM_CLICK -> {
                val todoId = intent.getStringExtra(GlazeWidgetConstants.EXTRA_TODO_ID) ?: return
                val rowAction = intent.getStringExtra(GlazeWidgetConstants.EXTRA_ROW_ACTION)
                    ?: GlazeWidgetConstants.ROW_ACTION_OPEN
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val container = (context.applicationContext as GlazeApplication).container
                        if (!container.repository.isLoaded.value) {
                            runCatching { container.repository.reloadAll() }.getOrNull()
                        }
                        val todo = container.repository.todos.value.firstOrNull { it.id == todoId } ?: return@launch
                        if (rowAction == GlazeWidgetConstants.ROW_ACTION_TOGGLE) {
                            if (todo.type == TodoType.HABIT) {
                                container.repository.toggleHabitCheckInForDate(todo.id)
                            } else {
                                container.repository.toggleTodoCompleted(todo.id)
                            }
                            GlazeWidgetUpdater.updateAllWidgets(context)
                        } else {
                            val launch = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                if (todo.timerMode != TimerMode.NO_TIMER) {
                                    putExtra(ReminderReceiver.EXTRA_START_TODO_ID, todo.id)
                                } else {
                                    putExtra(GlazeWidgetConstants.EXTRA_OPEN_TODO_DETAIL_ID, todo.id)
                                }
                            }
                            context.startActivity(launch)
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
