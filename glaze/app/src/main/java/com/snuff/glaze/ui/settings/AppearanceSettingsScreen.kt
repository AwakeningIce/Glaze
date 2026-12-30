package com.snuff.glaze.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.colorpalette.ColorPalette
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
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
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.snuff.glaze.R
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.RegisterSubPageDialogBackdrop
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.GlazeAccentPresets
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.theme.resolveAccentColor

private val GLASS_STYLE_LEVELS = listOf(
    AppMaterialLevel.SOFT,
    AppMaterialLevel.LIQUID,
    AppMaterialLevel.FROSTED,
)

private fun AppMaterialLevel.styleDisplayLabel(): String = when (this) {
    AppMaterialLevel.SOFT -> "柔光玻璃"
    AppMaterialLevel.LIQUID -> "液态玻璃"
    AppMaterialLevel.FROSTED -> "清透磨砂"
    AppMaterialLevel.NONE -> "已关闭"
}

/**
 * 外观与材质设置页（beta-0.44：参照 HyperOS「显示与亮度」排版重排）。
 *
 * - 顶部：浅色模式 / 深色模式双视觉预览卡片（随主题配色动态渐变 + 选中双层主色环）；
 * - 中部：独立「跟随系统深浅色」卡片 + 「高级材质 / 材质风格」双行卡片；
 * - 下部：主题配色（含自定义取色器）与宽屏侧栏设置。
 */
@Composable
fun AppearanceSettingsScreen(
    settings: GlazeSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectMaterialLevel: (AppMaterialLevel) -> Unit,
    onSelectAccentPreset: (Int) -> Unit,
    onSelectCustomAccent: (Long) -> Unit,
    onToggleTabletNavDefaultCollapsed: (Boolean) -> Unit = {},
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    RegisterSubPageDialogBackdrop(pageBackdrop)
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val isDark = NexioTheme.isDark

    var showCustomPalette by remember { mutableStateOf(settings.accentPresetId == -1) }
    var lastGlassLevel by remember {
        mutableStateOf(
            if (settings.materialLevel != AppMaterialLevel.NONE) settings.materialLevel else AppMaterialLevel.SOFT,
        )
    }
    LaunchedEffect(settings.materialLevel) {
        if (settings.materialLevel != AppMaterialLevel.NONE) {
            lastGlassLevel = settings.materialLevel
        }
    }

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

    val pageRecordKey = remember(
        isDark,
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
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val lightSelected = !isDark
    val darkSelected = isDark
    val advancedMaterialOn = settings.materialLevel != AppMaterialLevel.NONE

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            // 整页内容录制层（不透明底色位于 layerBackdrop 内部）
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
                    effectBackground = false,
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 1. 顶部浅色 / 深色双视觉预览大按钮（等外廓对齐下方白卡 + 选中向内微缩浮出同心主色环）
                    item(key = "theme_preview_pair") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ThemeSelectionBox(
                                title = "浅色模式",
                                previewRes = R.drawable.theme_preview_light,
                                selected = lightSelected,
                                onClick = {
                                    GlazeDiagnostics.log("APPEAR", "click themeMode=LIGHT")
                                    onSelectThemeMode(ThemeMode.LIGHT)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeSelectionBox(
                                title = "深色模式",
                                previewRes = R.drawable.theme_preview_night,
                                selected = darkSelected,
                                onClick = {
                                    GlazeDiagnostics.log("APPEAR", "click themeMode=DARK")
                                    onSelectThemeMode(ThemeMode.DARK)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // 2. 独立单行白卡：跟随系统深浅色
                    item(key = "theme_follow_system_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SwitchPreference(
                                checked = settings.themeMode == ThemeMode.SYSTEM,
                                onCheckedChange = { follow ->
                                    val next = if (follow) {
                                        ThemeMode.SYSTEM
                                    } else if (isDark) {
                                        ThemeMode.DARK
                                    } else {
                                        ThemeMode.LIGHT
                                    }
                                    GlazeDiagnostics.log("APPEAR", "toggle followSystem=$follow -> $next")
                                    onSelectThemeMode(next)
                                },
                                title = "跟随系统深浅色",
                                summary = "自动随系统浅色 / 深色模式切换",
                            )
                        }
                    }

                    // 3. 双行白卡：高级材质开关 + 材质风格选择
                    item(key = "advanced_material_card") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cardContentSize(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SwitchPreference(
                                checked = advancedMaterialOn,
                                onCheckedChange = { enabled ->
                                    val target = if (enabled) lastGlassLevel else AppMaterialLevel.NONE
                                    GlazeDiagnostics.log("APPEAR", "toggle advancedMaterial=$enabled -> $target")
                                    onSelectMaterialLevel(target)
                                },
                                title = "高级材质",
                                summary = "全局开启玻璃折射与模糊渲染效果，提供更细腻的视觉质感",
                            )
                            CardExpand(visible = advancedMaterialOn) {
                                OptionDropdownMenu(
                                    title = "材质风格",
                                    entry = DropdownEntry(
                                        items = GLASS_STYLE_LEVELS.map { level ->
                                            DropdownItem(
                                                text = level.styleDisplayLabel(),
                                                selected = settings.materialLevel == level,
                                                onClick = {
                                                    lastGlassLevel = level
                                                    GlazeDiagnostics.log("APPEAR", "pick material=$level")
                                                    onSelectMaterialLevel(level)
                                                },
                                            )
                                        },
                                    ),
                                    liquidGlassBackdrop = dialogBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // 4. 主题配色（预设圆球 + 可展开自定义取色器）
                    item(key = "accent_palette_group") {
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

                    // 5. 宽屏与平板侧边导航栏默认形态
                    item(key = "tablet_nav_group") {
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

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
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

/** 深浅色模式双预览大按钮：固定等大外廓并与下方白卡对齐，选中时预览图丝滑内缩浮出同心主色环。 */
@Composable
private fun ThemeSelectionBox(
    title: String,
    @DrawableRes previewRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val innerInset by animateDpAsState(
        targetValue = if (selected) 5.dp else 0.dp,
        animationSpec = folmeSpring(damping = 1.0f, response = 0.28f),
        label = "ThemeTileInset",
    )
    val innerRadius by animateDpAsState(
        targetValue = if (selected) 19.dp else 24.dp,
        animationSpec = folmeSpring(damping = 1.0f, response = 0.28f),
        label = "ThemeTileRadius",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = folmeSpring(damping = 1.0f, response = 0.24f),
        label = "ThemeTileBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.onSurface,
        animationSpec = folmeSpring(damping = 1.0f, response = 0.24f),
        label = "ThemeTileLabel",
    )

    Column(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .continuousBorder(
                    width = 2.5.dp,
                    color = borderColor,
                    cornerRadius = 24.dp,
                )
                .padding(innerInset.coerceAtLeast(0.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .continuousClip(innerRadius.coerceAtLeast(0.dp)),
            ) {
                Image(
                    painter = painterResource(id = previewRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        NexioText(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = labelColor,
        )
    }
}
