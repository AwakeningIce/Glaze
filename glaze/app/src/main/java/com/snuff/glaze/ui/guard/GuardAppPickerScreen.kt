package com.snuff.glaze.ui.guard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import androidx.compose.ui.state.ToggleableState
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.GuardAppRule
import com.snuff.glaze.data.model.GuardSuggestedApp
import com.snuff.glaze.data.repository.GuardStarRepository
import com.snuff.glaze.guard.GuardPermissionHelper
import com.snuff.glaze.guard.InstalledAppSummary
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 批量应用选择器（支持「想少用」与「想多用」双模式，聚合最近 7 天日均使用数据）。
 */
@Composable
fun GuardAppPickerScreen(
    mode: String, // "limit" / "suggested" / "focus_extra"
    repo: GuardStarRepository,
    existingRules: List<GuardAppRule>,
    existingSuggested: List<GuardSuggestedApp>,
    existingFocusExtraPackages: Set<String> = emptySet(),
    onSaveFocusExtraPackages: (Set<String>) -> Unit = {},
    useDynamicBg: Boolean,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    val isLimitMode = mode == "limit"
    val isFocusExtraMode = mode == "focus_extra"
    var apps by remember { mutableStateOf<List<InstalledAppSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    val selected = remember {
        mutableStateListOf<String>().apply {
            if (isFocusExtraMode) addAll(existingFocusExtraPackages)
        }
    }
    var batchMaxOpens by remember { mutableIntStateOf(5) }
    var batchMaxMins by remember { mutableIntStateOf(30) }

    LaunchedEffect(Unit) {
        apps = GuardPermissionHelper.loadInstalledAppsWithUsage(context)
        loading = false
    }

    val existingPkgs = remember(existingRules, existingSuggested, isLimitMode, isFocusExtraMode) {
        when {
            isFocusExtraMode -> emptySet()
            isLimitMode -> existingRules.map { it.packageName }.toSet()
            else -> existingSuggested.map { it.packageName }.toSet()
        }
    }

    val filtered = remember(apps, query, showSystem) {
        val q = query.trim().lowercase()
        apps.filter { item ->
            (showSystem || !item.isSystemApp) &&
                (q.isEmpty() || item.label.lowercase().contains(q) || item.packageName.lowercase().contains(q))
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarH = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. 被采样内容层
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, query, showSystem, loading, apps.size, settleTick),
                        mustRecord = { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f },
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .scrollEdge(listState, scrollBehavior)
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            top = topBarContentTopPadding(scrollBehavior),
                            start = 16.dp,
                            end = 16.dp,
                            bottom = navBottom + (if (isLimitMode) 148.dp else 96.dp),
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "picker_search") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    label = "搜索应用名称或包名",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlazeChoiceChip(
                                        label = "仅用户应用",
                                        selected = !showSystem,
                                        onClick = { showSystem = false },
                                    )
                                    GlazeChoiceChip(
                                        label = "包含系统应用",
                                        selected = showSystem,
                                        onClick = { showSystem = true },
                                    )
                                }
                            }
                        }
                        if (loading) {
                            item(key = "picker_loading") {
                                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(20.dp)) {
                                    NexioText(
                                        text = "正在读取已安装应用与近 7 天使用统计…",
                                        style = NexioTheme.textStyles.body2,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.packageName }) { item ->
                                val alreadyAdded = item.packageName in existingPkgs
                                val checked = item.packageName in selected
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    onClick = {
                                        if (!alreadyAdded) {
                                            if (checked) selected.remove(item.packageName)
                                            else selected.add(item.packageName)
                                        }
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Checkbox(
                                            state = if (alreadyAdded || checked) ToggleableState.On else ToggleableState.Off,
                                            enabled = !alreadyAdded,
                                            onClick = {
                                                if (!alreadyAdded) {
                                                    if (checked) selected.remove(item.packageName)
                                                    else selected.add(item.packageName)
                                                }
                                            },
                                        )
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = item.label,
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            val usageHint = if (item.avgDailyMinutes > 0 || item.avgDailyOpens > 0) {
                                                "近 7 天日均 ${item.avgDailyMinutes} 分钟 · 打开 ${item.avgDailyOpens} 次"
                                            } else "近 7 天暂无显著使用记录"
                                            NexioText(
                                                text = if (alreadyAdded) "已添加 · $usageHint" else usageHint,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 顶部玻璃栏（外部兄弟层）
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                height = topBarH,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}
            CollapsibleTopAppBar(
                title = when {
                    isFocusExtraMode -> "专注额外屏蔽应用"
                    isLimitMode -> "添加想少用应用"
                    else -> "添加想多用应用"
                },
                scrollBehavior = scrollBehavior,
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            )

            // 3. 底部统一限额配置与批量确认栏（外部兄弟层）
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = navBottom + 12.dp),
                insideMargin = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isLimitMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = "次数",
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurfaceVariantSummary,
                            )
                            listOf(3, 5, 10, 0).forEach { v ->
                                GlazeChoiceChip(
                                    label = if (v == 0) "不限" else "${v}次",
                                    selected = batchMaxOpens == v,
                                    onClick = { batchMaxOpens = v },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = "时长",
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurfaceVariantSummary,
                            )
                            listOf(15, 30, 60, 0).forEach { v ->
                                GlazeChoiceChip(
                                    label = if (v == 0) "不限" else "${v}分",
                                    selected = batchMaxMins == v,
                                    onClick = { batchMaxMins = v },
                                )
                            }
                        }
                    }
                    Button(
                        enabled = isFocusExtraMode || selected.isNotEmpty(),
                        onClick = {
                            if (isFocusExtraMode) {
                                onSaveFocusExtraPackages(selected.toSet())
                                onBack()
                            } else {
                                val pairs = apps
                                    .filter { it.packageName in selected }
                                    .map { it.packageName to it.label }
                                scope.launch {
                                    if (isLimitMode) {
                                        repo.addAppRulesBatch(pairs, batchMaxOpens, batchMaxMins)
                                    } else {
                                        repo.addSuggestedAppsBatch(pairs)
                                    }
                                    onBack()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NexioText(
                            text = when {
                                isFocusExtraMode -> "保存屏蔽名单（${selected.size} 个）"
                                selected.isEmpty() -> "请先勾选应用"
                                else -> "确认添加 ${selected.size} 个应用"
                            },
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}
