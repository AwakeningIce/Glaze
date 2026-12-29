package com.snuff.glaze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.colorpalette.ColorPalette
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.GlazeAccentPresets
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.theme.resolveAccentColor

/**
 * 外观与玻璃材质设置页。
 *
 * 严格遵循 SoftGlass 分层铁律：
 * - 底层 [bgBackdrop] 只录制背景（纯色或动态流光），绝不包裹内容或任何子 `layerBackdrop`；
 * - 列表内预览玻璃按钮、SegmentedControl 与顶栏按钮全部作为 [bgBackdrop] 的兄弟节点采样，
 *   彻底避免嵌套录制与自采样。
 */
@Composable
fun AppearanceSettingsScreen(
    settings: GlazeSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectMaterialLevel: (AppMaterialLevel) -> Unit,
    onSelectAccentPreset: (Int) -> Unit,
    onSelectCustomAccent: (Long) -> Unit,
    onToggleDynamicBg: (Boolean) -> Unit,
    onToggleTabletNavDefaultCollapsed: (Boolean) -> Unit = {},
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val layoutDirection = LocalLayoutDirection.current
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val isDark = NexioTheme.isDark
    var showCustomPalette by remember { mutableStateOf(settings.accentPresetId == -1) }

    DisposableEffect(Unit) {
        GlazeDiagnostics.log("APPEAR", "ENTER AppearanceSettingsScreen")
        onDispose {
            GlazeDiagnostics.log("APPEAR", "DISPOSE AppearanceSettingsScreen")
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { ns ->
            GlazeDiagnostics.log("APPEAR", "first frame rendered ns=$ns")
        }
    }
    val bgRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
        )
    }
    val pageRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.materialLevel,
        settings.themeMode,
        settings.tabletNavDefaultCollapsed,
        showCustomPalette,
        settleTick,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
            settings.materialLevel,
            settings.themeMode,
            settings.tabletNavDefaultCollapsed,
            showCustomPalette,
            settleTick,
        )
    }
    var bgTransitionActive by remember { mutableStateOf(false) }
    var bgInitDone by remember { mutableStateOf(false) }
    LaunchedEffect(isDark, settings.useDynamicBg, settings.accentPresetId, settings.customAccentArgb) {
        if (!bgInitDone) {
            bgInitDone = true
            return@LaunchedEffect
        }
        bgTransitionActive = true
        kotlinx.coroutines.delay(480L)
        bgTransitionActive = false
    }
    val bgMustRecord = remember { { bgTransitionActive } }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { bgTransitionActive || listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            // === 1. 纯背景录制层（无嵌套兄弟节点，专供列表内预览玻璃按钮与分段选择器采样） ===
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = bgRecordKey,
                        mustRecord = bgMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // === 2. 整页内容录制层（兄弟节点，专供顶栏 ProgressiveBlurTopBar 与返回按钮柔和模糊羽化） ===
            Box(
                Modifier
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
                GlassMeltGroup(
                    modifier = Modifier.fillMaxSize(),
                    config = remember { GlassMeltConfig(enabled = false) },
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
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 36.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 实时玻璃材质预览
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("实时材质预览")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(128.dp)
                                    .glazeContinuousBorder(
                                        width = 0.8.dp,
                                        color = scheme.dividerLine,
                                        cornerRadius = 20.dp,
                                    )
                                    .padding(16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = "当前材质：${settings.materialLevel.label}",
                                        style = NexioTheme.textStyles.title4,
                                        color = scheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                    ) {
                                        TextButton(
                                            text = "主玻璃按钮",
                                            onClick = {},
                                            backdrop = bgBackdrop,
                                            primary = true,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                        GlazeSecondaryGlassButton(
                                            text = "次玻璃按钮",
                                            onClick = {},
                                            backdrop = bgBackdrop,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 四档材质（官方互斥 SegmentedControl）
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmallTitle("玻璃材质档位")
                            SegmentedControl(
                                options = AppMaterialLevel.entries.map { it.label },
                                selectedIndex = AppMaterialLevel.entries.indexOf(settings.materialLevel),
                                onSelect = {
                                    val picked = AppMaterialLevel.entries[it]
                                    GlazeDiagnostics.log("APPEAR", "click material=$picked")
                                    onSelectMaterialLevel(picked)
                                },
                                backdrop = bgBackdrop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            NexioText(
                                text = settings.materialLevel.desc,
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    // 深浅色
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("深浅色模式")
                            SegmentedControl(
                                options = ThemeMode.entries.map {
                                    when (it) {
                                        ThemeMode.SYSTEM -> "跟随"
                                        ThemeMode.LIGHT -> "浅色"
                                        ThemeMode.DARK -> "深色"
                                    }
                                },
                                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                                onSelect = {
                                    val picked = ThemeMode.entries[it]
                                    GlazeDiagnostics.log("APPEAR", "click themeMode=$picked")
                                    onSelectThemeMode(picked)
                                },
                                backdrop = bgBackdrop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // 主题色预设 + CardExpand 自定义取色器（收起时不挂载 ColorPalette 降低开销）
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("主题配色")
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cardContentSize(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    GlazeAccentPresets.forEach { preset ->
                                        val color = if (isDark) preset.darkColor else preset.lightColor
                                        val selected = settings.accentPresetId == preset.id
                                        val capsuleShape = remember { ContinuousCapsule() }
                                        val interactionSource = remember { MutableInteractionSource() }
                                        val sink = remember { SinkFeedback() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.clickable(
                                                interactionSource = interactionSource,
                                                indication = sink,
                                            ) {
                                                showCustomPalette = false
                                                GlazeDiagnostics.log("APPEAR", "click accent=${preset.id}(${preset.name})")
                                                onSelectAccentPreset(preset.id)
                                            },
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(capsuleShape)
                                                    .continuousBackground(color, 19.dp)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.glazeContinuousBorder(2.5.dp, scheme.onSurface, 19.dp)
                                                        } else Modifier,
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = NexioIcons.Basic.Check,
                                                        contentDescription = "已选中",
                                                        tint = semantics.onAccentSurface,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                            NexioText(
                                                text = preset.name,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                ArrowPreference(
                                    title = "自定义取色器",
                                    endActions = {
                                        NexioText(
                                            text = if (showCustomPalette) "收起" else "展开",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = { showCustomPalette = !showCustomPalette },
                                )
                                CardExpand(visible = showCustomPalette) {
                                    if (showCustomPalette) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                        ) {
                                            ColorPalette(
                                                color = resolveAccentColor(settings, isDark),
                                                onColorChanged = { picked ->
                                                    onSelectCustomAccent(picked.copy(alpha = 1f).toArgb().toLong() and 0xFFFFFFFFL)
                                                },
                                                cornerRadius = 20.dp,
                                                indicatorRadius = 12.dp,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 动态流光背景
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("背景效果")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                SwitchPreference(
                                    checked = settings.useDynamicBg,
                                    onCheckedChange = {
                                        GlazeDiagnostics.log("APPEAR", "toggle dynamicBg=$it")
                                        onToggleDynamicBg(it)
                                    },
                                    title = "通透极光背景",
                                    summary = "静态极光渐变，低功耗为玻璃底栏与按钮提供柔和层次",
                                )
                            }
                        }
                    }

                    // 宽屏与平板侧边导航栏默认形态
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("宽屏与平板")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                SwitchPreference(
                                    checked = settings.tabletNavDefaultCollapsed,
                                    onCheckedChange = onToggleTabletNavDefaultCollapsed,
                                    title = "侧栏默认收起为图标轨",
                                    summary = "开启后进入宽屏或横屏时默认收起侧边导航栏，留出更多内容空间",
                                )
                            }
                        }
                    }
                }
            }
            }

            // === 3. 顶栏（兄弟节点，采样包含列表内容的 pageBackdrop，消除硬切） ===
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "外观与材质",
                largeTitle = "外观与材质",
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
        }
    }
}
