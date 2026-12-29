package com.snuff.glaze.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.R
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.prefs.GlazeSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/** 今日待办小组件列表数据工厂（运行于主进程，避免 DataStore 多进程冲突）。 */
class TodoWidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TodoWidgetRemoteViewsFactory(applicationContext)
}

private class TodoWidgetRemoteViewsFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TodoItem> = emptyList()
    private var habitCheckedToday: Set<String> = emptySet()
    private var palette: WidgetVisualPalette? = null
    private var checkedCircleBitmap: Bitmap? = null

    override fun onCreate() {
        loadData()
    }

    override fun onDataSetChanged() {
        loadData()
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_todo_row)
        val p = palette ?: GlazeWidgetThemeHelper.resolvePalette(context, GlazeSettings())
        val isDone = if (item.type == TodoType.HABIT) {
            habitCheckedToday.contains(item.id)
        } else {
            item.completed
        }

        val views = RemoteViews(context.packageName, R.layout.widget_todo_row)
        views.setInt(R.id.widget_row_root, "setBackgroundResource", p.itemBgDrawableRes)
        views.setTextViewText(R.id.widget_row_title, item.title)
        views.setTextColor(R.id.widget_row_title, if (isDone) p.mutedColor else p.titleColor)
        views.setInt(
            R.id.widget_row_title,
            "setPaintFlags",
            if (isDone) Paint.ANTI_ALIAS_FLAG or Paint.STRIKE_THRU_TEXT_FLAG else Paint.ANTI_ALIAS_FLAG,
        )

        // 勾选状态图标（已完成用主题色圆底白勾 Bitmap，避免 setColorFilter 盖住白勾）
        if (isDone) {
            val checkedBmp = checkedCircleBitmap
                ?: GlazeWidgetThemeHelper.renderCheckedCircle(accentColor = p.accentColor).also {
                    checkedCircleBitmap = it
                }
            views.setImageViewBitmap(R.id.widget_row_check, checkedBmp)
            views.setInt(R.id.widget_row_check, "setColorFilter", 0)
        } else {
            views.setImageViewResource(R.id.widget_row_check, R.drawable.ic_widget_check_off)
            views.setInt(R.id.widget_row_check, "setColorFilter", p.mutedColor)
        }

        // 右侧轻量元数据
        val meta = when {
            item.type == TodoType.HABIT -> "习惯"
            item.type == TodoType.GOAL -> "目标"
            item.timerMode == TimerMode.COUNTDOWN -> "${item.durationMinutes}分"
            item.timerMode == TimerMode.COUNTUP -> "正计"
            else -> ""
        }
        if (meta.isEmpty()) {
            views.setViewVisibility(R.id.widget_row_meta, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_row_meta, View.VISIBLE)
            views.setTextViewText(R.id.widget_row_meta, meta)
            views.setTextColor(R.id.widget_row_meta, p.mutedColor)
        }

        // 快捷专注按钮（仅支持计时的未完成项显示）
        val showPlay = !isDone && item.timerMode != TimerMode.NO_TIMER
        views.setViewVisibility(R.id.widget_row_play, if (showPlay) View.VISIBLE else View.GONE)
        if (showPlay) {
            views.setInt(R.id.widget_row_play, "setColorFilter", p.accentColor)
        }

        // 行内点击区分：左侧圆圈直接勾选完成 / 右侧内容启动专注或打开详情
        val toggleFill = Intent().apply {
            putExtra(GlazeWidgetConstants.EXTRA_TODO_ID, item.id)
            putExtra(GlazeWidgetConstants.EXTRA_ROW_ACTION, GlazeWidgetConstants.ROW_ACTION_TOGGLE)
        }
        val openFill = Intent().apply {
            putExtra(GlazeWidgetConstants.EXTRA_TODO_ID, item.id)
            putExtra(GlazeWidgetConstants.EXTRA_ROW_ACTION, GlazeWidgetConstants.ROW_ACTION_OPEN)
        }
        views.setOnClickFillInIntent(R.id.widget_row_check, toggleFill)
        views.setOnClickFillInIntent(R.id.widget_row_content, openFill)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun loadData() {
        val container = (context.applicationContext as GlazeApplication).container
        runBlocking {
            if (!container.repository.isLoaded.value) {
                runCatching { container.repository.reloadAll() }.getOrNull()
            }
            val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
            val resolved = GlazeWidgetThemeHelper.resolvePalette(context, settings)
            palette = resolved
            checkedCircleBitmap = GlazeWidgetThemeHelper.renderCheckedCircle(accentColor = resolved.accentColor)
            val todayStr = LocalDate.now().toString()
            habitCheckedToday = container.repository.habitCheckIns.value
                .asSequence()
                .filter { it.businessDate == todayStr }
                .map { it.todoId }
                .toSet()
            items = GlazeWidgetUpdater.filterDisplayTodos(
                todos = container.repository.todos.value,
                habitCheckInsToday = habitCheckedToday,
                todayOnly = settings.todoWidgetTodayOnly,
                todayCarryOver = settings.todayCarryOver,
            )
        }
    }
}
