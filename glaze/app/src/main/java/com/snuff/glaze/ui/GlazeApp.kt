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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key as composeKey
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.motion.OOBE_HOME_FADE_DELAY_MILLIS
import com.haooz.nexioui.motion.OOBE_HOME_FADE_MILLIS
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.tabletnav.TabletNavDefaults
import com.haooz.nexioui.tabletnav.TabletNavItem
import com.haooz.nexioui.tabletnav.TabletNavState
import com.haooz.nexioui.tabletnav.TabletNavigation
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.snuff.glaze.AppContainer
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.TodoDefaultSegment
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.reminder.ReminderScheduler
import com.snuff.glaze.timer.FocusTimerState
import com.snuff.glaze.timer.TimerPhase
import com.snuff.glaze.ui.breathe.BreatheScreen
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.GlazeFloatingGlassCapsule
import com.snuff.glaze.ui.components.GlazeNavIcons
import com.snuff.glaze.ui.components.GlazeSnackbarState
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeSubPageBackdropRegistry
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeAuroraBackdrop
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.LocalGlazeSubPageBackdropRegistry
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.onboarding.OnboardingScreen
import com.snuff.glaze.ui.settings.AboutScreen
import com.snuff.glaze.ui.settings.AppearanceSettingsScreen
import com.snuff.glaze.ui.settings.AudioSettingsScreen
import com.snuff.glaze.ui.settings.BackupAndDataScreen
import com.snuff.glaze.ui.settings.CloudSyncScreen
import com.snuff.glaze.ui.settings.InterfaceCustomizationScreen
import com.snuff.glaze.ui.settings.MeMainTab
import com.snuff.glaze.ui.settings.MottoScreen
import com.snuff.glaze.ui.settings.TimerSettingsScreen
import com.snuff.glaze.ui.settings.TodoPreferencesScreen
import com.snuff.glaze.ui.settings.UpdateScreen
import com.snuff.glaze.ui.settings.WidgetSettingsScreen
import com.snuff.glaze.ui.settings.rememberMeSettingEntries
import com.snuff.glaze.ui.stats.StatsMainTab
import com.snuff.glaze.ui.theme.GlazeTheme
import com.snuff.glaze.ui.theme.readScreenCornerRadiiPx
import com.snuff.glaze.ui.timeline.TimelineMainTab
import com.snuff.glaze.ui.timer.FocusTimerScreen
import com.snuff.glaze.ui.todo.SortTodoScreen
import com.snuff.glaze.ui.todo.TodoDetailScreen
import com.snuff.glaze.ui.todo.TodoMainTabContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 根级仅订阅结构性计时状态，彻底隔离每 500ms 变化的 elapsedSeconds，防止整树重组。 */
private data class TimerShellState(
    val isActive: Boolean = false,
    val phase: TimerPhase = TimerPhase.IDLE,
    val isFullscreenVisible: Boolean = false,
)

// 统一使用库内置 folmeSpring 弹簧工厂（对齐 AGENT.md §2.6）
private val pageSpring = folmeSpring<Float>(damping = 1.0f, response = 0.38f)

private fun GlazeMainTab.iconVector() = when (this) {
    GlazeMainTab.TODO -> NexioIcons.Home
    GlazeMainTab.TIMELINE -> NexioIcons.Recent
    GlazeMainTab.STATS -> GlazeNavIcons.StatsFilled
    GlazeMainTab.ME -> GlazeNavIcons.SettingsFilled
}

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

    // 优先命中 Application 预热的内存设置快照，消除冷启动二次全树重组与闪屏
    val cachedSettings = remember(container.preferences) { container.preferences.cachedSettings.value }
    val loadedSettings by container.preferences.settingsFlow.collectAsState(initial = cachedSettings)
    val settings = loadedSettings ?: GlazeSettings()
    val settingsReady = loadedSettings != null

    // 单一原子快照订阅 10 张业务表与加载态，彻底消除冷启动与同步期间 10 次级联重组
    val dataSnapshot by container.repository.snapshot.collectAsState()
    val todos = dataSnapshot.todos
    val collections = dataSnapshot.collections
    val checkIns = dataSnapshot.habitCheckIns
    val countdowns = dataSnapshot.futureCountdowns
    val focusSessions = dataSnapshot.focusSessions
    val clockOnRecords = dataSnapshot.clockOnRecords
    val reminders = dataSnapshot.reminders
    val mottos = dataSnapshot.mottos
    val subtasks = dataSnapshot.subtasks
    val tags = dataSnapshot.tags
    val dataLoaded = dataSnapshot.isLoaded
    val dataChangeTick = dataSnapshot.dataChangeTick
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
            runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }.getOrNull()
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

            val visibleTabs = remember(settings.mainTabOrder, settings.hiddenMainTabs) {
                settings.visibleMainTabs
            }
            var activeMainTab by remember { mutableStateOf(GlazeMainTab.TODO) }
            var startupTabApplied by remember { mutableStateOf(false) }
            val mountedTabs = remember { mutableStateListOf(GlazeMainTab.TODO) }
            var todoSegment by remember { mutableIntStateOf(0) }
            var timelineSegment by remember { mutableIntStateOf(0) }
            var timelineSelectedDate by remember { mutableStateOf(LocalDate.now()) }
            var timelineReverseOrder by remember { mutableStateOf(true) }
            var tabletSelectedTodoId by remember { mutableStateOf<String?>(null) }
            var tabletSelectedMeRoute by remember { mutableStateOf<GlazeRoute>(GlazeRoute.Appearance) }
            val currentWideMode = remember { mutableStateOf(false) }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { visibleTabs.size })
            var tabSettleTick by remember { mutableIntStateOf(0) }
            val navState = remember { TabletNavState(expanded = true) }
            val dialogs = rememberGlazeDialogState()

            LaunchedEffect(settingsReady, settings.tabletNavDefaultCollapsed) {
                if (settingsReady) {
                    navState.expanded = !settings.tabletNavDefaultCollapsed
                }
            }

            // 冷启动首帧应用自定义默认页（仅执行一次）
            LaunchedEffect(settingsReady) {
                if (settingsReady && !startupTabApplied) {
                    startupTabApplied = true
                    todoSegment = if (settings.defaultTodoSegment == TodoDefaultSegment.TODAY) 0 else 1
                    val startTab = settings.effectiveStartupTab
                    if (startTab !in mountedTabs) mountedTabs.add(startTab)
                    activeMainTab = startTab
                    val targetIdx = visibleTabs.indexOf(startTab).coerceAtLeast(0)
                    if (pagerState.currentPage != targetIdx) {
                        pagerState.scrollToPage(targetIdx)
                    }
                }
            }

            // 当用户重排或隐藏主导航 Tab 时保持 pager 与 activeMainTab 一致
            LaunchedEffect(visibleTabs) {
                val targetTab = if (activeMainTab in visibleTabs) activeMainTab else visibleTabs.first()
                activeMainTab = targetTab
                if (targetTab !in mountedTabs) mountedTabs.add(targetTab)
                val targetIdx = visibleTabs.indexOf(targetTab).coerceAtLeast(0)
                if (pagerState.currentPage != targetIdx) {
                    pagerState.scrollToPage(targetIdx)
                }
            }

            var searchVisible by remember { mutableStateOf(false) }
            var searchExpanded by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }
            var meSearchExpanded by remember { mutableStateOf(false) }
            var meSearchQuery by remember { mutableStateOf("") }

            val todayListState = rememberLazyListState()
            val todoListState = rememberLazyListState()
            val collectionListState = rememberLazyListState()
            val countdownListState = rememberLazyListState()
            val timelineListState = rememberLazyListState()
            val weekListState = rememberLazyListState()
            val statsListState = rememberLazyListState()
            val meListState = rememberLazyListState()

            val todoScrollBehavior = rememberSharedScrollBehavior()
            val timelineScrollBehavior = rememberSharedScrollBehavior()
            val statsScrollBehavior = rememberSharedScrollBehavior()
            val meScrollBehavior = rememberSharedScrollBehavior()
            val currentScrollBehavior = when (activeMainTab) {
                GlazeMainTab.TODO -> todoScrollBehavior
                GlazeMainTab.TIMELINE -> timelineScrollBehavior
                GlazeMainTab.STATS -> statsScrollBehavior
                GlazeMainTab.ME -> meScrollBehavior
            }

            fun selectTab(tab: GlazeMainTab) {
                val idx = visibleTabs.indexOf(tab)
                if (idx < 0) {
                    snackbarState.show("「${tab.label}」页已隐藏，可在界面自定义中开启")
                    return
                }
                if (tab !in mountedTabs) mountedTabs.add(tab)
                activeMainTab = tab
                if (tab != GlazeMainTab.ME && (meSearchExpanded || meSearchQuery.isNotEmpty())) {
                    meSearchExpanded = false
                    meSearchQuery = ""
                }
                scope.launch {
                    if (pagerState.currentPage != idx || pagerState.currentPageOffsetFraction != 0f) {
                        pagerState.animateScrollToPage(page = idx, animationSpec = pageSpring)
                    }
                }
            }

            // 首屏稳定后错峰后台预热其余可见 Tab，避免首次滑页构造大树卡帧
            LaunchedEffect(visibleTabs) {
                delay(550L)
                for (tab in visibleTabs) {
                    if (tab !in mountedTabs) {
                        mountedTabs.add(tab)
                    }
                    delay(160L)
                }
            }

            // 单向同步：仅在手势滑动落地（settledPage）时回写 activeMainTab，杜绝动画乒乓
            LaunchedEffect(pagerState, visibleTabs) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settled ->
                        val settledTab = visibleTabs.getOrNull(settled) ?: return@collect
                        if (settledTab !in mountedTabs) mountedTabs.add(settledTab)
                        if (activeMainTab != settledTab) {
                            activeMainTab = settledTab
                            if (settledTab != GlazeMainTab.ME && (meSearchExpanded || meSearchQuery.isNotEmpty())) {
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
                    if (wasScrolling && !scrolling) tabSettleTick++
                    wasScrolling = scrolling
                }
            }

            // 「我的」页搜索框点击展开联动
            LaunchedEffect(meSearchExpanded, activeMainTab) {
                if (activeMainTab == GlazeMainTab.ME) {
                    if (meSearchExpanded) meScrollBehavior.collapse() else meScrollBehavior.expand()
                }
            }

            // 小组件深度跳转
            LaunchedEffect(pendingOpenTodoDetailId, todos) {
                if (!pendingOpenTodoDetailId.isNullOrBlank() && todos.any { it.id == pendingOpenTodoDetailId }) {
                    if (currentWideMode.value) {
                        selectTab(GlazeMainTab.TODO)
                        tabletSelectedTodoId = pendingOpenTodoDetailId
                    } else {
                        pushRoute(GlazeRoute.TodoDetail(pendingOpenTodoDetailId))
                    }
                    onConsumeOpenTodoDetailId()
                }
            }
            LaunchedEffect(pendingQuickAddTodo) {
                if (pendingQuickAddTodo) {
                    selectTab(GlazeMainTab.TODO)
                    todoSegment = 1
                    dialogs.openNewTodo(null)
                    onConsumeQuickAddTodo()
                }
            }
            LaunchedEffect(pendingOpenCountdowns) {
                if (pendingOpenCountdowns) {
                    selectTab(GlazeMainTab.TODO)
                    todoSegment = 3
                    onConsumeOpenCountdowns()
                }
            }

            fun openSettingRoute(route: GlazeRoute) {
                if (currentWideMode.value) tabletSelectedMeRoute = route else pushRoute(route)
            }

            fun openTodoDetail(item: TodoItem) {
                if (currentWideMode.value) tabletSelectedTodoId = item.id
                else pushRoute(GlazeRoute.TodoDetail(item.id))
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

                    GlazeRoute.InterfaceCustomization -> InterfaceCustomizationScreen(
                        settings = settings,
                        prefs = container.preferences,
                        scope = scope,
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
                        onToggleTodoWidgetTodayOnly = {
                            scope.launch { container.preferences.setTodoWidgetTodayOnly(it) }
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
                        onSelectDefaultSegment = {
                            scope.launch { container.preferences.setDefaultTodoSegment(it) }
                        },
                        onToggleTodayCarryOver = {
                            scope.launch { container.preferences.setTodayCarryOver(it) }
                        },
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
                        onOpenTagManager = { dialogs.showTagManagerDialog = true },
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

                    GlazeRoute.AppUpdate -> UpdateScreen(
                        useDynamicBg = settings.useDynamicBg,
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

                    GlazeRoute.About -> AboutScreen(
                        useDynamicBg = settings.useDynamicBg,
                        onReplayOnboarding = { replayOnboarding = true },
                        onBack = { popRoute() },
                        updateChannel = settings.updateChannel,
                        giteeReleaseRepo = settings.giteeReleaseRepo,
                    )

                    else -> Box(Modifier.fillMaxSize().background(scheme.surface))
                }
            }

            val renderTodoDetailContent: @Composable (TodoItem) -> Unit = { item ->
                val detailTodayStr = LocalDate.now().toString()
                val detailInToday = item.isEffectiveInToday(detailTodayStr, settings.todayCarryOver)
                TodoDetailScreen(
                    todo = item,
                    collections = collections,
                    checkIns = checkIns,
                    reminders = reminders.filter { it.todoId == item.id },
                    subtasks = subtasks.filter { it.todoId == item.id },
                    tags = tags,
                    useDynamicBg = settings.useDynamicBg,
                    isInToday = detailInToday,
                    onBack = { popRoute() },
                    onEdit = { dialogs.openEditTodo(item) },
                    onStartFocus = {
                        requestNotifPermissionOnce()
                        container.timerEngine.startTodo(item, settings)
                    },
                    onToggleComplete = { scope.launch { container.repository.toggleTodoCompleted(item.id) } },
                    onTogglePin = { scope.launch { container.repository.toggleTodoPinned(item.id) } },
                    onToggleInToday = {
                        val next = !detailInToday
                        scope.launch {
                            container.repository.setTodoInToday(item.id, next, detailTodayStr)
                            snackbarState.show(if (next) "已加入今天" else "已移出今天")
                        }
                    },
                    onAddGoalProgress = { delta -> scope.launch { container.repository.addGoalProgress(item.id, delta) } },
                    onToggleHabitDate = { date ->
                        scope.launch { container.repository.toggleHabitCheckInForDate(item.id, date) }
                    },
                    onAddSubtask = { title -> scope.launch { container.repository.addSubtask(item.id, title) } },
                    onToggleSubtask = { stId -> scope.launch { container.repository.toggleSubtask(stId) } },
                    onDeleteSubtask = { stId -> scope.launch { container.repository.deleteSubtask(stId) } },
                    onReorderSubtasks = { orderedIds ->
                        scope.launch { container.repository.reorderSubtasks(item.id, orderedIds) }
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
                        dialogs.mergeSourceTodo = item
                        dialogs.showMergeDialog = true
                    },
                    onDelete = {
                        scope.launch {
                            container.repository.deleteTodo(item.id)
                            if (currentWideMode.value) {
                                if (tabletSelectedTodoId == item.id) tabletSelectedTodoId = null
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
                onOpenInterfaceCustomization = { openSettingRoute(GlazeRoute.InterfaceCustomization) },
                onOpenTimerSettings = { openSettingRoute(GlazeRoute.TimerSettings) },
                onOpenAudioSettings = { openSettingRoute(GlazeRoute.AudioSettings) },
                onOpenTodoPreferences = { openSettingRoute(GlazeRoute.TodoPreferences) },
                onOpenMottos = { openSettingRoute(GlazeRoute.Mottos) },
                onOpenClockOnThresholds = { dialogs.showClockOnDialog = true },
                onOpenBackupAndData = { openSettingRoute(GlazeRoute.BackupAndData) },
                onOpenUpdate = { openSettingRoute(GlazeRoute.AppUpdate) },
                onOpenAbout = { openSettingRoute(GlazeRoute.About) },
                onOpenCloudSync = { openSettingRoute(GlazeRoute.CloudSync) },
                onOpenWidgets = { openSettingRoute(GlazeRoute.Widgets) },
            )

            val bottomItems = remember(visibleTabs) {
                visibleTabs.map { BottomBarItem(icon = it.iconVector(), label = it.label) }
            }
            val tabletItems = remember(visibleTabs) {
                visibleTabs.map { TabletNavItem(icon = it.iconVector(), label = it.label, inTopBar = true) }
            }
            val activeVisibleIndex = visibleTabs.indexOf(activeMainTab).coerceAtLeast(0)

            // 背景模糊层经高半径高斯糊化，0.35f 采样较 0.5f 减少 51% 离屏像素填充与带宽，视觉无损
            val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
            val subPageBackdropRegistry = remember { GlazeSubPageBackdropRegistry() }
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
                    MainLayerTransition(mainTransition) {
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
                                wide && activeMainTab == GlazeMainTab.TODO && todoSegment in 0..2 -> 0.45f
                                wide && activeMainTab == GlazeMainTab.ME -> 0.38f
                                else -> 1f
                            }
                            val activeTabletTodo = remember(todos, tabletSelectedTodoId) {
                                todos.firstOrNull { it.id == tabletSelectedTodoId } ?: todos.firstOrNull()
                            }
                            val endPadding = (if (wide) 20.dp else 16.dp) + insetEnd
                            val showTopSearch = activeMainTab == GlazeMainTab.TODO && todoSegment == 1 && searchVisible
                            val animatedTodoExtraTop by animateDpAsState(
                                targetValue = if (showTopSearch) 114.dp else 56.dp,
                                animationSpec = folmeSpring(damping = 1.0f, response = 0.35f),
                                label = "TodoTopBarExtraHeight",
                            )
                            val baseTopInset = if (wide && navState.topBarMode) {
                                TabletNavDefaults.TopBarHeight + 8.dp
                            } else 0.dp
                            // 全部主 Tab 的 topPadding 改用静止常量（大标题展开差值由 Stats/Me 内 collapsibleTopInset 在 layout 期无重组补齐）
                            val todoTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + animatedTodoExtraTop
                            val timelineTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 56.dp
                            val statsTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset
                            val meTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 8.dp
                            val activeHasLargeTitle = (activeMainTab == GlazeMainTab.STATS || activeMainTab == GlazeMainTab.ME) && !wide
                            val activeBarHeight = when {
                                activeMainTab == GlazeMainTab.TODO || activeMainTab == GlazeMainTab.TIMELINE ->
                                    CollapsibleTopAppBarDefaults.CollapsedHeight
                                activeHasLargeTitle -> 96.dp
                                else -> CollapsibleTopAppBarDefaults.CollapsedHeight
                            }
                            val activeExtraTop = when (activeMainTab) {
                                GlazeMainTab.TODO -> animatedTodoExtraTop
                                GlazeMainTab.TIMELINE -> 56.dp
                                else -> 0.dp
                            }
                            val extraMiniBarSpace = if (timerShell.isActive && !showTimerOverlay) 88.dp else 0.dp
                            val contentBottomPadding = (if (wide) navBarBottom + 28.dp else navBarBottom + 104.dp) + extraMiniBarSpace
                            val navSampleTrack = remember(wide, navState) {
                                { if (wide) navState.expandProgress.floatValue else 0f }
                            }

                            val scrollSettleTick = rememberScrollSettleTick(
                                todayListState,
                                todoListState,
                                collectionListState,
                                countdownListState,
                                timelineListState,
                                weekListState,
                                statsListState,
                                meListState,
                            )
                            val hasOverlayRoute = navStack.isNotEmpty()
                            val auroraVersion = rememberGlazeAuroraVersion()
                            val mainRecordKey = remember(
                                visibleTabs,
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
                                auroraVersion,
                                settings.materialLevel,
                                settings.statsModuleOrder,
                                settings.hiddenStatsModules,
                                settings.todoCardDensity,
                                settings.todoCardShowNote,
                                settings.todoCardShowTags,
                                settings.todoCardShowSubtasks,
                                settings.todoCardShowQuickActions,
                                settings.todayCarryOver,
                                dataChangeTick,
                                todoTopPadding,
                                timelineTopPadding,
                                statsTopPadding,
                                meTopPadding,
                                contentBottomPadding,
                                startPadding,
                                scrollSettleTick,
                                tabSettleTick,
                                activeMainTab,
                                hasOverlayRoute,
                                tabletSelectedTodoId,
                                tabletSelectedMeRoute.key,
                            ) {
                                listOf(
                                    visibleTabs,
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
                                    auroraVersion,
                                    settings.materialLevel,
                                    settings.statsModuleOrder,
                                    settings.hiddenStatsModules,
                                    settings.todoCardDensity,
                                    settings.todoCardShowNote,
                                    settings.todoCardShowTags,
                                    settings.todoCardShowSubtasks,
                                    settings.todoCardShowQuickActions,
                                    settings.todayCarryOver,
                                    dataChangeTick,
                                    todoTopPadding,
                                    timelineTopPadding,
                                    statsTopPadding,
                                    meTopPadding,
                                    contentBottomPadding,
                                    startPadding,
                                    scrollSettleTick,
                                    tabSettleTick,
                                    activeMainTab,
                                    hasOverlayRoute,
                                    tabletSelectedTodoId,
                                    tabletSelectedMeRoute.key,
                                )
                            }
                            val effectiveUseDynamicBg = settingsReady && settings.useDynamicBg
                            var bgTransitionActive by remember { mutableStateOf(false) }
                            var bgInitDone by remember { mutableStateOf(false) }
                            LaunchedEffect(
                                isDark,
                                effectiveUseDynamicBg,
                                settings.accentPresetId,
                                settings.customAccentArgb,
                            ) {
                                if (!bgInitDone) {
                                    bgInitDone = true
                                    return@LaunchedEffect
                                }
                                bgTransitionActive = true
                                delay(480L)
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
                                            todayListState.isScrollInProgress ||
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

                            // === 1. 录制层：光栅化缓存极光背景 + 动态可见主页面 ===
                            val meSearchBgBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.25f)
                            val staticBgRecordKey = remember(
                                isDark,
                                effectiveUseDynamicBg,
                                settings.accentPresetId,
                                settings.customAccentArgb,
                                auroraVersion,
                            ) {
                                listOf(isDark, effectiveUseDynamicBg, settings.accentPresetId, settings.customAccentArgb, auroraVersion)
                            }
                            val staticBgMustRecord = remember { { bgTransitionActive } }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .layerBackdrop(
                                        backdrop = pageBackdrop,
                                        recordKey = mainRecordKey,
                                        mustRecord = mainMustRecord,
                                    ),
                            ) {
                                val auroraLayerMod = if (effectiveUseDynamicBg) {
                                    Modifier
                                        .fillMaxSize()
                                        .layerBackdrop(
                                            backdrop = meSearchBgBackdrop,
                                            recordKey = staticBgRecordKey,
                                            mustRecord = staticBgMustRecord,
                                        )
                                } else {
                                    Modifier.fillMaxSize()
                                }
                                GlazeStaticAuroraBackground(
                                    isDark = isDark,
                                    effectBackground = effectiveUseDynamicBg,
                                    isFullSize = true,
                                    modifier = auroraLayerMod,
                                ) {}
                                GlassMeltGroup(config = remember { GlassMeltConfig(enabled = false) }) {
                                    CompositionLocalProvider(
                                        LocalGlazeAuroraBackdrop provides if (effectiveUseDynamicBg) meSearchBgBackdrop else null,
                                    ) {
                                        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                                            HorizontalPager(
                                                state = pagerState,
                                                beyondViewportPageCount = 1,
                                                userScrollEnabled = !meSearchExpanded && !searchExpanded,
                                                key = { idx -> visibleTabs.getOrNull(idx)?.name ?: idx.toString() },
                                                modifier = Modifier.fillMaxSize(),
                                            ) { index ->
                                                val tab = visibleTabs.getOrNull(index) ?: return@HorizontalPager
                                                if (tab in mountedTabs || index == pagerState.currentPage) {
                                                    Box(Modifier.fillMaxSize()) {
                                                        when (tab) {
                                                            GlazeMainTab.TODO -> TodoMainTabContent(
                                                                segmentIndex = todoSegment,
                                                                todos = todos,
                                                                collections = collections,
                                                                checkIns = checkIns,
                                                                countdowns = countdowns,
                                                                focusSessions = focusSessions,
                                                                clockOnRecords = clockOnRecords,
                                                                subtasks = subtasks,
                                                                tags = tags,
                                                                settings = settings,
                                                                topPadding = todoTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                horizontalPadding = endPadding,
                                                                startPadding = startPadding,
                                                                searchQuery = searchQuery,
                                                                pageBackdrop = pageBackdrop,
                                                                onOpenDetail = { openTodoDetail(it) },
                                                                onEditTodo = { dialogs.openEditTodo(it) },
                                                                onToggleComplete = { id ->
                                                                    scope.launch { container.repository.toggleTodoCompleted(id) }
                                                                },
                                                                onToggleHabitToday = { id ->
                                                                    scope.launch { container.repository.toggleHabitCheckInForDate(id) }
                                                                },
                                                                onTogglePin = { id ->
                                                                    scope.launch { container.repository.toggleTodoPinned(id) }
                                                                },
                                                                onToggleInToday = { id, inToday ->
                                                                    scope.launch {
                                                                        container.repository.setTodoInToday(id, inToday)
                                                                        snackbarState.show(if (inToday) "已加入今天" else "已移出今天")
                                                                    }
                                                                },
                                                                onBatchSetInToday = { selectedIds ->
                                                                    scope.launch {
                                                                        container.repository.batchSetTodosInToday(selectedIds)
                                                                        snackbarState.show("已更新今日必做（${selectedIds.size} 项）")
                                                                    }
                                                                },
                                                                onReorderTodayTodos = { orderedIds ->
                                                                    scope.launch { container.repository.reorderTodayTodos(orderedIds) }
                                                                },
                                                                onOpenClockOn = { dialogs.showClockOnDialog = true },
                                                                onNewTodayTodo = { dialogs.openNewTodo(null, defaultInToday = true) },
                                                                onRequestMerge = {
                                                                    dialogs.mergeSourceTodo = it
                                                                    dialogs.showMergeDialog = true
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
                                                                onOpenTagManager = { dialogs.showTagManagerDialog = true },
                                                                onLongPressTodo = { item ->
                                                                    dialogs.quickActionTodo = item
                                                                    dialogs.showQuickActionDialog = true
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
                                                                onAddTodoInCollection = { colId -> dialogs.openNewTodo(colId) },
                                                                onToggleCollectionExpand = { id, expanded ->
                                                                    scope.launch {
                                                                        container.repository.toggleCollectionExpanded(id, expanded)
                                                                    }
                                                                },
                                                                onEditCollection = {
                                                                    dialogs.editingCollection = it
                                                                    dialogs.showCollectionSheet = true
                                                                },
                                                                onDeleteCollection = { id ->
                                                                    scope.launch { container.repository.deleteCollection(id) }
                                                                },
                                                                onEditCountdown = {
                                                                    dialogs.editingCountdown = it
                                                                    dialogs.showCountdownSheet = true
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
                                                                        Box(Modifier.fillMaxSize().padding(top = baseTopInset)) {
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
                                                                                    modifier = Modifier.fillMaxSize().padding(24.dp),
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
                                                                todayListState = todayListState,
                                                                todoListState = todoListState,
                                                                collectionListState = collectionListState,
                                                                countdownListState = countdownListState,
                                                                scrollBehavior = todoScrollBehavior,
                                                                dataLoaded = dataLoaded,
                                                            )

                                                            GlazeMainTab.TIMELINE -> TimelineMainTab(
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
                                                                onOpenManualAdd = { dialogs.showManualSessionDialog = true },
                                                                onEditSession = {
                                                                    dialogs.editingSession = it
                                                                    dialogs.showSessionEditDialog = true
                                                                },
                                                                onEditClockOn = { rec ->
                                                                    dialogs.openClockOnBackfill(rec.type, rec)
                                                                },
                                                                onBackfillClockOn = { type ->
                                                                    dialogs.openClockOnBackfill(type, null)
                                                                },
                                                                isWide = wide,
                                                                listState = timelineListState,
                                                                weekListState = weekListState,
                                                                scrollBehavior = timelineScrollBehavior,
                                                            )

                                                            GlazeMainTab.STATS -> StatsMainTab(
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
                                                                    dialogs.openClockOnBackfill(type, null)
                                                                },
                                                                onJumpWeekOverview = {
                                                                    timelineSegment = 1
                                                                    selectTab(GlazeMainTab.TIMELINE)
                                                                },
                                                                onOpenRankingDrillDown = { target ->
                                                                    dialogs.activeRankingTarget = target
                                                                    dialogs.showRankingDrillDown = true
                                                                },
                                                                onOpenInterfaceCustomization = {
                                                                    openSettingRoute(GlazeRoute.InterfaceCustomization)
                                                                },
                                                                isWide = wide,
                                                                listState = statsListState,
                                                                scrollBehavior = statsScrollBehavior,
                                                            )

                                                            GlazeMainTab.ME -> MeMainTab(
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
                                                                        Box(Modifier.fillMaxSize().padding(top = baseTopInset)) {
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

                            // === 2. 渐进模糊 + 顶栏（已拆分为 GlazeMainTopBar.kt） ===
                            GlazeMainTopBar(
                                activeMainTab = activeMainTab,
                                wide = wide,
                                splitLeftFraction = splitLeftFraction,
                                topBarMode = navState.topBarMode,
                                statusBarTop = statusBarTop,
                                activeBarHeight = activeBarHeight,
                                baseTopInset = baseTopInset,
                                activeExtraTop = activeExtraTop,
                                startPadding = startPadding,
                                endPadding = endPadding,
                                navRailInset = navRailInset,
                                pageBackdrop = pageBackdrop,
                                navSampleTrack = navSampleTrack,
                                currentScrollBehavior = currentScrollBehavior,
                                statsScrollBehavior = statsScrollBehavior,
                                meScrollBehavior = meScrollBehavior,
                                todoSegment = todoSegment,
                                onTodoSegmentChange = { todoSegment = it },
                                timelineSegment = timelineSegment,
                                onTimelineSegmentChange = { timelineSegment = it },
                                timelineReverseOrder = timelineReverseOrder,
                                onToggleTimelineReverse = { timelineReverseOrder = !timelineReverseOrder },
                                onTimelineToday = { timelineSelectedDate = it },
                                searchVisible = searchVisible,
                                onSearchVisibleChange = { searchVisible = it },
                                searchExpanded = searchExpanded,
                                onSearchExpandedChange = { searchExpanded = it },
                                searchQuery = searchQuery,
                                onSearchQueryChange = { searchQuery = it },
                                todos = todos,
                                onOpenTodoDetail = { openTodoDetail(it) },
                                onOpenBreathe = { pushRoute(GlazeRoute.Breathe) },
                                onOpenClockOn = { dialogs.showClockOnDialog = true },
                                onAddPrimary = {
                                    when (todoSegment) {
                                        0 -> dialogs.openNewTodo(null, defaultInToday = true)
                                        1 -> dialogs.openNewTodo(null, defaultInToday = false)
                                        2 -> {
                                            dialogs.editingCollection = null
                                            dialogs.showCollectionSheet = true
                                        }
                                        else -> {
                                            dialogs.editingCountdown = null
                                            dialogs.showCountdownSheet = true
                                        }
                                    }
                                },
                                onOpenManualSession = { dialogs.showManualSessionDialog = true },
                            )

                            // === 3. 后台运行中的悬浮计时胶囊 ===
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

                            // === 4. 动态底栏 / 平板侧栏（key 保护重排/隐藏后的内部滑块索引） ===
                            composeKey(visibleTabs) {
                                if (wide) {
                                    TabletNavigation(
                                        items = tabletItems,
                                        selectedIndex = activeVisibleIndex,
                                        onSelect = { idx -> visibleTabs.getOrNull(idx)?.let(::selectTab) },
                                        backdrop = pageBackdrop,
                                        state = navState,
                                        screenCornerRadiusPx = screenCornerRadii.maxRadius,
                                        navigationLabel = "Glaze",
                                        topInset = statusBarTop + 12.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    val tabWidthFraction = when (visibleTabs.size) {
                                        4 -> 0.221f
                                        3 -> 0.29f
                                        else -> 0.42f
                                    }
                                    BottomBar(
                                        items = bottomItems,
                                        selectedIndex = activeVisibleIndex,
                                        onSelect = { idx -> visibleTabs.getOrNull(idx)?.let(::selectTab) },
                                        backdrop = pageBackdrop,
                                        height = 62.dp,
                                        tabWidthFraction = tabWidthFraction,
                                        iconSize = 27.dp,
                                        labelFontSize = 13.sp,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(start = 8.dp, end = 8.dp, bottom = navBarBottom + 12.dp),
                                    )
                                }
                            }
                        }
                    }

                    // === 5. 二级页面栈 ===
                    CompositionLocalProvider(
                        LocalGlazeSubPageBackdropRegistry provides subPageBackdropRegistry,
                    ) {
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
                                    if (item != null) renderTodoDetailContent(item)
                                    else Box(Modifier.fillMaxSize().background(scheme.surface))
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
                                GlazeRoute.Breathe -> BreatheScreen(onBack = { popRoute() })
                                else -> renderSettingRoute(route)
                            }
                        }
                    }

                    // === 6. 全屏专注计时页覆盖层 ===
                    AnimatedVisibility(
                        visible = showTimerOverlay,
                        enter = slideInVertically(animationSpec = folmeSpring(damping = 0.92f, response = 0.36f)) { it },
                        exit = slideOutVertically(animationSpec = folmeSpring(damping = 0.95f, response = 0.32f)) { it },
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

                    // === 7. 首次欢迎引导覆盖层 ===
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
                            onSelectGestureMode = {
                                scope.launch { container.preferences.setTodoGestureMode(it) }
                            },
                            onFinish = {
                                replayOnboarding = false
                                scope.launch { container.preferences.setOnboardingCompleted(true) }
                            },
                        )
                    }

                    // === 8. 全局弹窗与响应式底部弹层（已拆分为 GlazeMainDialogs.kt） ===
                    GlazeMainDialogs(
                        state = dialogs,
                        container = container,
                        settings = settings,
                        todos = todos,
                        collections = collections,
                        tags = tags,
                        clockOnRecords = clockOnRecords,
                        timelineSelectedDate = timelineSelectedDate,
                        pageBackdrop = if (navStack.isNotEmpty()) (subPageBackdropRegistry.current ?: pageBackdrop) else pageBackdrop,
                        snackbarState = snackbarState,
                        scope = scope,
                        onPopTodoDetailIfActive = {
                            if (navStack.lastOrNull() is GlazeRoute.TodoDetail) popRoute()
                        },
                        onRequestNotifPermission = { requestNotifPermissionOnce() },
                    )
                }
            }
        }
    }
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
