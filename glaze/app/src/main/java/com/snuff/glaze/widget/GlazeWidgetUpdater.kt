package com.snuff.glaze.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.R
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.reminder.ReminderReceiver
import com.snuff.glaze.timer.FocusForegroundService
import com.snuff.glaze.timer.TimerPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 桌面小组件统一渲染与刷新引擎（兼容冷启动兜底与按需零空跑）。 */
object GlazeWidgetUpdater {

    suspend fun updateAllWidgets(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val todoIds = manager.getAppWidgetIds(ComponentName(appContext, TodoListWidgetProvider::class.java))
        val focusIds = manager.getAppWidgetIds(ComponentName(appContext, FocusOverviewWidgetProvider::class.java))
        val countdownIds = manager.getAppWidgetIds(ComponentName(appContext, CountdownWidgetProvider::class.java))
        val starConstIds = manager.getAppWidgetIds(ComponentName(appContext, StarConstellationWidgetProvider::class.java))
        val starCountIds = manager.getAppWidgetIds(ComponentName(appContext, StarCountWidgetProvider::class.java))
        if (todoIds.isEmpty() && focusIds.isEmpty() && countdownIds.isEmpty() &&
            starConstIds.isEmpty() && starCountIds.isEmpty()
        ) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.repository.isLoaded.value) {
            runCatching { container.repository.reloadAll() }.getOrNull()
        }
        if (!container.guardStarRepository.isLoaded.value) {
            runCatching { container.guardStarRepository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())

        if (todoIds.isNotEmpty()) {
            updateTodoWidgets(appContext, manager, todoIds, settings)
        }
        if (focusIds.isNotEmpty()) {
            updateFocusWidgets(appContext, manager, focusIds, settings)
        }
        if (countdownIds.isNotEmpty()) {
            updateCountdownWidgets(appContext, manager, countdownIds, settings)
        }
        if (starConstIds.isNotEmpty()) {
            updateStarConstellationWidgets(appContext, manager, starConstIds, settings)
        }
        if (starCountIds.isNotEmpty()) {
            updateStarCountWidgets(appContext, manager, starCountIds, settings)
        }
    }

    suspend fun updateFocusWidgetsOnly(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val focusIds = manager.getAppWidgetIds(ComponentName(appContext, FocusOverviewWidgetProvider::class.java))
        if (focusIds.isEmpty()) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.repository.isLoaded.value) {
            runCatching { container.repository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
        updateFocusWidgets(appContext, manager, focusIds, settings)
    }

    suspend fun updateTodoWidgetsOnly(context: Context, targetIds: IntArray? = null) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = targetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(appContext, TodoListWidgetProvider::class.java))
        if (ids.isEmpty()) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.repository.isLoaded.value) {
            runCatching { container.repository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
        updateTodoWidgets(appContext, manager, ids, settings)
    }

    suspend fun updateCountdownWidgetsOnly(context: Context, targetIds: IntArray? = null) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = targetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(appContext, CountdownWidgetProvider::class.java))
        if (ids.isEmpty()) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.repository.isLoaded.value) {
            runCatching { container.repository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
        updateCountdownWidgets(appContext, manager, ids, settings)
    }

    /** 过滤并排序待办列表（支持全量待办或仅「今天 / 聚焦」清单）。 */
    fun filterDisplayTodos(
        todos: List<TodoItem>,
        habitCheckInsToday: Set<String>,
        today: LocalDate = LocalDate.now(),
        todayOnly: Boolean = false,
        todayCarryOver: Boolean = true,
    ): List<TodoItem> {
        val todayStr = today.toString()
        val visible = todos.filter { item ->
            val hiddenNextDay = item.hideNextDay && item.completed &&
                item.completedDate != null && item.completedDate < todayStr
            if (hiddenNextDay) return@filter false
            if (todayOnly) {
                item.type == TodoType.HABIT || item.isEffectiveInToday(todayStr, todayCarryOver)
            } else {
                true
            }
        }
        return if (todayOnly) {
            visible.sortedWith(
                compareBy<TodoItem> { item ->
                    val done = if (item.type == TodoType.HABIT) habitCheckInsToday.contains(item.id) else item.completed
                    if (done) 1 else 0
                }
                    .thenBy { item -> if (item.type == TodoType.HABIT) 1 else 0 }
                    .thenBy { item -> if (item.type == TodoType.HABIT) item.sortOrder else item.todaySortOrder }
                    .thenBy { item -> item.createdAt },
            )
        } else {
            visible.sortedWith(
                compareBy<TodoItem> { item ->
                    val done = if (item.type == TodoType.HABIT) habitCheckInsToday.contains(item.id) else item.completed
                    if (done) 1 else 0
                }
                    .thenByDescending { it.pinned }
                    .thenBy { it.sortOrder }
                    .thenBy { it.createdAt },
            )
        }
    }

    private fun updateTodoWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        settings: GlazeSettings,
    ) {
        val container = (context.applicationContext as GlazeApplication).container
        val palette = GlazeWidgetThemeHelper.resolvePalette(context, settings)
        val todayStr = LocalDate.now().toString()
        val checkInsToday = container.repository.habitCheckIns.value
            .asSequence()
            .filter { it.businessDate == todayStr }
            .map { it.todoId }
            .toSet()
        val displayTodos = filterDisplayTodos(
            todos = container.repository.todos.value,
            habitCheckInsToday = checkInsToday,
            todayOnly = settings.todoWidgetTodayOnly,
            todayCarryOver = settings.todayCarryOver,
        )
        val unfinishedCount = displayTodos.count { item ->
            if (item.type == TodoType.HABIT) !checkInsToday.contains(item.id) else !item.completed
        }

        val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val mutableFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val openAppPi = PendingIntent.getActivity(
            context,
            1101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            immutableFlags,
        )
        val quickAddPi = PendingIntent.getActivity(
            context,
            1102,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(GlazeWidgetConstants.EXTRA_QUICK_ADD_TODO, true)
            },
            immutableFlags,
        )
        val refreshPi = PendingIntent.getBroadcast(
            context,
            1103,
            Intent(context, TodoListWidgetProvider::class.java).apply {
                action = GlazeWidgetConstants.ACTION_REFRESH_ALL
            },
            immutableFlags,
        )
        val itemTemplatePi = PendingIntent.getBroadcast(
            context,
            1104,
            Intent(context, TodoListWidgetProvider::class.java).apply {
                action = GlazeWidgetConstants.ACTION_ITEM_CLICK
            },
            mutableFlags,
        )

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_todo_list)
            views.setInt(R.id.widget_todo_root, "setBackgroundResource", palette.bgDrawableRes)
            views.setTextViewText(R.id.widget_todo_title, if (settings.todoWidgetTodayOnly) "今日聚焦" else "今日待办")
            views.setTextColor(R.id.widget_todo_title, palette.titleColor)
            views.setTextColor(R.id.widget_todo_count, palette.accentColor)
            views.setInt(R.id.widget_todo_count, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setTextViewText(R.id.widget_todo_count, unfinishedCount.toString())
            views.setInt(R.id.widget_todo_icon, "setColorFilter", palette.accentColor)
            views.setInt(R.id.widget_todo_refresh, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setInt(R.id.widget_todo_refresh, "setColorFilter", palette.subtitleColor)
            views.setInt(R.id.widget_todo_add, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setInt(R.id.widget_todo_add, "setColorFilter", palette.accentColor)
            views.setTextViewText(
                R.id.widget_todo_empty_title,
                if (settings.todoWidgetTodayOnly) "今天还没有聚焦任务" else "今天暂无待办",
            )
            views.setTextViewText(
                R.id.widget_todo_empty_sub,
                if (settings.todoWidgetTodayOnly) "在「今天」页挑选或点右上角 + 新建" else "点右上角 + 快速新建一条待办",
            )
            views.setTextColor(R.id.widget_todo_empty_title, palette.subtitleColor)
            views.setTextColor(R.id.widget_todo_empty_sub, palette.mutedColor)

            views.setOnClickPendingIntent(R.id.widget_todo_header, openAppPi)
            views.setOnClickPendingIntent(R.id.widget_todo_refresh, refreshPi)
            views.setOnClickPendingIntent(R.id.widget_todo_add, quickAddPi)
            views.setOnClickPendingIntent(R.id.widget_todo_empty, quickAddPi)

            if (displayTodos.isEmpty()) {
                views.setViewVisibility(R.id.widget_todo_list_view, View.GONE)
                views.setViewVisibility(R.id.widget_todo_empty, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_todo_list_view, View.VISIBLE)
                views.setViewVisibility(R.id.widget_todo_empty, View.GONE)
                val serviceIntent = Intent(context, TodoWidgetRemoteViewsService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.widget_todo_list_view, serviceIntent)
                views.setEmptyView(R.id.widget_todo_list_view, R.id.widget_todo_empty)
                views.setPendingIntentTemplate(R.id.widget_todo_list_view, itemTemplatePi)
            }

            manager.updateAppWidget(widgetId, views)
        }
        if (displayTodos.isNotEmpty()) {
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_todo_list_view)
        }
    }

    private fun updateFocusWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        settings: GlazeSettings,
    ) {
        val container = (context.applicationContext as GlazeApplication).container
        val palette = GlazeWidgetThemeHelper.resolvePalette(context, settings)
        val todayStr = LocalDate.now().toString()
        val validSessions = container.repository.focusSessions.value.filter {
            it.businessDate == todayStr && it.status != FocusStatus.ABANDONED
        }
        val totalSeconds = validSessions.sumOf { it.durationSeconds }
        val totalMinutes = totalSeconds / 60
        val sessionCount = validSessions.size
        val goalMinutes = settings.widgetDailyGoalMinutes.coerceAtLeast(15)
        val ratio = (totalMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
        val percent = (ratio * 100f).toInt().coerceIn(0, 999)

        val durationLabel = when {
            totalMinutes >= 60 -> "${totalMinutes / 60}h ${totalMinutes % 60}m"
            totalMinutes > 0 -> "$totalMinutes 分钟"
            totalSeconds > 0 -> "不足 1 分"
            else -> "0 分钟"
        }

        val timerState = container.timerEngine.state.value
        val isFocusingNow = timerState.isActive && timerState.phase != TimerPhase.IDLE
        val checkInsToday = container.repository.habitCheckIns.value
            .asSequence()
            .filter { it.businessDate == todayStr }
            .map { it.todoId }
            .toSet()
        val candidateTodo = timerState.currentTodo
            ?: filterDisplayTodos(
                todos = container.repository.todos.value,
                habitCheckInsToday = checkInsToday,
                todayOnly = settings.todoWidgetTodayOnly,
                todayCarryOver = settings.todayCarryOver,
            ).firstOrNull { !it.completed && it.timerMode != TimerMode.NO_TIMER }
            ?: filterDisplayTodos(container.repository.todos.value, checkInsToday)
                .firstOrNull { !it.completed && it.timerMode != TimerMode.NO_TIMER }
            ?: container.repository.todos.value.firstOrNull { it.timerMode != TimerMode.NO_TIMER }

        val progressBarBitmap = GlazeWidgetThemeHelper.renderFocusProgressBar(
            ratio = ratio,
            accentColor = palette.accentColor,
            isDark = palette.isDark,
        )
        val ringBitmap = GlazeWidgetThemeHelper.renderFocusRing(
            ratio = ratio,
            accentColor = palette.accentColor,
            isDark = palette.isDark,
        )
        val pillBitmap = GlazeWidgetThemeHelper.renderAccentPill(
            accentColor = palette.accentColor,
        )

        val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openStatsPi = PendingIntent.getActivity(
            context,
            1201,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            immutableFlags,
        )
        val actionIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when {
                isFocusingNow -> putExtra(FocusForegroundService.EXTRA_OPEN_TIMER, true)
                candidateTodo != null -> putExtra(ReminderReceiver.EXTRA_START_TODO_ID, candidateTodo.id)
                else -> putExtra(GlazeWidgetConstants.EXTRA_QUICK_ADD_TODO, true)
            }
        }
        val actionPi = PendingIntent.getActivity(context, 1202, actionIntent, immutableFlags)

        ids.forEach { widgetId ->
            val options = manager.getAppWidgetOptions(widgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val compact = minWidthDp < 200

            val views = RemoteViews(context.packageName, R.layout.widget_focus_overview)
            views.setInt(R.id.widget_focus_root, "setBackgroundResource", palette.bgDrawableRes)
            views.setInt(R.id.widget_focus_icon, "setColorFilter", palette.accentColor)
            views.setTextColor(R.id.widget_focus_badge, if (isFocusingNow) palette.accentColor else palette.subtitleColor)
            views.setTextViewText(R.id.widget_focus_badge, if (isFocusingNow) "正在专注" else "今日专注")
            views.setTextColor(R.id.widget_focus_duration, palette.titleColor)
            views.setTextViewText(R.id.widget_focus_duration, durationLabel)
            views.setTextColor(R.id.widget_focus_sub, palette.mutedColor)
            views.setTextViewText(R.id.widget_focus_sub, "已完成 $sessionCount 次 · 目标 $goalMinutes 分")
            views.setImageViewBitmap(R.id.widget_focus_bar, progressBarBitmap)
            views.setTextColor(R.id.widget_focus_percent, palette.accentColor)
            views.setTextViewText(R.id.widget_focus_percent, "$percent%")

            views.setImageViewBitmap(R.id.widget_focus_ring, ringBitmap)
            views.setInt(R.id.widget_focus_ring_play, "setColorFilter", palette.accentColor)
            views.setImageViewBitmap(R.id.widget_focus_start_bg, pillBitmap)
            views.setTextColor(R.id.widget_focus_next_todo, palette.subtitleColor)
            views.setTextViewText(
                R.id.widget_focus_next_todo,
                candidateTodo?.title ?: "新建待办",
            )
            views.setTextViewText(
                R.id.widget_focus_start_text,
                when {
                    isFocusingNow -> "回到计时"
                    candidateTodo != null -> "开始专注"
                    else -> "立即新建"
                },
            )
            // 超窄尺寸时自动隐藏右栏，避免内容挤爆
            views.setViewVisibility(R.id.widget_focus_action_area, if (compact) View.GONE else View.VISIBLE)

            views.setOnClickPendingIntent(R.id.widget_focus_stats_area, openStatsPi)
            views.setOnClickPendingIntent(R.id.widget_focus_action_area, actionPi)
            views.setOnClickPendingIntent(R.id.widget_focus_start_btn, actionPi)

            manager.updateAppWidget(widgetId, views)
        }
    }

    /** 筛选最值得展示的倒数日（未完成 > 标记计时页显示 > 最近未来日期）。 */
    fun pickPrimaryCountdown(
        countdowns: List<FutureCountdown>,
        today: LocalDate = LocalDate.now(),
    ): Pair<FutureCountdown, Long>? {
        val active = countdowns.filter { !it.completed }
        if (active.isEmpty()) return null
        val parsed = active.mapNotNull { cd ->
            val date = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull() ?: return@mapNotNull null
            cd to ChronoUnit.DAYS.between(today, date)
        }
        if (parsed.isEmpty()) return null
        val upcoming = parsed.filter { it.second >= 0 }
        val chosen = if (upcoming.isNotEmpty()) {
            upcoming.sortedWith(
                compareByDescending<Pair<FutureCountdown, Long>> { it.first.showOnTimer }
                    .thenBy { it.second },
            ).first()
        } else {
            parsed.sortedByDescending { it.second }.first()
        }
        return chosen
    }

    private fun updateCountdownWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        settings: GlazeSettings,
    ) {
        val container = (context.applicationContext as GlazeApplication).container
        val palette = GlazeWidgetThemeHelper.resolvePalette(context, settings)
        val picked = pickPrimaryCountdown(container.repository.futureCountdowns.value)

        val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPi = PendingIntent.getActivity(
            context,
            1301,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(GlazeWidgetConstants.EXTRA_OPEN_COUNTDOWNS, true)
            },
            immutableFlags,
        )

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_countdown)
            views.setInt(R.id.widget_cd_root, "setBackgroundResource", palette.bgDrawableRes)
            views.setInt(R.id.widget_cd_badge, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setTextColor(R.id.widget_cd_badge, palette.accentColor)
            views.setInt(R.id.widget_cd_icon, "setColorFilter", palette.accentColor)
            views.setTextColor(R.id.widget_cd_days, palette.titleColor)
            views.setTextColor(R.id.widget_cd_unit, palette.mutedColor)
            views.setTextColor(R.id.widget_cd_title, palette.titleColor)
            views.setTextColor(R.id.widget_cd_date, palette.mutedColor)

            if (picked == null) {
                views.setTextViewText(R.id.widget_cd_badge, "倒数日")
                views.setTextViewText(R.id.widget_cd_days, "--")
                views.setViewVisibility(R.id.widget_cd_unit, View.GONE)
                views.setTextViewText(R.id.widget_cd_title, "添加重要日子")
                views.setTextViewText(R.id.widget_cd_date, "点此前往创建")
            } else {
                val (cd, days) = picked
                val badge = when {
                    days > 0L -> "还有"
                    days == 0L -> "就是今天"
                    else -> "已过"
                }
                val absDays = kotlin.math.abs(days)
                views.setTextViewText(R.id.widget_cd_badge, badge)
                views.setTextViewText(R.id.widget_cd_days, absDays.toString())
                views.setViewVisibility(R.id.widget_cd_unit, View.VISIBLE)
                views.setTextViewText(R.id.widget_cd_title, cd.title)
                views.setTextViewText(R.id.widget_cd_date, cd.targetDate)
            }

            views.setOnClickPendingIntent(R.id.widget_cd_root, openPi)
            manager.updateAppWidget(widgetId, views)
        }
    }

    suspend fun updateStarConstellationWidgetsOnly(
        context: Context,
        targetIds: IntArray? = null,
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = targetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(appContext, StarConstellationWidgetProvider::class.java))
        if (ids.isEmpty()) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.guardStarRepository.isLoaded.value) {
            runCatching { container.guardStarRepository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
        updateStarConstellationWidgets(appContext, manager, ids, settings)
    }

    suspend fun updateStarCountWidgetsOnly(
        context: Context,
        targetIds: IntArray? = null,
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = targetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(appContext, StarCountWidgetProvider::class.java))
        if (ids.isEmpty()) return@withContext

        val container = (appContext as GlazeApplication).container
        if (!container.guardStarRepository.isLoaded.value) {
            runCatching { container.guardStarRepository.reloadAll() }.getOrNull()
        }
        val settings = runCatching { container.preferences.settingsFlow.first() }.getOrDefault(GlazeSettings())
        updateStarCountWidgets(appContext, manager, ids, settings)
    }

    private fun updateStarConstellationWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        settings: GlazeSettings,
    ) {
        val container = (context.applicationContext as GlazeApplication).container
        val palette = GlazeWidgetThemeHelper.resolvePalette(context, settings)
        val total = container.guardStarRepository.starRecords.value.size
        val constIdx = StarConstellationCatalog.constellationIndexForOrdinal(total + 1)
        val constName = StarConstellationCatalog.nameAt(constIdx)
        val lit = total % StarConstellationCatalog.STARS_PER_CONSTELLATION
        val completed = total / StarConstellationCatalog.STARS_PER_CONSTELLATION
        val ratio = lit.toFloat() / StarConstellationCatalog.STARS_PER_CONSTELLATION

        val art = GlazeWidgetThemeHelper.renderConstellationBitmap(
            litCount = if (lit == 0 && total > 0) StarConstellationCatalog.STARS_PER_CONSTELLATION else lit,
            accentColor = palette.accentColor,
            isDark = palette.isDark,
        )
        val bar = GlazeWidgetThemeHelper.renderFocusProgressBar(
            ratio = ratio,
            accentColor = palette.accentColor,
            isDark = palette.isDark,
        )
        val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openStarPi = PendingIntent.getActivity(
            context,
            1401,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(GlazeWidgetConstants.EXTRA_OPEN_STAR_TAB, true)
            },
            immutableFlags,
        )

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_star_constellation)
            views.setInt(R.id.widget_star_const_root, "setBackgroundResource", palette.bgDrawableRes)
            views.setInt(R.id.widget_star_const_badge, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setTextColor(R.id.widget_star_const_badge, palette.accentColor)
            views.setTextColor(R.id.widget_star_const_name, palette.titleColor)
            views.setTextViewText(R.id.widget_star_const_name, constName)
            views.setTextColor(R.id.widget_star_const_sub, palette.subtitleColor)
            views.setTextViewText(
                R.id.widget_star_const_sub,
                "已点亮 $lit/${StarConstellationCatalog.STARS_PER_CONSTELLATION} · 完成 $completed/88 座",
            )
            views.setImageViewBitmap(R.id.widget_star_const_bar, bar)
            views.setImageViewBitmap(R.id.widget_star_const_art, art)
            views.setOnClickPendingIntent(R.id.widget_star_const_root, openStarPi)
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun updateStarCountWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        settings: GlazeSettings,
    ) {
        val container = (context.applicationContext as GlazeApplication).container
        val palette = GlazeWidgetThemeHelper.resolvePalette(context, settings)
        val records = container.guardStarRepository.starRecords.value
        val total = records.size
        val gems = records.mapNotNull { it.rareGemType }.toSet().size
        val streak = container.guardStarRepository.milestoneState.value.currentStreakDays

        val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openStarPi = PendingIntent.getActivity(
            context,
            1402,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(GlazeWidgetConstants.EXTRA_OPEN_STAR_TAB, true)
            },
            immutableFlags,
        )

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_star_count)
            views.setInt(R.id.widget_star_count_root, "setBackgroundResource", palette.bgDrawableRes)
            views.setInt(R.id.widget_star_count_badge, "setBackgroundResource", palette.pillBgDrawableRes)
            views.setTextColor(R.id.widget_star_count_badge, palette.accentColor)
            views.setTextColor(R.id.widget_star_count_value, palette.titleColor)
            views.setTextViewText(R.id.widget_star_count_value, total.toString())
            views.setTextColor(R.id.widget_star_count_unit, palette.subtitleColor)
            views.setTextColor(R.id.widget_star_count_streak, palette.mutedColor)
            views.setTextViewText(R.id.widget_star_count_streak, "连胜 $streak 天 · 宝石 $gems/5")
            views.setOnClickPendingIntent(R.id.widget_star_count_root, openStarPi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
