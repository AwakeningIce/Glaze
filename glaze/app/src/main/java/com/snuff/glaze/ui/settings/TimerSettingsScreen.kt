package com.snuff.glaze.ui.settings

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.slider.SliderHapticEffect
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockColorModule
import com.snuff.glaze.data.model.ClockDiyConfig
import com.snuff.glaze.data.model.ClockFontModule
import com.snuff.glaze.data.model.ClockFrameModule
import com.snuff.glaze.data.model.ClockLayoutModule
import com.snuff.glaze.data.model.ClockProgressModule
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.ui.timer.ClockFaceDisplay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 专注计时与时钟工坊页面。
 *
 * 严格遵循 SoftGlass 分层铁律（与外观设置页同构）：
 * - 底层兄弟 [pageBgBackdrop] 严格按全局 `settings.useDynamicBg` 录制，专供页面内分段选择器与按钮采样；
 * - 底层兄弟 [stageBgBackdrop] 仅按预览舞台 `settings.timerBgMode` 录制，专供预览框内 SoftGlass 时钟采样；
 * - 兄弟层 [pageBackdrop] 录制整页列表内容，专供顶栏 ProgressiveBlurTopBar 模糊羽化，零嵌套零自采样。
 */
@Composable
fun TimerSettingsScreen(
    settings: GlazeSettings,
    prefs: GlazePreferences,
    scope: CoroutineScope,
    onOpenFocusExtraShieldPicker: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBgBackdrop = rememberGlazeSampleBackdrop()
    val stageBgBackdrop = rememberGlazeSampleBackdrop()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val pageVisible = LocalPageVisible.current
    val contentFrozen = LocalContentFrozen.current

    var clockTabIndex by remember {
        mutableIntStateOf(if (settings.clockStyle == ClockStyle.CUSTOM) 1 else 0)
    }

    // 本地滑块草稿值，拖动时不频繁写 DataStore 磁盘
    var focusMinutesDraft by remember(settings.defaultFocusMinutes) {
        mutableFloatStateOf(settings.defaultFocusMinutes.toFloat())
    }
    var shortBreakDraft by remember(settings.defaultShortBreakMinutes) {
        mutableFloatStateOf(settings.defaultShortBreakMinutes.toFloat())
    }
    var longBreakDraft by remember(settings.defaultLongBreakMinutes) {
        mutableFloatStateOf(settings.defaultLongBreakMinutes.toFloat())
    }
    var pauseLimitDraft by remember(settings.pauseLimitMinutes) {
        mutableFloatStateOf(settings.pauseLimitMinutes.toFloat())
    }
    var diyScaleDraft by remember(settings.clockDiy.scale) {
        mutableFloatStateOf(settings.clockDiy.scale)
    }

    // 降采样加载相册背景图用于预览，避免大图 OOM
    var previewPhotoBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(settings.timerBgMode, settings.timerBgPhotoUri) {
        if (settings.timerBgMode == TimerBgMode.PHOTO && settings.timerBgPhotoUri.isNotBlank()) {
            previewPhotoBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(settings.timerBgPhotoUri)
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else {
            previewPhotoBitmap = null
        }
    }

    var bgTransitionActive by remember { mutableStateOf(false) }
    var bgInitDone by remember { mutableStateOf(false) }
    LaunchedEffect(isDark, settings.useDynamicBg, settings.timerBgMode, settings.accentPresetId, settings.customAccentArgb) {
        if (!bgInitDone) {
            bgInitDone = true
            return@LaunchedEffect
        }
        bgTransitionActive = true
        delay(480L)
        bgTransitionActive = false
    }

    val auroraVersion = rememberGlazeAuroraVersion()
    val pageBgRecordKey = remember(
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
    val stageBgRecordKey = remember(
        isDark,
        settings.timerBgMode,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
    ) {
        listOf(
            isDark,
            settings.timerBgMode,
            settings.accentPresetId,
            settings.customAccentArgb,
            auroraVersion,
        )
    }
    val settleTick = rememberScrollSettleTick(listState)
    val pageRecordKey = listOf(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.materialLevel,
        settings.clockStyle,
        settings.clockDiy,
        settings.flipClockFreqSeconds,
        settings.timerBgMode,
        settings.timerBgPhotoUri,
        previewPhotoBitmap != null,
        clockTabIndex,
        settleTick,
    )
    val pageBgMustRecord = remember { { bgTransitionActive } }
    val stageBgMustRecord = remember { { bgTransitionActive } }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { bgTransitionActive || listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.getOrNull()
            scope.launch { prefs.setTimerBgPhotoUri(uri.toString()) }
        }
    }

    val previewUsesAurora = settings.timerBgMode == TimerBgMode.DYNAMIC
    val previewUsesStarry = settings.timerBgMode == TimerBgMode.STARRY_TRAIL
    val isPhotoPreview = settings.timerBgMode == TimerBgMode.PHOTO && previewPhotoBitmap != null

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            // === 1A. 页面级纯背景录制层（严格跟随全局极光开关，专供分段选择器与所有按钮采样） ===
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBgBackdrop,
                        recordKey = pageBgRecordKey,
                        mustRecord = pageBgMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = settings.useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // === 1B. 预览舞台独立纯背景录制层（严格跟随计时页背景设置，仅传给舞台内 SoftGlass 时钟） ===
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        when {
                            previewUsesStarry -> Color(0xFF060E24)
                            previewUsesAurora -> scheme.surface
                            else -> scheme.surfaceContainer
                        }
                    )
                    .layerBackdrop(
                        backdrop = stageBgBackdrop,
                        recordKey = stageBgRecordKey,
                        mustRecord = stageBgMustRecord,
                    ),
            ) {
                if (previewUsesAurora) {
                    GlazeStaticAuroraBackground(
                        isFullSize = true,
                        isDark = isDark,
                        effectBackground = true,
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                } else if (previewUsesStarry) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF060E24)))
                } else {
                    Box(Modifier.fillMaxSize().background(scheme.surfaceContainer))
                }
            }

            // === 2. 整页内容录制层（兄弟节点，专供顶栏 ProgressiveBlurTopBar 柔和模糊羽化） ===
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
                        // === 实时时钟风格与玻璃 DIY 预览舞台 ===
                        item {
                            val previewTextColor = if (isPhotoPreview) semantics.immersiveText else scheme.onSurface
                            val previewSubtleColor = if (isPhotoPreview) {
                                semantics.immersiveText.copy(alpha = 0.65f)
                            } else {
                                scheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SmallTitle("实时样式预览")
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(252.dp)
                                        .clip(ContinuousRoundedRectangle(24.dp))
                                        .glazeContinuousBorder(0.8.dp, scheme.dividerLine, 24.dp),
                                ) {
                                    when {
                                        isPhotoPreview && previewPhotoBitmap != null -> {
                                            Image(
                                                bitmap = previewPhotoBitmap!!,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Box(Modifier.fillMaxSize().background(semantics.immersiveScrim))
                                        }
                                        settings.timerBgMode == TimerBgMode.DYNAMIC -> {
                                            GlazeStaticAuroraBackground(
                                                isFullSize = true,
                                                isDark = isDark,
                                                effectBackground = true,
                                                modifier = Modifier.fillMaxSize(),
                                            ) {}
                                        }
                                        else -> {
                                            Box(Modifier.fillMaxSize().background(scheme.surfaceContainer))
                                        }
                                    }
                                    GlazeTag(
                                        text = "${settings.clockStyle.label} · ${settings.timerBgMode.label}",
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp),
                                    )
                                    ClockStylePreviewStage(
                                        style = settings.clockStyle,
                                        diyConfig = settings.clockDiy.copy(scale = diyScaleDraft),
                                        flipFreqSeconds = settings.flipClockFreqSeconds,
                                        accentColor = scheme.primary,
                                        textColor = previewTextColor,
                                        subtleColor = previewSubtleColor,
                                        isDark = isDark || isPhotoPreview,
                                        backdrop = if (isPhotoPreview) null else stageBgBackdrop,
                                        pageVisible = pageVisible,
                                        contentFrozen = contentFrozen,
                                        modifier = Modifier.align(Alignment.Center),
                                    )
                                    NexioText(
                                        text = when {
                                            settings.clockStyle == ClockStyle.CUSTOM ->
                                                "${settings.clockDiy.frame.label} · ${settings.clockDiy.layout.label}"
                                            settings.clockStyle == ClockStyle.FLIP ->
                                                "每 ${settings.flipClockFreqSeconds}s 翻页"
                                            else -> "实时玻璃效果"
                                        },
                                        style = NexioTheme.textStyles.footnote2,
                                        color = previewSubtleColor,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }

                                SegmentedControl(
                                    options = listOf("精选预设", "自由 DIY"),
                                    selectedIndex = clockTabIndex,
                                    onSelect = { idx ->
                                        clockTabIndex = idx
                                        if (idx == 1 && settings.clockStyle != ClockStyle.CUSTOM) {
                                            val fromStyle = settings.clockStyle
                                            scope.launch { prefs.applyPresetToDiy(fromStyle) }
                                        }
                                    },
                                    backdrop = pageBgBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (clockTabIndex == 0) {
                                    // 精选预设 10 套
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
                                                onClick = { scope.launch { prefs.setClockStyle(style) } },
                                                backdrop = pageBgBackdrop,
                                            )
                                        }
                                    }
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(0.dp),
                                    ) {
                                        ArrowPreference(
                                            title = "基于当前预设进入自由 DIY",
                                            summary = "将「${if (settings.clockStyle == ClockStyle.CUSTOM) "柔光光环" else settings.clockStyle.label}」拆成积木，自由替换底托、排版、进度、字体与光泽",
                                            onClick = {
                                                val seed = if (settings.clockStyle == ClockStyle.CUSTOM) {
                                                    ClockStyle.MODERN
                                                } else {
                                                    settings.clockStyle
                                                }
                                                scope.launch { prefs.applyPresetToDiy(seed) }
                                                clockTabIndex = 1
                                            },
                                        )
                                    }
                                } else {
                                    // 自由 DIY 积木工坊（6 大维度自由组合）
                                    val diy = settings.clockDiy
                                    val randomInteraction = remember { MutableInteractionSource() }
                                    val randomIndication = remember { SinkFeedback() }
                                    val resetInteraction = remember { MutableInteractionSource() }
                                    val resetIndication = remember { SinkFeedback() }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                NexioText(
                                                    text = "自由组合积木",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = scheme.onSurfaceVariantSummary,
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(ContinuousCapsule())
                                                            .continuousBackground(scheme.tertiaryContainer, 99.dp)
                                                            .clickable(
                                                                interactionSource = randomInteraction,
                                                                indication = randomIndication,
                                                            ) {
                                                                val rnd = ClockDiyConfig.random()
                                                                diyScaleDraft = rnd.scale
                                                                scope.launch {
                                                                    prefs.setClockStyle(ClockStyle.CUSTOM)
                                                                    prefs.setClockDiy(rnd)
                                                                }
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        NexioText(
                                                            text = "随机灵感",
                                                            style = NexioTheme.textStyles.footnote2,
                                                            color = scheme.primary,
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(ContinuousCapsule())
                                                            .continuousBackground(semantics.nestedSurface, 99.dp)
                                                            .clickable(
                                                                interactionSource = resetInteraction,
                                                                indication = resetIndication,
                                                            ) {
                                                                val def = ClockDiyConfig()
                                                                diyScaleDraft = def.scale
                                                                scope.launch {
                                                                    prefs.setClockStyle(ClockStyle.CUSTOM)
                                                                    prefs.setClockDiy(def)
                                                                }
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        NexioText(
                                                            text = "重置",
                                                            style = NexioTheme.textStyles.footnote2,
                                                            color = scheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                            DiyModuleRow(
                                                title = "底层容器",
                                                items = ClockFrameModule.entries,
                                                selected = diy.frame,
                                                labelOf = { it.label },
                                                backdrop = pageBgBackdrop,
                                                onSelect = { v ->
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(frame = v))
                                                    }
                                                },
                                            )
                                            DiyModuleRow(
                                                title = "数字排版",
                                                items = ClockLayoutModule.entries,
                                                selected = diy.layout,
                                                labelOf = { it.label },
                                                backdrop = pageBgBackdrop,
                                                onSelect = { v ->
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(layout = v))
                                                    }
                                                },
                                            )
                                            DiyModuleRow(
                                                title = "进度指示",
                                                items = ClockProgressModule.entries,
                                                selected = diy.progress,
                                                labelOf = { it.label },
                                                backdrop = pageBgBackdrop,
                                                onSelect = { v ->
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(progress = v))
                                                    }
                                                },
                                            )
                                            DiyModuleRow(
                                                title = "字体气质",
                                                items = ClockFontModule.entries,
                                                selected = diy.font,
                                                labelOf = { it.label },
                                                backdrop = pageBgBackdrop,
                                                onSelect = { v ->
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(font = v))
                                                    }
                                                },
                                            )
                                            DiyModuleRow(
                                                title = "色彩光泽",
                                                items = ClockColorModule.entries,
                                                selected = diy.color,
                                                labelOf = { it.label },
                                                backdrop = pageBgBackdrop,
                                                onSelect = { v ->
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(color = v))
                                                    }
                                                },
                                            )

                                            SliderLabelRow(
                                                "字号比例",
                                                "${(diyScaleDraft * 100).roundToInt()}%",
                                            )
                                            Slider(
                                                value = diyScaleDraft,
                                                onValueChange = { diyScaleDraft = it },
                                                onValueChangeFinished = {
                                                    scope.launch {
                                                        prefs.setClockStyle(ClockStyle.CUSTOM)
                                                        prefs.setClockDiy(diy.copy(scale = diyScaleDraft))
                                                    }
                                                },
                                                valueRange = 0.85f..1.20f,
                                                hapticEffect = SliderHapticEffect.Step,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(0.dp),
                                    ) {
                                        SwitchPreference(
                                            checked = diy.showPercent,
                                            onCheckedChange = { checked ->
                                                scope.launch {
                                                    prefs.setClockStyle(ClockStyle.CUSTOM)
                                                    prefs.setClockDiy(diy.copy(showPercent = checked))
                                                }
                                            },
                                            title = "显示完成百分比",
                                        )
                                        SwitchPreference(
                                            checked = diy.colonPulse,
                                            onCheckedChange = { checked ->
                                                scope.launch {
                                                    prefs.setClockStyle(ClockStyle.CUSTOM)
                                                    prefs.setClockDiy(diy.copy(colonPulse = checked))
                                                }
                                            },
                                            title = "冒号随秒呼吸律动",
                                        )
                                    }
                                }
                            }
                        }

                        // 时钟与背景（OptionDropdownMenu 标准分组卡）
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("时钟与背景")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    OptionDropdownMenu(
                                        title = "时钟风格",
                                        entry = DropdownEntry(
                                            items = ClockStyle.entries.map { style ->
                                                DropdownItem(
                                                    text = style.label,
                                                    selected = settings.clockStyle == style,
                                                    onClick = {
                                                        clockTabIndex = if (style == ClockStyle.CUSTOM) 1 else 0
                                                        scope.launch { prefs.setClockStyle(style) }
                                                    },
                                                )
                                            },
                                        ),
                                        liquidGlassBackdrop = pageBgBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (settings.clockStyle == ClockStyle.FLIP) {
                                        val freqs = listOf(1 to "1秒", 5 to "5秒", 30 to "30秒", 60 to "1分钟")
                                        OptionDropdownMenu(
                                            title = "翻页频率",
                                            entry = DropdownEntry(
                                                items = freqs.map { (sec, label) ->
                                                    DropdownItem(
                                                        text = label,
                                                        selected = settings.flipClockFreqSeconds == sec,
                                                        onClick = { scope.launch { prefs.setFlipClockFreqSeconds(sec) } },
                                                    )
                                                },
                                            ),
                                            liquidGlassBackdrop = pageBgBackdrop,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    OptionDropdownMenu(
                                        title = "计时页背景",
                                        entry = DropdownEntry(
                                            items = TimerBgMode.entries.map { mode ->
                                                DropdownItem(
                                                    text = mode.label,
                                                    selected = settings.timerBgMode == mode,
                                                    onClick = { scope.launch { prefs.setTimerBgMode(mode) } },
                                                )
                                            },
                                        ),
                                        liquidGlassBackdrop = pageBgBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (settings.timerBgMode == TimerBgMode.PHOTO) {
                                        ArrowPreference(
                                            title = "相册背景图片",
                                            summary = if (settings.timerBgPhotoUri.isBlank()) "点击从相册选择图片" else "已选择图片，点击可更换",
                                            onClick = { pickPhotoLauncher.launch(arrayOf("image/*")) },
                                        )
                                    }
                                }
                            }
                        }

                        // 默认时长与暂停上限
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("默认时长与暂停上限")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(16.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SliderLabelRow("默认专注时长", "${focusMinutesDraft.roundToInt()} 分钟")
                                        Slider(
                                            value = focusMinutesDraft,
                                            onValueChange = { focusMinutesDraft = it },
                                            onValueChangeFinished = {
                                                scope.launch { prefs.setDefaultFocusMinutes(focusMinutesDraft.roundToInt()) }
                                            },
                                            valueRange = 5f..120f,
                                            showKeyPoints = true,
                                            keyPoints = listOf(15f, 25f, 35f, 45f, 60f, 90f),
                                            hapticEffect = SliderHapticEffect.Step,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        SliderLabelRow("默认短休息", "${shortBreakDraft.roundToInt()} 分钟")
                                        Slider(
                                            value = shortBreakDraft,
                                            onValueChange = { shortBreakDraft = it },
                                            onValueChangeFinished = {
                                                scope.launch { prefs.setDefaultShortBreakMinutes(shortBreakDraft.roundToInt()) }
                                            },
                                            valueRange = 1f..30f,
                                            hapticEffect = SliderHapticEffect.Step,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        SliderLabelRow("默认长休息", "${longBreakDraft.roundToInt()} 分钟")
                                        Slider(
                                            value = longBreakDraft,
                                            onValueChange = { longBreakDraft = it },
                                            onValueChangeFinished = {
                                                scope.launch { prefs.setDefaultLongBreakMinutes(longBreakDraft.roundToInt()) }
                                            },
                                            valueRange = 5f..60f,
                                            hapticEffect = SliderHapticEffect.Step,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        val pauseDraftMin = pauseLimitDraft.roundToInt()
                                        SliderLabelRow(
                                            "单次暂停上限",
                                            if (pauseDraftMin == 0) "不限制" else "$pauseDraftMin 分钟",
                                        )
                                        Slider(
                                            value = pauseLimitDraft,
                                            onValueChange = { pauseLimitDraft = it },
                                            onValueChangeFinished = {
                                                scope.launch { prefs.setPauseLimitMinutes(pauseLimitDraft.roundToInt()) }
                                            },
                                            valueRange = 0f..60f,
                                            hapticEffect = SliderHapticEffect.Step,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        // V5-M2 专注期应用屏蔽联动
                        item(key = "focus_shield_link") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("专注期应用屏蔽联动")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    SwitchPreference(
                                        checked = settings.focusAutoShieldLimited,
                                        onCheckedChange = { scope.launch { prefs.setFocusAutoShieldLimited(it) } },
                                        title = "专注时自动包含想少用列表",
                                        summary = "开启后进入专注会话时自动屏蔽「守护」中的受限应用",
                                    )
                                    ArrowPreference(
                                        title = "额外屏蔽应用",
                                        summary = "仅在专注计时期间生效，不影响平时使用",
                                        endActions = {
                                            NexioText(
                                                text = if (settings.focusExtraShieldPackages.isEmpty()) "未添加"
                                                else "已选 ${settings.focusExtraShieldPackages.size} 个",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = onOpenFocusExtraShieldPicker,
                                    )
                                }
                            }
                        }

                        // 计时规则与沉浸保护
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("计时规则与沉浸保护")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    SwitchPreference(
                                        checked = settings.autoContinueCountUp,
                                        onCheckedChange = { scope.launch { prefs.setAutoContinueCountUp(it) } },
                                        title = "倒计时结束自动转续正计时",
                                        summary = "到点提示后继续记录超额心流时间",
                                    )
                                    SwitchPreference(
                                        checked = settings.midnightMode,
                                        onCheckedChange = { scope.launch { prefs.setMidnightMode(it) } },
                                        title = "午夜模式",
                                        summary = "0:00–4:00 开始的新计时归入前一天统计",
                                    )
                                    SwitchPreference(
                                        checked = settings.keepScreenOn,
                                        onCheckedChange = { scope.launch { prefs.setKeepScreenOn(it) } },
                                        title = "计时时屏幕常亮",
                                    )
                                    SwitchPreference(
                                        checked = settings.autoImmerseEnabled,
                                        onCheckedChange = { scope.launch { prefs.setAutoImmerseEnabled(it) } },
                                        title = "3 秒自动全黑沉浸模式",
                                        summary = "轻触任意位置即可恢复控制栏",
                                    )
                                    SwitchPreference(
                                        checked = settings.oledShiftEnabled,
                                        onCheckedChange = { scope.launch { prefs.setOledShiftEnabled(it) } },
                                        title = "OLED 防烧屏微移",
                                        summary = "每隔 35 秒轻微移动时钟位置",
                                    )
                                    SwitchPreference(
                                        checked = settings.showMottoOnTimer,
                                        onCheckedChange = { scope.launch { prefs.setShowMottoOnTimer(it) } },
                                        title = "在计时页显示格言",
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }

            // === 3. 顶栏（兄弟节点，采样包含列表内容的 pageBackdrop） ===
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "专注计时与时钟",
                largeTitle = "专注计时与时钟",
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

@Composable
private fun <T> DiyModuleRow(
    title: String,
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    backdrop: GlassBackdrop,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        NexioText(
            text = title,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                GlazeChoiceChip(
                    label = labelOf(item),
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    backdrop = backdrop,
                )
            }
        }
    }
}

/** 独立时钟预览舞台：仅在本组件内部按秒更新预览时间，避免每秒触发整页重组。 */
@Composable
private fun ClockStylePreviewStage(
    style: ClockStyle,
    diyConfig: ClockDiyConfig,
    flipFreqSeconds: Int,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    backdrop: GlassBackdrop?,
    pageVisible: Boolean,
    contentFrozen: Boolean,
    modifier: Modifier = Modifier,
) {
    var previewSeconds by remember { mutableIntStateOf(20 * 60 + 18) }
    LaunchedEffect(pageVisible, contentFrozen) {
        if (!pageVisible || contentFrozen) return@LaunchedEffect
        while (true) {
            delay(1000L)
            previewSeconds = if (previewSeconds <= 1) 25 * 60 else previewSeconds - 1
        }
    }
    val previewProgress = (1f - previewSeconds / (25f * 60f)).coerceIn(0f, 1f)
    ClockFaceDisplay(
        style = style,
        seconds = previewSeconds,
        progress = previewProgress,
        flipFreqSeconds = flipFreqSeconds,
        accentColor = accentColor,
        textColor = textColor,
        subtleColor = subtleColor,
        isDark = isDark,
        showProgressRing = true,
        compact = true,
        diyConfig = diyConfig,
        backdrop = backdrop,
        modifier = modifier,
    )
}

@Composable
private fun SliderLabelRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NexioText(label, style = NexioTheme.textStyles.body2, color = NexioTheme.colorScheme.onSurface)
        NexioText(
            value,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantActions,
            textAlign = TextAlign.End,
        )
    }
}
