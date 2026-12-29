package com.snuff.glaze.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.anim.folmeSpring
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.pressfeedback.SinkFeedback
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
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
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
        desc = "三种类型统一管理，支持待办集顺序执行与倒数日提醒",
        colorIndex = 0,
    ),
    OnboardingFeature(
        icon = NexioIcons.Timer,
        title = "沉浸专注与四套时钟",
        desc = "现代数字、翻页、表盘与数码管，配离线白噪音与实况通知",
        colorIndex = 1,
    ),
    OnboardingFeature(
        icon = NexioIcons.GridView,
        title = "时间轴与多维复盘",
        desc = "折叠月历、7×24 一周纵览及 7 项纯本地统计图表",
        colorIndex = 2,
    ),
    OnboardingFeature(
        icon = NexioIcons.Theme,
        title = "液态玻璃通透质感",
        desc = "柔光、液态、磨砂与纯色四档实时切换，支持极光渐变背景",
        colorIndex = 3,
    ),
)

private val FOCUS_MINUTE_PRESETS = listOf(15, 25, 35, 45, 60)

/**
 * 4 页交互式首次引导页。
 *
 * - 修复底部玻璃 `TextButton` 外层叠加 `graphicsLayer` 导致 HWUI 离屏合成裁切花屏的问题；
 * - 每一面对应一类核心配置（欢迎概览 / 外观材质 / 专注时钟 / 待办习惯），改动实时持久化；
 * - 静态极光采样背景（`dynamicBackground = false, mustRecord = null`），兼顾通透美感与极低功耗。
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
    onFinish: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val auroraVersion = rememberGlazeAuroraVersion()
    val bgRecordKey = remember(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.materialLevel,
    ) {
        listOf(
            isDark,
            settings.useDynamicBg,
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
            // === 1. 单层静态极光采样背景（0.5x 离屏，静止零重录） ===
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = bgRecordKey,
                        mustRecord = null,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // === 2. 前景内容（关闭融球组避免真机离屏合成错位，底部玻璃按钮直出零 graphicsLayer） ===
            GlassMeltGroup(
                modifier = Modifier.fillMaxSize(),
                config = remember { GlassMeltConfig(enabled = false) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    // 顶部步骤指示条 + 跳过入口
                    Row(
                        modifier = Modifier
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
                                onToggleDefaultHideNextDay = onToggleDefaultHideNextDay,
                                onToggleFixedSortOrder = onToggleFixedSortOrder,
                                onToggleHideStrikethrough = onToggleHideStrikethrough,
                                onToggleRememberExpand = onToggleRememberExpand,
                            )
                        }
                    }

                    // 底部固定操作栏（绝不包裹 graphicsLayer alpha/translationY，彻底杜绝花屏）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (pagerState.currentPage > 0) {
                            FlatTextButton(
                                text = "上一步",
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                    }
                                },
                                textColor = scheme.onSurfaceSecondary,
                            )
                        }
                        val isLast = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1
                        TextButton(
                            text = if (isLast) "开始使用 Glaze" else "下一步",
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
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomePage() {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .overScrollVertical()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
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
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(22.dp))

        NexioText(
            text = "欢迎来到 Glaze",
            style = NexioTheme.textStyles.title1,
            color = scheme.onSurface,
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
            insideMargin = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                                modifier = Modifier.size(20.dp),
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
                        text = "主按钮",
                        onClick = {},
                        backdrop = bgBackdrop,
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                    GlazeSecondaryGlassButton(
                        text = "次按钮",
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
                                    } else Modifier,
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
                text = "选择时钟风格、默认专注时长与计时背景",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        // 静态时钟风格实时预览（不跑高频帧，1:1 正圆无裁切）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(ContinuousRoundedRectangle(20.dp))
                .glazeContinuousBorder(0.8.dp, scheme.dividerLine, 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (settings.timerBgMode == TimerBgMode.DYNAMIC) {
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
    onToggleDefaultHideNextDay: (Boolean) -> Unit,
    onToggleFixedSortOrder: (Boolean) -> Unit,
    onToggleHideStrikethrough: (Boolean) -> Unit,
    onToggleRememberExpand: (Boolean) -> Unit,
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
                text = "定制待办展示习惯",
                style = NexioTheme.textStyles.title2,
                color = scheme.onSurface,
            )
            NexioText(
                text = "按个人偏好设置列表排序、划线与折叠方式",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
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
