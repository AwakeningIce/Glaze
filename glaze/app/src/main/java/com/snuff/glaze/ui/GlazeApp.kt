package com.snuff.glaze.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.key as composeKey
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.background.BgEffectBackground
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.icon.extended.Reset
import com.haooz.nexioui.icon.extended.Search
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.icon.extended.Sort
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.motion.OOBE_HOME_FADE_DELAY_MILLIS
import com.haooz.nexioui.motion.OOBE_HOME_FADE_MILLIS
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.searchbar.SearchBar
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.tabletnav.TabletNavDefaults
import com.haooz.nexioui.tabletnav.TabletNavItem
import com.haooz.nexioui.tabletnav.TabletNavState
import com.haooz.nexioui.tabletnav.TabletNavigation
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.snuff.glaze.AppContainer
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.reminder.ReminderScheduler
import com.snuff.glaze.timer.FocusTimerState
import com.snuff.glaze.timer.TimerPhase
import com.snuff.glaze.ui.breathe.BreatheScreen
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.GlazeFloatingGlassCapsule
import com.snuff.glaze.ui.components.GlazeSnackbarHost
import com.snuff.glaze.ui.components.GlazeSnackbarState
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeAuroraBackdrop
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.onboarding.OnboardingScreen
import com.snuff.glaze.ui.settings.AboutScreen
import com.snuff.glaze.ui.settings.AppearanceSettingsScreen
import com.snuff.glaze.ui.settings.AudioSettingsScreen
import com.snuff.glaze.ui.settings.BackupAndDataScreen
import com.snuff.glaze.ui.settings.CloudSyncScreen
import com.snuff.glaze.ui.settings.MeMainTab
import com.snuff.glaze.ui.settings.MeSettingCategoryRow
import com.snuff.glaze.ui.settings.MottoScreen
import com.snuff.glaze.ui.settings.TimerSettingsScreen
import com.snuff.glaze.ui.settings.TodoPreferencesScreen
import com.snuff.glaze.ui.settings.WidgetSettingsScreen
import com.snuff.glaze.ui.settings.rememberMeSettingEntries
import com.snuff.glaze.ui.stats.RankingDrillDownDialog
import com.snuff.glaze.ui.stats.RankingDrillDownTarget
import com.snuff.glaze.ui.stats.StatsMainTab
import com.snuff.glaze.ui.theme.GlazeTheme
import com.snuff.glaze.ui.theme.readScreenCornerRadiiPx
import com.snuff.glaze.ui.timeline.ClockOnBackfillDialog
import com.snuff.glaze.ui.timeline.ManualSessionDialog
import com.snuff.glaze.ui.timeline.SessionEditDialog
import com.snuff.glaze.ui.timeline.TimelineMainTab
import com.snuff.glaze.ui.timer.FocusTimerScreen
import com.snuff.glaze.ui.todo.CollectionEditorSheet
import com.snuff.glaze.ui.todo.FutureCountdownEditorSheet
import com.snuff.glaze.ui.todo.MergeTodoDialog
import com.snuff.glaze.ui.todo.QuickClockOnDialog
import com.snuff.glaze.ui.todo.SortTodoScreen
import com.snuff.glaze.ui.todo.TodoDetailScreen
import com.snuff.glaze.ui.todo.TodoEditorSheet
import com.snuff.glaze.ui.todo.TodoMainTabContent
import com.snuff.glaze.ui.todo.TodoQuickActionDialog
import com.snuff.glaze.ui.todo.TodoTagManagerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed class GlazeRoute(val key: String) {
    data class TodoDetail(val todoId: String) : GlazeRoute("todo_detail_$todoId")
    data object SortTodos : GlazeRoute("sort_todos")
    data object Appearance : GlazeRoute("appearance")
    data object Widgets : GlazeRoute("widgets")
    data object TimerSettings : GlazeRoute("timer_settings")
    data object AudioSettings : GlazeRoute("audio_settings")
    data object TodoPreferences : GlazeRoute("todo_preferences")
    data object Mottos : GlazeRoute("mottos")
    data object BackupAndData : GlazeRoute("backup_and_data")
    data object CloudSync : GlazeRoute("cloud_sync")
    data object Breathe : GlazeRoute("breathe")
    data object About : GlazeRoute("about")
}

/** 根级仅订阅结构性计时状态，彻底隔离每 500ms 变化的 elapsedSeconds，防止整树重组。 */
private data class TimerShellState(
    val isActive: Boolean = false,
    val phase: TimerPhase = TimerPhase.IDLE,
    val isFullscreenVisible: Boolean = false,
)

// 统一使用库内置 folmeSpring 弹簧工厂（对齐 AGENT.md §2.6）
private val pageSpring = folmeSpring<Float>(damping = 1.0f, response = 0.38f)

@Composable
fun GlazeApp(
    container: AppContainer,
    pendingStartTodoId: String? = null,
    onConsumeStartTodoId: () -> Unit = {},
    pendingOpenTimer: Boolean = false,
    onConsumeOpenTimer: () -> Unit = {},
    pendingOpenTodoDetailId: String? = null,
    onConsumeOpenTodoDetailId: () -> Unit = {},
    pendingQuickAddTodo: Boolean = false,
    onConsumeQuickAddTodo: () -> Unit = {},
    pendingOpenCountdowns: Boolean = false,
    onConsumeOpenCountdowns: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // 使用 null 作为初始值以区分 DataStore 加载完成前，避免首帧闪现引导页
    val loadedSettings by container.preferences.settingsFlow.collectAsState(initial = null)
    val settings = loadedSettings ?: GlazeSettings()
    val settingsReady = loadedSettings != null

    val todos by container.repository.todos.collectAsState()
    val collections by container.repository.collections.collectAsState()
    val checkIns by container.repository.habitCheckIns.collectAsState()
    val countdowns by container.repository.futureCountdowns.collectAsState()
    val focusSessions by container.repository.focusSessions.collectAsState()
    val clockOnRecords by container.repository.clockOnRecords.collectAsState()
    val reminders by container.repository.reminders.collectAsState()
    val mottos by container.repository.mottos.collectAsState()
    val subtasks by container.repository.subtasks.collectAsState()
    val tags by container.repository.tags.collectAsState()
    val dataLoaded by container.repository.isLoaded.collectAsState()
    val dataChangeTick by container.repository.dataChangeTick.collectAsState()
    val syncState by container.cloudSyncManager.uiState.collectAsState()

    val currentTimerTodoId by remember(container.timerEngine) {
        container.timerEngine.state
            .map { it.currentTodo?.id }
            .distinctUntilChanged()
    }.collectAsState(initial = null)

    val timerShell by remember(container.timerEngine) {
        container.timerEngine.state
            .map { TimerShellState(it.isActive, it.phase, it.isFullscreenVisible) }
            .distinctUntilChanged()
    }.collectAsState(initial = TimerShellState())

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {}

    LaunchedEffect(Unit) {
        if (!container.repository.isLoaded.value) {
            container.repository.reloadAll()
        }
    }
    LaunchedEffect(settings) {
        container.timerEngine.updateSettings(settings)
    }

    // 处理提醒通知点击直达对应待办计时
    LaunchedEffect(pendingStartTodoId, todos) {
        if (!pendingStartTodoId.isNullOrBlank() && todos.isNotEmpty()) {
            val target = todos.firstOrNull { it.id == pendingStartTodoId }
            if (target != null) {
                container.timerEngine.startTodo(target, settings)
            }
            onConsumeStartTodoId()
        }
    }

    // 处理实况通知/悬浮窗点击回到全屏计时页
    LaunchedEffect(pendingOpenTimer, timerShell) {
        if (pendingOpenTimer) {
            if (timerShell.isActive || timerShell.phase == TimerPhase.SUMMARY) {
                container.timerEngine.showFullscreen()
            }
            onConsumeOpenTimer()
        }
    }

    fun requestNotifPermissionOnce() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    val screenCornerRadii = remember(view) { readScreenCornerRadiiPx(view) }
    val appContext = context.applicationContext
    val snackbarState = remember(appContext) { GlazeSnackbarState(appContext) }

    val navStack = remember { mutableStateListOf<GlazeRoute>() }
    var navDirection by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPopped by remember { mutableStateOf<GlazeRoute?>(null) }
    val mainTransition = rememberNavTransitionState(initialValue = 0f)
    var replayOnboarding by remember { mutableStateOf(false) }

    fun pushRoute(route: GlazeRoute) {
        navDirection = NavStackDirection.Push
        navStack.add(route)
        GlazeDiagnostics.log("NAV", "pushRoute=${route.key} stack=${navStack.map { it.key }}")
    }

    fun popRoute() {
        if (navStack.isNotEmpty()) {
            navDirection = NavStackDirection.Pop
            lastPopped = navStack.removeAt(navStack.lastIndex)
            GlazeDiagnostics.log("NAV", "popRoute=${lastPopped?.key} stack=${navStack.map { it.key }}")
        }
    }

    LaunchedEffect(Unit) {
        GlazeDiagnostics.log(
            "APP",
            "startup radii=[${screenCornerRadii.topLeft},${screenCornerRadii.topRight},${screenCornerRadii.bottomRight},${screenCornerRadii.bottomLeft}] mat=${settings.materialLevel} theme=${settings.themeMode} dynBg=${settings.useDynamicBg}",
        )
    }

    GlazeTheme(settings = settings) {
        CompositionLocalProvider(LocalGlazeSnackbar provides snackbarState) {
            val scheme = NexioTheme.colorScheme
            val isDark = NexioTheme.isDark
            val layoutDirection = LocalLayoutDirection.current

            var activeTab by remember { mutableIntStateOf(0) }
            val mountedTabs = remember { mutableStateListOf(0) }
            var todoSegment by remember { mutableIntStateOf(0) }
            var timelineSegment by remember { mutableIntStateOf(0) }
            var timelineSelectedDate by remember { mutableStateOf(LocalDate.now()) }
            var timelineReverseOrder by remember { mutableStateOf(true) }
            var tabletSelectedTodoId by remember { mutableStateOf<String?>(null) }
            var tabletSelectedMeRoute by remember { mutableStateOf<GlazeRoute>(GlazeRoute.Appearance) }
            val currentWideMode = remember { mutableStateOf(false) }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
            var tabSettleTick by remember { mutableIntStateOf(0) }
            val navState = remember { TabletNavState(expanded = true) }

            LaunchedEffect(settingsReady, settings.tabletNavDefaultCollapsed) {
                if (settingsReady) {
                    navState.expanded = !settings.tabletNavDefaultCollapsed
                }
            }

            var showTodoSheet by remember { mutableStateOf(false) }
            var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
            var initialCollectionId by remember { mutableStateOf<String?>(null) }

            var showCollectionSheet by remember { mutableStateOf(false) }
            var editingCollection by remember { mutableStateOf<TodoCollection?>(null) }

            var showCountdownSheet by remember { mutableStateOf(false) }
            var editingCountdown by remember { mutableStateOf<FutureCountdown?>(null) }

            var showMergeDialog by remember { mutableStateOf(false) }
            var mergeSourceTodo by remember { mutableStateOf<TodoItem?>(null) }
            var showClockOnDialog by remember { mutableStateOf(false) }

            var showManualSessionDialog by remember { mutableStateOf(false) }
            var showSessionEditDialog by remember { mutableStateOf(false) }
            var editingSession by remember { mutableStateOf<FocusSession?>(null) }
            var showClockOnBackfillDialog by remember { mutableStateOf(false) }
            var backfillClockOnType by remember { mutableStateOf(ClockOnType.WAKE_UP) }
            var editingClockOnRecord by remember { mutableStateOf<ClockOnRecord?>(null) }
            var showRankingDrillDown by remember { mutableStateOf(false) }
            var activeRankingTarget by remember { mutableStateOf<RankingDrillDownTarget?>(null) }
            var showTagManagerDialog by remember { mutableStateOf(false) }
            var showQuickActionDialog by remember { mutableStateOf(false) }
            var quickActionTodo by remember { mutableStateOf<TodoItem?>(null) }

            var searchVisible by remember { mutableStateOf(false) }
            var searchExpanded by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }
            var meSearchExpanded by remember { mutableStateOf(false) }
            var meSearchQuery by remember { mutableStateOf("") }

            val todoListState = rememberLazyListState()
            val collectionListState = rememberLazyListState()
            val countdownListState = rememberLazyListState()
            val timelineListState = rememberLazyListState()
            val weekListState = rememberLazyListState()
            val statsListState = rememberLazyListState()
            val meListState = rememberLazyListState()

            // 4 个主 Tab 各自的折叠顶栏滚动行为（大标题随滚动丝滑折叠，不叠字）
            val todoScrollBehavior = rememberSharedScrollBehavior()
            val timelineScrollBehavior = rememberSharedScrollBehavior()
            val statsScrollBehavior = rememberSharedScrollBehavior()
            val meScrollBehavior = rememberSharedScrollBehavior()
            val currentScrollBehavior = when (activeTab) {
                0 -> todoScrollBehavior
                1 -> timelineScrollBehavior
                2 -> statsScrollBehavior
                else -> meScrollBehavior
            }

            fun selectTab(index: Int) {
                val target = index.coerceIn(0, 3)
                if (target !in mountedTabs) {
                    mountedTabs.add(target)
                }
                activeTab = target
                if (target != 3 && (meSearchExpanded || meSearchQuery.isNotEmpty())) {
                    meSearchExpanded = false
                    meSearchQuery = ""
                }
                scope.launch {
                    if (pagerState.currentPage != target || pagerState.currentPageOffsetFraction != 0f) {
                        pagerState.animateScrollToPage(
                            page = target,
                            animationSpec = pageSpring,
                        )
                    }
                }
            }

            // 首屏稳定后错峰后台预热其余 3 个 Tab，避免首次滑页构造大树卡帧
            LaunchedEffect(Unit) {
                delay(550L)
                for (tab in listOf(1, 3, 2)) {
                    if (tab !in mountedTabs) {
                        mountedTabs.add(tab)
                    }
                    delay(160L)
                }
            }

            // 单向同步：仅在手势滑动落地（settledPage）时回写 activeTab，杜绝动画乒乓
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settled ->
                        if (settled !in mountedTabs) {
                            mountedTabs.add(settled)
                        }
                        if (activeTab != settled) {
                            activeTab = settled
                            if (settled != 3 && (meSearchExpanded || meSearchQuery.isNotEmpty())) {
                                meSearchExpanded = false
                                meSearchQuery = ""
                            }
                        }
                    }
            }

            // 监听 HorizontalPager 滑动停稳瞬间，补录 1 帧玻璃采样
            LaunchedEffect(pagerState) {
                var wasScrolling = false
                snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
                    if (wasScrolling && !scrolling) {
                        tabSettleTick++
                    }
                    wasScrolling = scrolling
                }
            }

            // 「我的」页搜索框点击展开联动：平滑折叠大标题，搜索框随顶栏上移；收起时展开大标题
            LaunchedEffect(meSearchExpanded, activeTab) {
                if (activeTab == 3) {
                    if (meSearchExpanded) {
                        meScrollBehavior.collapse()
                    } else {
                        meScrollBehavior.expand()
                    }
                }
            }

            // 小组件深度跳转：直达待办详情
            LaunchedEffect(pendingOpenTodoDetailId, todos) {
                if (!pendingOpenTodoDetailId.isNullOrBlank() && todos.any { it.id == pendingOpenTodoDetailId }) {
                    if (currentWideMode.value) {
                        selectTab(0)
                        tabletSelectedTodoId = pendingOpenTodoDetailId
                    } else {
                        pushRoute(GlazeRoute.TodoDetail(pendingOpenTodoDetailId))
                    }
                    onConsumeOpenTodoDetailId()
                }
            }

            // 小组件深度跳转：快捷新建待办
            LaunchedEffect(pendingQuickAddTodo) {
                if (pendingQuickAddTodo) {
                    selectTab(0)
                    todoSegment = 0
                    editingTodo = null
                    initialCollectionId = null
                    showTodoSheet = true
                    onConsumeQuickAddTodo()
                }
            }

            // 小组件深度跳转：直达未来倒数日列表
            LaunchedEffect(pendingOpenCountdowns) {
                if (pendingOpenCountdowns) {
                    selectTab(0)
                    todoSegment = 2
                    onConsumeOpenCountdowns()
                }
            }

            fun openSettingRoute(route: GlazeRoute) {
                if (currentWideMode.value) {
                    tabletSelectedMeRoute = route
                } else {
                    pushRoute(route)
                }
            }

            fun openTodoDetail(item: TodoItem) {
                if (currentWideMode.value) {
                    tabletSelectedTodoId = item.id
                } else {
                    pushRoute(GlazeRoute.TodoDetail(item.id))
                }
            }

            val renderSettingRoute: @Composable (GlazeRoute) -> Unit = { route ->
                when (route) {
                    GlazeRoute.Appearance -> AppearanceSettingsScreen(
                        settings = settings,
                        onSelectThemeMode = { scope.launch { container.preferences.setThemeMode(it) } },
                        onSelectMaterialLevel = { scope.launch { container.preferences.setMaterialLevel(it) } },
                        onSelectAccentPreset = { scope.launch { container.preferences.setAccentPreset(it) } },
                        onSelectCustomAccent = { scope.launch { container.preferences.setCustomAccent(it) } },
                        onToggleDynamicBg = { scope.launch { container.preferences.setUseDynamicBg(it) } },
                        onToggleTabletNavDefaultCollapsed = {
                            scope.launch { container.preferences.setTabletNavDefaultCollapsed(it) }
                        },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.Widgets -> WidgetSettingsScreen(
                        settings = settings,
                        todos = todos,
                        checkIns = checkIns,
                        focusSessions = focusSessions,
                        countdowns = countdowns,
                        onSelectTransparency = {
                            scope.launch { container.preferences.setWidgetTransparency(it) }
                        },
                        onSelectDailyGoalMinutes = {
                            scope.launch { container.preferences.setWidgetDailyGoalMinutes(it) }
                        },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.TimerSettings -> TimerSettingsScreen(
                        settings = settings,
                        prefs = container.preferences,
                        scope = scope,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.AudioSettings -> AudioSettingsScreen(
                        settings = settings,
                        prefs = container.preferences,
                        audioManager = container.audioManager,
                        scope = scope,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.TodoPreferences -> TodoPreferencesScreen(
                        settings = settings,
                        tagsCount = tags.size,
                        onToggleDefaultHideNextDay = {
                            scope.launch { container.preferences.setDefaultHideNextDay(it) }
                        },
                        onToggleFixedSortOrder = {
                            scope.launch { container.preferences.setFixedSortOrder(it) }
                        },
                        onToggleHideStrikethrough = {
                            scope.launch { container.preferences.setHideStrikethrough(it) }
                        },
                        onToggleRememberExpand = {
                            scope.launch { container.preferences.setRememberCollectionExpand(it) }
                        },
                        onSelectGestureMode = {
                            scope.launch { container.preferences.setTodoGestureMode(it) }
                        },
                        onSelectLeftSwipeAction = {
                            scope.launch { container.preferences.setTodoLeftSwipeAction(it) }
                        },
                        onSelectRightSwipeAction = {
                            scope.launch { container.preferences.setTodoRightSwipeAction(it) }
                        },
                        onOpenTagManager = { showTagManagerDialog = true },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.Mottos -> MottoScreen(
                        mottos = mottos,
                        useDynamicBg = settings.useDynamicBg,
                        onAddMotto = { text -> scope.launch { container.repository.addMotto(text) } },
                        onDeleteMotto = { id -> scope.launch { container.repository.deleteMotto(id) } },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.BackupAndData -> BackupAndDataScreen(
                        backupManager = container.backupManager,
                        todosCount = todos.size,
                        collectionsCount = collections.size,
                        countdownsCount = countdowns.size,
                        sessions = focusSessions,
                        clockOnRecords = clockOnRecords,
                        clockOnCount = clockOnRecords.size,
                        checkInCount = checkIns.size,
                        remindersCount = reminders.size,
                        mottosCount = mottos.size,
                        subtasksCount = subtasks.size,
                        tagsCount = tags.size,
                        useDynamicBg = settings.useDynamicBg,
                        scope = scope,
                        onBack = { popRoute() },
                        syncState = syncState,
                        onOpenCloudSync = { openSettingRoute(GlazeRoute.CloudSync) },
                    )

                    GlazeRoute.CloudSync -> CloudSyncScreen(
                        syncManager = container.cloudSyncManager,
                        syncState = syncState,
                        useDynamicBg = settings.useDynamicBg,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.About -> AboutScreen(
                        useDynamicBg = settings.useDynamicBg,
                        onReplayOnboarding = { replayOnboarding = true },
                        onBack = { popRoute() },
                        updateChannel = settings.updateChannel,
                        giteeReleaseRepo = settings.giteeReleaseRepo,
                        onUpdateChannelChange = { ch, repo ->
                            scope.launch {
                                container.preferences.setUpdateChannel(ch)
                                container.preferences.setGiteeReleaseRepo(repo)
                            }
                        },
                    )

                    else -> Box(Modifier.fillMaxSize().background(scheme.surface))
                }
            }

            val renderTodoDetailContent: @Composable (TodoItem) -> Unit = { item ->
                TodoDetailScreen(
                    todo = item,
                    collections = collections,
                    checkIns = checkIns,
                    reminders = reminders.filter { it.todoId == item.id },
                    subtasks = subtasks.filter { it.todoId == item.id },
                    tags = tags,
                    useDynamicBg = settings.useDynamicBg,
                    onBack = { popRoute() },
                    onEdit = {
                        editingTodo = item
                        initialCollectionId = item.collectionId
                        showTodoSheet = true
                    },
                    onStartFocus = {
                        requestNotifPermissionOnce()
                        container.timerEngine.startTodo(item, settings)
                    },
                    onToggleComplete = {
                        scope.launch { container.repository.toggleTodoCompleted(item.id) }
                    },
                    onTogglePin = {
                        scope.launch { container.repository.toggleTodoPinned(item.id) }
                    },
                    onAddGoalProgress = { delta ->
                        scope.launch { container.repository.addGoalProgress(item.id, delta) }
                    },
                    onToggleHabitDate = { date ->
                        scope.launch { container.repository.toggleHabitCheckInForDate(item.id, date) }
                    },
                    onAddSubtask = { title ->
                        scope.launch { container.repository.addSubtask(item.id, title) }
                    },
                    onToggleSubtask = { stId ->
                        scope.launch { container.repository.toggleSubtask(stId) }
                    },
                    onDeleteSubtask = { stId ->
                        scope.launch { container.repository.deleteSubtask(stId) }
                    },
                    onMoveSubtask = { stId, up ->
                        val currentList = subtasks.filter { it.todoId == item.id }.map { it.id }.toMutableList()
                        val idx = currentList.indexOf(stId)
                        val targetIdx = if (up) idx - 1 else idx + 1
                        if (idx in currentList.indices && targetIdx in currentList.indices) {
                            val tmp = currentList[idx]
                            currentList[idx] = currentList[targetIdx]
                            currentList[targetIdx] = tmp
                            scope.launch { container.repository.reorderSubtasks(item.id, currentList) }
                        }
                    },
                    onAddReminder = { hour, minute, mask ->
                        requestNotifPermissionOnce()
                        val rem = TodoReminder(
                            todoId = item.id,
                            hour = hour,
                            minute = minute,
                            weekdayMask = mask,
                            enabled = true,
                        )
                        scope.launch {
                            container.repository.upsertReminder(rem)
                            ReminderScheduler.schedule(context, rem, item.title)
                            snackbarState.show("已设定 %02d:%02d 提醒".format(hour, minute))
                        }
                    },
                    onToggleReminder = { id, enabled ->
                        scope.launch {
                            container.repository.toggleReminder(id, enabled)
                            val target = reminders.firstOrNull { it.id == id }
                            if (target != null) {
                                if (enabled) {
                                    ReminderScheduler.schedule(context, target.copy(enabled = true), item.title)
                                } else {
                                    ReminderScheduler.cancel(context, id)
                                }
                            }
                        }
                    },
                    onDeleteReminder = { id ->
                        scope.launch {
                            ReminderScheduler.cancel(context, id)
                            container.repository.deleteReminder(id)
                        }
                    },
                    onOpenMerge = {
                        mergeSourceTodo = item
                        showMergeDialog = true
                    },
                    onDelete = {
                        scope.launch {
                            container.repository.deleteTodo(item.id)
                            if (currentWideMode.value) {
                                if (tabletSelectedTodoId == item.id) {
                                    tabletSelectedTodoId = null
                                }
                            } else {
                                popRoute()
                            }
                        }
                    },
                )
            }

            val meEntries = rememberMeSettingEntries(
                settings = settings,
                mottoCount = mottos.size,
                onOpenAppearance = {
                    GlazeDiagnostics.log("ME", "click 外观与玻璃材质")
                    openSettingRoute(GlazeRoute.Appearance)
                },
                onOpenTimerSettings = { openSettingRoute(GlazeRoute.TimerSettings) },
                onOpenAudioSettings = { openSettingRoute(GlazeRoute.AudioSettings) },
                onOpenTodoPreferences = { openSettingRoute(GlazeRoute.TodoPreferences) },
                onOpenMottos = { openSettingRoute(GlazeRoute.Mottos) },
                onOpenClockOnThresholds = { showClockOnDialog = true },
                onOpenBackupAndData = { openSettingRoute(GlazeRoute.BackupAndData) },
                onOpenAbout = { openSettingRoute(GlazeRoute.About) },
                onOpenCloudSync = { openSettingRoute(GlazeRoute.CloudSync) },
                onOpenWidgets = { openSettingRoute(GlazeRoute.Widgets) },
            )

            val bottomItems = remember {
                listOf(
                    BottomBarItem(icon = NexioIcons.Home, label = "待办"),
                    BottomBarItem(icon = NexioIcons.Recent, label = "时间轴"),
                    BottomBarItem(icon = NexioIcons.GridView, label = "统计"),
                    BottomBarItem(icon = NexioIcons.Settings, label = "我的"),
                )
            }
            val tabletItems = remember {
                listOf(
                    TabletNavItem(icon = NexioIcons.Home, label = "待办", inTopBar = true),
                    TabletNavItem(icon = NexioIcons.Recent, label = "时间轴", inTopBar = true),
                    TabletNavItem(icon = NexioIcons.GridView, label = "统计", inTopBar = true),
                    TabletNavItem(icon = NexioIcons.Settings, label = "我的", inTopBar = true),
                )
            }

            // 0.35x 降分辨率离屏采样，正文仍 1x 清晰上屏
            val pageBackdrop = rememberGlazeSampleBackdrop()
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val showTimerOverlay = timerShell.isFullscreenVisible && timerShell.phase != TimerPhase.IDLE
            val showOnboarding = (settingsReady && !settings.hasCompletedOnboarding) || replayOnboarding

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = scheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { scaffoldPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(scaffoldPadding),
                ) {
                    val pageVisible = LocalPageVisible.current
                    val contentFrozen = LocalContentFrozen.current

                    MainLayerTransition(mainTransition) {
                        val dynamicBgActive = settings.useDynamicBg &&
                            navStack.isEmpty() &&
                            !showTimerOverlay &&
                            !showOnboarding &&
                            pageVisible && !contentFrozen

                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val wide = maxWidth >= 840.dp
                            currentWideMode.value = wide
                            val expandedInset = maxOf(
                                maxWidth * 0.22f,
                                TabletNavDefaults.ExpandedMinWidth + TabletNavDefaults.SideInset,
                            )
                            val collapsedInset = TabletNavDefaults.RailWidth + TabletNavDefaults.SideInset
                            val insetStart = scaffoldPadding.calculateStartPadding(layoutDirection)
                            val insetEnd = scaffoldPadding.calculateEndPadding(layoutDirection)
                            val startPadding = when {
                                !wide -> 16.dp + insetStart
                                navState.topBarMode -> 16.dp + insetStart
                                navState.expanded -> expandedInset + 16.dp
                                else -> collapsedInset + 16.dp
                            }
                            val navRailInset = (startPadding - 16.dp).coerceAtLeast(0.dp)
                            val splitLeftFraction = when {
                                wide && activeTab == 0 && todoSegment != 2 -> 0.45f
                                wide && activeTab == 3 -> 0.38f
                                else -> 1f
                            }
                            val activeTabletTodo = remember(todos, tabletSelectedTodoId) {
                                todos.firstOrNull { it.id == tabletSelectedTodoId } ?: todos.firstOrNull()
                            }
                            val endPadding = (if (wide) 20.dp else 16.dp) + insetEnd
                            val showTopSearch = activeTab == 0 && todoSegment == 0 && searchVisible
                            val todoTargetExtraTop = if (showTopSearch) 114.dp else 56.dp
                            // 待办页搜索栏展开/收起高度使用 folmeSpring 平滑过渡（B16）
                            val animatedTodoExtraTop by animateDpAsState(
                                targetValue = todoTargetExtraTop,
                                animationSpec = folmeSpring(damping = 1.0f, response = 0.35f),
                                label = "TodoTopBarExtraHeight",
                            )
                            val baseTopInset = if (wide && navState.topBarMode) {
                                TabletNavDefaults.TopBarHeight + 8.dp
                            } else {
                                0.dp
                            }
                            val density = LocalDensity.current
                            val todoTopPadding = resolveTabTopPadding(
                                scrollBehavior = todoScrollBehavior,
                                hasLargeTitle = false,
                                statusBarTop = statusBarTop,
                                baseTopInset = baseTopInset,
                                extraTop = animatedTodoExtraTop,
                                densityPxToDp = { with(density) { it.toDp() } },
                            )
                            val timelineTopPadding = resolveTabTopPadding(
                                scrollBehavior = timelineScrollBehavior,
                                hasLargeTitle = false,
                                statusBarTop = statusBarTop,
                                baseTopInset = baseTopInset,
                                extraTop = 56.dp,
                                densityPxToDp = { with(density) { it.toDp() } },
                            )
                            val statsTopPadding = resolveTabTopPadding(
                                scrollBehavior = statsScrollBehavior,
                                hasLargeTitle = !wide,
                                statusBarTop = statusBarTop,
                                baseTopInset = baseTopInset,
                                extraTop = 0.dp,
                                densityPxToDp = { with(density) { it.toDp() } },
                            )
                            val meTopPadding = resolveTabTopPadding(
                                scrollBehavior = meScrollBehavior,
                                hasLargeTitle = !wide,
                                statusBarTop = statusBarTop,
                                baseTopInset = baseTopInset,
                                extraTop = 8.dp,
                                densityPxToDp = { with(density) { it.toDp() } },
                            )
                            val activeHasLargeTitle = activeTab >= 2 && !wide
                            val activeReportedPx = currentScrollBehavior.currentHeightPx
                            val activeBarHeight = if (activeTab == 0 || activeTab == 1) {
                                CollapsibleTopAppBarDefaults.CollapsedHeight
                            } else if (activeReportedPx > 0f) {
                                with(density) { activeReportedPx.toDp() }
                            } else if (activeHasLargeTitle) {
                                96.dp
                            } else {
                                CollapsibleTopAppBarDefaults.CollapsedHeight
                            }
                            val activeExtraTop = when (activeTab) {
                                0 -> animatedTodoExtraTop
                                1 -> 56.dp
                                else -> 0.dp
                            }
                            val extraMiniBarSpace = if (timerShell.isActive && !showTimerOverlay) 88.dp else 0.dp
                            val contentBottomPadding = (if (wide) navBarBottom + 28.dp else navBarBottom + 104.dp) + extraMiniBarSpace
                            val navSampleTrack = remember(wide, navState) {
                                { if (wide) navState.expandProgress.floatValue else 0f }
                            }

                            // 监听所有主 Tab 列表滚动停稳瞬间（零组合期像素订阅，彻底告别 120fps 全树重组）
                            val scrollSettleTick = rememberScrollSettleTick(
                                todoListState,
                                collectionListState,
                                countdownListState,
                                timelineListState,
                                weekListState,
                                statsListState,
                                meListState,
                            )
                            val hasOverlayRoute = navStack.isNotEmpty()

                            // recordKey 不含 activeTab 与 firstVisibleItem*（滚动期间由 mustRecord 零重组驱动，停稳补录 1 帧）
                            val mainRecordKey = remember(
                                todoSegment,
                                timelineSegment,
                                timelineSelectedDate,
                                timelineReverseOrder,
                                searchVisible,
                                searchExpanded,
                                searchQuery,
                                isDark,
                                settings.accentPresetId,
                                settings.customAccentArgb,
                                settings.useDynamicBg,
                                settings.materialLevel,
                                dataChangeTick,
                                todoTopPadding,
                                timelineTopPadding,
                                statsTopPadding,
                                meTopPadding,
                                contentBottomPadding,
                                startPadding,
                                scrollSettleTick,
                                tabSettleTick,
                                activeTab,
                                hasOverlayRoute,
                                tabletSelectedTodoId,
                                tabletSelectedMeRoute.key,
                            ) {
                                listOf(
                                    todoSegment,
                                    timelineSegment,
                                    timelineSelectedDate,
                                    timelineReverseOrder,
                                    searchVisible,
                                    searchExpanded,
                                    searchQuery,
                                    isDark,
                                    settings.accentPresetId,
                                    settings.customAccentArgb,
                                    settings.useDynamicBg,
                                    settings.materialLevel,
                                    dataChangeTick,
                                    todoTopPadding,
                                    timelineTopPadding,
                                    statsTopPadding,
                                    meTopPadding,
                                    contentBottomPadding,
                                    startPadding,
                                    scrollSettleTick,
                                    tabSettleTick,
                                    activeTab,
                                    hasOverlayRoute,
                                    tabletSelectedTodoId,
                                    tabletSelectedMeRoute.key,
                                )
                            }
                            val effectiveUseDynamicBg = settingsReady && settings.useDynamicBg
                            var bgTransitionActive by remember { mutableStateOf(false) }
                            LaunchedEffect(
                                isDark,
                                effectiveUseDynamicBg,
                                settings.accentPresetId,
                                settings.customAccentArgb,
                            ) {
                                bgTransitionActive = true
                                kotlinx.coroutines.delay(680L)
                                bgTransitionActive = false
                            }
                            val mainMustRecord = remember(
                                todoListState,
                                collectionListState,
                                countdownListState,
                                timelineListState,
                                weekListState,
                                statsListState,
                                meListState,
                                todoScrollBehavior,
                                timelineScrollBehavior,
                                statsScrollBehavior,
                                meScrollBehavior,
                                navState,
                                wide,
                                hasOverlayRoute,
                                showTimerOverlay,
                                showOnboarding,
                            ) {
                                {
                                    !hasOverlayRoute && !showTimerOverlay && !showOnboarding && (
                                        bgTransitionActive ||
                                            pagerState.isScrollInProgress ||
                                            todoListState.isScrollInProgress ||
                                            collectionListState.isScrollInProgress ||
                                            countdownListState.isScrollInProgress ||
                                            timelineListState.isScrollInProgress ||
                                            weekListState.isScrollInProgress ||
                                            statsListState.isScrollInProgress ||
                                            meListState.isScrollInProgress ||
                                            todoScrollBehavior.edge.overScrollPx != 0f ||
                                            timelineScrollBehavior.edge.overScrollPx != 0f ||
                                            statsScrollBehavior.edge.overScrollPx != 0f ||
                                            meScrollBehavior.edge.overScrollPx != 0f ||
                                            (wide && navState.expandProgress.floatValue in 0.001f..0.999f)
                                        )
                                }
                            }

                            // === 1. 录制层：光栅化缓存极光背景 + 4 页内容（静止零重录，滚动零 AGSL 着色器重算） ===
                            val meSearchBgBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.25f)
                            val staticBgRecordKey = remember(
                                isDark,
                                effectiveUseDynamicBg,
                                settings.accentPresetId,
                                settings.customAccentArgb,
                            ) {
                                listOf(
                                    isDark,
                                    effectiveUseDynamicBg,
                                    settings.accentPresetId,
                                    settings.customAccentArgb,
                                )
                            }
                            val staticBgMustRecord = remember { { bgTransitionActive } }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(scheme.surface)
                                    .layerBackdrop(
                                        backdrop = pageBackdrop,
                                        recordKey = mainRecordKey,
                                        mustRecord = mainMustRecord,
                                    ),
                            ) {
                                GlazeStaticAuroraBackground(
                                    isDark = isDark,
                                    effectBackground = effectiveUseDynamicBg,
                                    isFullSize = true,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .layerBackdrop(
                                            backdrop = meSearchBgBackdrop,
                                            recordKey = staticBgRecordKey,
                                            mustRecord = staticBgMustRecord,
                                        ),
                                ) {}
                                GlassMeltGroup(
                                    config = remember { GlassMeltConfig(enabled = false) },
                                ) {
                                    CompositionLocalProvider(
                                        LocalGlazeAuroraBackdrop provides if (effectiveUseDynamicBg) meSearchBgBackdrop else null,
                                    ) {
                                    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                                        HorizontalPager(
                                            state = pagerState,
                                            beyondViewportPageCount = 1,
                                            userScrollEnabled = !meSearchExpanded && !searchExpanded,
                                            modifier = Modifier.fillMaxSize(),
                                        ) { index ->
                                            if (index in mountedTabs || index == pagerState.currentPage) {
                                                Box(Modifier.fillMaxSize()) {
                                                        when (index) {
                                                            0 -> TodoMainTabContent(
                                                                segmentIndex = todoSegment,
                                                                todos = todos,
                                                                collections = collections,
                                                                checkIns = checkIns,
                                                                countdowns = countdowns,
                                                                subtasks = subtasks,
                                                                tags = tags,
                                                                settings = settings,
                                                                topPadding = todoTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                horizontalPadding = endPadding,
                                                                startPadding = startPadding,
                                                                searchQuery = searchQuery,
                                                                onOpenDetail = { openTodoDetail(it) },
                                                                onEditTodo = {
                                                                    editingTodo = it
                                                                    initialCollectionId = it.collectionId
                                                                    showTodoSheet = true
                                                                },
                                                                onToggleComplete = { id ->
                                                                    scope.launch { container.repository.toggleTodoCompleted(id) }
                                                                },
                                                                onToggleHabitToday = { id ->
                                                                    scope.launch { container.repository.toggleHabitCheckInForDate(id) }
                                                                },
                                                                onTogglePin = { id ->
                                                                    scope.launch { container.repository.toggleTodoPinned(id) }
                                                                },
                                                                onRequestMerge = {
                                                                    mergeSourceTodo = it
                                                                    showMergeDialog = true
                                                                },
                                                                onDeleteTodo = { id ->
                                                                    scope.launch { container.repository.deleteTodo(id) }
                                                                },
                                                                onToggleSubtask = { stId ->
                                                                    scope.launch { container.repository.toggleSubtask(stId) }
                                                                },
                                                                onAddSubtask = { todoId, title ->
                                                                    scope.launch { container.repository.addSubtask(todoId, title) }
                                                                },
                                                                onOpenTagManager = { showTagManagerDialog = true },
                                                                onLongPressTodo = { item ->
                                                                    quickActionTodo = item
                                                                    showQuickActionDialog = true
                                                                },
                                                                onOpenSort = { pushRoute(GlazeRoute.SortTodos) },
                                                                onStartTimerHint = { item ->
                                                                    requestNotifPermissionOnce()
                                                                    container.timerEngine.startTodo(item, settings)
                                                                },
                                                                onStartCollectionFocus = { col, children ->
                                                                    requestNotifPermissionOnce()
                                                                    container.timerEngine.startCollection(col, children, settings)
                                                                },
                                                                onAddTodoInCollection = { colId ->
                                                                    editingTodo = null
                                                                    initialCollectionId = colId
                                                                    showTodoSheet = true
                                                                },
                                                                onToggleCollectionExpand = { id, expanded ->
                                                                    scope.launch {
                                                                        container.repository.toggleCollectionExpanded(id, expanded)
                                                                    }
                                                                },
                                                                onEditCollection = {
                                                                    editingCollection = it
                                                                    showCollectionSheet = true
                                                                },
                                                                onDeleteCollection = { id ->
                                                                    scope.launch { container.repository.deleteCollection(id) }
                                                                },
                                                                onEditCountdown = {
                                                                    editingCountdown = it
                                                                    showCountdownSheet = true
                                                                },
                                                                onToggleCountdownShowOnTimer = { id ->
                                                                    scope.launch { container.repository.toggleFutureShowOnTimer(id) }
                                                                },
                                                                onToggleCountdownDone = { id ->
                                                                    scope.launch { container.repository.toggleFutureCompleted(id) }
                                                                },
                                                                onDeleteCountdown = { id ->
                                                                    scope.launch { container.repository.deleteFutureCountdown(id) }
                                                                },
                                                                isWide = wide,
                                                                selectedTodoId = activeTabletTodo?.id,
                                                                rightDetailPane = if (wide) {
                                                                    {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxSize()
                                                                                .padding(top = baseTopInset),
                                                                        ) {
                                                                            val detailTodo = activeTabletTodo
                                                                            if (detailTodo != null) {
                                                                                CompositionLocalProvider(
                                                                                    LocalEmbeddedInSplitPane provides true,
                                                                                    LocalOverlayDialogBackdrop provides pageBackdrop,
                                                                                ) {
                                                                                    composeKey(detailTodo.id) {
                                                                                        renderTodoDetailContent(detailTodo)
                                                                                    }
                                                                                }
                                                                            } else {
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .fillMaxSize()
                                                                                        .padding(24.dp),
                                                                                    contentAlignment = Alignment.Center,
                                                                                ) {
                                                                                    GlazeEmptyCard(
                                                                                        icon = NexioIcons.Tasks,
                                                                                        title = "选择一项待办",
                                                                                        subtitle = "在左侧列表中点选任意待办即可查看详情与提醒",
                                                                                    )
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                } else null,
                                                                todoListState = todoListState,
                                                                collectionListState = collectionListState,
                                                                countdownListState = countdownListState,
                                                                scrollBehavior = todoScrollBehavior,
                                                                dataLoaded = dataLoaded,
                                                            )

                                                            1 -> TimelineMainTab(
                                                                segmentIndex = timelineSegment,
                                                                selectedDate = timelineSelectedDate,
                                                                onSelectDate = { timelineSelectedDate = it },
                                                                reverseOrder = timelineReverseOrder,
                                                                focusSessions = focusSessions,
                                                                clockOnRecords = clockOnRecords,
                                                                todos = todos,
                                                                collections = collections,
                                                                topPadding = timelineTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                startPadding = startPadding,
                                                                endPadding = endPadding,
                                                                onOpenManualAdd = { showManualSessionDialog = true },
                                                                onEditSession = {
                                                                    editingSession = it
                                                                    showSessionEditDialog = true
                                                                },
                                                                onEditClockOn = { rec ->
                                                                    editingClockOnRecord = rec
                                                                    backfillClockOnType = rec.type
                                                                    showClockOnBackfillDialog = true
                                                                },
                                                                onBackfillClockOn = { type ->
                                                                    editingClockOnRecord = null
                                                                    backfillClockOnType = type
                                                                    showClockOnBackfillDialog = true
                                                                },
                                                                isWide = wide,
                                                                listState = timelineListState,
                                                                weekListState = weekListState,
                                                                scrollBehavior = timelineScrollBehavior,
                                                            )

                                                            2 -> StatsMainTab(
                                                                focusSessions = focusSessions,
                                                                clockOnRecords = clockOnRecords,
                                                                todos = todos,
                                                                collections = collections,
                                                                settings = settings,
                                                                topPadding = statsTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                startPadding = startPadding,
                                                                endPadding = endPadding,
                                                                onChangeTrendRange = { days ->
                                                                    scope.launch { container.preferences.setStatsTrendRangeDays(days) }
                                                                },
                                                                onToggleTrendCurved = { curved ->
                                                                    scope.launch { container.preferences.setStatsTrendCurved(curved) }
                                                                },
                                                                onToggleStatsUnitHours = { useHours ->
                                                                    scope.launch { container.preferences.setStatsUnitHours(useHours) }
                                                                },
                                                                onOpenClockOnBackfill = { type ->
                                                                    editingClockOnRecord = null
                                                                    backfillClockOnType = type
                                                                    showClockOnBackfillDialog = true
                                                                },
                                                                onJumpWeekOverview = {
                                                                    timelineSegment = 1
                                                                    selectTab(1)
                                                                },
                                                                onOpenRankingDrillDown = { target ->
                                                                    activeRankingTarget = target
                                                                    showRankingDrillDown = true
                                                                },
                                                                isWide = wide,
                                                                listState = statsListState,
                                                                scrollBehavior = statsScrollBehavior,
                                                            )

                                                            else -> MeMainTab(
                                                                entries = meEntries,
                                                                searchQuery = meSearchQuery,
                                                                onSearchQueryChange = { meSearchQuery = it },
                                                                searchExpanded = meSearchExpanded,
                                                                onSearchExpandedChange = { meSearchExpanded = it },
                                                                searchBackdrop = meSearchBgBackdrop,
                                                                searchBackdropAlpha = if (effectiveUseDynamicBg) 1f else 0f,
                                                                topPadding = meTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                startPadding = startPadding,
                                                                endPadding = endPadding,
                                                                onOpenAbout = { openSettingRoute(GlazeRoute.About) },
                                                                syncState = syncState,
                                                                onOpenCloudSync = { openSettingRoute(GlazeRoute.CloudSync) },
                                                                selectedRouteKey = tabletSelectedMeRoute.key,
                                                                isWide = wide,
                                                                rightSettingPane = if (wide) {
                                                                    {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxSize()
                                                                                .padding(top = baseTopInset),
                                                                        ) {
                                                                            CompositionLocalProvider(
                                                                                LocalEmbeddedInSplitPane provides true,
                                                                                LocalOverlayDialogBackdrop provides pageBackdrop,
                                                                            ) {
                                                                                composeKey(tabletSelectedMeRoute.key) {
                                                                                    renderSettingRoute(tabletSelectedMeRoute)
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                } else null,
                                                                listState = meListState,
                                                                scrollBehavior = meScrollBehavior,
                                                            )
                                                        }
                                                }
                                            } else {
                                                Box(Modifier.fillMaxSize())
                                            }
                                        }
                                    }
                                    }
                                }
                            }

                            // === 2. 渐进模糊 + 顶栏（待办/时间轴为 30.sp 固定大字号与右侧按钮对齐；统计/我的为可折叠大标题） ===
                            val topBarMaterial = rememberTopBarMaterialState(currentScrollBehavior)
                            val targetTopBlurHeight = statusBarTop + activeBarHeight + baseTopInset + activeExtraTop + if (activeTab < 2) 8.dp else 0.dp
                            val animatedTopBlurHeight by animateDpAsState(
                                targetValue = targetTopBlurHeight,
                                animationSpec = tween(durationMillis = 180),
                                label = "TopBlurHeight",
                            )
                            if (wide && splitLeftFraction < 1f) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .padding(start = navRailInset),
                                ) {
                                    ProgressiveBlurTopBar(
                                        backdrop = pageBackdrop,
                                        height = animatedTopBlurHeight,
                                        sampleTrack = navSampleTrack,
                                        modifier = Modifier.weight(splitLeftFraction),
                                    ) {}
                                    Spacer(Modifier.weight(1f - splitLeftFraction))
                                }
                            } else {
                                ProgressiveBlurTopBar(
                                    backdrop = pageBackdrop,
                                    height = animatedTopBlurHeight,
                                    sampleTrack = navSampleTrack,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth(),
                                ) {}
                            }

                            val topBarStartPad = if (wide && splitLeftFraction < 1f) 16.dp else startPadding
                            val topBarEndPad = if (wide && splitLeftFraction < 1f) 10.dp else endPadding
                            val topBarContainerModifier = if (wide && splitLeftFraction < 1f) {
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(top = baseTopInset, start = navRailInset)
                            } else {
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(top = baseTopInset)
                            }

                            Box(modifier = topBarContainerModifier) {
                                val topBarContent: @Composable () -> Unit = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // 按 Tab 彻底拆分顶栏分支：消除 Crossfade 同时挂载 104dp 大标题与 56dp 小标题造成分段栏瞬移闪现
                                        when (activeTab) {
                                            0 -> {
                                                val btnAlpha = topBarMaterial.alpha()
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                        .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                        .padding(start = topBarStartPad, end = topBarEndPad),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    NexioText(
                                                        text = "Glaze",
                                                        fontSize = 30.sp,
                                                        fontWeight = FontWeight.Normal,
                                                        color = scheme.onSurface,
                                                        maxLines = 1,
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(if (wide && splitLeftFraction < 1f) 6.dp else 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (todoSegment == 0) {
                                                            IconButton(
                                                                onClick = {
                                                                    searchVisible = !searchVisible
                                                                    if (!searchVisible) {
                                                                        searchExpanded = false
                                                                        searchQuery = ""
                                                                    }
                                                                },
                                                                backdrop = pageBackdrop,
                                                                icon = NexioIcons.Search,
                                                                contentDescription = "搜索待办",
                                                                backdropAlpha = btnAlpha,
                                                                shadowAlpha = btnAlpha,
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { pushRoute(GlazeRoute.Breathe) },
                                                            backdrop = pageBackdrop,
                                                            icon = NexioIcons.Stopwatch,
                                                            contentDescription = "小憩呼吸",
                                                            backdropAlpha = btnAlpha,
                                                            shadowAlpha = btnAlpha,
                                                        )
                                                        IconButton(
                                                            onClick = { showClockOnDialog = true },
                                                            backdrop = pageBackdrop,
                                                            icon = NexioIcons.Alarm,
                                                            contentDescription = "作息打卡",
                                                            backdropAlpha = btnAlpha,
                                                            shadowAlpha = btnAlpha,
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                when (todoSegment) {
                                                                    0 -> {
                                                                        editingTodo = null
                                                                        initialCollectionId = null
                                                                        showTodoSheet = true
                                                                    }
                                                                    1 -> {
                                                                        editingCollection = null
                                                                        showCollectionSheet = true
                                                                    }
                                                                    else -> {
                                                                        editingCountdown = null
                                                                        showCountdownSheet = true
                                                                    }
                                                                }
                                                            },
                                                            backdrop = pageBackdrop,
                                                            icon = NexioIcons.Add,
                                                            contentDescription = "新建",
                                                            backdropAlpha = btnAlpha,
                                                            shadowAlpha = btnAlpha,
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = topBarStartPad, end = topBarEndPad, top = 4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    SegmentedControl(
                                                        options = listOf("待办", "待办集", "倒数日"),
                                                        selectedIndex = todoSegment,
                                                        onSelect = { todoSegment = it },
                                                        backdrop = pageBackdrop,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    if (showTopSearch) {
                                                        val searchMatches = remember(todos, searchQuery) {
                                                            val q = searchQuery.trim()
                                                            if (q.isEmpty()) emptyList()
                                                            else todos.filter {
                                                                it.title.contains(q, ignoreCase = true) ||
                                                                    it.note.contains(q, ignoreCase = true)
                                                            }.take(6)
                                                        }
                                                        SearchBar(
                                                            inputField = {
                                                                InputField(
                                                                    query = searchQuery,
                                                                    onQueryChange = { searchQuery = it },
                                                                    onSearch = { searchExpanded = false },
                                                                    expanded = searchExpanded,
                                                                    onExpandedChange = { searchExpanded = it },
                                                                    label = "搜索待办名称或备注",
                                                                    backdrop = pageBackdrop,
                                                                    backdropAlpha = 1f,
                                                                )
                                                            },
                                                            expanded = searchExpanded,
                                                            onExpandedChange = { searchExpanded = it },
                                                            actionIcon = NexioIcons.Basic.Close,
                                                            onActionClick = {
                                                                searchExpanded = false
                                                                searchVisible = false
                                                                searchQuery = ""
                                                            },
                                                            backdrop = pageBackdrop,
                                                            backdropAlpha = 1f,
                                                            insideMargin = DpSize(0.dp, 0.dp),
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            if (searchQuery.isNotBlank()) {
                                                                Card(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(top = 8.dp),
                                                                    insideMargin = PaddingValues(0.dp),
                                                                ) {
                                                                    if (searchMatches.isEmpty()) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(vertical = 18.dp),
                                                                            contentAlignment = Alignment.Center,
                                                                        ) {
                                                                            NexioText(
                                                                                text = "未找到匹配待办",
                                                                                style = NexioTheme.textStyles.footnote1,
                                                                                color = scheme.onSurfaceVariantSummary,
                                                                            )
                                                                        }
                                                                    } else {
                                                                        searchMatches.forEach { item ->
                                                                            BasicComponent(
                                                                                title = item.title,
                                                                                summary = item.note.ifBlank { item.type.label },
                                                                                onClick = {
                                                                                    searchExpanded = false
                                                                                    openTodoDetail(item)
                                                                                },
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            1 -> {
                                                val btnAlpha = topBarMaterial.alpha()
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                                                        .height(CollapsibleTopAppBarDefaults.CollapsedHeight)
                                                        .padding(start = startPadding, end = endPadding),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    NexioText(
                                                        text = "时间轴",
                                                        fontSize = 30.sp,
                                                        fontWeight = FontWeight.Normal,
                                                        color = scheme.onSurface,
                                                        maxLines = 1,
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (timelineSegment == 0) {
                                                            IconButton(
                                                                onClick = { timelineSelectedDate = LocalDate.now() },
                                                                backdrop = pageBackdrop,
                                                                icon = NexioIcons.Reset,
                                                                contentDescription = "回到今日",
                                                                backdropAlpha = btnAlpha,
                                                                shadowAlpha = btnAlpha,
                                                            )
                                                            IconButton(
                                                                onClick = { timelineReverseOrder = !timelineReverseOrder },
                                                                backdrop = pageBackdrop,
                                                                icon = NexioIcons.Sort,
                                                                contentDescription = "切换正倒序",
                                                                backdropAlpha = btnAlpha,
                                                                shadowAlpha = btnAlpha,
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { showManualSessionDialog = true },
                                                            backdrop = pageBackdrop,
                                                            icon = NexioIcons.Add,
                                                            contentDescription = "补录专注",
                                                            backdropAlpha = btnAlpha,
                                                            shadowAlpha = btnAlpha,
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = startPadding, end = endPadding, top = 4.dp),
                                                ) {
                                                    SegmentedControl(
                                                        options = listOf("时间轴", "周纵览"),
                                                        selectedIndex = timelineSegment,
                                                        onSelect = { timelineSegment = it },
                                                        backdrop = pageBackdrop,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }

                                            2 -> {
                                                key(2) {
                                                    CollapsibleTopAppBar(
                                                        title = "统计",
                                                        largeTitle = "统计",
                                                        showLargeTitle = !wide,
                                                        titleStartAligned = wide,
                                                        titleModifier = if (wide && !navState.topBarMode) {
                                                            Modifier.padding(start = navRailInset)
                                                        } else {
                                                            Modifier
                                                        },
                                                        scrollBehavior = statsScrollBehavior,
                                                    )
                                                }
                                            }

                                            else -> {
                                                key(3) {
                                                    CollapsibleTopAppBar(
                                                        title = "我的",
                                                        largeTitle = "我的",
                                                        showLargeTitle = !wide,
                                                        titleStartAligned = wide,
                                                        titleModifier = if (wide && splitLeftFraction < 1f) {
                                                            Modifier
                                                        } else if (wide && !navState.topBarMode) {
                                                            Modifier.padding(start = navRailInset)
                                                        } else {
                                                            Modifier
                                                        },
                                                        scrollBehavior = meScrollBehavior,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (wide && splitLeftFraction < 1f) {
                                    Row(Modifier.fillMaxWidth()) {
                                        Box(Modifier.weight(splitLeftFraction)) {
                                            topBarContent()
                                        }
                                        Spacer(Modifier.weight(1f - splitLeftFraction))
                                    }
                                } else {
                                    topBarContent()
                                }
                            }

                            // === 3. 后台运行中的悬浮计时胶囊（移除外层 AnimatedVisibility，杜绝 graphicsLayer 合成黑边/遮盖） ===
                            if (timerShell.isActive && !showTimerOverlay) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                            start = if (wide) startPadding else 16.dp,
                                            end = 16.dp,
                                            bottom = if (wide) navBarBottom + 18.dp else navBarBottom + 94.dp,
                                        ),
                                ) {
                                    FloatingTimerMiniBar(
                                        timerStateFlow = container.timerEngine.state,
                                        backdrop = pageBackdrop,
                                        onExpand = { container.timerEngine.showFullscreen() },
                                    )
                                }
                            }

                            // === 4. 底栏（按小米音箱参考图加宽加高调整）/ 平板侧栏 ===
                            if (wide) {
                                TabletNavigation(
                                    items = tabletItems,
                                    selectedIndex = activeTab,
                                    onSelect = { selectTab(it) },
                                    backdrop = pageBackdrop,
                                    state = navState,
                                    screenCornerRadiusPx = screenCornerRadii.maxRadius,
                                    navigationLabel = "Glaze",
                                    topInset = statusBarTop + 12.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                BottomBar(
                                    items = bottomItems,
                                    selectedIndex = activeTab,
                                    onSelect = { selectTab(it) },
                                    backdrop = pageBackdrop,
                                    height = 62.dp,
                                    tabWidthFraction = 0.221f,
                                    iconSize = 27.dp,
                                    labelFontSize = 13.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                            start = 8.dp,
                                            end = 8.dp,
                                            bottom = navBarBottom + 12.dp,
                                        ),
                                )
                            }
                        }
                    }

                    // === 5. 二级页面栈 ===
                    NexioNavStack(
                        routes = navStack.toList(),
                        current = navStack.lastOrNull(),
                        direction = navDirection,
                        lastPopped = lastPopped,
                        routeKey = { it.key },
                        mainTransition = mainTransition,
                        screenCornerRadii = screenCornerRadii,
                        onBack = { popRoute() },
                        predictiveBackEnabled = { false },
                    ) { _, route ->
                        when (route) {
                            is GlazeRoute.TodoDetail -> {
                                val item = todos.firstOrNull { it.id == route.todoId }
                                if (item != null) {
                                    renderTodoDetailContent(item)
                                } else {
                                    Box(Modifier.fillMaxSize().background(scheme.surface))
                                }
                            }

                            GlazeRoute.SortTodos -> SortTodoScreen(
                                todos = todos,
                                useDynamicBg = settings.useDynamicBg,
                                onSaveOrder = { orderedIds ->
                                    scope.launch {
                                        container.repository.reorderTodos(orderedIds)
                                        popRoute()
                                    }
                                },
                                onBack = { popRoute() },
                            )

                            GlazeRoute.Breathe -> BreatheScreen(
                                onBack = { popRoute() },
                            )

                            else -> renderSettingRoute(route)
                        }
                    }

                    // === 6. 全屏专注计时页覆盖层（NexioUI folmeSpring 垂直滑入滑出，零 alpha/scale 黑边） ===
                    AnimatedVisibility(
                        visible = showTimerOverlay,
                        enter = slideInVertically(
                            animationSpec = folmeSpring(damping = 0.92f, response = 0.36f),
                        ) { it },
                        exit = slideOutVertically(
                            animationSpec = folmeSpring(damping = 0.95f, response = 0.32f),
                        ) { it },
                    ) {
                        FocusTimerScreen(
                            timerStateFlow = container.timerEngine.state,
                            settings = settings,
                            mottos = mottos,
                            countdowns = countdowns,
                            onMinimize = { container.timerEngine.minimizeFullscreen() },
                            onPause = { container.timerEngine.pause() },
                            onResume = { container.timerEngine.resume() },
                            onFinishEarly = { container.timerEngine.finishEarly() },
                            onAbandon = { reason -> container.timerEngine.abandon(reason) },
                            onSkipBreak = { container.timerEngine.skipBreak() },
                            onOpenBreathe = {
                                container.timerEngine.minimizeFullscreen()
                                pushRoute(GlazeRoute.Breathe)
                            },
                            onToggleBgmMute = { container.timerEngine.toggleBgmTempMute() },
                            onCycleClockStyle = {
                                val styles = ClockStyle.entries
                                val next = styles[(styles.indexOf(settings.clockStyle) + 1) % styles.size]
                                scope.launch { container.preferences.setClockStyle(next) }
                                snackbarState.show("时钟风格：${next.label}")
                            },
                            onSaveReflection = { sid, text ->
                                scope.launch { container.repository.updateSessionReflection(sid, text) }
                            },
                            onAddCustomGoalProgress = { todoId, delta ->
                                scope.launch { container.repository.addGoalProgress(todoId, delta) }
                            },
                            onDismissSummary = { container.timerEngine.dismissSummary() },
                            currentTodoSubtasks = remember(subtasks, currentTimerTodoId) {
                                if (currentTimerTodoId == null) emptyList()
                                else subtasks.filter { it.todoId == currentTimerTodoId }
                            },
                            onToggleSubtask = { stId ->
                                scope.launch { container.repository.toggleSubtask(stId) }
                            },
                        )
                    }

                    // === 7. 首次欢迎引导覆盖层（使用库 OOBE 淡出时序） ===
                    AnimatedVisibility(
                        visible = showOnboarding,
                        enter = fadeIn(tween(durationMillis = OOBE_HOME_FADE_MILLIS)),
                        exit = fadeOut(
                            tween(
                                durationMillis = OOBE_HOME_FADE_MILLIS,
                                delayMillis = OOBE_HOME_FADE_DELAY_MILLIS,
                            ),
                        ),
                    ) {
                        OnboardingScreen(
                            settings = settings,
                            onSelectMaterialLevel = { scope.launch { container.preferences.setMaterialLevel(it) } },
                            onSelectThemeMode = { scope.launch { container.preferences.setThemeMode(it) } },
                            onSelectAccentPreset = { scope.launch { container.preferences.setAccentPreset(it) } },
                            onToggleDynamicBg = { scope.launch { container.preferences.setUseDynamicBg(it) } },
                            onSelectClockStyle = { scope.launch { container.preferences.setClockStyle(it) } },
                            onSelectDefaultFocusMinutes = {
                                scope.launch { container.preferences.setDefaultFocusMinutes(it) }
                            },
                            onSelectTimerBgMode = { scope.launch { container.preferences.setTimerBgMode(it) } },
                            onToggleDefaultHideNextDay = {
                                scope.launch { container.preferences.setDefaultHideNextDay(it) }
                            },
                            onToggleFixedSortOrder = {
                                scope.launch { container.preferences.setFixedSortOrder(it) }
                            },
                            onToggleHideStrikethrough = {
                                scope.launch { container.preferences.setHideStrikethrough(it) }
                            },
                            onToggleRememberExpand = {
                                scope.launch { container.preferences.setRememberCollectionExpand(it) }
                            },
                            onFinish = {
                                replayOnboarding = false
                                scope.launch { container.preferences.setOnboardingCompleted(true) }
                            },
                        )
                    }

                    // === 8. 全局弹窗与响应式底部弹层 ===
                    TodoEditorSheet(
                        show = showTodoSheet,
                        editing = editingTodo,
                        initialCollectionId = initialCollectionId,
                        defaultHideNextDay = settings.defaultHideNextDay,
                        defaultFocusMinutes = settings.defaultFocusMinutes,
                        defaultShortBreakMinutes = settings.defaultShortBreakMinutes,
                        defaultLongBreakMinutes = settings.defaultLongBreakMinutes,
                        collections = collections,
                        tags = tags,
                        pageBackdrop = pageBackdrop,
                        onOpenTagManager = { showTagManagerDialog = true },
                        onSave = { item, initialSubtasks ->
                            scope.launch {
                                container.repository.upsertTodo(item)
                                if (editingTodo == null && initialSubtasks.isNotEmpty()) {
                                    container.repository.replaceSubtasksForNewTodo(item.id, initialSubtasks)
                                }
                                showTodoSheet = false
                                editingTodo = null
                            }
                        },
                        onDismiss = {
                            showTodoSheet = false
                            editingTodo = null
                        },
                    )

                    CollectionEditorSheet(
                        show = showCollectionSheet,
                        editing = editingCollection,
                        pageBackdrop = pageBackdrop,
                        onSave = { item ->
                            scope.launch {
                                container.repository.upsertCollection(item)
                                showCollectionSheet = false
                                editingCollection = null
                            }
                        },
                        onDismiss = {
                            showCollectionSheet = false
                            editingCollection = null
                        },
                    )

                    FutureCountdownEditorSheet(
                        show = showCountdownSheet,
                        editing = editingCountdown,
                        pageBackdrop = pageBackdrop,
                        onSave = { item ->
                            scope.launch {
                                container.repository.upsertFutureCountdown(item)
                                showCountdownSheet = false
                                editingCountdown = null
                            }
                        },
                        onDismiss = {
                            showCountdownSheet = false
                            editingCountdown = null
                        },
                    )

                    MergeTodoDialog(
                        show = showMergeDialog,
                        sourceTodo = mergeSourceTodo,
                        allTodos = todos,
                        pageBackdrop = pageBackdrop,
                        onConfirmMerge = { targetId, sourceId, mergedTitle ->
                            scope.launch {
                                container.repository.mergeTodos(targetId, sourceId, mergedTitle)
                                showMergeDialog = false
                                if (navStack.lastOrNull() is GlazeRoute.TodoDetail) {
                                    popRoute()
                                }
                                snackbarState.show("合并完成")
                            }
                        },
                        onDismiss = { showMergeDialog = false },
                        onDismissFinished = { mergeSourceTodo = null },
                    )

                    QuickClockOnDialog(
                        show = showClockOnDialog,
                        records = clockOnRecords,
                        wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
                        sleepThresholdMinutes = settings.sleepThresholdMinutes,
                        pageBackdrop = pageBackdrop,
                        onClockOn = { type ->
                            scope.launch {
                                container.repository.recordClockOn(
                                    type = type,
                                    wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
                                    sleepThresholdMinutes = settings.sleepThresholdMinutes,
                                )
                                snackbarState.show("${type.label}打卡已记录")
                            }
                        },
                        onUpdateThresholds = { wakeMin, sleepMin ->
                            scope.launch {
                                container.preferences.setWakeUpThresholdMinutes(wakeMin)
                                container.preferences.setSleepThresholdMinutes(sleepMin)
                            }
                        },
                        onRequestBackfill = {
                            editingClockOnRecord = null
                            backfillClockOnType = ClockOnType.WAKE_UP
                            showClockOnBackfillDialog = true
                        },
                        onDismiss = { showClockOnDialog = false },
                    )

                    ManualSessionDialog(
                        show = showManualSessionDialog,
                        initialDate = timelineSelectedDate,
                        todos = todos,
                        pageBackdrop = pageBackdrop,
                        onSave = { todo, customTitle, startAt, durationMin, reflection ->
                            scope.launch {
                                val res = container.repository.addManualFocusSession(
                                    todo = todo,
                                    startAt = startAt,
                                    durationMinutes = durationMin,
                                    reflection = reflection,
                                    midnightMode = settings.midnightMode,
                                    customTitle = customTitle,
                                )
                                res.onSuccess {
                                    showManualSessionDialog = false
                                    snackbarState.show("补录已保存")
                                }.onFailure { err ->
                                    snackbarState.show(err.message ?: "补录失败")
                                }
                            }
                        },
                        onDismiss = { showManualSessionDialog = false },
                    )

                    SessionEditDialog(
                        show = showSessionEditDialog,
                        session = editingSession,
                        todos = todos,
                        pageBackdrop = pageBackdrop,
                        onSave = { id, newDurationSec, newTodoId, newTitle, reflection ->
                            scope.launch {
                                container.repository.updateFocusSession(id, newDurationSec, newTodoId, newTitle, reflection)
                                showSessionEditDialog = false
                                snackbarState.show("记录已更新")
                            }
                        },
                        onDelete = { id ->
                            scope.launch {
                                container.repository.deleteFocusSession(id)
                                showSessionEditDialog = false
                                snackbarState.show("记录已删除")
                            }
                        },
                        onDismiss = { showSessionEditDialog = false },
                        onDismissFinished = { editingSession = null },
                    )

                    ClockOnBackfillDialog(
                        show = showClockOnBackfillDialog,
                        initialDate = timelineSelectedDate,
                        initialType = backfillClockOnType,
                        existingRecord = editingClockOnRecord,
                        pageBackdrop = pageBackdrop,
                        onSave = { type, date, hour, minute ->
                            scope.launch {
                                container.repository.upsertClockOnForDate(
                                    type = type,
                                    date = date,
                                    hour = hour,
                                    minute = minute,
                                    wakeThresholdMinutes = settings.wakeUpThresholdMinutes,
                                    sleepThresholdMinutes = settings.sleepThresholdMinutes,
                                )
                                showClockOnBackfillDialog = false
                                snackbarState.show("${type.label}打卡已保存")
                            }
                        },
                        onDelete = { id ->
                            scope.launch {
                                container.repository.deleteClockOnRecord(id)
                                showClockOnBackfillDialog = false
                                snackbarState.show("打卡记录已删除")
                            }
                        },
                        onDismiss = { showClockOnBackfillDialog = false },
                        onDismissFinished = { editingClockOnRecord = null },
                    )

                    val rankingDialogBackdrop = overlayDialogBackdrop(pageBackdrop)
                    RankingDrillDownDialog(
                        show = showRankingDrillDown,
                        target = activeRankingTarget,
                        dialogBackdrop = rankingDialogBackdrop,
                        onDismiss = { showRankingDrillDown = false },
                        onDismissFinished = { activeRankingTarget = null },
                    )

                    TodoTagManagerDialog(
                        show = showTagManagerDialog,
                        tags = tags,
                        dialogBackdrop = rankingDialogBackdrop,
                        onUpsertTag = { tag ->
                            scope.launch { container.repository.upsertTag(tag) }
                        },
                        onDeleteTag = { id ->
                            scope.launch { container.repository.deleteTag(id) }
                        },
                        onDismiss = { showTagManagerDialog = false },
                    )

                    TodoQuickActionDialog(
                        show = showQuickActionDialog,
                        item = quickActionTodo,
                        dialogBackdrop = rankingDialogBackdrop,
                        onStartOrComplete = { item ->
                            when {
                                item.type == com.snuff.glaze.data.model.TodoType.HABIT && item.timerMode == com.snuff.glaze.data.model.TimerMode.NO_TIMER ->
                                    scope.launch { container.repository.toggleHabitCheckInForDate(item.id) }
                                item.timerMode == com.snuff.glaze.data.model.TimerMode.NO_TIMER ->
                                    scope.launch { container.repository.toggleTodoCompleted(item.id) }
                                else -> {
                                    requestNotifPermissionOnce()
                                    container.timerEngine.startTodo(item, settings)
                                }
                            }
                        },
                        onTogglePin = { item ->
                            scope.launch { container.repository.toggleTodoPinned(item.id) }
                        },
                        onEdit = { item ->
                            editingTodo = item
                            initialCollectionId = item.collectionId
                            showTodoSheet = true
                        },
                        onMerge = { item ->
                            mergeSourceTodo = item
                            showMergeDialog = true
                        },
                        onDelete = { item ->
                            scope.launch { container.repository.deleteTodo(item.id) }
                        },
                        onDismiss = { showQuickActionDialog = false },
                        onDismissFinished = { quickActionTodo = null },
                    )
                }
            }
        }
    }
}

/** 计算各主 Tab 独立顶部留白；未上报高度前按有无大标题提供准确兜底值。 */
private fun resolveTabTopPadding(
    scrollBehavior: SharedScrollBehavior,
    hasLargeTitle: Boolean,
    statusBarTop: Dp,
    baseTopInset: Dp,
    extraTop: Dp,
    densityPxToDp: (Float) -> Dp,
): Dp {
    val reportedPx = scrollBehavior.currentHeightPx
    val barHeight = when {
        reportedPx > 0f -> densityPxToDp(reportedPx)
        hasLargeTitle -> 96.dp
        else -> CollapsibleTopAppBarDefaults.CollapsedHeight
    }
    return statusBarTop + barHeight + 8.dp + baseTopInset + extraTop
}

/** 独立迷你计时胶囊：仅订阅标题，倒计时数字再下沉到 [FloatingTimerClockText]，每秒零玻璃层重组。 */
@Composable
private fun FloatingTimerMiniBar(
    timerStateFlow: StateFlow<FocusTimerState>,
    backdrop: GlassBackdrop,
    onExpand: () -> Unit,
) {
    val todoTitle by remember(timerStateFlow) {
        timerStateFlow.map { it.currentTodo?.title ?: "正在专注" }.distinctUntilChanged()
    }.collectAsState(initial = timerStateFlow.value.currentTodo?.title ?: "正在专注")
    val scheme = NexioTheme.colorScheme
    GlazeFloatingGlassCapsule(
        backdrop = backdrop,
        onClick = onExpand,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = NexioIcons.Timer,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp),
            )
            NexioText(
                text = todoTitle,
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
        FloatingTimerClockText(timerStateFlow = timerStateFlow)
    }
}

@Composable
private fun FloatingTimerClockText(
    timerStateFlow: StateFlow<FocusTimerState>,
) {
    val formatted by remember(timerStateFlow) {
        timerStateFlow.map { it.formattedTime() }.distinctUntilChanged()
    }.collectAsState(initial = timerStateFlow.value.formattedTime())
    NexioText(
        text = formatted,
        style = NexioTheme.textStyles.headline2.copy(fontFeatureSettings = "tnum"),
        color = NexioTheme.colorScheme.primary,
    )
}
