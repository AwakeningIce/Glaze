package com.snuff.glaze.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 收集星星总数 2×2 桌面小组件。 */
class StarCountWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlazeWidgetUpdater.updateStarCountWidgetsOnly(context, appWidgetIds)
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
                GlazeWidgetUpdater.updateStarCountWidgetsOnly(context, intArrayOf(appWidgetId))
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
                        GlazeWidgetUpdater.updateStarCountWidgetsOnly(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
