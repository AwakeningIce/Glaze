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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.GuardShieldPreset
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.repository.GuardStarRepository
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 拦截盾牌文案与等待读秒 / 星星联动防刷设置页。 */
@Composable
fun GuardShieldSettingsScreen(
    settings: GlazeSettings,
    prefs: GlazePreferences,
    repo: GuardStarRepository,
    presets: List<GuardShieldPreset>,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    var showAddPreset by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newSubtitle by remember { mutableStateOf("") }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarH = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(isDark, settings.useDynamicBg, auroraVersion, presets.size, settleTick),
                        mustRecord = { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f },
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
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
                            bottom = navBottom + 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "delay_card") {
                            Column {
                                SmallTitle("拦截等待与冷静期")
                                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            NexioText(
                                                text = "申请使用前深呼吸读秒",
                                                style = NexioTheme.textStyles.body1,
                                                color = scheme.onSurface,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(3, 5, 10, 15).forEach { s ->
                                                    GlazeChoiceChip(
                                                        label = "${s}秒",
                                                        selected = settings.guardDelaySeconds == s,
                                                        onClick = { scope.launch { prefs.setGuardDelaySeconds(s) } },
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            NexioText(
                                                text = "删除限制规则冷静期",
                                                style = NexioTheme.textStyles.body1,
                                                color = scheme.onSurface,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(0, 5, 10, 15).forEach { s ->
                                                    GlazeChoiceChip(
                                                        label = if (s == 0) "关闭" else "${s}秒",
                                                        selected = settings.guardDeleteCooldownSeconds == s,
                                                        onClick = { scope.launch { prefs.setGuardDeleteCooldownSeconds(s) } },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "star_link_card") {
                            Column {
                                SmallTitle("星星激励联动")
                                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    Column {
                                        SwitchPreference(
                                            title = "待办完成与习惯打卡点亮星星",
                                            summary = "关闭后仅专注、克制退出与正向跳转收获星星",
                                            checked = settings.starEarnFromTodoHabit,
                                            onCheckedChange = { scope.launch { prefs.setStarEarnFromTodoHabit(it) } },
                                        )
                                        if (settings.starEarnFromTodoHabit) {
                                            Column(
                                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                NexioText(
                                                    text = "每日待办/习惯星星防刷上限",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = scheme.onSurfaceVariantSummary,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(3, 5, 8, 12).forEach { cap ->
                                                        GlazeChoiceChip(
                                                            label = "${cap}颗",
                                                            selected = settings.starDailyTodoLimit == cap,
                                                            onClick = { scope.launch { prefs.setStarDailyTodoLimit(cap) } },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "presets_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SmallTitle("拦截盾牌文案")
                                FlatTextButton(
                                    text = "+ 新增文案",
                                    onClick = { showAddPreset = true },
                                )
                            }
                        }

                        items(presets, key = { it.id }) { preset ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                                onClick = { scope.launch { repo.selectShieldPreset(preset.id) } },
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NexioText(
                                            text = preset.title,
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (preset.isSelected) {
                                            NexioText(
                                                text = "使用中",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.primary,
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = preset.subtitle,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    if (!preset.isBuiltIn) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            FlatTextButton(
                                                text = "删除",
                                                onClick = { scope.launch { repo.deleteShieldPreset(preset.id) } },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                height = topBarH,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}
            CollapsibleTopAppBar(
                title = "拦截盾牌与文案",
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

            OverlayDialog(
                show = showAddPreset,
                title = "新增盾牌文案",
                summary = "写一句能让自己瞬间清醒的话。",
                onDismissRequest = { showAddPreset = false },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = "主标题（例如：现在刷手机，真的开心吗？）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        value = newSubtitle,
                        onValueChange = { newSubtitle = it },
                        label = "副标题（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showAddPreset = false },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = newTitle.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    repo.addShieldPreset(newTitle, newSubtitle)
                                    newTitle = ""
                                    newSubtitle = ""
                                    showAddPreset = false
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
    }
}
