package com.snuff.glaze.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.core.view.WindowCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key as composeKey
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.motion.LocalMorphSourceExclusions
import com.haooz.nexioui.motion.MirroredSnapshotBackdrop
import com.haooz.nexioui.motion.OOBE_HOME_FADE_DELAY_MILLIS
import com.haooz.nexioui.motion.OOBE_HOME_FADE_MILLIS
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.motion.freezeSource
import com.haooz.nexioui.motion.morphClip
import com.haooz.nexioui.motion.morphDimAlpha
import com.haooz.nexioui.motion.morphReopenOnCardTap
import com.haooz.nexioui.motion.morphSnapshotBackground
import com.haooz.nexioui.motion.morphSourceExclusion
import com.haooz.nexioui.motion.recordShaped
import com.haooz.nexioui.motion.rememberMorphSourceExclusions
import com.haooz.nexioui.motion.rememberMorphTransition
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.tabletnav.TabletNavDefaults
import com.haooz.nexioui.tabletnav.TabletNavItem
import com.haooz.nexioui.tabletnav.TabletNavState
import com.haooz.nexioui.tabletnav.TabletNavigation
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousCapsule
import com.snuff.glaze.AppContainer
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.GlazeMainTab
import com.snuff.glaze.data.model.TodoDefaultSegment
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoReminder
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.reminder.ReminderScheduler
import com.snuff.glaze.timer.FocusTimerState
import com.snuff.glaze.timer.TimerPhase
import com.snuff.glaze.ui.breathe.BreatheScreen
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.GlazeFloatingGlassCapsule
import com.snuff.glaze.ui.components.GlazeMarkdownText
import com.snuff.glaze.ui.components.GlazeNavIcons
import com.snuff.glaze.ui.components.GlazeSnackbarState
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeSubPageBackdropRegistry
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeAuroraBackdrop
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.LocalGlazeSubPageBackdropRegistry
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.update.AppUpdater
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
import com.snuff.glaze.guard.AppMonitorService
import com.snuff.glaze.guard.GuardPermissionHealthJobService
import com.snuff.glaze.guard.GuardRuleEngine
import com.snuff.glaze.data.model.AudioPlayMode
import com.snuff.glaze.ui.guard.GuardAppPickerScreen
import com.snuff.glaze.ui.guard.GuardMainTab
import com.snuff.glaze.ui.guard.GuardPermissionCenterScreen
import com.snuff.glaze.ui.guard.GuardShieldSettingsScreen
import com.snuff.glaze.ui.guard.GuardVendorGuideScreen
import com.snuff.glaze.ui.star.BadgeShowcaseScreen
import com.snuff.glaze.ui.star.CompanionPickerScreen
import com.snuff.glaze.ui.star.GemShowcaseScreen
import com.snuff.glaze.ui.star.PlanetArchiveScreen
import com.snuff.glaze.ui.star.StarArchiveScreen
import com.snuff.glaze.ui.star.StarExpansionPackScreen
import com.snuff.glaze.ui.star.StarMainTab
import com.snuff.glaze.ui.star.StarRewardOverlay
import com.snuff.glaze.ui.stats.ScreenTrendSection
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.roundToInt

/** 专注计时形变源胶囊在快照排除集合中的唯一标识。 */
private const val TIMER_MINI_BAR_SOURCE_ID = "glaze-timer-mini-bar"

/** 根级仅订阅结构性计时状态，彻底隔离每 500ms 变化的 elapsedSeconds，防止整树重组。 */
private data class TimerShellState(
    val isActive: Boolean = false,
    val phase: TimerPhase = TimerPhase.IDLE,
    val isFullscreenVisible: Boolean = false,
)

// 统一使用轻快高刚度弹簧，切页干脆跟手
private val pageSpring = spring<Float>(dampingRatio = 0.94f, stiffness = 620f)

private fun GlazeMainTab.iconVector() = when (this) {
    GlazeMainTab.TODO -> NexioIcons.Home
    GlazeMainTab.GUARD -> GlazeNavIcons.GuardFilled
    GlazeMainTab.STAR -> GlazeNavIcons.StarFilled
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
    pendingOpenStarTab: Boolean = false,
    onConsumeOpenStarTab: () -> Unit = {},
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

    // 自动静默检查更新状态
    var autoUpdateChecked by remember { mutableStateOf(false) }
    var startupUpdateRelease by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var showStartupUpdateDialog by remember { mutableStateOf(false) }
    var pendingUpdateRelease by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var autoStartUpdateDownload by remember { mutableStateOf(false) }

    // 专注计时 MorphTransition 锚点与双层硬件快照状态（两阶段源排除防重影）
    var miniBarBounds by remember { mutableStateOf<Rect?>(null) }
    var rootOriginX by remember { mutableFloatStateOf(0f) }
    var rootOriginY by remember { mutableFloatStateOf(0f) }
    var rootScreenWidthPx by remember { mutableFloatStateOf(0f) }
    var rootScreenHeightPx by remember { mutableFloatStateOf(0f) }
    var lastMiniBarStartPx by remember { mutableFloatStateOf(0f) }
    var lastMiniBarBottomInsetPx by remember { mutableFloatStateOf(0f) }
    val underlayWithSourceLayer = rememberGraphicsLayer()
    val underlayCleanBgLayer = rememberGraphicsLayer()
    val cardCaptureLayer = rememberGraphicsLayer()
    val morphExclusions = rememberMorphSourceExclusions()
    var underlayCaptureStage by remember { mutableIntStateOf(0) } // 0=空闲, 1=录带源整页+裁胶囊, 2=排除源后录干净背景
    var underlayCaptureCardRect by remember { mutableStateOf<Rect?>(null) }
    var underlayCaptureDone by remember { mutableIntStateOf(0) }
    var underlayHiddenForMorph by remember { mutableStateOf(false) }
    var underlaySnapshot by remember { mutableStateOf<TransitionLayerSnapshot?>(null) }
    var cardSnapshot by remember { mutableStateOf<TransitionLayerSnapshot?>(null) }
    var morphOverlayMounted by remember { mutableStateOf(false) }
    var morphOverlayStarted by remember { mutableStateOf(false) }
    var morphAnchorBounds by remember { mutableStateOf<Rect?>(null) }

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
            var starHideChrome by remember { mutableStateOf(false) }
            var starShowControlSheet by remember { mutableStateOf(false) }
            val mountedTabs = remember { mutableStateListOf(GlazeMainTab.TODO) }
            val guardRepo = container.guardStarRepository
            val guardRules by guardRepo.appRules.collectAsState()
            val guardWebsiteRules by guardRepo.websiteRules.collectAsState()
            val guardSuggested by guardRepo.suggestedApps.collectAsState()
            val guardSchedules by guardRepo.timedSchedules.collectAsState()
            val guardShieldPresets by guardRepo.shieldPresets.collectAsState()
            val guardUnlockLogs by guardRepo.unlockLogs.collectAsState()
            val starRecords by guardRepo.starRecords.collectAsState()
            val starMilestone by guardRepo.milestoneState.collectAsState()
            val recentAwardedStar by guardRepo.recentAwardedStar.collectAsState()
            var pendingFocusConstellationIdx by remember { mutableStateOf(-1) }
            var pendingPreviewPlanetId by remember { mutableStateOf<String?>(null) }
            var rewardStarOverlay by remember { mutableStateOf<com.snuff.glaze.data.model.StarCollectionRecord?>(null) }

            LaunchedEffect(settings.bgmPlayMode) {
                container.audioManager.setPlayMode(settings.bgmPlayMode)
            }

            LaunchedEffect(recentAwardedStar) {
                recentAwardedStar?.let { star ->
                    rewardStarOverlay = star
                    guardRepo.consumeRecentAwardedStar()
                }
            }

            LaunchedEffect(
                settings.guardGlobalEnabled,
                guardRules,
                timerShell.isActive,
                settings.focusAutoShieldLimited,
                settings.focusExtraShieldPackages,
            ) {
                val hasEnabledRules = guardRules.any { it.enabled }
                val forceFocus = timerShell.isActive &&
                    (settings.focusExtraShieldPackages.isNotEmpty() || (settings.focusAutoShieldLimited && hasEnabledRules))
                AppMonitorService.syncState(
                    context = context,
                    enabled = settings.guardGlobalEnabled,
                    hasEnabledRules = hasEnabledRules,
                    forceActiveForFocus = forceFocus,
                )
                GuardPermissionHealthJobService.syncSchedule(
                    context = context,
                    enabled = settings.guardGlobalEnabled,
                    hasRules = hasEnabledRules,
                )
            }

            var todoSegment by remember { mutableIntStateOf(0) }
            var guardSegment by remember { mutableIntStateOf(0) }
            var statsSegment by remember { mutableIntStateOf(0) }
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
            val guardListState = rememberLazyListState()
            val starListState = rememberLazyListState()
            val timelineListState = rememberLazyListState()
            val weekListState = rememberLazyListState()
            val trendListState = rememberLazyListState()
            val statsListState = rememberLazyListState()
            val meListState = rememberLazyListState()

            val todoScrollBehavior = rememberSharedScrollBehavior()
            val guardScrollBehavior = rememberSharedScrollBehavior()
            val starScrollBehavior = rememberSharedScrollBehavior()
            val timelineScrollBehavior = rememberSharedScrollBehavior()
            val statsScrollBehavior = rememberSharedScrollBehavior()
            val meScrollBehavior = rememberSharedScrollBehavior()
            val currentScrollBehavior = when (activeMainTab) {
                GlazeMainTab.TODO -> todoScrollBehavior
                GlazeMainTab.GUARD -> guardScrollBehavior
                GlazeMainTab.STAR -> starScrollBehavior
                GlazeMainTab.STATS -> if (statsSegment == 1 || statsSegment == 2) timelineScrollBehavior else statsScrollBehavior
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
                    val dist = kotlin.math.abs(idx - pagerState.currentPage)
                    if (dist > 1) {
                        // 跨多 Tab 切换直接瞬达，避免一路滑过中间的星空 OpenGL 页，并单次补录玻璃采样
                        pagerState.scrollToPage(idx)
                        tabSettleTick++
                    } else if (pagerState.currentPage != idx || pagerState.currentPageOffsetFraction != 0f) {
                        // 相邻切换由 LaunchedEffect(pagerState) 落地后统一触发唯一 1 次采样
                        pagerState.animateScrollToPage(page = idx, animationSpec = pageSpring)
                    }
                }
            }

            // 切离星空页时自动复位纯享模式与控制台弹层状态
            LaunchedEffect(activeMainTab) {
                if (activeMainTab != GlazeMainTab.STAR) {
                    starHideChrome = false
                    starShowControlSheet = false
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
            LaunchedEffect(pendingOpenStarTab) {
                if (pendingOpenStarTab) {
                    selectTab(GlazeMainTab.STAR)
                    onConsumeOpenStarTab()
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
                        onOpenFocusExtraShieldPicker = {
                            pushRoute(GlazeRoute.GuardAppPicker("focus_extra"))
                        },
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
                        preloadedRelease = pendingUpdateRelease,
                        autoStartDownload = autoStartUpdateDownload,
                        onConsumeAutoStartDownload = { autoStartUpdateDownload = false },
                    )

                    GlazeRoute.About -> AboutScreen(
                        useDynamicBg = settings.useDynamicBg,
                        onReplayOnboarding = { replayOnboarding = true },
                        onBack = { popRoute() },
                        updateChannel = settings.updateChannel,
                        giteeReleaseRepo = settings.giteeReleaseRepo,
                    )

                    is GlazeRoute.GuardAppPicker -> GuardAppPickerScreen(
                        mode = route.mode,
                        repo = guardRepo,
                        existingRules = guardRules,
                        existingSuggested = guardSuggested,
                        existingFocusExtraPackages = settings.focusExtraShieldPackages,
                        onSaveFocusExtraPackages = { pkgs ->
                            scope.launch { container.preferences.setFocusExtraShieldPackages(pkgs) }
                        },
                        useDynamicBg = settings.useDynamicBg,
                        scope = scope,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.GuardShieldSettings -> GuardShieldSettingsScreen(
                        settings = settings,
                        prefs = container.preferences,
                        repo = guardRepo,
                        presets = guardShieldPresets,
                        scope = scope,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.GuardPermissionCenter -> GuardPermissionCenterScreen(
                        useDynamicBg = settings.useDynamicBg,
                        isProtectionWindowActive = timerShell.isActive ||
                            guardSchedules.any { it.enabled && GuardRuleEngine.isScheduleActive(it, java.time.LocalDateTime.now()) },
                        onOpenVendorGuide = { pushRoute(GlazeRoute.GuardVendorGuide) },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.GuardVendorGuide -> GuardVendorGuideScreen(
                        useDynamicBg = settings.useDynamicBg,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.StarArchive -> StarArchiveScreen(
                        starRecords = starRecords,
                        useDynamicBg = settings.useDynamicBg,
                        onFocusInSky = { idx ->
                            pendingFocusConstellationIdx = idx
                            popRoute()
                            selectTab(GlazeMainTab.STAR)
                        },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.PlanetArchive -> PlanetArchiveScreen(
                        totalStars = starRecords.size,
                        useDynamicBg = settings.useDynamicBg,
                        onPreviewPlanet = { planetId ->
                            pendingPreviewPlanetId = planetId
                            popRoute()
                            selectTab(GlazeMainTab.STAR)
                        },
                        onBack = { popRoute() },
                    )

                    is GlazeRoute.GemShowcase -> GemShowcaseScreen(
                        starRecords = starRecords,
                        initialGemName = route.initialGem,
                        qualityLevel = settings.starQualityLevel,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.BadgeShowcase -> BadgeShowcaseScreen(
                        milestoneState = starMilestone,
                        useDynamicBg = settings.useDynamicBg,
                        onBack = { popRoute() },
                    )

                    GlazeRoute.CompanionPicker -> CompanionPickerScreen(
                        activeCompanionId = settings.activeCompanionId,
                        showOnStar = settings.showCompanionOnStar,
                        useDynamicBg = settings.useDynamicBg,
                        onSelectCompanion = { id ->
                            scope.launch { container.preferences.setActiveCompanionId(id) }
                        },
                        onToggleShowOnStar = { show ->
                            scope.launch { container.preferences.setShowCompanionOnStar(show) }
                        },
                        onOpenExpansionPacks = { pushRoute(GlazeRoute.StarExpansionPacks) },
                        onBack = { popRoute() },
                    )

                    GlazeRoute.StarExpansionPacks -> StarExpansionPackScreen(
                        useDynamicBg = settings.useDynamicBg,
                        onBack = { popRoute() },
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
                onOpenPermissionCenter = { openSettingRoute(GlazeRoute.GuardPermissionCenter) },
                onOpenShieldSettings = { openSettingRoute(GlazeRoute.GuardShieldSettings) },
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
            val forceWhiteStatusBar = (navStack.lastOrNull() is GlazeRoute.GemShowcase) ||
                (navStack.isEmpty() && !showTimerOverlay && !showOnboarding && activeMainTab == GlazeMainTab.STAR)
            val appActivityWindow = (context as? Activity)?.window
            SideEffect {
                appActivityWindow?.let { win ->
                    WindowCompat.getInsetsController(win, win.decorView).isAppearanceLightStatusBars =
                        !forceWhiteStatusBar && !isDark
                }
            }
            LaunchedEffect(forceWhiteStatusBar, isDark) {
                appActivityWindow?.let { win ->
                    WindowCompat.getInsetsController(win, win.decorView).isAppearanceLightStatusBars =
                        !forceWhiteStatusBar && !isDark
                }
            }
            val density = LocalDensity.current

            // 每次冷启动静默检查一次更新：有新版本主动弹窗，无更新或网络异常完全静默
            LaunchedEffect(settingsReady, showOnboarding) {
                if (settingsReady && !showOnboarding && !autoUpdateChecked) {
                    autoUpdateChecked = true
                    delay(1500L)
                    runCatching {
                        AppUpdater.fetchLatestRelease(settings.updateChannel, settings.giteeReleaseRepo)
                    }.onSuccess { rel ->
                        if (rel.hasNewVersion) {
                            startupUpdateRelease = rel
                            showStartupUpdateDialog = true
                        }
                    }
                }
            }

            LaunchedEffect(showTimerOverlay) {
                if (!showTimerOverlay) {
                    morphOverlayMounted = false
                    morphOverlayStarted = false
                    underlayHiddenForMorph = false
                    underlayCaptureStage = 0
                    underlayCaptureCardRect = null
                    morphExclusions.restoreSources()
                    underlaySnapshot = null
                    cardSnapshot = null
                    morphAnchorBounds = null
                    return@LaunchedEffect
                }
                if (rootScreenWidthPx <= 0f || rootScreenHeightPx <= 0f) {
                    withFrameNanos { }
                }
                // 刚从待办/详情点「开始专注」时，给悬浮胶囊最多 2 帧完成挂载与测量
                if (navStack.isEmpty() && miniBarBounds == null) {
                    withFrameNanos { }
                    if (miniBarBounds == null) withFrameNanos { }
                }
                val fallbackH = with(density) { 54.dp.toPx() }
                val fallbackEnd = with(density) { 16.dp.toPx() }
                val fallbackStart = lastMiniBarStartPx.takeIf { it > 0f } ?: fallbackEnd
                val fallbackBottomInset = lastMiniBarBottomInsetPx.takeIf { it > 0f }
                    ?: with(density) { (navBarBottom + 82.dp).toPx() }
                val fallbackBounds = Rect(
                    left = fallbackStart,
                    top = (rootScreenHeightPx - fallbackBottomInset - fallbackH).coerceAtLeast(0f),
                    right = (rootScreenWidthPx - fallbackEnd).coerceAtLeast(fallbackStart + 1f),
                    bottom = (rootScreenHeightPx - fallbackBottomInset).coerceAtLeast(fallbackH),
                )
                val validMini = miniBarBounds?.takeIf { it.width >= 2f && it.height >= 2f }
                val anchor = validMini ?: fallbackBounds
                morphAnchorBounds = anchor
                val captureCard = if (navStack.isEmpty() && validMini != null) validMini else null
                underlayCaptureCardRect = captureCard

                try {
                    // Stage 1：录制包含源胶囊的整页并裁出源胶囊快照
                    val target1 = underlayCaptureDone + 1
                    underlayCaptureStage = 1
                    val stage1Ok = withTimeoutOrNull(120L) {
                        snapshotFlow { underlayCaptureDone >= target1 }.first { it }
                    } != null
                    if (stage1Ok) {
                        if (captureCard != null) {
                            val cSnap = TransitionLayerSnapshot(cardCaptureLayer).also { it.freezeSource() }
                            // Stage 2：排除源胶囊并录制不含源胶囊的干净背景快照（消除退出双层重影）
                            morphExclusions.excludeSources(setOf(TIMER_MINI_BAR_SOURCE_ID))
                            val target2 = underlayCaptureDone + 1
                            underlayCaptureStage = 2
                            val stage2Ok = withTimeoutOrNull(120L) {
                                snapshotFlow { underlayCaptureDone >= target2 }.first { it }
                            } != null
                            morphExclusions.restoreSources()
                            val bgSnap = if (stage2Ok) {
                                TransitionLayerSnapshot(underlayCleanBgLayer).also { it.freezeSource() }
                            } else {
                                TransitionLayerSnapshot(underlayWithSourceLayer).also { it.freezeSource() }
                            }
                            underlaySnapshot = bgSnap
                            cardSnapshot = cSnap
                        } else {
                            underlaySnapshot = TransitionLayerSnapshot(underlayWithSourceLayer).also {
                                it.freezeSource()
                            }
                            cardSnapshot = null
                        }
                    } else {
                        underlayCaptureStage = 0
                        underlaySnapshot = null
                        cardSnapshot = null
                    }
                } finally {
                    underlayCaptureStage = 0
                    morphExclusions.restoreSources()
                }
                morphOverlayMounted = true
                // 兜底：若前景预热超过 160ms 仍未回调，强制放行避免覆盖层卡死
                delay(160L)
                if (showTimerOverlay && !morphOverlayStarted) {
                    underlayHiddenForMorph = true
                    morphOverlayStarted = true
                }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = scheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { scaffoldPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(scaffoldPadding)
                        .onGloballyPositioned { coords ->
                            val origin = coords.positionInRoot()
                            rootOriginX = origin.x
                            rootOriginY = origin.y
                            rootScreenWidthPx = coords.size.width.toFloat()
                            rootScreenHeightPx = coords.size.height.toFloat()
                        },
                ) {
                    // 下层页面容器（主页 + 二级页栈）：两阶段无闪录制，排除源胶囊后固化干净背景快照
                    CompositionLocalProvider(LocalMorphSourceExclusions provides morphExclusions) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    when (underlayCaptureStage) {
                                        1 -> {
                                            underlayWithSourceLayer.record { this@drawWithContent.drawContent() }
                                            val cardRect = underlayCaptureCardRect
                                            if (cardRect != null && cardRect.width >= 2f && cardRect.height >= 2f) {
                                                cardCaptureLayer.recordShaped(
                                                    density = density,
                                                    layoutDirection = layoutDirection,
                                                    size = IntSize(
                                                        cardRect.width.roundToInt().coerceAtLeast(1),
                                                        cardRect.height.roundToInt().coerceAtLeast(1),
                                                    ),
                                                    shape = ContinuousCapsule(),
                                                ) {
                                                    translate(-cardRect.left, -cardRect.top) {
                                                        drawLayer(underlayWithSourceLayer)
                                                    }
                                                }
                                            }
                                            underlayCaptureStage = 0
                                            underlayCaptureDone++
                                            drawLayer(underlayWithSourceLayer)
                                        }
                                        2 -> {
                                            underlayCleanBgLayer.record { this@drawWithContent.drawContent() }
                                            underlayCaptureStage = 0
                                            underlayCaptureDone++
                                            // 本帧仍绘制带源整页到屏幕，确保排除源那 1 帧用户看不到胶囊闪灭
                                            drawLayer(underlayWithSourceLayer)
                                        }
                                        else -> {
                                            if (!underlayHiddenForMorph) {
                                                drawContent()
                                            }
                                        }
                                    }
                                },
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
                            val guardTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 56.dp
                            val starTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset
                            val timelineTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 56.dp
                            val statsTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 56.dp
                            val meTopPadding = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp + baseTopInset + 8.dp
                            val activeHasLargeTitle = activeMainTab == GlazeMainTab.ME && !wide
                            val activeBarHeight = when {
                                activeHasLargeTitle -> 96.dp
                                else -> CollapsibleTopAppBarDefaults.CollapsedHeight
                            }
                            val activeExtraTop = when (activeMainTab) {
                                GlazeMainTab.TODO -> animatedTodoExtraTop
                                GlazeMainTab.GUARD -> 56.dp
                                GlazeMainTab.STATS -> 56.dp
                                else -> 0.dp
                            }
                            val extraMiniBarSpace = if (timerShell.isActive) 88.dp else 0.dp
                            val contentBottomPadding = (if (wide) navBarBottom + 28.dp else navBarBottom + 92.dp) + extraMiniBarSpace
                            val navSampleTrack = remember(wide, navState) {
                                { if (wide) navState.expandProgress.floatValue else 0f }
                            }

                            val scrollSettleTick = rememberScrollSettleTick(
                                todayListState,
                                todoListState,
                                collectionListState,
                                countdownListState,
                                guardListState,
                                starListState,
                                timelineListState,
                                weekListState,
                                trendListState,
                                statsListState,
                                meListState,
                            )
                            val hasOverlayRoute = navStack.isNotEmpty()
                            val auroraVersion = rememberGlazeAuroraVersion()
                            val mainRecordKey = remember(
                                visibleTabs,
                                todoSegment,
                                guardSegment,
                                statsSegment,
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
                                    guardSegment,
                                    statsSegment,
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
                                    hasOverlayRoute,
                                    tabletSelectedTodoId,
                                    tabletSelectedMeRoute.key,
                                )
                            }
                            val effectiveUseDynamicBg = false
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
                                guardListState,
                                starListState,
                                timelineListState,
                                weekListState,
                                trendListState,
                                statsListState,
                                meListState,
                                todoScrollBehavior,
                                guardScrollBehavior,
                                starScrollBehavior,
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
                                    activeMainTab != GlazeMainTab.STAR &&
                                        !hasOverlayRoute && !showTimerOverlay && !showOnboarding && (
                                        bgTransitionActive ||
                                            todayListState.isScrollInProgress ||
                                            todoListState.isScrollInProgress ||
                                            collectionListState.isScrollInProgress ||
                                            countdownListState.isScrollInProgress ||
                                            guardListState.isScrollInProgress ||
                                            starListState.isScrollInProgress ||
                                            timelineListState.isScrollInProgress ||
                                            weekListState.isScrollInProgress ||
                                            trendListState.isScrollInProgress ||
                                            statsListState.isScrollInProgress ||
                                            meListState.isScrollInProgress ||
                                            todoScrollBehavior.edge.overScrollPx != 0f ||
                                            guardScrollBehavior.edge.overScrollPx != 0f ||
                                            starScrollBehavior.edge.overScrollPx != 0f ||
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
                                                beyondViewportPageCount = 0,
                                                userScrollEnabled = false,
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

                                                            GlazeMainTab.GUARD -> GuardMainTab(
                                                                segment = guardSegment,
                                                                settings = settings,
                                                                repo = guardRepo,
                                                                rules = guardRules,
                                                                websiteRules = guardWebsiteRules,
                                                                suggestedApps = guardSuggested,
                                                                timedSchedules = guardSchedules,
                                                                unlockLogs = guardUnlockLogs,
                                                                starRecords = starRecords,
                                                                milestoneState = starMilestone,
                                                                topPadding = guardTopPadding,
                                                                bottomPadding = contentBottomPadding,
                                                                startPadding = startPadding,
                                                                endPadding = endPadding,
                                                                listState = guardListState,
                                                                scrollBehavior = guardScrollBehavior,
                                                                dialogBackdrop = pageBackdrop,
                                                                scope = scope,
                                                                onToggleGlobalEnabled = { enabled ->
                                                                    scope.launch { container.preferences.setGuardGlobalEnabled(enabled) }
                                                                },
                                                                onOpenAppPicker = { mode -> pushRoute(GlazeRoute.GuardAppPicker(mode)) },
                                                                onOpenPermissionCenter = { pushRoute(GlazeRoute.GuardPermissionCenter) },
                                                                onOpenShieldSettings = { pushRoute(GlazeRoute.GuardShieldSettings) },
                                                            )

                                                            GlazeMainTab.STAR -> {
                                                                val starIdx = visibleTabs.indexOf(GlazeMainTab.STAR)
                                                                val starActive = (activeMainTab == GlazeMainTab.STAR || pagerState.targetPage == starIdx) &&
                                                                    navStack.isEmpty() &&
                                                                    !showTimerOverlay &&
                                                                    !showOnboarding &&
                                                                    rewardStarOverlay == null
                                                                StarMainTab(
                                                                    starRecords = starRecords,
                                                                    milestoneState = starMilestone,
                                                                    qualityLevel = settings.starQualityLevel,
                                                                    syncRealLocation = settings.starSyncRealLocation,
                                                                    activeCompanionId = settings.activeCompanionId,
                                                                    showCompanionOnStar = settings.showCompanionOnStar,
                                                                    hideChrome = starHideChrome,
                                                                    showControlSheet = starShowControlSheet,
                                                                    onDismissControlSheet = { starShowControlSheet = false },
                                                                    isSceneActive = starActive,
                                                                    topPadding = starTopPadding,
                                                                    bottomPadding = contentBottomPadding,
                                                                    startPadding = startPadding,
                                                                    endPadding = endPadding,
                                                                    listState = starListState,
                                                                    scrollBehavior = starScrollBehavior,
                                                                    pageBackdrop = pageBackdrop,
                                                                    dialogBackdrop = pageBackdrop,
                                                                    pendingFocusConstellationIdx = pendingFocusConstellationIdx,
                                                                    onConsumeFocusConstellation = { pendingFocusConstellationIdx = -1 },
                                                                    pendingPreviewPlanetId = pendingPreviewPlanetId,
                                                                    onConsumePreviewPlanet = { pendingPreviewPlanetId = null },
                                                                    onQualityChange = { lv ->
                                                                        scope.launch { container.preferences.setStarQualityLevel(lv) }
                                                                    },
                                                                    onSyncRealLocationChange = { enabled ->
                                                                        scope.launch { container.preferences.setStarSyncRealLocation(enabled) }
                                                                    },
                                                                    onOpenArchive = { pushRoute(GlazeRoute.StarArchive) },
                                                                    onOpenPlanetArchive = { pushRoute(GlazeRoute.PlanetArchive) },
                                                                    onOpenGemShowcase = { gem ->
                                                                        pushRoute(GlazeRoute.GemShowcase(gem?.name.orEmpty()))
                                                                    },
                                                                    onOpenBadgeShowcase = { pushRoute(GlazeRoute.BadgeShowcase) },
                                                                    onOpenCompanionPicker = { pushRoute(GlazeRoute.CompanionPicker) },
                                                                    onOpenExpansionPacks = { pushRoute(GlazeRoute.StarExpansionPacks) },
                                                                )
                                                            }

                                                            GlazeMainTab.STATS -> when (statsSegment) {
                                                                1, 2 -> TimelineMainTab(
                                                                    segmentIndex = statsSegment - 1,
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
                                                                3 -> ScreenTrendSection(
                                                                    rules = guardRules,
                                                                    unlockLogs = guardUnlockLogs,
                                                                    starRecords = starRecords,
                                                                    todaySettlement = guardRepo.currentSettlementDate(),
                                                                    topPadding = statsTopPadding,
                                                                    bottomPadding = contentBottomPadding,
                                                                    startPadding = startPadding,
                                                                    endPadding = endPadding,
                                                                    listState = trendListState,
                                                                    scrollBehavior = statsScrollBehavior,
                                                                )
                                                                else -> StatsMainTab(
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
                                                                        statsSegment = 2
                                                                        selectTab(GlazeMainTab.STATS)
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
                                                            }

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

                            // === 2. 渐进模糊 + 顶栏（跟随页面同步平移，已拆分为 GlazeMainTopBar.kt） ===
                            GlazeMainTopBar(
                                visibleTabs = visibleTabs,
                                pagerState = pagerState,
                                wide = wide,
                                topBarMode = navState.topBarMode,
                                statusBarTop = statusBarTop,
                                baseTopInset = baseTopInset,
                                animatedTodoExtraTop = animatedTodoExtraTop,
                                startPadding = startPadding,
                                endPadding = endPadding,
                                navRailInset = navRailInset,
                                pageBackdrop = pageBackdrop,
                                navSampleTrack = navSampleTrack,
                                todoScrollBehavior = todoScrollBehavior,
                                timelineScrollBehavior = timelineScrollBehavior,
                                statsScrollBehavior = statsScrollBehavior,
                                meScrollBehavior = meScrollBehavior,
                                todoSegment = todoSegment,
                                onTodoSegmentChange = { todoSegment = it },
                                guardSegment = guardSegment,
                                onGuardSegmentChange = { guardSegment = it },
                                statsSegment = statsSegment,
                                onStatsSegmentChange = { statsSegment = it },
                                guardScrollBehavior = guardScrollBehavior,
                                starScrollBehavior = starScrollBehavior,
                                onToggleTimelineReverse = { timelineReverseOrder = !timelineReverseOrder },
                                onTimelineToday = { timelineSelectedDate = it },
                                onOpenPermissionCenter = { pushRoute(GlazeRoute.GuardPermissionCenter) },
                                onOpenShieldSettings = { pushRoute(GlazeRoute.GuardShieldSettings) },
                                onAddGuardItem = {
                                    val mode = when (guardSegment) {
                                        2 -> "suggested"
                                        else -> "limit"
                                    }
                                    pushRoute(GlazeRoute.GuardAppPicker(mode))
                                },
                                onOpenStarArchive = { pushRoute(GlazeRoute.StarArchive) },
                                starHideChrome = starHideChrome,
                                onOpenStarControlSheet = { starShowControlSheet = true },
                                onToggleStarHideChrome = { starHideChrome = !starHideChrome },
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

                            // === 3. 后台运行中的悬浮计时胶囊（保留占位测量锚点，供 MorphTransition 原位展开/落回） ===
                            val miniBarStartDp = if (wide) startPadding else 16.dp
                            val miniBarBottomDp = if (wide) navBarBottom + 18.dp else navBarBottom + 82.dp
                            lastMiniBarStartPx = with(density) { miniBarStartDp.toPx() }
                            lastMiniBarBottomInsetPx = with(density) { miniBarBottomDp.toPx() }
                            if (timerShell.isActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                            start = miniBarStartDp,
                                            end = 16.dp,
                                            bottom = miniBarBottomDp,
                                        )
                                        .then(morphSourceExclusion(TIMER_MINI_BAR_SOURCE_ID))
                                        .onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            val left = pos.x - rootOriginX
                                            val top = pos.y - rootOriginY
                                            miniBarBounds = Rect(
                                                left = left,
                                                top = top,
                                                right = left + coords.size.width,
                                                bottom = top + coords.size.height,
                                            )
                                        },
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
                                        5 -> 0.184f
                                        4 -> 0.221f
                                        3 -> 0.29f
                                        else -> 0.42f
                                    }
                                    AnimatedVisibility(
                                        visible = !(activeMainTab == GlazeMainTab.STAR && starHideChrome),
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    ) {
                                        val starDarkNav = activeMainTab == GlazeMainTab.STAR
                                        NexioTheme(
                                            isDark = if (starDarkNav) true else isDark,
                                            colorScheme = if (starDarkNav) NexioDarkColorScheme.copy(primary = scheme.primary) else scheme,
                                        ) {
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
                                                    .padding(start = 8.dp, end = 8.dp, bottom = navBarBottom.coerceAtLeast(8.dp)),
                                            )
                                        }
                                    }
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
                    }
                    }

                    // === 6. 全屏专注计时页覆盖层（双层硬件快照驱动 MorphTransition，形变期零 SoftGlass 重算） ===
                    if (showTimerOverlay && morphOverlayMounted && rootScreenWidthPx > 0f && rootScreenHeightPx > 0f) {
                        val fallbackH = with(density) { 54.dp.toPx() }
                        val fallbackEnd = with(density) { 16.dp.toPx() }
                        val fallbackStart = lastMiniBarStartPx.takeIf { it > 0f } ?: fallbackEnd
                        val fallbackBottomInset = lastMiniBarBottomInsetPx.takeIf { it > 0f }
                            ?: with(density) { (navBarBottom + 82.dp).toPx() }
                        val fallbackBounds = Rect(
                            left = fallbackStart,
                            top = (rootScreenHeightPx - fallbackBottomInset - fallbackH).coerceAtLeast(0f),
                            right = (rootScreenWidthPx - fallbackEnd).coerceAtLeast(fallbackStart + 1f),
                            bottom = (rootScreenHeightPx - fallbackBottomInset).coerceAtLeast(fallbackH),
                        )
                        val anchorBounds = morphAnchorBounds
                            ?: miniBarBounds?.takeIf { it.width > 0f && it.height > 0f }
                            ?: fallbackBounds
                        val isSummaryPhase = timerShell.phase == TimerPhase.SUMMARY

                        FocusTimerMorphOverlay(
                            anchorBounds = anchorBounds,
                            screenWidthPx = rootScreenWidthPx,
                            screenHeightPx = rootScreenHeightPx,
                            screenCornerRadii = screenCornerRadii,
                            isDark = isDark,
                            surfaceColor = scheme.surface,
                            started = morphOverlayStarted,
                            underlaySnapshot = underlaySnapshot,
                            cardSnapshot = cardSnapshot,
                            waitExtraAuroraFrame = settings.timerBgMode == TimerBgMode.DYNAMIC,
                            onReadyToStart = {
                                if (showTimerOverlay) {
                                    underlayHiddenForMorph = true
                                    morphOverlayStarted = true
                                }
                            },
                            onExitFinishedCleanup = {
                                underlayHiddenForMorph = false
                                morphOverlayStarted = false
                                morphOverlayMounted = false
                                underlaySnapshot = null
                                cardSnapshot = null
                            },
                            defaultCloseAction = {
                                if (isSummaryPhase) container.timerEngine.dismissSummary()
                                else container.timerEngine.minimizeFullscreen()
                            },
                        ) { closeWithMorph ->
                            FocusTimerScreen(
                                timerStateFlow = container.timerEngine.state,
                                settings = settings,
                                mottos = mottos,
                                countdowns = countdowns,
                                handleSystemBack = false,
                                onMinimize = { closeWithMorph { container.timerEngine.minimizeFullscreen() } },
                                onPause = { container.timerEngine.pause() },
                                onResume = { container.timerEngine.resume() },
                                onFinishEarly = { container.timerEngine.finishEarly() },
                                onAbandon = { reason -> closeWithMorph { container.timerEngine.abandon(reason) } },
                                onSkipBreak = { container.timerEngine.skipBreak() },
                                onOpenBreathe = {
                                    closeWithMorph {
                                        container.timerEngine.minimizeFullscreen()
                                        pushRoute(GlazeRoute.Breathe)
                                    }
                                },
                                onToggleBgmMute = { container.timerEngine.toggleBgmTempMute() },
                                onNextBgm = {
                                    val nextKey = container.audioManager.nextBgm(settings.customBgmUri, settings.bgmVolume)
                                    scope.launch { container.preferences.setSelectedBgmKey(nextKey) }
                                },
                                onCycleBgmPlayMode = {
                                    val list = AudioPlayMode.entries
                                    val next = list[(list.indexOf(settings.bgmPlayMode) + 1) % list.size]
                                    container.audioManager.setPlayMode(next)
                                    scope.launch { container.preferences.setBgmPlayMode(next) }
                                },
                                sampleSpectrumBands = { out -> container.audioManager.sampleSpectrumBands(out) },
                                isBgmPlayingFlow = container.audioManager.isBgmPlaying,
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
                                onDismissSummary = { closeWithMorph { container.timerEngine.dismissSummary() } },
                                currentTodoSubtasks = remember(subtasks, currentTimerTodoId) {
                                    if (currentTimerTodoId == null) emptyList()
                                    else subtasks.filter { it.todoId == currentTimerTodoId }
                                },
                                onToggleSubtask = { stId ->
                                    scope.launch { container.repository.toggleSubtask(stId) }
                                },
                            )
                        }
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
                    val activeDialogBaseBackdrop =
                        if (navStack.isNotEmpty()) (subPageBackdropRegistry.current ?: pageBackdrop) else pageBackdrop
                    GlazeMainDialogs(
                        state = dialogs,
                        container = container,
                        settings = settings,
                        todos = todos,
                        collections = collections,
                        tags = tags,
                        clockOnRecords = clockOnRecords,
                        timelineSelectedDate = timelineSelectedDate,
                        pageBackdrop = activeDialogBaseBackdrop,
                        snackbarState = snackbarState,
                        scope = scope,
                        onPopTodoDetailIfActive = {
                            if (navStack.lastOrNull() is GlazeRoute.TodoDetail) popRoute()
                        },
                        onRequestNotifPermission = { requestNotifPermissionOnce() },
                    )

                    // === 9. 冷启动静默检查发现新版本提示弹窗 ===
                    val startupDialogBackdrop = overlayDialogBackdrop(activeDialogBaseBackdrop)
                    val detectedRel = startupUpdateRelease
                    OverlayDialog(
                        show = showStartupUpdateDialog && detectedRel != null,
                        title = "发现新版本",
                        liquidGlassBackdrop = startupDialogBackdrop,
                        onDismissRequest = { showStartupUpdateDialog = false },
                    ) {
                        if (detectedRel != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GlazeTag(text = BuildConfig.VERSION_NAME)
                                    NexioText(
                                        text = "→",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    GlazeTag(text = detectedRel.tagName)
                                    if (detectedRel.isPrerelease) {
                                        GlazeTag(text = "Beta")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    val sizeLabel = AppUpdater.formatBytes(detectedRel.apkSizeBytes)
                                    if (sizeLabel.isNotBlank()) {
                                        NexioText(
                                            text = sizeLabel,
                                            style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    }
                                }
                                if (detectedRel.notes.isNotBlank()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = androidx.compose.foundation.layout.PaddingValues(14.dp),
                                        colors = CardDefaults.defaultColors(
                                            color = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                        ),
                                    ) {
                                        GlazeMarkdownText(
                                            markdown = detectedRel.notes,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .verticalScroll(rememberScrollState()),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Button(
                                        onClick = { showStartupUpdateDialog = false },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText(
                                            text = "稍后再说",
                                            style = NexioTheme.textStyles.button,
                                            color = scheme.onSecondaryVariant,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            showStartupUpdateDialog = false
                                            pendingUpdateRelease = detectedRel
                                            autoStartUpdateDownload = true
                                            openSettingRoute(GlazeRoute.AppUpdate)
                                        },
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText(
                                            text = "立即更新",
                                            style = NexioTheme.textStyles.button,
                                            color = scheme.onPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // === 10. V5-M4 飞星入空奖励仪式覆盖层 ===
                    StarRewardOverlay(
                        star = rewardStarOverlay,
                        qualityLevel = settings.starQualityLevel,
                        onDismiss = { rewardStarOverlay = null },
                        onOpenGemShowcase = { gem ->
                            rewardStarOverlay = null
                            pushRoute(GlazeRoute.GemShowcase(gem.name))
                        },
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

/**
 * 专注计时页双层硬件位图 MorphTransition 原位形变覆盖层。
 *
 * - 展开前先预热首帧 `FocusTimerScreen` 并固化为单张硬件位图，形变全程零 SoftGlass 折射重算、零嵌套 FBO；
 * - 展开/收起期间底层主页由 [underlaySnapshot] + `MirroredSnapshotBackdrop` 接管，活树完全跳过绘制；
 * - 全屏落地后自动释放前景位图并恢复活树交互与跳秒。
 */
@Composable
private fun FocusTimerMorphOverlay(
    anchorBounds: Rect,
    screenWidthPx: Float,
    screenHeightPx: Float,
    screenCornerRadii: ScreenCornerRadiiPx,
    isDark: Boolean,
    surfaceColor: Color,
    started: Boolean,
    underlaySnapshot: TransitionLayerSnapshot?,
    cardSnapshot: TransitionLayerSnapshot?,
    waitExtraAuroraFrame: Boolean,
    onReadyToStart: () -> Unit,
    onExitFinishedCleanup: () -> Unit,
    defaultCloseAction: () -> Unit,
    content: @Composable (closeWithMorph: (onFinished: () -> Unit) -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val startedState = rememberUpdatedState(started)
    val contentLayer = rememberGraphicsLayer()
    var frozenContentBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var pendingCaptureMode by remember { mutableIntStateOf(0) } // 0=无, 1=展开前预热, 2=按钮收起前捕获
    var pendingCaptureTick by remember { mutableIntStateOf(0) }
    var asyncFreezeNeeded by remember { mutableStateOf(false) }
    var closeInFlight by remember { mutableStateOf(false) }
    val capsuleShape = remember { ContinuousCapsule() }
    val density = LocalDensity.current
    val startCornerRadiusDp = remember(anchorBounds.height, density) {
        (anchorBounds.height / 2f / density.density).coerceIn(16f, 40f)
    }

    val morph = rememberMorphTransition(
        cardLeft = anchorBounds.left,
        cardTop = anchorBounds.top,
        cardWidth = anchorBounds.width,
        cardHeight = anchorBounds.height,
        screenWidth = screenWidthPx,
        screenHeight = screenHeightPx,
        screenCornerRadius = screenCornerRadii,
        startCornerRadiusDp = startCornerRadiusDp,
        onBackStart = { asyncFreezeNeeded = true },
        onReopen = { closeInFlight = false },
        onBack = {
            onExitFinishedCleanup()
            defaultCloseAction()
        },
        autoStart = false,
        autoStartSignal = { startedState.value },
        predictiveBackEnabled = { true },
    )

    // MorphTransition 展开阶段不会将 animating 置 true，必须联合 progress/scale/gesture 判定
    val isForegroundMorphing by remember(morph, started) {
        derivedStateOf {
            val s = morph.state.value
            !started || morph.animating.value || s.progress < 0.999f || s.gesture > 0.001f || s.scale < 0.999f
        }
    }

    // 展开前预热首帧：待 FocusTimerScreen 完成首次布局与极光落帧后录成硬件位图再放行形变
    LaunchedEffect(Unit) {
        withTimeoutOrNull(140L) {
            withFrameNanos { }
            if (waitExtraAuroraFrame) {
                withFrameNanos { }
                withFrameNanos { }
            }
            val targetTick = pendingCaptureTick + 1
            pendingCaptureMode = 1
            snapshotFlow { pendingCaptureTick >= targetTick }.first { it }
            frozenContentBitmap = runCatching { contentLayer.toImageBitmap() }.getOrNull()
        }
        pendingCaptureMode = 0
        onReadyToStart()
    }

    // 全屏落地后立即释放前景硬件位图，恢复活树交互并节省显存
    LaunchedEffect(isForegroundMorphing, started) {
        if (started && !isForegroundMorphing) {
            frozenContentBitmap = null
            asyncFreezeNeeded = false
            closeInFlight = false
        }
    }

    // 侧滑预测性返回首帧无法挂起，在触发后下一帧异步固化为硬件位图
    LaunchedEffect(asyncFreezeNeeded) {
        if (asyncFreezeNeeded && frozenContentBitmap == null) {
            withFrameNanos { }
            frozenContentBitmap = runCatching { contentLayer.toImageBitmap() }.getOrNull()
        }
    }

    // 横竖屏旋转导致屏幕尺寸变化时丢弃旧尺寸位图
    LaunchedEffect(screenWidthPx, screenHeightPx) {
        frozenContentBitmap = null
    }

    val closeWithMorph: (onFinished: () -> Unit) -> Unit = remember(morph, scope) {
        { onFinished ->
            if (!closeInFlight && !morph.animating.value) {
                closeInFlight = true
                scope.launch {
                    withTimeoutOrNull(60L) {
                        val targetTick = pendingCaptureTick + 1
                        pendingCaptureMode = 2
                        snapshotFlow { pendingCaptureTick >= targetTick }.first { it }
                        frozenContentBitmap = runCatching { contentLayer.toImageBitmap() }.getOrNull()
                    }
                    pendingCaptureMode = 0
                    morph.close {
                        onExitFinishedCleanup()
                        onFinished()
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 下层快照镜像缩退背景（仅形变进行中绘制，全屏落地后完全跳过）
        if (started && isForegroundMorphing && underlaySnapshot != null) {
            MirroredSnapshotBackdrop(
                snapshot = underlaySnapshot,
                shrink = { morph.backgroundScale.value },
                backgroundColor = surfaceColor,
                blurRadiusPx = { 0f },
            )
        }

        // 2. 压暗遮罩与收起途中点源胶囊续开命中层
        if (started && isForegroundMorphing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = morph.state.value.bgAlpha.morphDimAlpha(isDark)
                        if (a > 0.001f) drawRect(Color.Black.copy(alpha = a))
                    }
                    .morphReopenOnCardTap(morph),
            )
        }

        // 3. 前景形变容器（预热期保持恒等变换且 alpha=1 防止 HWUI 跳过录制，内层控制是否上屏）
        val outerCardModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!started) {
                    scaleX = 1f
                    scaleY = 1f
                    translationX = 0f
                    translationY = 0f
                    alpha = 1f
                } else {
                    val s = morph.state.value
                    scaleX = s.scale
                    scaleY = s.scale
                    translationX = s.translationX
                    translationY = s.translationY
                    transformOrigin = TransformOrigin(s.anchorX, 0.5f)
                    // 有源胶囊快照时全程 alpha=1，消除外层离屏 FBO；无快照时柔和淡入淡出
                    alpha = if (cardSnapshot != null) 1f else (s.progress / 0.25f).coerceIn(0f, 1f)
                }
            }
            .then(
                if (started) {
                    Modifier
                        .morphClip(morph)
                        .morphSnapshotBackground(
                            morph = morph,
                            snapshot = cardSnapshot,
                            background = surfaceColor,
                            sourceShape = capsuleShape,
                            sourceBackground = surfaceColor,
                        )
                } else {
                    Modifier
                },
            )

        Box(modifier = outerCardModifier) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        when (pendingCaptureMode) {
                            1 -> {
                                contentLayer.record { this@drawWithContent.drawContent() }
                                pendingCaptureMode = 0
                                pendingCaptureTick++
                            }
                            2 -> {
                                contentLayer.record { this@drawWithContent.drawContent() }
                                pendingCaptureMode = 0
                                pendingCaptureTick++
                                drawLayer(contentLayer)
                            }
                            else -> {
                                if (!started) {
                                    // 预热未完成前不上屏，保持真实主页无闪动露出
                                    return@drawWithContent
                                }
                                if (isForegroundMorphing) {
                                    val bmp = frozenContentBitmap
                                    val a = morph.state.value.contentAlpha
                                    val w = size.width.roundToInt()
                                    val h = size.height.roundToInt()
                                    if (bmp != null && bmp.width == w && bmp.height == h) {
                                        if (a > 0.001f) {
                                            drawImage(
                                                image = bmp,
                                                dstSize = IntSize(w, h),
                                                alpha = a,
                                            )
                                        }
                                    } else {
                                        // 侧滑手势等尚未预冻位图的首帧：先录层再上屏并请求异步冻结
                                        contentLayer.record { this@drawWithContent.drawContent() }
                                        if (a > 0.001f) {
                                            drawLayer(contentLayer)
                                        }
                                        asyncFreezeNeeded = true
                                    }
                                } else {
                                    drawContent()
                                }
                            }
                        }
                    },
            ) {
                CompositionLocalProvider(LocalContentFrozen provides isForegroundMorphing) {
                    content(closeWithMorph)
                }
            }
        }
    }
}
