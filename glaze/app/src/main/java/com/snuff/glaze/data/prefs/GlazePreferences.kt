package com.snuff.glaze.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.AudioPlayMode
import com.snuff.glaze.data.model.ClockColorModule
import com.snuff.glaze.data.model.ClockDiyConfig
import com.snuff.glaze.data.model.ClockFontModule
import com.snuff.glaze.data.model.ClockFrameModule
import com.snuff.glaze.data.model.ClockLayoutModule
import com.snuff.glaze.data.model.ClockProgressModule
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.data.model.StatsModuleId
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.model.TimerGestureAction
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.model.TodoDefaultSegment
import com.snuff.glaze.data.model.TodoGestureMode
import com.snuff.glaze.data.model.TodoSwipeAction
import com.snuff.glaze.data.model.WidgetTransparencyStyle
import com.snuff.glaze.sync.PreferenceSyncPayload
import com.snuff.glaze.sync.toDeviceSnapshot
import com.snuff.glaze.sync.toSharedSnapshot
import com.snuff.glaze.update.AppUpdater
import com.snuff.glaze.update.UpdateChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.Serializable

private val Context.glazeDataStore: DataStore<Preferences> by preferencesDataStore(name = "glaze_prefs")

@Serializable
enum class TimerBgMode(val label: String) {
    DYNAMIC("动态流光"),
    SOLID("纯色"),
    PHOTO("相册图片"),
    STARRY_TRAIL("3D 星空星轨"),
}

@Immutable
data class GlazeSettings(
    // 外观与材质
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val materialLevel: AppMaterialLevel = AppMaterialLevel.SOFT,
    /** 0 = Nexio 默认蓝，1..6 = 柔和预设，-1 = 自定义取色 */
    val accentPresetId: Int = 0,
    val customAccentArgb: Long = 0xFF3482FF,
    val useDynamicBg: Boolean = false,
    // 待办列表行为
    val defaultHideNextDay: Boolean = false,
    val fixedSortOrder: Boolean = false,
    val hideStrikethrough: Boolean = false,
    val rememberCollectionExpand: Boolean = true,
    // M2 计时与沉浸设置
    val defaultFocusMinutes: Int = 25,
    val defaultShortBreakMinutes: Int = 5,
    val defaultLongBreakMinutes: Int = 15,
    val clockStyle: ClockStyle = ClockStyle.MODERN,
    val clockDiy: ClockDiyConfig = ClockDiyConfig(),
    val flipClockFreqSeconds: Int = 1,
    val autoContinueCountUp: Boolean = false,
    val pauseLimitMinutes: Int = 10, // 0 表示不限制
    val keepScreenOn: Boolean = true,
    val autoImmerseEnabled: Boolean = false,
    val oledShiftEnabled: Boolean = true,
    val midnightMode: Boolean = false,
    val showMottoOnTimer: Boolean = true,
    val timerBgMode: TimerBgMode = TimerBgMode.DYNAMIC,
    val timerBgPhotoUri: String = "",
    // M2 白噪音与提示音
    val selectedBgmKey: String = "none",
    val customBgmUri: String = "",
    val bgmVolume: Float = 0.6f,
    val selectedRingKey: String = "ring_complete",
    val customRingUri: String = "",
    val vibrateOnFinish: Boolean = true,
    // M3 作息分界线（当天分钟数）与统计偏好
    val wakeUpThresholdMinutes: Int = 8 * 60, // 08:00
    val sleepThresholdMinutes: Int = 23 * 60 + 30, // 23:30
    val statsTrendRangeDays: Int = 7, // 7 或 30
    val statsTrendCurved: Boolean = true,
    val statsUnitHours: Boolean = false, // false=分钟, true=小时
    val hasCompletedOnboarding: Boolean = false,
    // 应用内更新渠道（默认 Gitee，国内直连稳定）
    val updateChannel: UpdateChannel = UpdateChannel.GITEE,
    val giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
    // 桌面小组件设置
    val widgetTransparency: WidgetTransparencyStyle = WidgetTransparencyStyle.GLASS,
    val widgetDailyGoalMinutes: Int = 120,
    // 宽屏与平板侧边导航栏默认收起为图标轨
    val tabletNavDefaultCollapsed: Boolean = false,
    // V3-M1 待办快捷手势偏好
    val todoGestureMode: TodoGestureMode = TodoGestureMode.SWIPE,
    val todoLeftSwipeAction: TodoSwipeAction = TodoSwipeAction.ACTION_MENU,
    val todoRightSwipeAction: TodoSwipeAction = TodoSwipeAction.NONE,
    // V4-M3 今天 / 聚焦偏好
    val defaultTodoSegment: TodoDefaultSegment = TodoDefaultSegment.TODAY,
    val todayCarryOver: Boolean = true,
    val todoWidgetTodayOnly: Boolean = false,
    // V3-M2 4 维度界面与交互自定义
    val mainTabOrder: List<GlazeMainTab> = GlazeMainTab.entries,
    val hiddenMainTabs: Set<GlazeMainTab> = emptySet(),
    val startupTab: GlazeMainTab = GlazeMainTab.TODO,
    val statsModuleOrder: List<StatsModuleId> = StatsModuleId.entries,
    val hiddenStatsModules: Set<StatsModuleId> = emptySet(),
    val todoCardDensity: TodoCardDensity = TodoCardDensity.STANDARD,
    val todoCardShowNote: Boolean = true,
    val todoCardShowTags: Boolean = true,
    val todoCardShowSubtasks: Boolean = true,
    val todoCardShowQuickActions: Boolean = true,
    val timerShowSubtasksBtn: Boolean = true,
    val timerShowClockStyleBtn: Boolean = true,
    val timerShowBgmBtn: Boolean = true,
    val timerShowOrientationBtn: Boolean = true,
    val timerShowFloatingBtn: Boolean = true,
    val timerSingleTapAction: TimerGestureAction = TimerGestureAction.NONE,
    val timerDoubleTapAction: TimerGestureAction = TimerGestureAction.TOGGLE_PAUSE,
    // V5 守护与专注星空偏好
    val guardGlobalEnabled: Boolean = true,
    val guardDelaySeconds: Int = 5,
    val guardDeleteCooldownSeconds: Int = 10,
    val guardExtraGrantMinutes: Int = 10,
    val starEarnFromTodoHabit: Boolean = true,
    val starDailyTodoLimit: Int = 5,
    val starQualityLevel: StarQualityLevel = StarQualityLevel.ULTRA,
    val starSyncRealLocation: Boolean = false,
    val activeCompanionId: String = "cat",
    val showCompanionOnStar: Boolean = true,
    // V5-M2 专注期屏蔽联动与音频频谱
    val focusAutoShieldLimited: Boolean = true,
    val focusExtraShieldPackages: Set<String> = emptySet(),
    val bgmPlayMode: AudioPlayMode = AudioPlayMode.REPEAT_ONE,
    val showFocusSpectrum: Boolean = true,
) {
    /** 规范化后的可见主导航 Tab（TODO 与 ME 强制始终保留）。 */
    val visibleMainTabs: List<GlazeMainTab>
        get() {
            val normalizedOrder = normalizeMainTabOrder(mainTabOrder)
            val effectiveHidden = hiddenMainTabs.filterNot { it.required }.toSet()
            return normalizedOrder.filterNot { it in effectiveHidden }.ifEmpty {
                listOf(GlazeMainTab.TODO, GlazeMainTab.ME)
            }
        }

    /** 有效冷启动 Tab（若原定启动页被隐藏则自动回退到首个可见页）。 */
    val effectiveStartupTab: GlazeMainTab
        get() = if (startupTab in visibleMainTabs) startupTab else visibleMainTabs.first()

    /** 规范化后的可见统计模块列表。 */
    val visibleStatsModules: List<StatsModuleId>
        get() = normalizeStatsModuleOrder(statsModuleOrder).filterNot { it in hiddenStatsModules }
}

private fun normalizeMainTabOrder(raw: List<GlazeMainTab>): List<GlazeMainTab> {
    val result = raw.distinct().toMutableList()
    // 兼容旧版 4 Tab：缺失 GUARD / STAR 时按默认顺序插入到 TODO 之后、STATS 之前
    if (GlazeMainTab.GUARD !in result) {
        val insertAt = result.indexOf(GlazeMainTab.STATS).takeIf { it >= 0 }
            ?: (result.indexOf(GlazeMainTab.TODO).takeIf { it >= 0 }?.plus(1) ?: 0)
        result.add(insertAt, GlazeMainTab.GUARD)
    }
    if (GlazeMainTab.STAR !in result) {
        val insertAt = result.indexOf(GlazeMainTab.GUARD).takeIf { it >= 0 }?.plus(1)
            ?: (result.indexOf(GlazeMainTab.STATS).takeIf { it >= 0 } ?: result.size)
        result.add(insertAt, GlazeMainTab.STAR)
    }
    GlazeMainTab.entries.forEach { if (it !in result) result.add(it) }
    return result
}

private fun normalizeStatsModuleOrder(raw: List<StatsModuleId>): List<StatsModuleId> {
    val result = raw.distinct().toMutableList()
    StatsModuleId.entries.forEach { if (it !in result) result.add(it) }
    return result
}

private inline fun <reified T : Enum<T>> decodeEnumList(raw: String?): List<T> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(',')
        .mapNotNull { token ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) null
            else runCatching { enumValueOf<T>(trimmed) }.getOrNull()
        }
        .distinct()
}

private fun <T : Enum<T>> encodeEnumList(items: Collection<T>): String =
    items.joinToString(",") { it.name }

class GlazePreferences(private val context: Context) {

    private val _cachedSettings = MutableStateFlow<GlazeSettings?>(null)
    /** 内存预热后的最新设置快照，供首帧直接命中避免二次闪屏与重组。 */
    val cachedSettings: StateFlow<GlazeSettings?> = _cachedSettings.asStateFlow()

    suspend fun warmUp(): GlazeSettings {
        val loaded = settingsFlow.first()
        _cachedSettings.value = loaded
        return loaded
    }

    val settingsFlow: Flow<GlazeSettings> = context.glazeDataStore.data.map { p ->
        GlazeSettings(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            materialLevel = p[Keys.MATERIAL_LEVEL]?.let {
                runCatching { AppMaterialLevel.valueOf(it) }.getOrNull()
            } ?: AppMaterialLevel.SOFT,
            accentPresetId = p[Keys.ACCENT_PRESET_ID] ?: 0,
            customAccentArgb = p[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFF3482FF,
            useDynamicBg = false,
            defaultHideNextDay = p[Keys.DEFAULT_HIDE_NEXT_DAY] ?: false,
            fixedSortOrder = p[Keys.FIXED_SORT_ORDER] ?: false,
            hideStrikethrough = p[Keys.HIDE_STRIKETHROUGH] ?: false,
            rememberCollectionExpand = p[Keys.REMEMBER_COLLECTION_EXPAND] ?: true,
            defaultFocusMinutes = p[Keys.DEFAULT_FOCUS_MIN] ?: 25,
            defaultShortBreakMinutes = p[Keys.DEFAULT_SHORT_BREAK_MIN] ?: 5,
            defaultLongBreakMinutes = p[Keys.DEFAULT_LONG_BREAK_MIN] ?: 15,
            clockStyle = p[Keys.CLOCK_STYLE]?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
                ?: ClockStyle.MODERN,
            clockDiy = ClockDiyConfig(
                frame = p[Keys.CLOCK_DIY_FRAME]?.let { runCatching { ClockFrameModule.valueOf(it) }.getOrNull() }
                    ?: ClockFrameModule.GLASS_CIRCLE,
                layout = p[Keys.CLOCK_DIY_LAYOUT]?.let { runCatching { ClockLayoutModule.valueOf(it) }.getOrNull() }
                    ?: ClockLayoutModule.INLINE,
                progress = p[Keys.CLOCK_DIY_PROGRESS]?.let { runCatching { ClockProgressModule.valueOf(it) }.getOrNull() }
                    ?: ClockProgressModule.HALO_RING,
                font = p[Keys.CLOCK_DIY_FONT]?.let { runCatching { ClockFontModule.valueOf(it) }.getOrNull() }
                    ?: ClockFontModule.MONO_TECH,
                color = p[Keys.CLOCK_DIY_COLOR]?.let { runCatching { ClockColorModule.valueOf(it) }.getOrNull() }
                    ?: ClockColorModule.AUTO_INK,
                scale = (p[Keys.CLOCK_DIY_SCALE] ?: 1.0f).coerceIn(0.85f, 1.20f),
                showPercent = p[Keys.CLOCK_DIY_SHOW_PERCENT] ?: true,
                colonPulse = p[Keys.CLOCK_DIY_COLON_PULSE] ?: true,
            ),
            flipClockFreqSeconds = p[Keys.FLIP_CLOCK_FREQ_SEC] ?: 1,
            autoContinueCountUp = p[Keys.AUTO_CONTINUE_COUNT_UP] ?: false,
            pauseLimitMinutes = p[Keys.PAUSE_LIMIT_MIN] ?: 10,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: true,
            autoImmerseEnabled = p[Keys.AUTO_IMMERSE] ?: false,
            oledShiftEnabled = p[Keys.OLED_SHIFT] ?: true,
            midnightMode = p[Keys.MIDNIGHT_MODE] ?: false,
            showMottoOnTimer = p[Keys.SHOW_MOTTO_ON_TIMER] ?: true,
            timerBgMode = p[Keys.TIMER_BG_MODE]?.let { runCatching { TimerBgMode.valueOf(it) }.getOrNull() }
                ?: TimerBgMode.DYNAMIC,
            timerBgPhotoUri = p[Keys.TIMER_BG_PHOTO_URI] ?: "",
            selectedBgmKey = p[Keys.SELECTED_BGM_KEY] ?: "none",
            customBgmUri = p[Keys.CUSTOM_BGM_URI] ?: "",
            bgmVolume = p[Keys.BGM_VOLUME] ?: 0.6f,
            selectedRingKey = p[Keys.SELECTED_RING_KEY] ?: "ring_complete",
            customRingUri = p[Keys.CUSTOM_RING_URI] ?: "",
            vibrateOnFinish = p[Keys.VIBRATE_ON_FINISH] ?: true,
            wakeUpThresholdMinutes = p[Keys.WAKE_THRESHOLD_MIN] ?: (8 * 60),
            sleepThresholdMinutes = p[Keys.SLEEP_THRESHOLD_MIN] ?: (23 * 60 + 30),
            statsTrendRangeDays = (p[Keys.STATS_TREND_RANGE_DAYS] ?: 7).let { if (it == 30) 30 else 7 },
            statsTrendCurved = p[Keys.STATS_TREND_CURVED] ?: true,
            statsUnitHours = p[Keys.STATS_UNIT_HOURS] ?: false,
            hasCompletedOnboarding = p[Keys.ONBOARDING_COMPLETED] ?: false,
            updateChannel = p[Keys.UPDATE_CHANNEL]?.let {
                runCatching { UpdateChannel.valueOf(it) }.getOrNull()
            } ?: UpdateChannel.GITEE,
            giteeReleaseRepo = p[Keys.GITEE_RELEASE_REPO]?.ifBlank { AppUpdater.DEFAULT_GITEE_REPO }
                ?: AppUpdater.DEFAULT_GITEE_REPO,
            widgetTransparency = p[Keys.WIDGET_TRANSPARENCY]?.let {
                runCatching { WidgetTransparencyStyle.valueOf(it) }.getOrNull()
            } ?: WidgetTransparencyStyle.GLASS,
            widgetDailyGoalMinutes = (p[Keys.WIDGET_DAILY_GOAL_MIN] ?: 120).coerceIn(15, 600),
            tabletNavDefaultCollapsed = p[Keys.TABLET_NAV_DEFAULT_COLLAPSED] ?: false,
            todoGestureMode = p[Keys.TODO_GESTURE_MODE]?.let {
                runCatching { TodoGestureMode.valueOf(it) }.getOrNull()
            } ?: TodoGestureMode.SWIPE,
            todoLeftSwipeAction = p[Keys.TODO_LEFT_SWIPE_ACTION]?.let {
                runCatching { TodoSwipeAction.valueOf(it) }.getOrNull()
            } ?: TodoSwipeAction.ACTION_MENU,
            todoRightSwipeAction = p[Keys.TODO_RIGHT_SWIPE_ACTION]?.let {
                runCatching { TodoSwipeAction.valueOf(it) }.getOrNull()
            } ?: TodoSwipeAction.NONE,
            defaultTodoSegment = p[Keys.DEFAULT_TODO_SEGMENT]?.let {
                runCatching { TodoDefaultSegment.valueOf(it) }.getOrNull()
            } ?: TodoDefaultSegment.TODAY,
            todayCarryOver = p[Keys.TODAY_CARRY_OVER] ?: true,
            todoWidgetTodayOnly = p[Keys.TODO_WIDGET_TODAY_ONLY] ?: false,
            mainTabOrder = normalizeMainTabOrder(decodeEnumList(p[Keys.MAIN_TAB_ORDER])),
            hiddenMainTabs = decodeEnumList<GlazeMainTab>(p[Keys.HIDDEN_MAIN_TABS])
                .filterNot { it.required }
                .toSet(),
            startupTab = p[Keys.STARTUP_TAB]?.let {
                runCatching { GlazeMainTab.valueOf(it) }.getOrNull()
            } ?: GlazeMainTab.TODO,
            statsModuleOrder = normalizeStatsModuleOrder(decodeEnumList(p[Keys.STATS_MODULE_ORDER])),
            hiddenStatsModules = decodeEnumList<StatsModuleId>(p[Keys.HIDDEN_STATS_MODULES]).toSet(),
            todoCardDensity = p[Keys.TODO_CARD_DENSITY]?.let {
                runCatching { TodoCardDensity.valueOf(it) }.getOrNull()
            } ?: TodoCardDensity.STANDARD,
            todoCardShowNote = p[Keys.TODO_CARD_SHOW_NOTE] ?: true,
            todoCardShowTags = p[Keys.TODO_CARD_SHOW_TAGS] ?: true,
            todoCardShowSubtasks = p[Keys.TODO_CARD_SHOW_SUBTASKS] ?: true,
            todoCardShowQuickActions = p[Keys.TODO_CARD_SHOW_QUICK_ACTIONS] ?: true,
            timerShowSubtasksBtn = p[Keys.TIMER_SHOW_SUBTASKS_BTN] ?: true,
            timerShowClockStyleBtn = p[Keys.TIMER_SHOW_CLOCK_STYLE_BTN] ?: true,
            timerShowBgmBtn = p[Keys.TIMER_SHOW_BGM_BTN] ?: true,
            timerShowOrientationBtn = p[Keys.TIMER_SHOW_ORIENTATION_BTN] ?: true,
            timerShowFloatingBtn = p[Keys.TIMER_SHOW_FLOATING_BTN] ?: true,
            timerSingleTapAction = p[Keys.TIMER_SINGLE_TAP_ACTION]?.let {
                runCatching { TimerGestureAction.valueOf(it) }.getOrNull()
            } ?: TimerGestureAction.NONE,
            timerDoubleTapAction = p[Keys.TIMER_DOUBLE_TAP_ACTION]?.let {
                runCatching { TimerGestureAction.valueOf(it) }.getOrNull()
            } ?: TimerGestureAction.TOGGLE_PAUSE,
            guardGlobalEnabled = p[Keys.GUARD_GLOBAL_ENABLED] ?: true,
            guardDelaySeconds = (p[Keys.GUARD_DELAY_SECONDS] ?: 5).coerceIn(3, 30),
            guardDeleteCooldownSeconds = (p[Keys.GUARD_DELETE_COOLDOWN_SECONDS] ?: 10).coerceIn(0, 60),
            guardExtraGrantMinutes = (p[Keys.GUARD_EXTRA_GRANT_MINUTES] ?: 10).coerceIn(5, 30),
            starEarnFromTodoHabit = p[Keys.STAR_EARN_FROM_TODO_HABIT] ?: true,
            starDailyTodoLimit = (p[Keys.STAR_DAILY_TODO_LIMIT] ?: 5).coerceIn(1, 30),
            starQualityLevel = p[Keys.STAR_QUALITY_LEVEL]?.let {
                runCatching { StarQualityLevel.valueOf(it) }.getOrNull()
            } ?: StarQualityLevel.ULTRA,
            starSyncRealLocation = p[Keys.STAR_SYNC_REAL_LOCATION] ?: false,
            activeCompanionId = p[Keys.ACTIVE_COMPANION_ID] ?: "cat",
            showCompanionOnStar = p[Keys.SHOW_COMPANION_ON_STAR] ?: true,
            focusAutoShieldLimited = p[Keys.FOCUS_AUTO_SHIELD_LIMITED] ?: true,
            focusExtraShieldPackages = p[Keys.FOCUS_EXTRA_SHIELD_PACKAGES]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet() ?: emptySet(),
            bgmPlayMode = p[Keys.BGM_PLAY_MODE]?.let {
                runCatching { AudioPlayMode.valueOf(it) }.getOrNull()
            } ?: AudioPlayMode.REPEAT_ONE,
            showFocusSpectrum = p[Keys.SHOW_FOCUS_SPECTRUM] ?: true,
        )
    }.onEach { _cachedSettings.value = it }

    val sharedPrefsUpdatedAtFlow: Flow<Long> = context.glazeDataStore.data
        .map { it[Keys.SHARED_PREFS_UPDATED_AT] ?: 0L }
        .distinctUntilChanged()

    suspend fun exportPreferencePayload(includeDevice: Boolean): PreferenceSyncPayload {
        val prefs = context.glazeDataStore.data.first()
        val settings = settingsFlow.first()
        val sharedTs = prefs[Keys.SHARED_PREFS_UPDATED_AT] ?: 0L
        val deviceTs = prefs[Keys.DEVICE_PREFS_UPDATED_AT] ?: 0L
        return PreferenceSyncPayload(
            schemaVersion = 1,
            updatedAt = sharedTs,
            shared = settings.toSharedSnapshot(),
            deviceUpdatedAt = if (includeDevice) deviceTs else 0L,
            device = if (includeDevice) settings.toDeviceSnapshot() else null,
        )
    }

    /** 应用偏好同步载荷（单次 DataStore edit 事务完成，保留传入时间戳防回环上传）。 */
    suspend fun applyPreferencePayload(
        payload: PreferenceSyncPayload,
        includeDevice: Boolean,
    ) = update { prefs ->
        val s = payload.shared
        val targetSharedTs = payload.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        prefs[Keys.SHARED_PREFS_UPDATED_AT] = targetSharedTs
        prefs[Keys.THEME_MODE] = s.themeMode.name
        prefs[Keys.ACCENT_PRESET_ID] = s.accentPresetId
        prefs[Keys.CUSTOM_ACCENT_ARGB] = s.customAccentArgb
        prefs[Keys.DEFAULT_HIDE_NEXT_DAY] = s.defaultHideNextDay
        prefs[Keys.FIXED_SORT_ORDER] = s.fixedSortOrder
        prefs[Keys.HIDE_STRIKETHROUGH] = s.hideStrikethrough
        prefs[Keys.REMEMBER_COLLECTION_EXPAND] = s.rememberCollectionExpand
        prefs[Keys.TODO_GESTURE_MODE] = s.todoGestureMode.name
        prefs[Keys.TODO_LEFT_SWIPE_ACTION] = s.todoLeftSwipeAction.name
        prefs[Keys.TODO_RIGHT_SWIPE_ACTION] = s.todoRightSwipeAction.name
        prefs[Keys.DEFAULT_TODO_SEGMENT] = s.defaultTodoSegment.name
        prefs[Keys.TODAY_CARRY_OVER] = s.todayCarryOver
        prefs[Keys.TODO_WIDGET_TODAY_ONLY] = s.todoWidgetTodayOnly
        prefs[Keys.DEFAULT_FOCUS_MIN] = s.defaultFocusMinutes.coerceIn(1, 180)
        prefs[Keys.DEFAULT_SHORT_BREAK_MIN] = s.defaultShortBreakMinutes.coerceIn(1, 50)
        prefs[Keys.DEFAULT_LONG_BREAK_MIN] = s.defaultLongBreakMinutes.coerceIn(1, 100)
        prefs[Keys.CLOCK_STYLE] = s.clockStyle.name
        prefs[Keys.CLOCK_DIY_FRAME] = s.clockDiy.frame.name
        prefs[Keys.CLOCK_DIY_LAYOUT] = s.clockDiy.layout.name
        prefs[Keys.CLOCK_DIY_PROGRESS] = s.clockDiy.progress.name
        prefs[Keys.CLOCK_DIY_FONT] = s.clockDiy.font.name
        prefs[Keys.CLOCK_DIY_COLOR] = s.clockDiy.color.name
        prefs[Keys.CLOCK_DIY_SCALE] = s.clockDiy.scale.coerceIn(0.85f, 1.20f)
        prefs[Keys.CLOCK_DIY_SHOW_PERCENT] = s.clockDiy.showPercent
        prefs[Keys.CLOCK_DIY_COLON_PULSE] = s.clockDiy.colonPulse
        prefs[Keys.FLIP_CLOCK_FREQ_SEC] = s.flipClockFreqSeconds
        prefs[Keys.AUTO_CONTINUE_COUNT_UP] = s.autoContinueCountUp
        prefs[Keys.PAUSE_LIMIT_MIN] = s.pauseLimitMinutes.coerceIn(0, 120)
        prefs[Keys.KEEP_SCREEN_ON] = s.keepScreenOn
        prefs[Keys.AUTO_IMMERSE] = s.autoImmerseEnabled
        prefs[Keys.OLED_SHIFT] = s.oledShiftEnabled
        prefs[Keys.MIDNIGHT_MODE] = s.midnightMode
        prefs[Keys.SHOW_MOTTO_ON_TIMER] = s.showMottoOnTimer
        // 若远端设为相册背景或自定义音频而本机无对应文件 URI，则自动安全回退
        val hasLocalPhoto = !prefs[Keys.TIMER_BG_PHOTO_URI].isNullOrBlank()
        prefs[Keys.TIMER_BG_MODE] = if (s.timerBgMode == TimerBgMode.PHOTO && !hasLocalPhoto) {
            TimerBgMode.DYNAMIC.name
        } else s.timerBgMode.name
        val hasLocalBgm = !prefs[Keys.CUSTOM_BGM_URI].isNullOrBlank()
        prefs[Keys.SELECTED_BGM_KEY] = if (s.selectedBgmKey == "custom" && !hasLocalBgm) "none" else s.selectedBgmKey
        prefs[Keys.BGM_VOLUME] = s.bgmVolume.coerceIn(0f, 1f)
        val hasLocalRing = !prefs[Keys.CUSTOM_RING_URI].isNullOrBlank()
        prefs[Keys.SELECTED_RING_KEY] = if (s.selectedRingKey == "custom" && !hasLocalRing) "ring_complete" else s.selectedRingKey
        prefs[Keys.VIBRATE_ON_FINISH] = s.vibrateOnFinish
        prefs[Keys.WAKE_THRESHOLD_MIN] = s.wakeUpThresholdMinutes.coerceIn(4 * 60, 12 * 60)
        prefs[Keys.SLEEP_THRESHOLD_MIN] = s.sleepThresholdMinutes.coerceIn(19 * 60, 23 * 60 + 59)
        prefs[Keys.STATS_TREND_RANGE_DAYS] = if (s.statsTrendRangeDays == 30) 30 else 7
        prefs[Keys.STATS_TREND_CURVED] = s.statsTrendCurved
        prefs[Keys.STATS_UNIT_HOURS] = s.statsUnitHours
        prefs[Keys.WIDGET_DAILY_GOAL_MIN] = s.widgetDailyGoalMinutes.coerceIn(15, 600)

        val normTabs = normalizeMainTabOrder(s.mainTabOrder)
        val safeHiddenTabs = s.hiddenMainTabs.filterNot { it.required }.toSet()
        val visibleTabs = normTabs.filterNot { it in safeHiddenTabs }.ifEmpty { listOf(GlazeMainTab.TODO, GlazeMainTab.ME) }
        val safeStartup = if (s.startupTab in visibleTabs) s.startupTab else visibleTabs.first()
        prefs[Keys.MAIN_TAB_ORDER] = encodeEnumList(normTabs)
        prefs[Keys.HIDDEN_MAIN_TABS] = encodeEnumList(safeHiddenTabs)
        prefs[Keys.STARTUP_TAB] = safeStartup.name
        prefs[Keys.STATS_MODULE_ORDER] = encodeEnumList(normalizeStatsModuleOrder(s.statsModuleOrder))
        prefs[Keys.HIDDEN_STATS_MODULES] = encodeEnumList(s.hiddenStatsModules)
        prefs[Keys.TODO_CARD_DENSITY] = s.todoCardDensity.name
        prefs[Keys.TODO_CARD_SHOW_NOTE] = s.todoCardShowNote
        prefs[Keys.TODO_CARD_SHOW_TAGS] = s.todoCardShowTags
        prefs[Keys.TODO_CARD_SHOW_SUBTASKS] = s.todoCardShowSubtasks
        prefs[Keys.TODO_CARD_SHOW_QUICK_ACTIONS] = s.todoCardShowQuickActions
        prefs[Keys.TIMER_SHOW_SUBTASKS_BTN] = s.timerShowSubtasksBtn
        prefs[Keys.TIMER_SHOW_CLOCK_STYLE_BTN] = s.timerShowClockStyleBtn
        prefs[Keys.TIMER_SHOW_BGM_BTN] = s.timerShowBgmBtn
        prefs[Keys.TIMER_SHOW_ORIENTATION_BTN] = s.timerShowOrientationBtn
        prefs[Keys.TIMER_SHOW_FLOATING_BTN] = s.timerShowFloatingBtn
        prefs[Keys.TIMER_SINGLE_TAP_ACTION] = s.timerSingleTapAction.name
        prefs[Keys.TIMER_DOUBLE_TAP_ACTION] = s.timerDoubleTapAction.name

        val d = payload.device
        if (includeDevice && d != null) {
            prefs[Keys.DEVICE_PREFS_UPDATED_AT] = payload.deviceUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            prefs[Keys.MATERIAL_LEVEL] = d.materialLevel.name
            prefs[Keys.USE_DYNAMIC_BG] = false
            prefs[Keys.TABLET_NAV_DEFAULT_COLLAPSED] = d.tabletNavDefaultCollapsed
            prefs[Keys.WIDGET_TRANSPARENCY] = d.widgetTransparency.name
            prefs[Keys.UPDATE_CHANNEL] = d.updateChannel.name
            prefs[Keys.GITEE_RELEASE_REPO] = d.giteeReleaseRepo.trim().trim('/').ifEmpty { AppUpdater.DEFAULT_GITEE_REPO }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = updateShared { it[Keys.THEME_MODE] = mode.name }
    suspend fun setMaterialLevel(level: AppMaterialLevel) = updateDevice { it[Keys.MATERIAL_LEVEL] = level.name }
    suspend fun setAccentPreset(id: Int) = updateShared { it[Keys.ACCENT_PRESET_ID] = id }
    suspend fun setCustomAccent(argb: Long) = updateShared {
        it[Keys.CUSTOM_ACCENT_ARGB] = argb
        it[Keys.ACCENT_PRESET_ID] = -1
    }

    suspend fun setUseDynamicBg(enabled: Boolean) = updateDevice { it[Keys.USE_DYNAMIC_BG] = enabled }
    suspend fun setDefaultHideNextDay(enabled: Boolean) = updateShared { it[Keys.DEFAULT_HIDE_NEXT_DAY] = enabled }
    suspend fun setFixedSortOrder(enabled: Boolean) = updateShared { it[Keys.FIXED_SORT_ORDER] = enabled }
    suspend fun setHideStrikethrough(enabled: Boolean) = updateShared { it[Keys.HIDE_STRIKETHROUGH] = enabled }
    suspend fun setRememberCollectionExpand(enabled: Boolean) =
        updateShared { it[Keys.REMEMBER_COLLECTION_EXPAND] = enabled }

    suspend fun setDefaultFocusMinutes(minutes: Int) = updateShared { it[Keys.DEFAULT_FOCUS_MIN] = minutes.coerceIn(1, 180) }
    suspend fun setDefaultShortBreakMinutes(minutes: Int) =
        updateShared { it[Keys.DEFAULT_SHORT_BREAK_MIN] = minutes.coerceIn(1, 50) }
    suspend fun setDefaultLongBreakMinutes(minutes: Int) =
        updateShared { it[Keys.DEFAULT_LONG_BREAK_MIN] = minutes.coerceIn(1, 100) }
    suspend fun setClockStyle(style: ClockStyle) = updateShared { it[Keys.CLOCK_STYLE] = style.name }
    suspend fun setClockDiy(config: ClockDiyConfig) = updateShared {
        it[Keys.CLOCK_DIY_FRAME] = config.frame.name
        it[Keys.CLOCK_DIY_LAYOUT] = config.layout.name
        it[Keys.CLOCK_DIY_PROGRESS] = config.progress.name
        it[Keys.CLOCK_DIY_FONT] = config.font.name
        it[Keys.CLOCK_DIY_COLOR] = config.color.name
        it[Keys.CLOCK_DIY_SCALE] = config.scale.coerceIn(0.85f, 1.20f)
        it[Keys.CLOCK_DIY_SHOW_PERCENT] = config.showPercent
        it[Keys.CLOCK_DIY_COLON_PULSE] = config.colonPulse
    }

    suspend fun applyPresetToDiy(style: ClockStyle) = updateShared {
        val cfg = ClockDiyConfig.fromPreset(style)
        it[Keys.CLOCK_STYLE] = ClockStyle.CUSTOM.name
        it[Keys.CLOCK_DIY_FRAME] = cfg.frame.name
        it[Keys.CLOCK_DIY_LAYOUT] = cfg.layout.name
        it[Keys.CLOCK_DIY_PROGRESS] = cfg.progress.name
        it[Keys.CLOCK_DIY_FONT] = cfg.font.name
        it[Keys.CLOCK_DIY_COLOR] = cfg.color.name
        it[Keys.CLOCK_DIY_SCALE] = cfg.scale
        it[Keys.CLOCK_DIY_SHOW_PERCENT] = cfg.showPercent
        it[Keys.CLOCK_DIY_COLON_PULSE] = cfg.colonPulse
    }
    suspend fun setFlipClockFreqSeconds(seconds: Int) = updateShared { it[Keys.FLIP_CLOCK_FREQ_SEC] = seconds }
    suspend fun setAutoContinueCountUp(enabled: Boolean) = updateShared { it[Keys.AUTO_CONTINUE_COUNT_UP] = enabled }
    suspend fun setPauseLimitMinutes(minutes: Int) = updateShared { it[Keys.PAUSE_LIMIT_MIN] = minutes.coerceIn(0, 120) }
    suspend fun setKeepScreenOn(enabled: Boolean) = updateShared { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun setAutoImmerseEnabled(enabled: Boolean) = updateShared { it[Keys.AUTO_IMMERSE] = enabled }
    suspend fun setOledShiftEnabled(enabled: Boolean) = updateShared { it[Keys.OLED_SHIFT] = enabled }
    suspend fun setMidnightMode(enabled: Boolean) = updateShared { it[Keys.MIDNIGHT_MODE] = enabled }
    suspend fun setShowMottoOnTimer(enabled: Boolean) = updateShared { it[Keys.SHOW_MOTTO_ON_TIMER] = enabled }
    suspend fun setTimerBgMode(mode: TimerBgMode) = updateShared { it[Keys.TIMER_BG_MODE] = mode.name }
    suspend fun setTimerBgPhotoUri(uri: String) = update {
        it[Keys.TIMER_BG_PHOTO_URI] = uri
        it[Keys.TIMER_BG_MODE] = TimerBgMode.PHOTO.name
    }

    suspend fun setSelectedBgmKey(key: String) = updateShared { it[Keys.SELECTED_BGM_KEY] = key }
    suspend fun setCustomBgmUri(uri: String) = update {
        it[Keys.CUSTOM_BGM_URI] = uri
        it[Keys.SELECTED_BGM_KEY] = "custom"
    }
    suspend fun setBgmVolume(volume: Float) = updateShared { it[Keys.BGM_VOLUME] = volume.coerceIn(0f, 1f) }
    suspend fun setSelectedRingKey(key: String) = updateShared { it[Keys.SELECTED_RING_KEY] = key }
    suspend fun setCustomRingUri(uri: String) = update {
        it[Keys.CUSTOM_RING_URI] = uri
        it[Keys.SELECTED_RING_KEY] = "custom"
    }
    suspend fun setVibrateOnFinish(enabled: Boolean) = updateShared { it[Keys.VIBRATE_ON_FINISH] = enabled }

    // M3 作息分界线与统计偏好 setter
    suspend fun setWakeUpThresholdMinutes(minutes: Int) =
        updateShared { it[Keys.WAKE_THRESHOLD_MIN] = minutes.coerceIn(4 * 60, 12 * 60) }

    suspend fun setSleepThresholdMinutes(minutes: Int) =
        updateShared { it[Keys.SLEEP_THRESHOLD_MIN] = minutes.coerceIn(19 * 60, 23 * 60 + 59) }

    suspend fun setStatsTrendRangeDays(days: Int) =
        updateShared { it[Keys.STATS_TREND_RANGE_DAYS] = if (days == 30) 30 else 7 }

    suspend fun setStatsTrendCurved(curved: Boolean) =
        updateShared { it[Keys.STATS_TREND_CURVED] = curved }

    suspend fun setStatsUnitHours(useHours: Boolean) =
        updateShared { it[Keys.STATS_UNIT_HOURS] = useHours }

    suspend fun setOnboardingCompleted(completed: Boolean) =
        update { it[Keys.ONBOARDING_COMPLETED] = completed }

    suspend fun setUpdateChannel(channel: UpdateChannel) =
        updateDevice { it[Keys.UPDATE_CHANNEL] = channel.name }

    suspend fun setGiteeReleaseRepo(repo: String) =
        updateDevice { it[Keys.GITEE_RELEASE_REPO] = repo.trim().trim('/').ifEmpty { AppUpdater.DEFAULT_GITEE_REPO } }

    suspend fun setWidgetTransparency(style: WidgetTransparencyStyle) =
        updateDevice { it[Keys.WIDGET_TRANSPARENCY] = style.name }

    suspend fun setWidgetDailyGoalMinutes(minutes: Int) =
        updateShared { it[Keys.WIDGET_DAILY_GOAL_MIN] = minutes.coerceIn(15, 600) }

    suspend fun setTabletNavDefaultCollapsed(collapsed: Boolean) =
        updateDevice { it[Keys.TABLET_NAV_DEFAULT_COLLAPSED] = collapsed }

    suspend fun setTodoGestureMode(mode: TodoGestureMode) =
        updateShared { it[Keys.TODO_GESTURE_MODE] = mode.name }

    suspend fun setTodoLeftSwipeAction(action: TodoSwipeAction) =
        updateShared { it[Keys.TODO_LEFT_SWIPE_ACTION] = action.name }

    suspend fun setTodoRightSwipeAction(action: TodoSwipeAction) =
        updateShared { it[Keys.TODO_RIGHT_SWIPE_ACTION] = action.name }

    // V4-M3 今天 / 聚焦偏好
    suspend fun setDefaultTodoSegment(segment: TodoDefaultSegment) =
        updateShared { it[Keys.DEFAULT_TODO_SEGMENT] = segment.name }

    suspend fun setTodayCarryOver(enabled: Boolean) =
        updateShared { it[Keys.TODAY_CARRY_OVER] = enabled }

    suspend fun setTodoWidgetTodayOnly(enabled: Boolean) =
        updateShared { it[Keys.TODO_WIDGET_TODAY_ONLY] = enabled }

    // V3-M2 导航与启动页自定义
    suspend fun setMainTabOrder(order: List<GlazeMainTab>) =
        updateShared { it[Keys.MAIN_TAB_ORDER] = encodeEnumList(normalizeMainTabOrder(order)) }

    suspend fun setMainTabHidden(tab: GlazeMainTab, hidden: Boolean) = updateShared { prefs ->
        if (tab.required) return@updateShared
        val order = normalizeMainTabOrder(decodeEnumList(prefs[Keys.MAIN_TAB_ORDER]))
        val currentHidden = decodeEnumList<GlazeMainTab>(prefs[Keys.HIDDEN_MAIN_TABS])
            .filterNot { it.required }
            .toMutableSet()
        if (hidden) currentHidden.add(tab) else currentHidden.remove(tab)
        prefs[Keys.HIDDEN_MAIN_TABS] = encodeEnumList(currentHidden)
        val currentStartup = prefs[Keys.STARTUP_TAB]?.let {
            runCatching { GlazeMainTab.valueOf(it) }.getOrNull()
        } ?: GlazeMainTab.TODO
        if (hidden && currentStartup == tab) {
            val fallback = order.firstOrNull { it !in currentHidden } ?: GlazeMainTab.TODO
            prefs[Keys.STARTUP_TAB] = fallback.name
        }
    }

    suspend fun setStartupTab(tab: GlazeMainTab) = updateShared { prefs ->
        val currentHidden = decodeEnumList<GlazeMainTab>(prefs[Keys.HIDDEN_MAIN_TABS])
            .filterNot { it.required }
            .toSet()
        if (tab !in currentHidden) {
            prefs[Keys.STARTUP_TAB] = tab.name
        }
    }

    suspend fun resetMainTabCustomization() = updateShared { prefs ->
        prefs[Keys.MAIN_TAB_ORDER] = encodeEnumList(GlazeMainTab.entries)
        prefs[Keys.HIDDEN_MAIN_TABS] = ""
        prefs[Keys.STARTUP_TAB] = GlazeMainTab.TODO.name
    }

    // V3-M2 统计图表模块自定义
    suspend fun setStatsModuleOrder(order: List<StatsModuleId>) =
        updateShared { it[Keys.STATS_MODULE_ORDER] = encodeEnumList(normalizeStatsModuleOrder(order)) }

    suspend fun setStatsModuleHidden(module: StatsModuleId, hidden: Boolean) = updateShared { prefs ->
        val currentHidden = decodeEnumList<StatsModuleId>(prefs[Keys.HIDDEN_STATS_MODULES]).toMutableSet()
        if (hidden) currentHidden.add(module) else currentHidden.remove(module)
        prefs[Keys.HIDDEN_STATS_MODULES] = encodeEnumList(currentHidden)
    }

    suspend fun resetStatsModules() = updateShared { prefs ->
        prefs[Keys.STATS_MODULE_ORDER] = encodeEnumList(StatsModuleId.entries)
        prefs[Keys.HIDDEN_STATS_MODULES] = ""
    }

    // V3-M2 待办卡片密度与元素自定义
    suspend fun setTodoCardDensity(density: TodoCardDensity) =
        updateShared { it[Keys.TODO_CARD_DENSITY] = density.name }

    suspend fun setTodoCardShowNote(show: Boolean) =
        updateShared { it[Keys.TODO_CARD_SHOW_NOTE] = show }

    suspend fun setTodoCardShowTags(show: Boolean) =
        updateShared { it[Keys.TODO_CARD_SHOW_TAGS] = show }

    suspend fun setTodoCardShowSubtasks(show: Boolean) =
        updateShared { it[Keys.TODO_CARD_SHOW_SUBTASKS] = show }

    suspend fun setTodoCardShowQuickActions(show: Boolean) =
        updateShared { it[Keys.TODO_CARD_SHOW_QUICK_ACTIONS] = show }

    // V3-M2 专注计时页工具栏与手势自定义
    suspend fun setTimerShowSubtasksBtn(show: Boolean) =
        updateShared { it[Keys.TIMER_SHOW_SUBTASKS_BTN] = show }

    suspend fun setTimerShowClockStyleBtn(show: Boolean) =
        updateShared { it[Keys.TIMER_SHOW_CLOCK_STYLE_BTN] = show }

    suspend fun setTimerShowBgmBtn(show: Boolean) =
        updateShared { it[Keys.TIMER_SHOW_BGM_BTN] = show }

    suspend fun setTimerShowOrientationBtn(show: Boolean) =
        updateShared { it[Keys.TIMER_SHOW_ORIENTATION_BTN] = show }

    suspend fun setTimerShowFloatingBtn(show: Boolean) =
        updateShared { it[Keys.TIMER_SHOW_FLOATING_BTN] = show }

    suspend fun setTimerSingleTapAction(action: TimerGestureAction) =
        updateShared { it[Keys.TIMER_SINGLE_TAP_ACTION] = action.name }

    suspend fun setTimerDoubleTapAction(action: TimerGestureAction) =
        updateShared { it[Keys.TIMER_DOUBLE_TAP_ACTION] = action.name }

    // V5 守护与专注星空设置
    suspend fun setGuardGlobalEnabled(enabled: Boolean) =
        updateDevice { it[Keys.GUARD_GLOBAL_ENABLED] = enabled }

    suspend fun setGuardDelaySeconds(seconds: Int) =
        updateShared { it[Keys.GUARD_DELAY_SECONDS] = seconds.coerceIn(3, 30) }

    suspend fun setGuardDeleteCooldownSeconds(seconds: Int) =
        updateShared { it[Keys.GUARD_DELETE_COOLDOWN_SECONDS] = seconds.coerceIn(0, 60) }

    suspend fun setGuardExtraGrantMinutes(minutes: Int) =
        updateShared { it[Keys.GUARD_EXTRA_GRANT_MINUTES] = minutes.coerceIn(5, 30) }

    suspend fun setStarEarnFromTodoHabit(enabled: Boolean) =
        updateShared { it[Keys.STAR_EARN_FROM_TODO_HABIT] = enabled }

    suspend fun setStarDailyTodoLimit(limit: Int) =
        updateShared { it[Keys.STAR_DAILY_TODO_LIMIT] = limit.coerceIn(1, 30) }

    suspend fun setStarQualityLevel(level: StarQualityLevel) =
        updateDevice { it[Keys.STAR_QUALITY_LEVEL] = level.name }

    suspend fun setStarSyncRealLocation(enabled: Boolean) =
        updateDevice { it[Keys.STAR_SYNC_REAL_LOCATION] = enabled }

    suspend fun setActiveCompanionId(id: String) =
        updateShared { it[Keys.ACTIVE_COMPANION_ID] = id }

    suspend fun setShowCompanionOnStar(show: Boolean) =
        updateShared { it[Keys.SHOW_COMPANION_ON_STAR] = show }

    // V5-M2 专注期屏蔽联动与音频频谱
    suspend fun setFocusAutoShieldLimited(enabled: Boolean) =
        updateShared { it[Keys.FOCUS_AUTO_SHIELD_LIMITED] = enabled }

    suspend fun setFocusExtraShieldPackages(packages: Set<String>) =
        updateDevice { prefs ->
            prefs[Keys.FOCUS_EXTRA_SHIELD_PACKAGES] = packages
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
                .joinToString(",")
        }

    suspend fun setBgmPlayMode(mode: AudioPlayMode) =
        updateShared { it[Keys.BGM_PLAY_MODE] = mode.name }

    suspend fun setShowFocusSpectrum(show: Boolean) =
        updateShared { it[Keys.SHOW_FOCUS_SPECTRUM] = show }

    suspend fun resetAllInterfaceCustomization() = updateShared { prefs ->
        prefs[Keys.MAIN_TAB_ORDER] = encodeEnumList(GlazeMainTab.entries)
        prefs[Keys.HIDDEN_MAIN_TABS] = ""
        prefs[Keys.STARTUP_TAB] = GlazeMainTab.TODO.name
        prefs[Keys.STATS_MODULE_ORDER] = encodeEnumList(StatsModuleId.entries)
        prefs[Keys.HIDDEN_STATS_MODULES] = ""
        prefs[Keys.TODO_CARD_DENSITY] = TodoCardDensity.STANDARD.name
        prefs[Keys.TODO_CARD_SHOW_NOTE] = true
        prefs[Keys.TODO_CARD_SHOW_TAGS] = true
        prefs[Keys.TODO_CARD_SHOW_SUBTASKS] = true
        prefs[Keys.TODO_CARD_SHOW_QUICK_ACTIONS] = true
        prefs[Keys.TIMER_SHOW_SUBTASKS_BTN] = true
        prefs[Keys.TIMER_SHOW_CLOCK_STYLE_BTN] = true
        prefs[Keys.TIMER_SHOW_BGM_BTN] = true
        prefs[Keys.TIMER_SHOW_ORIENTATION_BTN] = true
        prefs[Keys.TIMER_SHOW_FLOATING_BTN] = true
        prefs[Keys.TIMER_SINGLE_TAP_ACTION] = TimerGestureAction.NONE.name
        prefs[Keys.TIMER_DOUBLE_TAP_ACTION] = TimerGestureAction.TOGGLE_PAUSE.name
    }

    private suspend fun update(block: (MutablePreferences) -> Unit) {
        context.glazeDataStore.edit(block)
    }

    private suspend fun updateShared(block: (MutablePreferences) -> Unit) {
        context.glazeDataStore.edit { prefs ->
            block(prefs)
            prefs[Keys.SHARED_PREFS_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    private suspend fun updateDevice(block: (MutablePreferences) -> Unit) {
        context.glazeDataStore.edit { prefs ->
            block(prefs)
            prefs[Keys.DEVICE_PREFS_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MATERIAL_LEVEL = stringPreferencesKey("material_level")
        val ACCENT_PRESET_ID = intPreferencesKey("accent_preset_id")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val USE_DYNAMIC_BG = booleanPreferencesKey("use_dynamic_bg")
        val DEFAULT_HIDE_NEXT_DAY = booleanPreferencesKey("default_hide_next_day")
        val FIXED_SORT_ORDER = booleanPreferencesKey("fixed_sort_order")
        val HIDE_STRIKETHROUGH = booleanPreferencesKey("hide_strikethrough")
        val REMEMBER_COLLECTION_EXPAND = booleanPreferencesKey("remember_collection_expand")
        val DEFAULT_FOCUS_MIN = intPreferencesKey("default_focus_min")
        val DEFAULT_SHORT_BREAK_MIN = intPreferencesKey("default_short_break_min")
        val DEFAULT_LONG_BREAK_MIN = intPreferencesKey("default_long_break_min")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val CLOCK_DIY_FRAME = stringPreferencesKey("clock_diy_frame")
        val CLOCK_DIY_LAYOUT = stringPreferencesKey("clock_diy_layout")
        val CLOCK_DIY_PROGRESS = stringPreferencesKey("clock_diy_progress")
        val CLOCK_DIY_FONT = stringPreferencesKey("clock_diy_font")
        val CLOCK_DIY_COLOR = stringPreferencesKey("clock_diy_color")
        val CLOCK_DIY_SCALE = floatPreferencesKey("clock_diy_scale")
        val CLOCK_DIY_SHOW_PERCENT = booleanPreferencesKey("clock_diy_show_percent")
        val CLOCK_DIY_COLON_PULSE = booleanPreferencesKey("clock_diy_colon_pulse")
        val FLIP_CLOCK_FREQ_SEC = intPreferencesKey("flip_clock_freq_sec")
        val AUTO_CONTINUE_COUNT_UP = booleanPreferencesKey("auto_continue_count_up")
        val PAUSE_LIMIT_MIN = intPreferencesKey("pause_limit_min")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_IMMERSE = booleanPreferencesKey("auto_immerse")
        val OLED_SHIFT = booleanPreferencesKey("oled_shift")
        val MIDNIGHT_MODE = booleanPreferencesKey("midnight_mode")
        val SHOW_MOTTO_ON_TIMER = booleanPreferencesKey("show_motto_on_timer")
        val TIMER_BG_MODE = stringPreferencesKey("timer_bg_mode")
        val TIMER_BG_PHOTO_URI = stringPreferencesKey("timer_bg_photo_uri")
        val SELECTED_BGM_KEY = stringPreferencesKey("selected_bgm_key")
        val CUSTOM_BGM_URI = stringPreferencesKey("custom_bgm_uri")
        val BGM_VOLUME = floatPreferencesKey("bgm_volume")
        val SELECTED_RING_KEY = stringPreferencesKey("selected_ring_key")
        val CUSTOM_RING_URI = stringPreferencesKey("custom_ring_uri")
        val VIBRATE_ON_FINISH = booleanPreferencesKey("vibrate_on_finish")
        val WAKE_THRESHOLD_MIN = intPreferencesKey("wake_threshold_min")
        val SLEEP_THRESHOLD_MIN = intPreferencesKey("sleep_threshold_min")
        val STATS_TREND_RANGE_DAYS = intPreferencesKey("stats_trend_range_days")
        val STATS_TREND_CURVED = booleanPreferencesKey("stats_trend_curved")
        val STATS_UNIT_HOURS = booleanPreferencesKey("stats_unit_hours")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val GITEE_RELEASE_REPO = stringPreferencesKey("gitee_release_repo")
        val WIDGET_TRANSPARENCY = stringPreferencesKey("widget_transparency")
        val WIDGET_DAILY_GOAL_MIN = intPreferencesKey("widget_daily_goal_min")
        val TABLET_NAV_DEFAULT_COLLAPSED = booleanPreferencesKey("tablet_nav_default_collapsed")
        val TODO_GESTURE_MODE = stringPreferencesKey("todo_gesture_mode")
        val TODO_LEFT_SWIPE_ACTION = stringPreferencesKey("todo_left_swipe_action")
        val TODO_RIGHT_SWIPE_ACTION = stringPreferencesKey("todo_right_swipe_action")
        val DEFAULT_TODO_SEGMENT = stringPreferencesKey("default_todo_segment")
        val TODAY_CARRY_OVER = booleanPreferencesKey("today_carry_over")
        val TODO_WIDGET_TODAY_ONLY = booleanPreferencesKey("todo_widget_today_only")
        val MAIN_TAB_ORDER = stringPreferencesKey("main_tab_order")
        val HIDDEN_MAIN_TABS = stringPreferencesKey("hidden_main_tabs")
        val STARTUP_TAB = stringPreferencesKey("startup_tab")
        val STATS_MODULE_ORDER = stringPreferencesKey("stats_module_order")
        val HIDDEN_STATS_MODULES = stringPreferencesKey("hidden_stats_modules")
        val TODO_CARD_DENSITY = stringPreferencesKey("todo_card_density")
        val TODO_CARD_SHOW_NOTE = booleanPreferencesKey("todo_card_show_note")
        val TODO_CARD_SHOW_TAGS = booleanPreferencesKey("todo_card_show_tags")
        val TODO_CARD_SHOW_SUBTASKS = booleanPreferencesKey("todo_card_show_subtasks")
        val TODO_CARD_SHOW_QUICK_ACTIONS = booleanPreferencesKey("todo_card_show_quick_actions")
        val TIMER_SHOW_SUBTASKS_BTN = booleanPreferencesKey("timer_show_subtasks_btn")
        val TIMER_SHOW_CLOCK_STYLE_BTN = booleanPreferencesKey("timer_show_clock_style_btn")
        val TIMER_SHOW_BGM_BTN = booleanPreferencesKey("timer_show_bgm_btn")
        val TIMER_SHOW_ORIENTATION_BTN = booleanPreferencesKey("timer_show_orientation_btn")
        val TIMER_SHOW_FLOATING_BTN = booleanPreferencesKey("timer_show_floating_btn")
        val TIMER_SINGLE_TAP_ACTION = stringPreferencesKey("timer_single_tap_action")
        val TIMER_DOUBLE_TAP_ACTION = stringPreferencesKey("timer_double_tap_action")
        val SHARED_PREFS_UPDATED_AT = longPreferencesKey("shared_prefs_updated_at")
        val DEVICE_PREFS_UPDATED_AT = longPreferencesKey("device_prefs_updated_at")
        val GUARD_GLOBAL_ENABLED = booleanPreferencesKey("guard_global_enabled")
        val GUARD_DELAY_SECONDS = intPreferencesKey("guard_delay_seconds")
        val GUARD_DELETE_COOLDOWN_SECONDS = intPreferencesKey("guard_delete_cooldown_seconds")
        val GUARD_EXTRA_GRANT_MINUTES = intPreferencesKey("guard_extra_grant_minutes")
        val STAR_EARN_FROM_TODO_HABIT = booleanPreferencesKey("star_earn_from_todo_habit")
        val STAR_DAILY_TODO_LIMIT = intPreferencesKey("star_daily_todo_limit")
        val STAR_QUALITY_LEVEL = stringPreferencesKey("star_quality_level")
        val STAR_SYNC_REAL_LOCATION = booleanPreferencesKey("star_sync_real_location")
        val ACTIVE_COMPANION_ID = stringPreferencesKey("active_companion_id")
        val SHOW_COMPANION_ON_STAR = booleanPreferencesKey("show_companion_on_star")
        val FOCUS_AUTO_SHIELD_LIMITED = booleanPreferencesKey("focus_auto_shield_limited")
        val FOCUS_EXTRA_SHIELD_PACKAGES = stringPreferencesKey("focus_extra_shield_packages")
        val BGM_PLAY_MODE = stringPreferencesKey("bgm_play_mode")
        val SHOW_FOCUS_SPECTRUM = booleanPreferencesKey("show_focus_spectrum")
    }
}
