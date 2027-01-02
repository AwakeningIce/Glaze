package com.snuff.glaze

import android.content.Context
import com.snuff.glaze.audio.GlazeAudioManager
import com.snuff.glaze.data.backup.GlazeBackupManager
import com.snuff.glaze.data.db.GlazeDatabaseHelper
import com.snuff.glaze.data.model.StarSourceType
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.data.repository.GuardStarRepository
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.timer.FocusTimerEngine
import com.snuff.glaze.widget.GlazeWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 轻量级依赖容器（无 Hilt/KAPT，适配 AGP 9 + Kotlin 2.5）。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val databaseHelper = GlazeDatabaseHelper(appContext)
    val repository = GlazeRepository(databaseHelper)
    val guardStarRepository = GuardStarRepository(databaseHelper)
    val preferences = GlazePreferences(appContext)
    val audioManager by lazy(LazyThreadSafetyMode.NONE) { GlazeAudioManager(appContext) }
    val backupManager by lazy(LazyThreadSafetyMode.NONE) {
        GlazeBackupManager(appContext, repository, guardStarRepository, preferences)
    }
    val cloudSyncManager by lazy(LazyThreadSafetyMode.NONE) {
        CloudSyncManager(appContext, repository, guardStarRepository, backupManager, preferences)
    }
    val timerEngine by lazy(LazyThreadSafetyMode.NONE) {
        FocusTimerEngine(appContext, repository, audioManager).also { engine ->
            engine.onFocusCompletedStarHook = { title, durationSec ->
                preloadScope.launch {
                    val mins = (durationSec / 60).coerceAtLeast(1)
                    runCatching {
                        guardStarRepository.awardStar(
                            sourceType = StarSourceType.FOCUS,
                            sourceLabel = "$title · ${mins}分钟",
                        )
                    }.getOrNull()
                }
            }
        }
    }

    init {
        repository.onTodoCompletedStarHook = { title ->
            preloadScope.launch {
                val s = preferences.cachedSettings.value ?: runCatching { preferences.warmUp() }.getOrNull()
                if (s?.starEarnFromTodoHabit != false) {
                    runCatching {
                        guardStarRepository.awardStar(
                            sourceType = StarSourceType.TODO,
                            sourceLabel = title,
                            allowTodoHabit = true,
                            dailyTodoLimit = s?.starDailyTodoLimit ?: 5,
                        )
                    }.getOrNull()
                }
            }
        }
        repository.onHabitCheckInStarHook = { todoId ->
            preloadScope.launch {
                val s = preferences.cachedSettings.value ?: runCatching { preferences.warmUp() }.getOrNull()
                if (s?.starEarnFromTodoHabit != false) {
                    val title = repository.todos.value.firstOrNull { it.id == todoId }?.title ?: "习惯打卡"
                    runCatching {
                        guardStarRepository.awardStar(
                            sourceType = StarSourceType.HABIT,
                            sourceLabel = title,
                            allowTodoHabit = true,
                            dailyTodoLimit = s?.starDailyTodoLimit ?: 5,
                        )
                    }.getOrNull()
                }
            }
        }
    }

    /** 在 Application 创建时优先并发预热 DataStore 与 SQLite；云同步延后避免抢占首帧 CPU/Keystore。 */
    fun preloadAsync() {
        preloadScope.launch {
            runCatching { preferences.warmUp() }.getOrNull()
        }
        preloadScope.launch {
            runCatching { repository.reloadAll() }.getOrNull()
        }
        preloadScope.launch {
            runCatching { guardStarRepository.reloadAll() }.getOrNull()
        }
        preloadScope.launch {
            delay(650L)
            runCatching { cloudSyncManager.ensureLoaded() }.getOrNull()
        }
        observeWidgetUpdates()
    }

    /** 监听业务数据、外观偏好与计时阶段变化，按需静默刷新桌面小组件（无实例时零渲染）。 */
    @OptIn(FlowPreview::class)
    private fun observeWidgetUpdates() {
        preloadScope.launch {
            repository.dataChangeTick
                .drop(1)
                .debounce(250L)
                .collect {
                    runCatching { GlazeWidgetUpdater.updateAllWidgets(appContext) }.getOrNull()
                }
        }
        preloadScope.launch {
            guardStarRepository.dataChangeTick
                .drop(1)
                .debounce(300L)
                .collect {
                    runCatching {
                        GlazeWidgetUpdater.updateStarConstellationWidgetsOnly(appContext)
                        GlazeWidgetUpdater.updateStarCountWidgetsOnly(appContext)
                    }.getOrNull()
                }
        }
        preloadScope.launch {
            preferences.settingsFlow
                .map { s ->
                    listOf(
                        s.themeMode,
                        s.accentPresetId,
                        s.customAccentArgb,
                        s.widgetTransparency,
                        s.widgetDailyGoalMinutes,
                        s.todoWidgetTodayOnly,
                        s.todayCarryOver,
                    )
                }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    runCatching { GlazeWidgetUpdater.updateAllWidgets(appContext) }.getOrNull()
                }
        }
        preloadScope.launch {
            timerEngine.state
                .map { Triple(it.phase, it.currentTodo?.id, it.isActive) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    runCatching { GlazeWidgetUpdater.updateFocusWidgetsOnly(appContext) }.getOrNull()
                }
        }
    }
}
