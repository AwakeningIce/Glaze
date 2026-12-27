package com.snuff.glaze.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 今日专注概览与快捷启动 4×2 桌面小组件。 */
class FocusOverviewWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlazeWidgetUpdater.updateFocusWidgetsOnly(context)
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
                GlazeWidgetUpdater.updateFocusWidgetsOnly(context)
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
                        GlazeWidgetUpdater.updateFocusWidgetsOnly(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
