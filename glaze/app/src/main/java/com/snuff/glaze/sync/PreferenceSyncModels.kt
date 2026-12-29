package com.snuff.glaze.sync

import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.ClockDiyConfig
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.StatsModuleId
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.model.TimerGestureAction
import com.snuff.glaze.data.model.TodoCardDensity
import com.snuff.glaze.data.model.TodoDefaultSegment
import com.snuff.glaze.data.model.TodoGestureMode
import com.snuff.glaze.data.model.TodoSwipeAction
import com.snuff.glaze.data.model.WidgetTransparencyStyle
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.update.AppUpdater
import com.snuff.glaze.update.UpdateChannel
import kotlinx.serialization.Serializable

/**
 * 跨端通用偏好快照（手机与平板间自动双向合并）。
 * 不包含任何本机私有文件路径（如相册背景 URI、本地音频 URI）或敏感凭据。
 */
@Serializable
data class SharedPreferencesSnapshot(
    // 外观（主题与配色跨端统一）
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPresetId: Int = 0,
    val customAccentArgb: Long = 0xFF3482FF,
    // 待办与快捷手势
    val defaultHideNextDay: Boolean = false,
    val fixedSortOrder: Boolean = false,
    val hideStrikethrough: Boolean = false,
    val rememberCollectionExpand: Boolean = true,
    val todoGestureMode: TodoGestureMode = TodoGestureMode.SWIPE,
    val todoLeftSwipeAction: TodoSwipeAction = TodoSwipeAction.ACTION_MENU,
    val todoRightSwipeAction: TodoSwipeAction = TodoSwipeAction.NONE,
    // V4-M3 今天 / 聚焦偏好
    val defaultTodoSegment: TodoDefaultSegment = TodoDefaultSegment.TODAY,
    val todayCarryOver: Boolean = true,
    val todoWidgetTodayOnly: Boolean = false,
    // 专注计时与 DIY 时钟
    val defaultFocusMinutes: Int = 25,
    val defaultShortBreakMinutes: Int = 5,
    val defaultLongBreakMinutes: Int = 15,
    val clockStyle: ClockStyle = ClockStyle.MODERN,
    val clockDiy: ClockDiyConfig = ClockDiyConfig(),
    val flipClockFreqSeconds: Int = 1,
    val autoContinueCountUp: Boolean = false,
    val pauseLimitMinutes: Int = 10,
    val keepScreenOn: Boolean = true,
    val autoImmerseEnabled: Boolean = false,
    val oledShiftEnabled: Boolean = true,
    val midnightMode: Boolean = false,
    val showMottoOnTimer: Boolean = true,
    val timerBgMode: TimerBgMode = TimerBgMode.DYNAMIC,
    // 白噪音与提示音
    val selectedBgmKey: String = "none",
    val bgmVolume: Float = 0.6f,
    val selectedRingKey: String = "ring_complete",
    val vibrateOnFinish: Boolean = true,
    // 作息分界线与统计偏好
    val wakeUpThresholdMinutes: Int = 8 * 60,
    val sleepThresholdMinutes: Int = 23 * 60 + 30,
    val statsTrendRangeDays: Int = 7,
    val statsTrendCurved: Boolean = true,
    val statsUnitHours: Boolean = false,
    // 桌面小组件目标
    val widgetDailyGoalMinutes: Int = 120,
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
)

/**
 * 设备专属偏好快照（默认手机与平板各自隔离，仅在用户主动触发全量推送/拉取时同步）。
 */
@Serializable
data class DevicePreferencesSnapshot(
    val materialLevel: AppMaterialLevel = AppMaterialLevel.SOFT,
    val useDynamicBg: Boolean = false,
    val tabletNavDefaultCollapsed: Boolean = false,
    val widgetTransparency: WidgetTransparencyStyle = WidgetTransparencyStyle.GLASS,
    val updateChannel: UpdateChannel = UpdateChannel.GITEE,
    val giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
)

/**
 * 独立偏好同步载荷（云端路径：`accounts/<username>/preferences.json`，同时可选嵌入本地备份 JSON）。
 */
@Serializable
data class PreferenceSyncPayload(
    val schemaVersion: Int = 1,
    val updatedAt: Long = 0L,
    val shared: SharedPreferencesSnapshot = SharedPreferencesSnapshot(),
    val deviceUpdatedAt: Long = 0L,
    val device: DevicePreferencesSnapshot? = null,
)

fun GlazeSettings.toSharedSnapshot(): SharedPreferencesSnapshot = SharedPreferencesSnapshot(
    themeMode = themeMode,
    accentPresetId = accentPresetId,
    customAccentArgb = customAccentArgb,
    defaultHideNextDay = defaultHideNextDay,
    fixedSortOrder = fixedSortOrder,
    hideStrikethrough = hideStrikethrough,
    rememberCollectionExpand = rememberCollectionExpand,
    todoGestureMode = todoGestureMode,
    todoLeftSwipeAction = todoLeftSwipeAction,
    todoRightSwipeAction = todoRightSwipeAction,
    defaultTodoSegment = defaultTodoSegment,
    todayCarryOver = todayCarryOver,
    todoWidgetTodayOnly = todoWidgetTodayOnly,
    defaultFocusMinutes = defaultFocusMinutes,
    defaultShortBreakMinutes = defaultShortBreakMinutes,
    defaultLongBreakMinutes = defaultLongBreakMinutes,
    clockStyle = clockStyle,
    clockDiy = clockDiy,
    flipClockFreqSeconds = flipClockFreqSeconds,
    autoContinueCountUp = autoContinueCountUp,
    pauseLimitMinutes = pauseLimitMinutes,
    keepScreenOn = keepScreenOn,
    autoImmerseEnabled = autoImmerseEnabled,
    oledShiftEnabled = oledShiftEnabled,
    midnightMode = midnightMode,
    showMottoOnTimer = showMottoOnTimer,
    timerBgMode = timerBgMode,
    selectedBgmKey = selectedBgmKey,
    bgmVolume = bgmVolume,
    selectedRingKey = selectedRingKey,
    vibrateOnFinish = vibrateOnFinish,
    wakeUpThresholdMinutes = wakeUpThresholdMinutes,
    sleepThresholdMinutes = sleepThresholdMinutes,
    statsTrendRangeDays = statsTrendRangeDays,
    statsTrendCurved = statsTrendCurved,
    statsUnitHours = statsUnitHours,
    widgetDailyGoalMinutes = widgetDailyGoalMinutes,
    mainTabOrder = mainTabOrder,
    hiddenMainTabs = hiddenMainTabs.filterNot { it.required }.toSet(),
    startupTab = effectiveStartupTab,
    statsModuleOrder = statsModuleOrder,
    hiddenStatsModules = hiddenStatsModules,
    todoCardDensity = todoCardDensity,
    todoCardShowNote = todoCardShowNote,
    todoCardShowTags = todoCardShowTags,
    todoCardShowSubtasks = todoCardShowSubtasks,
    todoCardShowQuickActions = todoCardShowQuickActions,
    timerShowSubtasksBtn = timerShowSubtasksBtn,
    timerShowClockStyleBtn = timerShowClockStyleBtn,
    timerShowBgmBtn = timerShowBgmBtn,
    timerShowOrientationBtn = timerShowOrientationBtn,
    timerShowFloatingBtn = timerShowFloatingBtn,
    timerSingleTapAction = timerSingleTapAction,
    timerDoubleTapAction = timerDoubleTapAction,
)

fun GlazeSettings.toDeviceSnapshot(): DevicePreferencesSnapshot = DevicePreferencesSnapshot(
    materialLevel = materialLevel,
    useDynamicBg = useDynamicBg,
    tabletNavDefaultCollapsed = tabletNavDefaultCollapsed,
    widgetTransparency = widgetTransparency,
    updateChannel = updateChannel,
    giteeReleaseRepo = giteeReleaseRepo,
)
