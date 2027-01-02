package com.snuff.glaze.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.FocusStatus
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.HabitCheckIn
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoType
import com.snuff.glaze.data.model.WidgetTransparencyStyle
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.widget.CountdownWidgetProvider
import com.snuff.glaze.widget.FocusOverviewWidgetProvider
import com.snuff.glaze.widget.GlazeWidgetPinHelper
import com.snuff.glaze.widget.GlazeWidgetUpdater
import com.snuff.glaze.widget.StarConstellationWidgetProvider
import com.snuff.glaze.widget.StarCountWidgetProvider
import com.snuff.glaze.widget.TodoListWidgetProvider
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

/**
 * 桌面小组件设置与实时预览页（严格遵循 NexioUI + SoftGlass 双无环兄弟层采样规范）。
 */
@Composable
fun WidgetSettingsScreen(
    settings: GlazeSettings,
    todos: List<TodoItem>,
    checkIns: List<HabitCheckIn>,
    focusSessions: List<FocusSession>,
    countdowns: List<FutureCountdown>,
    onSelectTransparency: (WidgetTransparencyStyle) -> Unit,
    onSelectDailyGoalMinutes: (Int) -> Unit,
    onToggleTodoWidgetTodayOnly: (Boolean) -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = LocalGlazeSnackbar.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    // 双无环兄弟采样层：bgBackdrop 仅服务页面内分段栏与芯片，pageBackdrop 仅供顶栏与返回按钮
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    var showPermDialog by remember { mutableStateOf(false) }
    var shortcutPermDenied by remember { mutableStateOf(GlazeWidgetPinHelper.isMiuiShortcutPermissionDenied(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shortcutPermDenied = GlazeWidgetPinHelper.isMiuiShortcutPermissionDenied(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    val todoPinCount = remember(manager, settleTick) {
        runCatching {
            manager.getAppWidgetIds(ComponentName(context, TodoListWidgetProvider::class.java)).size
        }.getOrDefault(0)
    }
    val focusPinCount = remember(manager, settleTick) {
        runCatching {
            manager.getAppWidgetIds(ComponentName(context, FocusOverviewWidgetProvider::class.java)).size
        }.getOrDefault(0)
    }
    val cdPinCount = remember(manager, settleTick) {
        runCatching {
            manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java)).size
        }.getOrDefault(0)
    }
    val starConstPinCount = remember(manager, settleTick) {
        runCatching {
            manager.getAppWidgetIds(ComponentName(context, StarConstellationWidgetProvider::class.java)).size
        }.getOrDefault(0)
    }
    val starCountPinCount = remember(manager, settleTick) {
        runCatching {
            manager.getAppWidgetIds(ComponentName(context, StarCountWidgetProvider::class.java)).size
        }.getOrDefault(0)
    }

    val todayStr = remember { LocalDate.now().toString() }
    val checkInsToday = remember(checkIns, todayStr) {
        checkIns.asSequence().filter { it.businessDate == todayStr }.map { it.todoId }.toSet()
    }
    val previewTodos = remember(todos, checkInsToday, settings.todoWidgetTodayOnly, settings.todayCarryOver) {
        GlazeWidgetUpdater.filterDisplayTodos(
            todos = todos,
            habitCheckInsToday = checkInsToday,
            todayOnly = settings.todoWidgetTodayOnly,
            todayCarryOver = settings.todayCarryOver,
        ).take(3)
    }
    val unfinishedCount = remember(todos, checkInsToday, settings.todoWidgetTodayOnly, settings.todayCarryOver) {
        GlazeWidgetUpdater.filterDisplayTodos(
            todos = todos,
            habitCheckInsToday = checkInsToday,
            todayOnly = settings.todoWidgetTodayOnly,
            todayCarryOver = settings.todayCarryOver,
        ).count { item ->
            if (item.type == TodoType.HABIT) !checkInsToday.contains(item.id) else !item.completed
        }
    }
    val todayFocusMinutes = remember(focusSessions, todayStr) {
        focusSessions.filter { it.businessDate == todayStr && it.status != FocusStatus.ABANDONED }
            .sumOf { it.durationSeconds } / 60
    }
    val todayFocusCount = remember(focusSessions, todayStr) {
        focusSessions.count { it.businessDate == todayStr && it.status != FocusStatus.ABANDONED }
    }
    val primaryCountdown = remember(countdowns) {
        GlazeWidgetUpdater.pickPrimaryCountdown(countdowns)
    }

    val auroraVersion = rememberGlazeAuroraVersion()
    val bgRecordKey = remember(isDark, settings.useDynamicBg, auroraVersion) { listOf(isDark, settings.useDynamicBg, auroraVersion) }
    val pageRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.widgetTransparency,
        settings.widgetDailyGoalMinutes,
        settings.todoWidgetTodayOnly,
        settings.todayCarryOver,
        settleTick,
        todos.size,
        focusSessions.size,
        countdowns.size,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
            settings.widgetTransparency,
            settings.widgetDailyGoalMinutes,
            settings.todoWidgetTodayOnly,
            settings.todayCarryOver,
            settleTick,
            todos.size,
            focusSessions.size,
            countdowns.size,
        )
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val cardBgColor = remember(settings.widgetTransparency, isDark) {
        when (settings.widgetTransparency) {
            WidgetTransparencyStyle.GLASS -> if (isDark) Color(0xBF1C1F26) else Color(0xC4FFFFFF)
            WidgetTransparencyStyle.FROSTED -> if (isDark) Color(0xE61A1D24) else Color(0xE8F8FAFC)
            WidgetTransparencyStyle.SOLID -> if (isDark) Color(0xFF1B1D22) else Color(0xFFFFFFFF)
        }
    }
    val cardBorderColor = remember(settings.widgetTransparency, isDark) {
        when (settings.widgetTransparency) {
            WidgetTransparencyStyle.GLASS -> if (isDark) Color(0x36FFFFFF) else Color(0xB3FFFFFF)
            WidgetTransparencyStyle.FROSTED -> if (isDark) Color(0x28FFFFFF) else Color(0xCCFFFFFF)
            WidgetTransparencyStyle.SOLID -> if (isDark) Color(0x20FFFFFF) else Color(0x14000000)
        }
    }

    fun requestPin(
        providerClass: Class<out android.appwidget.AppWidgetProvider>,
        label: String,
    ) {
        GlazeWidgetPinHelper.requestPin(
            context = context,
            providerClass = providerClass,
            label = label,
            onNeedShortcutPermission = {
                shortcutPermDenied = true
                showPermDialog = true
            },
            onUnsupported = {
                snackbar?.show("当前桌面不支持直接添加，请长按桌面进入「小部件 → 安卓小部件」手动添加")
            },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 兄弟层 1：纯背景层（不透明底色位于 layerBackdrop 内部首个子节点，严禁在外层先挂 background）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = bgRecordKey,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // 兄弟层 2：页面主内容层（供顶部渐进模糊与返回按钮采样）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = pageRecordKey,
                        mustRecord = pageMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .scrollEdge(listState, scrollBehavior)
                        .scrollEndHaptic(),
                    contentPadding = PaddingValues(
                        top = topBarContentTopPadding(scrollBehavior),
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 36.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 外观与目标设置
                    item(key = "widget_style_card") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("材质与目标")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    NexioText(
                                        text = "小组件背景质感",
                                        style = NexioTheme.textStyles.headline2,
                                        color = scheme.onSurface,
                                    )
                                    SegmentedControl(
                                        options = WidgetTransparencyStyle.entries.map { it.label },
                                        selectedIndex = WidgetTransparencyStyle.entries.indexOf(settings.widgetTransparency),
                                        onSelect = { idx ->
                                            onSelectTransparency(WidgetTransparencyStyle.entries[idx])
                                        },
                                        backdrop = bgBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    NexioText(
                                        text = settings.widgetTransparency.desc,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    NexioText(
                                        text = "今日专注目标时长",
                                        style = NexioTheme.textStyles.headline2,
                                        color = scheme.onSurface,
                                    )
                                    val goalOptions = listOf(60, 90, 120, 180)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        goalOptions.forEach { mins ->
                                            GlazeChoiceChip(
                                                label = "${mins}分",
                                                selected = settings.widgetDailyGoalMinutes == mins,
                                                onClick = { onSelectDailyGoalMinutes(mins) },
                                                backdrop = bgBackdrop,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    SwitchPreference(
                                        checked = settings.todoWidgetTodayOnly,
                                        onCheckedChange = onToggleTodoWidgetTodayOnly,
                                        title = "待办小组件仅显示今日聚焦",
                                        summary = "开启后仅展示「今天」页的今日必做与今日习惯",
                                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
                                    )
                                    if (shortcutPermDenied) {
                                        ArrowPreference(
                                            title = "开启桌面快捷方式权限",
                                            summary = "小米澎湃OS需先允许此权限，方可应用内一键添加小组件",
                                            insideMargin = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
                                            onClick = { GlazeWidgetPinHelper.openShortcutPermissionSettings(context) },
                                        )
                                    }
                                    ArrowPreference(
                                        title = "立即同步桌面小组件",
                                        summary = "将最新待办、主题色与通透材质推送至桌面",
                                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
                                        endActions = {
                                            Icon(
                                                imageVector = NexioIcons.Refresh,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                        onClick = {
                                            scope.launch {
                                                GlazeWidgetUpdater.updateAllWidgets(context)
                                                snackbar?.show("已同步全部桌面小组件")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 预览 1：今日待办清单 (4×2)
                    item(key = "preview_todo") {
                        WidgetPreviewCard(
                            title = "今日待办清单",
                            sizeTag = "4 × 2",
                            pinnedCount = todoPinCount,
                            description = "支持直接在桌面勾选完成或打卡习惯，点击任务直达专注计时，右上角 + 快速新建。",
                            onAddClick = { requestPin(TodoListWidgetProvider::class.java, "今日待办清单") },
                        ) {
                            WidgetWallpaperStage(isDark = isDark, accent = scheme.primary) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(20.dp))
                                        .background(cardBgColor)
                                        .border(1.dp, cardBorderColor, ContinuousRoundedRectangle(20.dp))
                                        .padding(14.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.Ok,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            NexioText(
                                                text = if (settings.todoWidgetTodayOnly) "今日聚焦" else "今日待办",
                                                style = NexioTheme.textStyles.headline2.copy(fontSize = 14.sp),
                                                color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(ContinuousCapsule)
                                                    .background(if (isDark) Color(0x28FFFFFF) else Color(0x160F172A))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                NexioText(
                                                    text = unfinishedCount.toString(),
                                                    style = NexioTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                                                    color = scheme.primary,
                                                )
                                            }
                                            Spacer(Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(ContinuousCapsule)
                                                    .background(if (isDark) Color(0x28FFFFFF) else Color(0x160F172A)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = NexioIcons.Add,
                                                    contentDescription = null,
                                                    tint = scheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }

                                        val sampleRows = previewTodos.ifEmpty {
                                            listOf(
                                                TodoItem(title = "阅读 30 分钟", durationMinutes = 30),
                                                TodoItem(title = "晨间复盘打卡", type = TodoType.HABIT, completed = true),
                                            )
                                        }
                                        sampleRows.forEach { item ->
                                            val isDone = if (item.type == TodoType.HABIT) {
                                                checkInsToday.contains(item.id) || (previewTodos.isEmpty() && item.completed)
                                            } else {
                                                item.completed
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(ContinuousRoundedRectangle(11.dp))
                                                    .background(if (isDark) Color(0x1AFFFFFF) else Color(0x120F172A))
                                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(ContinuousCapsule)
                                                        .background(if (isDone) scheme.primary else Color.Transparent)
                                                        .border(
                                                            width = if (isDone) 0.dp else 1.5.dp,
                                                            color = if (isDone) Color.Transparent else (if (isDark) Color(0xFF94A3B8) else Color(0xFF8892A0)),
                                                            shape = ContinuousCapsule,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (isDone) {
                                                        Icon(
                                                            imageVector = NexioIcons.Ok,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp),
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                NexioText(
                                                    text = item.title,
                                                    style = NexioTheme.textStyles.body2.copy(
                                                        fontSize = 12.5.sp,
                                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                    ),
                                                    color = when {
                                                        isDone -> if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280)
                                                        isDark -> Color(0xFFF3F4F6)
                                                        else -> Color(0xFF111827)
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                NexioText(
                                                    text = when {
                                                        item.type == TodoType.HABIT -> "习惯"
                                                        item.type == TodoType.GOAL -> "目标"
                                                        else -> "${item.durationMinutes}分"
                                                    },
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 预览 2：今日专注概览 (4×2)
                    item(key = "preview_focus") {
                        val goalMin = settings.widgetDailyGoalMinutes.coerceAtLeast(15)
                        val ratio = (todayFocusMinutes.toFloat() / goalMin.toFloat()).coerceIn(0f, 1f)
                        val percent = (ratio * 100f).toInt().coerceIn(0, 999)
                        val durationText = when {
                            todayFocusMinutes >= 60 -> "${todayFocusMinutes / 60}h ${todayFocusMinutes % 60}m"
                            todayFocusMinutes > 0 -> "$todayFocusMinutes 分钟"
                            else -> "0 分钟"
                        }
                        WidgetPreviewCard(
                            title = "今日专注概览",
                            sizeTag = "4 × 2",
                            pinnedCount = focusPinCount,
                            description = "展示今日累计专注时长、次数与目标进度环，右侧按钮可一键开启下一项专注。",
                            onAddClick = { requestPin(FocusOverviewWidgetProvider::class.java, "今日专注概览") },
                        ) {
                            WidgetWallpaperStage(isDark = isDark, accent = scheme.primary) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(20.dp))
                                        .background(cardBgColor)
                                        .border(1.dp, cardBorderColor, ContinuousRoundedRectangle(20.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = NexioIcons.Timer,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            NexioText(
                                                text = "今日专注",
                                                style = NexioTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
                                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF4B5563),
                                            )
                                        }
                                        NexioText(
                                            text = durationText,
                                            style = NexioTheme.textStyles.title1.copy(
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                        )
                                        NexioText(
                                            text = "已完成 $todayFocusCount 次 · 目标 $goalMin 分",
                                            style = NexioTheme.textStyles.footnote2,
                                            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(7.dp)
                                                    .clip(ContinuousCapsule)
                                                    .background(if (isDark) Color(0x2EFFFFFF) else Color(0x1A0F172A)),
                                            ) {
                                                if (ratio > 0f) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .fillMaxWidth(ratio.coerceAtLeast(0.06f))
                                                            .clip(ContinuousCapsule)
                                                            .background(scheme.primary),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            NexioText(
                                                text = "$percent%",
                                                style = NexioTheme.textStyles.footnote2.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = scheme.primary,
                                            )
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val ringColor = scheme.primary
                                        val trackColor = if (isDark) Color(0x34FFFFFF) else Color(0x1C0F172A)
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .drawBehind {
                                                    val stroke = 5.dp.toPx()
                                                    val pad = stroke / 2f
                                                    val sz = Size(size.width - stroke, size.height - stroke)
                                                    drawArc(
                                                        color = trackColor,
                                                        startAngle = 0f,
                                                        sweepAngle = 360f,
                                                        useCenter = false,
                                                        topLeft = Offset(pad, pad),
                                                        size = sz,
                                                        style = Stroke(stroke, cap = StrokeCap.Round),
                                                    )
                                                    if (ratio > 0f) {
                                                        drawArc(
                                                            color = ringColor,
                                                            startAngle = -90f,
                                                            sweepAngle = 360f * ratio,
                                                            useCenter = false,
                                                            topLeft = Offset(pad, pad),
                                                            size = sz,
                                                            style = Stroke(stroke, cap = StrokeCap.Round),
                                                        )
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.Timer,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousCapsule)
                                                .background(scheme.primary)
                                                .padding(horizontal = 12.dp, vertical = 5.dp),
                                        ) {
                                            NexioText(
                                                text = "开始专注",
                                                style = NexioTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 预览 3：未来倒数日 (2×2)
                    item(key = "preview_countdown") {
                        val badge = when {
                            primaryCountdown == null -> "倒数日"
                            primaryCountdown.second > 0L -> "还有"
                            primaryCountdown.second == 0L -> "就是今天"
                            else -> "已过"
                        }
                        val daysText = primaryCountdown?.let { abs(it.second).toString() } ?: "14"
                        val titleText = primaryCountdown?.first?.title ?: "添加重要日子"
                        val dateText = primaryCountdown?.first?.targetDate ?: "点此前往创建"

                        WidgetPreviewCard(
                            title = "未来倒数日",
                            sizeTag = "2 × 2",
                            pinnedCount = cdPinCount,
                            description = "优先展示已标记在计时页显示且最近到来的重要日程，点击直达倒数日列表。",
                            onAddClick = { requestPin(CountdownWidgetProvider::class.java, "未来倒数日") },
                        ) {
                            WidgetWallpaperStage(isDark = isDark, accent = scheme.primary) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(152.dp)
                                            .height(142.dp)
                                            .clip(ContinuousRoundedRectangle(22.dp))
                                            .background(cardBgColor)
                                            .border(1.dp, cardBorderColor, ContinuousRoundedRectangle(22.dp))
                                            .padding(14.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(ContinuousCapsule)
                                                        .background(if (isDark) Color(0x28FFFFFF) else Color(0x160F172A))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                                ) {
                                                    NexioText(
                                                        text = badge,
                                                        style = NexioTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Bold),
                                                        color = scheme.primary,
                                                    )
                                                }
                                                Spacer(Modifier.weight(1f))
                                                Icon(
                                                    imageVector = NexioIcons.Months,
                                                    contentDescription = null,
                                                    tint = scheme.primary,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.Bottom) {
                                                NexioText(
                                                    text = daysText,
                                                    style = NexioTheme.textStyles.title1.copy(
                                                        fontSize = 34.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                NexioText(
                                                    text = "天",
                                                    style = NexioTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                                    modifier = Modifier.padding(bottom = 5.dp),
                                                )
                                            }
                                            Column {
                                                NexioText(
                                                    text = titleText,
                                                    style = NexioTheme.textStyles.body2.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                NexioText(
                                                    text = dateText,
                                                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                                                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 预览 4：星座点亮进度 (4×2)
                    item(key = "preview_star_constellation") {
                        WidgetPreviewCard(
                            title = "星座点亮进度",
                            sizeTag = "4 × 2",
                            pinnedCount = starConstPinCount,
                            description = "展示当前正在点亮的星座连线与完成座数，点击直达专注星空舞台。",
                            onAddClick = { requestPin(StarConstellationWidgetProvider::class.java, "星座点亮进度") },
                        ) {
                            WidgetWallpaperStage(isDark = isDark, accent = scheme.primary) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(22.dp))
                                        .background(cardBgColor)
                                        .border(1.dp, cardBorderColor, ContinuousRoundedRectangle(22.dp))
                                        .padding(16.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            NexioText("专注星空", style = NexioTheme.textStyles.footnote2, color = scheme.primary)
                                            NexioText(
                                                "仙女座",
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                            )
                                            NexioText(
                                                "已点亮 3/7 · 完成 0/88 座",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                            )
                                        }
                                        NexioText(
                                            "✦ ─ ✦ ─ ✧",
                                            fontSize = 18.sp,
                                            color = scheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 预览 5：星光收集总数 (2×2)
                    item(key = "preview_star_count") {
                        WidgetPreviewCard(
                            title = "星光收集总数",
                            sizeTag = "2 × 2",
                            pinnedCount = starCountPinCount,
                            description = "一览累计点亮的星星总数、总连胜天数与稀有宝石收集进度。",
                            onAddClick = { requestPin(StarCountWidgetProvider::class.java, "星光收集总数") },
                        ) {
                            WidgetWallpaperStage(isDark = isDark, accent = scheme.primary) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(152.dp)
                                            .height(132.dp)
                                            .clip(ContinuousRoundedRectangle(22.dp))
                                            .background(cardBgColor)
                                            .border(1.dp, cardBorderColor, ContinuousRoundedRectangle(22.dp))
                                            .padding(14.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            NexioText("星光收藏", style = NexioTheme.textStyles.footnote2, color = scheme.primary)
                                            Row(verticalAlignment = Alignment.Bottom) {
                                                NexioText(
                                                    "42",
                                                    fontSize = 34.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                NexioText(
                                                    "颗",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                                    modifier = Modifier.padding(bottom = 5.dp),
                                                )
                                            }
                                            NexioText(
                                                "连胜 7 天 · 宝石 2/5",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 适配说明
                    item(key = "widget_hyperos_tips") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                NexioText(
                                    text = "Xiaomi HyperOS 与原生桌面适配说明",
                                    style = NexioTheme.textStyles.headline2,
                                    color = scheme.onSurface,
                                )
                                NexioText(
                                    text = "• 支持 Android 原生桌面与 Xiaomi HyperOS 曝光刷新机制，滑动至对应桌面页自动同步最新状态。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                                NexioText(
                                    text = "• 个人未上架应用不会出现在在线「小部件中心」，点击上方「添加到桌面」即可一键固定到桌面，或在系统小部件页底部「安卓小部件」中添加。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                                NexioText(
                                    text = "• 长按桌面小组件可自由拖动缩放；深浅色模式与主题色变更后自动跟随更新。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            if (scrollBehavior.edge.scrolledPx > 0.5f || scrollBehavior.edge.overScrollPx < -0.5f) {
                ProgressiveBlurTopBar(
                    backdrop = pageBackdrop,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                ) {}
            }

            CollapsibleTopAppBar(
                title = "桌面小组件",
                largeTitle = "桌面小组件",
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = if (LocalEmbeddedInSplitPane.current) null else { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )

            val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
            OverlayDialog(
                show = showPermDialog,
                title = "需要开启「桌面快捷方式」权限",
                summary = "小米澎湃OS 默认限制应用在桌面创建小组件。请前往权限管理 → 其他权限，开启「桌面快捷方式」，返回后再点击「添加到桌面」；也可直接在桌面小部件列表底部「安卓小部件」中添加。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showPermDialog = false },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { showPermDialog = false },
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "取消",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onSecondaryVariant,
                        )
                    }
                    Button(
                        onClick = {
                            showPermDialog = false
                            GlazeWidgetPinHelper.openShortcutPermissionSettings(context)
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "去开启权限",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    title: String,
    sizeTag: String,
    pinnedCount: Int,
    description: String,
    onAddClick: () -> Unit,
    previewContent: @Composable () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.headline2,
                    color = scheme.onSurface,
                )
                GlazeTag(text = sizeTag)
                Spacer(Modifier.weight(1f))
                if (pinnedCount > 0) {
                    GlazeTag(text = "已添加 $pinnedCount 个")
                }
            }

            previewContent()

            NexioText(
                text = description,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )

            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                NexioText(
                    text = "添加到桌面",
                    style = NexioTheme.textStyles.button,
                    color = scheme.onPrimary,
                )
            }
        }
    }
}

/** 模拟桌面壁纸柔和渐变底，让用户直观预览通透玻璃/磨砂/纯色三种质感差异。 */
@Composable
private fun WidgetWallpaperStage(
    isDark: Boolean,
    accent: Color,
    content: @Composable () -> Unit,
) {
    val brush = remember(isDark, accent) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.42f),
                    Color(0xFF1F2A44),
                    Color(0xFF2D1E3E),
                ),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.34f),
                    Color(0xFFBFD9FF),
                    Color(0xFFE7D0FA),
                ),
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(22.dp))
            .background(brush)
            .padding(14.dp),
    ) {
        content()
    }
}
