package com.snuff.glaze.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.motion.OobeQuartOutSoftStartEasing
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.ripple.WaterRippleOverlay
import com.haooz.nexioui.ripple.supportsWaterRipple
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.R
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.model.TodoGestureMode
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeNavIcons
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.theme.GlazeAccentPresets
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timer.ClockFaceDisplay
import kotlinx.coroutines.launch

private const val ONBOARDING_PAGE_COUNT = 4

private data class OnboardingFeature(
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val colorIndex: Int,
)

private val ONBOARDING_FEATURES = listOf(
    OnboardingFeature(
        icon = NexioIcons.Tasks,
        title = "待办、目标与习惯",
        desc = "支持子步骤清单、彩色标签、快捷手势与倒数日提醒",
        colorIndex = 0,
    ),
    OnboardingFeature(
        icon = NexioIcons.Recent,
        title = "沉浸专注与十套玻璃时钟",
        desc = "10 套高定预设与 6 维 DIY 工坊，配白噪音与实况通知",
        colorIndex = 1,
    ),
    OnboardingFeature(
        icon = GlazeNavIcons.StatsFilled,
        title = "时间轴与多维复盘",
        desc = "折叠月历、年度热力图、24 小时分布与 10 大自定义图表",
        colorIndex = 2,
    ),
    OnboardingFeature(
        icon = GlazeNavIcons.ThemeFilled,
        title = "液态玻璃与多端云同步",
        desc = "四档通透材质、低功耗极光渐变与双渠道自动云同步",
        colorIndex = 3,
    ),
)

private val FOCUS_MINUTE_PRESETS = listOf(15, 25, 35, 45, 60)

/**
 * V4-M2 重做：4 页交互式首次引导页（OOBE）。
 *
 * - 接入官方 `WaterRippleOverlay` 开场水波揭幕（仅播一次随后自动撤除）与 `OobeQuartOutSoftStartEasing` 入场动效；
 * - 欢迎页恒定展示随主题色联动的低功耗静态缓存极光，第 1–3 配置页实时跟随全局开关；
 * - 第 2 页独立 `stageBgBackdrop` 兄弟层，真实呈示 10 套 `SoftGlass` 玻璃时钟折射效果（零自采样）；
 * - 底部操作栏采用主玻璃 + 轻盈次玻璃 `GlazeSecondaryGlassButton` 双胶囊，严禁父层叠加 `graphicsLayer`；
 * - 宽屏下统一 `widthIn(max = 520.dp)` 居中约束，手机与平板观感一致。
 */
@Composable
fun OnboardingScreen(
    settings: GlazeSettings,
    onSelectMaterialLevel: (AppMaterialLevel) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPreset: (Int) -> Unit,
    onToggleDynamicBg: (Boolean) -> Unit,
    onSelectClockStyle: (ClockStyle) -> Unit,
    onSelectDefaultFocusMinutes: (Int) -> Unit,
    onSelectTimerBgMode: (TimerBgMode) -> Unit,
    onToggleDefaultHideNextDay: (Boolean) -> Unit,
    onToggleFixedSortOrder: (Boolean) -> Unit,
    onToggleHideStrikethrough: (Boolean) -> Unit,
    onToggleRememberExpand: (Boolean) -> Unit,
    onSelectGestureMode: (TodoGestureMode) -> Unit = {},
    onFinish: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val rippleProgress = remember { Animatable(0f) }

    val showAurora = pagerState.currentPage == 0 || settings.useDynamicBg
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val auroraVersion = rememberGlazeAuroraVersion()
    val bgRecordKey = remember(
        isDark,
        showAurora,
        pagerState.settledPage,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.materialLevel,
    ) {
        listOf(
            isDark,
            showAurora,
            pagerState.settledPage,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
            settings.materialLevel,
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // === 1. 单层低功耗静态极光采样背景（底色置于 layerBackdrop 内部，零透明破洞） ===
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = bgRecordKey,
                        mustRecord = null,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = showAurora,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // === 2. 前景内容（关闭融球组，底部玻璃按钮直出零 graphicsLayer） ===
            GlassMeltGroup(
                modifier = Modifier.fillMaxSize(),
                config = remember { GlassMeltConfig(enabled = false) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 顶部步骤指示条 + 跳过入口
                    Row(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(ONBOARDING_PAGE_COUNT) { idx ->
                                val active = pagerState.currentPage == idx
                                val dotWidth by animateDpAsState(
                                    targetValue = if (active) 24.dp else 8.dp,
                                    animationSpec = folmeSpring(damping = 0.9f, response = 0.28f),
                                    label = "OobeDotWidth",
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = if (active) scheme.primary else scheme.onSurface.copy(alpha = 0.16f),
                                    label = "OobeDotColor",
                                )
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(6.dp)
                                        .continuousBackground(dotColor, 3.dp),
                                )
                            }
                        }

                        if (pagerState.currentPage < ONBOARDING_PAGE_COUNT - 1) {
                            FlatTextButton(
                                text = "跳过",
                                onClick = onFinish,
                                textColor = scheme.onSurfaceSecondary,
                            )
                        } else {
                            Spacer(Modifier.height(36.dp))
                        }
                    }

                    // 中部 4 页内容
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        userScrollEnabled = true,
                    ) { page ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 520.dp)
                                    .fillMaxSize(),
                            ) {
                                when (page) {
                                    0 -> OnboardingWelcomePage()
                                    1 -> OnboardingAppearancePage(
                                        settings = settings,
                                        bgBackdrop = bgBackdrop,
                                        onSelectMaterialLevel = onSelectMaterialLevel,
                                        onSelectThemeMode = onSelectThemeMode,
                                        onSelectAccentPreset = onSelectAccentPreset,
                                        onToggleDynamicBg = onToggleDynamicBg,
                                    )
                                    2 -> OnboardingTimerPage(
                                        settings = settings,
                                        bgBackdrop = bgBackdrop,
                                        onSelectClockStyle = onSelectClockStyle,
                                        onSelectDefaultFocusMinutes = onSelectDefaultFocusMinutes,
                                        onSelectTimerBgMode = onSelectTimerBgMode,
                                    )
                                    else -> OnboardingTodoPrefsPage(
                                        settings = settings,
                                        bgBackdrop = bgBackdrop,
                                        onToggleDefaultHideNextDay = onToggleDefaultHideNextDay,
                                        onToggleFixedSortOrder = onToggleFixedSortOrder,
                                        onToggleHideStrikethrough = onToggleHideStrikethrough,
                                        onToggleRememberExpand = onToggleRememberExpand,
                                        onSelectGestureMode = onSelectGestureMode,
                                    )
                                }
                            }
                        }
                    }

                    // 底部固定操作栏（绝不包裹 graphicsLayer alpha/translationY，杜绝离屏裁切花屏）
                    Row(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val isFirst = pagerState.currentPage == 0
                        val isLast = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1
                        if (isFirst) {
                            TextButton(
                                text = "开始定制",
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                },
                                backdrop = bgBackdrop,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            GlazeSecondaryGlassButton(
                                text = "上一步",
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                    }
                                },
                                backdrop = bgBackdrop,
                                modifier = Modifier.weight(0.38f),
                            )
                            TextButton(
                                text = if (isLast) "进入 Glaze" else "下一步",
                                onClick = {
                                    if (isLast) {
                                        onFinish()
                                    } else {
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                (pagerState.currentPage + 1).coerceAtMost(ONBOARDING_PAGE_COUNT - 1),
                                            )
                                        }
                                    }
                                },
                                backdrop = bgBackdrop,
                                primary = true,
                                modifier = Modifier.weight(0.62f),
                            )
                        }
                    }
                }
            }

            // === 3. 官方开场水波揭幕（仅播一次，1.6s 后自动撤除零功耗） ===
            if (supportsWaterRipple()) {
                WaterRippleOverlay(progress = rippleProgress)
            }
        }
    }
}

@Composable
private fun OnboardingWelcomePage() {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val introProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        introProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 650,
                delayMillis = 220,
                easing = OobeQuartOutSoftStartEasing,
            ),
        )
    }

    val welcomeCardColors = CardDefaults.defaultColors(
        color = scheme.surfaceContainer.copy(alpha = if (isDark) 0.78f else 0.88f),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .overScrollVertical()
            .padding(horizontal = 24.dp)
            .graphicsLayer {
                alpha = introProgress.value
                translationY = (1f - introProgress.value) * 28.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(ContinuousRoundedRectangle(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Glaze 图标",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.38f
                        scaleY = 1.38f
                    },
            )
        }

        Spacer(Modifier.height(22.dp))

        NexioText(
            text = "Glaze",
            fontSize = 30.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        NexioText(
            text = "通透、专注、克制的个人时间空间",
            style = NexioTheme.textStyles.body2,
            color = scheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(28.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(18.dp),
            colors = welcomeCardColors,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                ONBOARDING_FEATURES.forEach { feature ->
                    val tintColor = semantics.chartPalette[feature.colorIndex % semantics.chartPalette.size]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .continuousBackground(tintColor, 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = feature.icon,
                                contentDescription = null,
                                tint = semantics.onAccentSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            NexioText(
                                text = feature.title,
                                style = NexioTheme.textStyles.headline2,
                                color = scheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            NexioText(
                                text = feature.desc,
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun OnboardingAppearancePage(
    settings: GlazeSettings,
    bgBackdrop: GlassBackdrop,
    onSelectMaterialLevel: (AppMaterialLevel) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPreset: (Int) -> Unit,
    onToggleDynamicBg: (Boolean) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .overScrollVertical()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "选择你喜欢的通透质感",
                style = NexioTheme.textStyles.title2,
                color = scheme.onSurface,
            )
            NexioText(
                text = "实时预览玻璃材质、深浅色与主题配色",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        // 实时材质预览框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glazeContinuousBorder(0.8.dp, scheme.dividerLine, 20.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexioText(
                    text = "当前材质：${settings.materialLevel.label}",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = "主玻璃按钮",
                        onClick = {},
                        backdrop = bgBackdrop,
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                    GlazeSecondaryGlassButton(
                        text = "次玻璃按钮",
                        onClick = {},
                        backdrop = bgBackdrop,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "玻璃材质档位",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            SegmentedControl(
                options = AppMaterialLevel.entries.map { it.label },
                selectedIndex = AppMaterialLevel.entries.indexOf(settings.materialLevel),
                onSelect = { onSelectMaterialLevel(AppMaterialLevel.entries[it]) },
                backdrop = bgBackdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "深浅色模式",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            SegmentedControl(
                options = listOf("跟随", "浅色", "深色"),
                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                onSelect = { onSelectThemeMode(ThemeMode.entries[it]) },
                backdrop = bgBackdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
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
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = sink,
                        ) { onSelectAccentPreset(preset.id) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(capsuleShape)
                                .continuousBackground(color, 18.dp)
                                .then(
                                    if (selected) {
                                        Modifier.glazeContinuousBorder(2.5.dp, scheme.onSurface, 18.dp)
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = NexioIcons.Basic.Check,
                                    contentDescription = "已选中",
                                    tint = semantics.onAccentSurface,
                                    modifier = Modifier.size(16.dp),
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
            SwitchPreference(
                checked = settings.useDynamicBg,
                onCheckedChange = onToggleDynamicBg,
                title = "通透极光背景",
                summary = "静态极光渐变，低功耗保留柔和层次",
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun OnboardingTimerPage(
    settings: GlazeSettings,
    bgBackdrop: GlassBackdrop,
    onSelectClockStyle: (ClockStyle) -> Unit,
    onSelectDefaultFocusMinutes: (Int) -> Unit,
    onSelectTimerBgMode: (TimerBgMode) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val previewSeconds = settings.defaultFocusMinutes * 60
    val stageUsesAurora = settings.timerBgMode != TimerBgMode.SOLID
    val stageBgBackdrop = rememberGlazeSampleBackdrop()
    val auroraVersion = rememberGlazeAuroraVersion()
    val stageRecordKey = remember(
        isDark,
        stageUsesAurora,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
    ) {
        listOf(
            isDark,
            stageUsesAurora,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .overScrollVertical()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "打造你的专注时钟",
                style = NexioTheme.textStyles.title2,
                color = scheme.onSurface,
            )
            NexioText(
                text = "10 套高定玻璃预设，也可随时进入 DIY 工坊自由拼装",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        // 独立无环采样预览舞台：真实呈示 SoftGlass 玻璃时钟折射效果（236dp 避免下方百分比胶囊被裁切）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .clip(ContinuousRoundedRectangle(22.dp))
                .glazeContinuousBorder(0.8.dp, scheme.dividerLine, 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = stageBgBackdrop,
                        recordKey = stageRecordKey,
                        mustRecord = null,
                    ),
            ) {
                if (stageUsesAurora) {
                    GlazeStaticAuroraBackground(
                        isFullSize = true,
                        isDark = isDark,
                        effectBackground = true,
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(scheme.surfaceContainer),
                    )
                }
            }
            ClockFaceDisplay(
                style = settings.clockStyle,
                seconds = previewSeconds,
                progress = 0.65f,
                flipFreqSeconds = settings.flipClockFreqSeconds,
                accentColor = scheme.primary,
                textColor = scheme.onSurface,
                subtleColor = scheme.onSurfaceVariantSummary,
                isDark = isDark,
                showProgressRing = true,
                compact = true,
                diyConfig = settings.clockDiy,
                backdrop = stageBgBackdrop,
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexioText(
                        text = "时钟风格",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClockStyle.presets.forEach { style ->
                            GlazeChoiceChip(
                                label = style.label,
                                selected = settings.clockStyle == style,
                                onClick = { onSelectClockStyle(style) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexioText(
                        text = "默认专注时长",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FOCUS_MINUTE_PRESETS.forEach { minutes ->
                            GlazeChoiceChip(
                                label = "${minutes}分",
                                selected = settings.defaultFocusMinutes == minutes,
                                onClick = { onSelectDefaultFocusMinutes(minutes) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexioText(
                        text = "计时页背景",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    val bgIdx = if (settings.timerBgMode == TimerBgMode.SOLID) 1 else 0
                    SegmentedControl(
                        options = listOf("极光渐变", "纯净底色"),
                        selectedIndex = bgIdx,
                        onSelect = { idx ->
                            onSelectTimerBgMode(if (idx == 1) TimerBgMode.SOLID else TimerBgMode.DYNAMIC)
                        },
                        backdrop = bgBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun OnboardingTodoPrefsPage(
    settings: GlazeSettings,
    bgBackdrop: GlassBackdrop,
    onToggleDefaultHideNextDay: (Boolean) -> Unit,
    onToggleFixedSortOrder: (Boolean) -> Unit,
    onToggleHideStrikethrough: (Boolean) -> Unit,
    onToggleRememberExpand: (Boolean) -> Unit,
    onSelectGestureMode: (TodoGestureMode) -> Unit,
) {
    val scheme = NexioTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .overScrollVertical()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "定制待办习惯与手势",
                style = NexioTheme.textStyles.title2,
                color = scheme.onSurface,
            )
            NexioText(
                text = "选择列表快捷手势，以及排序、划线与折叠偏好",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NexioText(
                text = "快捷手势模式",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            SegmentedControl(
                options = TodoGestureMode.entries.map { it.label },
                selectedIndex = TodoGestureMode.entries.indexOf(settings.todoGestureMode),
                onSelect = { onSelectGestureMode(TodoGestureMode.entries[it]) },
                backdrop = bgBackdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(0.dp),
        ) {
            SwitchPreference(
                checked = settings.defaultHideNextDay,
                onCheckedChange = onToggleDefaultHideNextDay,
                title = "默认勾选「完成后次日不显示」",
                summary = "仅作用于新建的普通待办",
            )
            SwitchPreference(
                checked = settings.fixedSortOrder,
                onCheckedChange = onToggleFixedSortOrder,
                title = "固定排序",
                summary = "已完成的待办不再自动移动至列表底部",
            )
            SwitchPreference(
                checked = settings.hideStrikethrough,
                onCheckedChange = onToggleHideStrikethrough,
                title = "不在已完成待办上划横线",
                summary = "仅以淡色区分完成状态",
            )
            SwitchPreference(
                checked = settings.rememberCollectionExpand,
                onCheckedChange = onToggleRememberExpand,
                title = "记住待办集展开状态",
                summary = "重启后保持每个待办集的折叠偏好",
            )
        }

        NexioText(
            text = "以上偏好随时可在「我的 → 待办列表偏好」重新调整",
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
    }
}
