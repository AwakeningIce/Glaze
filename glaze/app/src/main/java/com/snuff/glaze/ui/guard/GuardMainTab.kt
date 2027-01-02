package com.snuff.glaze.ui.guard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.GuardActionType
import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardSuggestedApp
import com.snuff.glaze.data.model.GuardTimedSchedule
import com.snuff.glaze.data.model.GuardUnlockLog
import com.snuff.glaze.data.model.GuardWebsiteRule
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.repository.GuardStarRepository
import com.snuff.glaze.guard.GuardPermissionHelper
import com.snuff.glaze.guard.GuardUnlockLiveNotification
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 「守护」主 Tab（100% NexioUI + SoftGlass）：
 * - 总连胜与冻结状态概览卡 + 今日点亮星星
 * - 渐进式权限缺失引导条（不强制弹窗打扰纯待办用户）
 * - 三分段：想少用（含次日 05:00 生效与删除冷静期）/ 想多用 / 定时屏蔽
 */
@Composable
fun GuardMainTab(
    segment: Int,
    settings: GlazeSettings,
    repo: GuardStarRepository,
    rules: List<GuardAppRule>,
    websiteRules: List<GuardWebsiteRule> = emptyList(),
    suggestedApps: List<GuardSuggestedApp>,
    timedSchedules: List<GuardTimedSchedule>,
    unlockLogs: List<GuardUnlockLog>,
    starRecords: List<StarCollectionRecord>,
    milestoneState: StarMilestoneState,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dialogBackdrop: GlassBackdrop,
    scope: CoroutineScope,
    onToggleGlobalEnabled: (Boolean) -> Unit,
    onOpenAppPicker: (String) -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onOpenShieldSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val lifecycleOwner = LocalLifecycleOwner.current

    var permStatus by remember { mutableStateOf(GuardPermissionHelper.checkStatus(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permStatus = GuardPermissionHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var editingRule by remember { mutableStateOf<GuardAppRule?>(null) }
    var deletingRule by remember { mutableStateOf<GuardAppRule?>(null) }
    var editingSchedule by remember { mutableStateOf<GuardTimedSchedule?>(null) }
    var showCreateSchedule by remember { mutableStateOf(false) }
    var showAddWebsite by remember { mutableStateOf(false) }
    var newWebsiteDomain by remember { mutableStateOf("") }

    val todaySettlement = remember(unlockLogs, starRecords) { repo.currentSettlementDate() }
    val todayStars = remember(starRecords, todaySettlement) {
        starRecords.count { it.businessDate == todaySettlement }
    }
    val todayRestraints = remember(unlockLogs, todaySettlement) {
        unlockLogs.count {
            it.businessDate == todaySettlement &&
                (it.actionType == GuardActionType.RESTRAINED_EXIT || it.actionType == GuardActionType.JUMPED_SUGGESTED)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = topPadding,
                start = startPadding,
                end = endPadding,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 总连胜 + 今日星星概览卡
            item(key = "guard_hero") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NexioText(
                                        text = "${milestoneState.currentStreakDays} 天",
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                    )
                                    if (milestoneState.isFrozen) {
                                        Box(
                                            modifier = Modifier
                                                .continuousBackground(
                                                    color = semantics.warning.copy(alpha = 0.16f),
                                                    cornerRadius = 999.dp,
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            NexioText(
                                                text = "已冻结",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = semantics.warning,
                                            )
                                        }
                                    }
                                }
                                NexioText(
                                    text = "总连胜 · 最高 ${milestoneState.bestStreakDays} 天 · 徽章 ${milestoneState.unlockedBadges.size}/7",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                            Switch(
                                checked = settings.guardGlobalEnabled,
                                onCheckedChange = onToggleGlobalEnabled,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GuardMetricPill(
                                label = "今日点亮",
                                value = "$todayStars 颗星",
                                modifier = Modifier.weight(1f),
                            )
                            GuardMetricPill(
                                label = "克制退出",
                                value = "$todayRestraints 次",
                                modifier = Modifier.weight(1f),
                            )
                            GuardMetricPill(
                                label = "守护规则",
                                value = "${rules.count { it.enabled }} 条",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 2. 渐进式权限引导条（仅当核心权限缺失时温和展示）
            if (!permStatus.coreGuardReady) {
                item(key = "guard_perm_nudge") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BasicComponent(
                            title = "开启守护权限以自动拦截",
                            summary = buildString {
                                val missing = mutableListOf<String>()
                                if (!permStatus.usageStatsGranted) missing.add("使用统计")
                                if (!permStatus.overlayGranted) missing.add("悬浮窗")
                                append("还需开启：${missing.joinToString("、")}（仅在你启用限制时按需授权）")
                            },
                            onClick = onOpenPermissionCenter,
                        )
                    }
                }
            }

            // 3. 分段内容
            when (segment) {
                // 0 · 想少用
                0 -> {
                    item(key = "guard_limit_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmallTitle("想少用的应用")
                            GlazeChoiceChip(
                                label = "+ 批量添加",
                                selected = false,
                                elevated = true,
                                onClick = { onOpenAppPicker("limit") },
                            )
                        }
                    }
                    if (rules.isEmpty()) {
                        item(key = "guard_limit_empty") {
                            GlazeEmptyCard(
                                icon = NexioIcons.Tasks,
                                title = "还没有想少用的应用",
                                subtitle = "比如短视频、社交或游戏。每次克制退出，都会在星空里点亮一颗星。",
                                actionText = "添加应用限制",
                                onAction = { onOpenAppPicker("limit") },
                            )
                        }
                    } else {
                        items(rules, key = { it.id }) { rule ->
                            val stats = repo.getTodayStatsForApp(rule.packageName, todaySettlement)
                            val unlocked = stats.isTempUnlocked()
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = rule.appLabel,
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            val openDesc = if (rule.dailyMaxOpens > 0) "${stats.openedCount}/${rule.dailyMaxOpens} 次" else "不限次数"
                                            val minDesc = if (rule.dailyMaxMinutes > 0) "${stats.usedMinutes}/${rule.dailyMaxMinutes} 分钟" else "不限时长"
                                            NexioText(
                                                text = "今日 $openDesc · $minDesc · 连胜 ${rule.streakDays} 天",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        Switch(
                                            checked = rule.enabled,
                                            onCheckedChange = { checked ->
                                                scope.launch { repo.toggleRuleEnabled(rule.id, checked) }
                                            },
                                        )
                                    }
                                    if (rule.hasPendingChange()) {
                                        NexioText(
                                            text = "待生效改动：${rule.pendingMaxOpens ?: rule.dailyMaxOpens} 次 / ${rule.pendingMaxMinutes ?: rule.dailyMaxMinutes} 分钟（次日 05:00 生效）",
                                            style = NexioTheme.textStyles.footnote2,
                                            color = semantics.warning,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (unlocked) {
                                            val remMin = ((stats.activeGrantExpireAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
                                            GlazeChoiceChip(
                                                label = "放行中 ${remMin}m · 立即上锁",
                                                selected = true,
                                                onClick = {
                                                    GuardUnlockLiveNotification.cancel(context, rule.packageName)
                                                    scope.launch {
                                                        repo.forceRelockApp(rule.packageName, rule.appLabel)
                                                    }
                                                },
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        FlatTextButton(
                                            text = "编辑限额",
                                            onClick = { editingRule = rule },
                                        )
                                        FlatTextButton(
                                            text = "删除",
                                            onClick = { deletingRule = rule },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 1 · 网址域名拦截
                1 -> {
                    item(key = "guard_web_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmallTitle("浏览器网址拦截")
                            GlazeChoiceChip(
                                label = "+ 添加网站",
                                selected = false,
                                elevated = true,
                                onClick = { showAddWebsite = true },
                            )
                        }
                    }
                    if (!permStatus.accessibilityGranted) {
                        item(key = "guard_web_acc_nudge") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "开启无障碍服务以识别网址",
                                    summary = "仅在 Chrome / Edge / 夸克 / 系统浏览器中读取域名并触发停顿盾牌",
                                    onClick = onOpenPermissionCenter,
                                )
                            }
                        }
                    }
                    item(key = "guard_web_quick_chips") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("bilibili.com", "weibo.com", "zhihu.com", "douyin.com").forEach { d ->
                                val exists = websiteRules.any { it.domain == d }
                                GlazeChoiceChip(
                                    label = if (exists) "✓ $d" else "+ $d",
                                    selected = exists,
                                    onClick = {
                                        if (!exists) scope.launch { repo.addWebsiteRule(d) }
                                    },
                                )
                            }
                        }
                    }
                    if (websiteRules.isEmpty()) {
                        item(key = "guard_web_empty") {
                            GlazeEmptyCard(
                                icon = NexioIcons.Tasks,
                                title = "还没有网址拦截规则",
                                subtitle = "可点上方快捷添加常见易沉迷网站，或点击「+ 添加网站」输入任意域名。",
                                actionText = "添加自定义网站",
                                onAction = { showAddWebsite = true },
                            )
                        }
                    } else {
                        items(websiteRules, key = { it.id }) { wr ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        NexioText(
                                            text = wr.domain,
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                        )
                                        NexioText(
                                            text = "对全部受支持浏览器生效",
                                            style = NexioTheme.textStyles.footnote2,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    FlatTextButton(
                                        text = "删除",
                                        onClick = { scope.launch { repo.deleteWebsiteRule(wr.id) } },
                                    )
                                    Switch(
                                        checked = wr.enabled,
                                        onCheckedChange = { checked ->
                                            scope.launch { repo.toggleWebsiteRule(wr.id, checked) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 2 · 想多用
                2 -> {
                    item(key = "guard_suggested_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmallTitle("想多用的正向应用")
                            GlazeChoiceChip(
                                label = "+ 添加应用",
                                selected = false,
                                elevated = true,
                                onClick = { onOpenAppPicker("suggested") },
                            )
                        }
                    }
                    if (suggestedApps.isEmpty()) {
                        item(key = "guard_suggested_empty") {
                            GlazeEmptyCard(
                                icon = NexioIcons.Tasks,
                                title = "还没有想多用的应用",
                                subtitle = "添加阅读、学习或工具应用，触发拦截时会主动引导你转向这里并奖励星星。",
                                actionText = "选择正向应用",
                                onAction = { onOpenAppPicker("suggested") },
                            )
                        }
                    } else {
                        items(suggestedApps, key = { it.id }) { app ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        NexioText(
                                            text = app.appLabel,
                                            style = NexioTheme.textStyles.body1,
                                            color = scheme.onSurface,
                                        )
                                        NexioText(
                                            text = app.packageName,
                                            style = NexioTheme.textStyles.footnote2,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    FlatTextButton(
                                        text = "打开",
                                        onClick = { GuardPermissionHelper.launchApp(context, app.packageName) },
                                    )
                                    FlatTextButton(
                                        text = "移除",
                                        onClick = { scope.launch { repo.deleteSuggestedApp(app.id) } },
                                    )
                                }
                            }
                        }
                    }
                }

                // 3 · 定时屏蔽
                3 -> {
                    item(key = "guard_schedule_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmallTitle("定时屏蔽时段")
                            GlazeChoiceChip(
                                label = "+ 新建时段",
                                selected = false,
                                elevated = true,
                                onClick = { showCreateSchedule = true },
                            )
                        }
                    }
                    if (timedSchedules.isEmpty()) {
                        item(key = "guard_schedule_empty") {
                            GlazeEmptyCard(
                                icon = NexioIcons.Alarm,
                                title = "还没有定时屏蔽",
                                subtitle = "例如每晚 22:30–07:00 或工作时间段，「想少用」应用在时段内自动保持静默。",
                                actionText = "新建屏蔽时段",
                                onAction = { showCreateSchedule = true },
                            )
                        }
                    } else {
                        items(timedSchedules, key = { it.id }) { sc ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = sc.name,
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            NexioText(
                                                text = "${sc.formatRange()} · ${formatWeekdayMask(sc.weekdayMask)}",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        Switch(
                                            checked = sc.enabled,
                                            onCheckedChange = { checked ->
                                                scope.launch { repo.toggleTimedSchedule(sc.id, checked) }
                                            },
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Spacer(Modifier.weight(1f))
                                        FlatTextButton(
                                            text = "编辑",
                                            onClick = { editingSchedule = sc },
                                        )
                                        FlatTextButton(
                                            text = "删除",
                                            onClick = { scope.launch { repo.deleteTimedSchedule(sc.id) } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 快捷入口卡片
            item(key = "guard_quick_links") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    Column {
                        BasicComponent(
                            title = "拦截盾牌与文案设置",
                            summary = "自定义深呼吸读秒、盾牌文案、待办星星防刷上限",
                            onClick = onOpenShieldSettings,
                        )
                        BasicComponent(
                            title = "守护权限中心",
                            summary = "管理使用统计、悬浮窗、通知与电池优化权限",
                            onClick = onOpenPermissionCenter,
                        )
                    }
                }
            }
        }

        // 添加网址域名拦截弹窗
        if (showAddWebsite) {
            OverlayDialog(
                show = true,
                title = "添加网站域名拦截",
                summary = "输入域名或完整链接（如 zhihu.com 或 https://www.bilibili.com），自动提取规范域名。",
                onDismissRequest = { showAddWebsite = false },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = newWebsiteDomain,
                        onValueChange = { newWebsiteDomain = it },
                        label = "例如：youtube.com / bilibili.com",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showAddWebsite = false },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = repo.normalizeDomain(newWebsiteDomain) != null,
                            onClick = {
                                val target = newWebsiteDomain
                                scope.launch {
                                    repo.addWebsiteRule(target)
                                    newWebsiteDomain = ""
                                    showAddWebsite = false
                                }
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(text = "添加", color = scheme.onPrimary)
                        }
                    }
                }
            }
        }

        // 编辑规则限额弹窗（次日 05:00 生效）
        editingRule?.let { target ->
            var opensInput by remember(target.id) { mutableStateOf(target.dailyMaxOpens.toString()) }
            var minsInput by remember(target.id) { mutableStateOf(target.dailyMaxMinutes.toString()) }
            OverlayDialog(
                show = true,
                title = "编辑限额 · ${target.appLabel}",
                summary = "为避免临时放宽，修改后的次数与时长将于次日 05:00 正式生效。",
                onDismissRequest = { editingRule = null },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = opensInput,
                        onValueChange = { opensInput = it.filter(Char::isDigit) },
                        label = "每日最大打开次数（0 表示不限）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        value = minsInput,
                        onValueChange = { minsInput = it.filter(Char::isDigit) },
                        label = "每日最大使用分钟（0 表示不限）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { editingRule = null },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val nextOpens = opensInput.toIntOrNull() ?: target.dailyMaxOpens
                                val nextMins = minsInput.toIntOrNull() ?: target.dailyMaxMinutes
                                scope.launch {
                                    repo.scheduleRuleLimitChange(target.id, nextOpens, nextMins)
                                    editingRule = null
                                }
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(text = "保存（明日生效）", color = scheme.onPrimary)
                        }
                    }
                }
            }
        }

        // 删除规则冷静期倒计时弹窗
        deletingRule?.let { target ->
            var cooldown by remember(target.id) { mutableIntStateOf(settings.guardDeleteCooldownSeconds.coerceAtLeast(0)) }
            LaunchedEffect(target.id) {
                while (cooldown > 0) {
                    delay(1000L)
                    cooldown--
                }
            }
            OverlayDialog(
                show = true,
                title = "删除「${target.appLabel}」规则？",
                summary = if (cooldown > 0) "冷静期倒计时 ${cooldown} 秒，请确认是否真的需要移除。" else "冷静期结束，可确认删除该限制规则。",
                onDismissRequest = { deletingRule = null },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatTextButton(
                        text = "保留规则",
                        onClick = { deletingRule = null },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = cooldown <= 0,
                        onClick = {
                            scope.launch {
                                repo.deleteAppRule(target.id)
                                deletingRule = null
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = if (cooldown > 0) "等待 ${cooldown}s" else "确认删除",
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }

        // 新建/编辑定时屏蔽弹窗
        if (showCreateSchedule || editingSchedule != null) {
            val existing = editingSchedule
            var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "晚间静默") }
            var startHour by remember(existing?.id) { mutableStateOf(((existing?.startMinute ?: 22 * 60 + 30) / 60).toString()) }
            var startMin by remember(existing?.id) { mutableStateOf(((existing?.startMinute ?: 22 * 60 + 30) % 60).toString()) }
            var endHour by remember(existing?.id) { mutableStateOf(((existing?.endMinute ?: 7 * 60) / 60).toString()) }
            var endMin by remember(existing?.id) { mutableStateOf(((existing?.endMinute ?: 7 * 60) % 60).toString()) }
            var mask by remember(existing?.id) { mutableIntStateOf(existing?.weekdayMask ?: 0b1111111) }

            OverlayDialog(
                show = true,
                title = if (existing == null) "新建定时屏蔽" else "编辑定时屏蔽",
                summary = "支持跨午夜时段（如 22:30 - 07:00），对全部「想少用」应用生效。",
                onDismissRequest = {
                    showCreateSchedule = false
                    editingSchedule = null
                },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = name,
                        onValueChange = { name = it },
                        label = "时段名称",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(
                            value = startHour,
                            onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                            label = "开始时",
                            modifier = Modifier.weight(1f),
                        )
                        TextField(
                            value = startMin,
                            onValueChange = { startMin = it.filter(Char::isDigit).take(2) },
                            label = "分",
                            modifier = Modifier.weight(1f),
                        )
                        TextField(
                            value = endHour,
                            onValueChange = { endHour = it.filter(Char::isDigit).take(2) },
                            label = "结束时",
                            modifier = Modifier.weight(1f),
                        )
                        TextField(
                            value = endMin,
                            onValueChange = { endMin = it.filter(Char::isDigit).take(2) },
                            label = "分",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
                        labels.forEachIndexed { idx, lbl ->
                            val bit = 1 shl idx
                            GlazeChoiceChip(
                                label = lbl,
                                selected = (mask and bit) != 0,
                                onClick = { mask = mask xor bit },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = {
                                showCreateSchedule = false
                                editingSchedule = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val sm = (startHour.toIntOrNull() ?: 22).coerceIn(0, 23) * 60 +
                                    (startMin.toIntOrNull() ?: 30).coerceIn(0, 59)
                                val em = (endHour.toIntOrNull() ?: 7).coerceIn(0, 23) * 60 +
                                    (endMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                                val next = (existing ?: GuardTimedSchedule(
                                    name = name,
                                    startMinute = sm,
                                    endMinute = em,
                                )).copy(
                                    name = name.trim().ifEmpty { "定时屏蔽" },
                                    startMinute = sm,
                                    endMinute = em,
                                    weekdayMask = if (mask == 0) 0b1111111 else mask,
                                )
                                scope.launch {
                                    repo.upsertTimedSchedule(next)
                                    showCreateSchedule = false
                                    editingSchedule = null
                                }
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(text = "保存", color = scheme.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = modifier
            .continuousBackground(
                color = scheme.surfaceContainerHigh,
                cornerRadius = 14.dp,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
    }
}

private fun formatWeekdayMask(mask: Int): String {
    if ((mask and 0b1111111) == 0b1111111) return "每天"
    if ((mask and 0b1111111) == 0b0011111) return "工作日"
    if ((mask and 0b1111111) == 0b1100000) return "周末"
    val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return names.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }.joinToString("、").ifEmpty { "每天" }
}
