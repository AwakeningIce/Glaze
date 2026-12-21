package com.snuff.glaze.ui.settings

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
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
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.data.prefs.TimerBgMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeTag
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

@Composable
fun TimerSettingsScreen(
    settings: GlazeSettings,
    prefs: GlazePreferences,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val pageVisible = LocalPageVisible.current
    val contentFrozen = LocalContentFrozen.current
    val dynamicOn = pageVisible && !contentFrozen && settings.useDynamicBg
    val previewDynamicOn = pageVisible && !contentFrozen && settings.timerBgMode == TimerBgMode.DYNAMIC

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

    val settleTick = rememberScrollSettleTick(listState)
    val pageRecordKey = listOf(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        settings.materialLevel,
        settings.clockStyle,
        settings.flipClockFreqSeconds,
        settings.timerBgMode,
        settings.timerBgPhotoUri,
        previewPhotoBitmap != null,
        settleTick,
    )
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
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
            }
            scope.launch { prefs.setTimerBgPhotoUri(uri.toString()) }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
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
                    // 实时时钟风格与背景样式预览舞台
                    item {
                        val isPhotoPreview = settings.timerBgMode == TimerBgMode.PHOTO && previewPhotoBitmap != null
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
                                    .height(220.dp)
                                    .clip(ContinuousRoundedRectangle(20.dp))
                                    .glazeContinuousBorder(0.8.dp, scheme.dividerLine, 20.dp),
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
                                    flipFreqSeconds = settings.flipClockFreqSeconds,
                                    accentColor = scheme.primary,
                                    textColor = previewTextColor,
                                    subtleColor = previewSubtleColor,
                                    isDark = isDark || isPhotoPreview,
                                    pageVisible = pageVisible,
                                    contentFrozen = contentFrozen,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                                NexioText(
                                    text = if (settings.clockStyle == ClockStyle.FLIP) {
                                        "每 ${settings.flipClockFreqSeconds}s 翻页"
                                    } else {
                                        "实时效果"
                                    },
                                    style = NexioTheme.textStyles.footnote2,
                                    color = previewSubtleColor,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ClockStyle.entries.forEach { style ->
                                    GlazeChoiceChip(
                                        label = style.label,
                                        selected = settings.clockStyle == style,
                                        onClick = { scope.launch { prefs.setClockStyle(style) } },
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
                                                onClick = { scope.launch { prefs.setClockStyle(style) } },
                                            )
                                        },
                                    ),
                                    liquidGlassBackdrop = pageBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (settings.clockStyle == ClockStyle.FLIP) {
                                    HorizontalDivider()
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
                                        liquidGlassBackdrop = pageBackdrop,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                HorizontalDivider()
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
                                    liquidGlassBackdrop = pageBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (settings.timerBgMode == TimerBgMode.PHOTO) {
                                    HorizontalDivider()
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
                                    HorizontalDivider()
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
                                    HorizontalDivider()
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
                                    HorizontalDivider()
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
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.midnightMode,
                                    onCheckedChange = { scope.launch { prefs.setMidnightMode(it) } },
                                    title = "午夜模式",
                                    summary = "0:00–4:00 开始的新计时归入前一天统计",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.keepScreenOn,
                                    onCheckedChange = { scope.launch { prefs.setKeepScreenOn(it) } },
                                    title = "计时时屏幕常亮",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.autoImmerseEnabled,
                                    onCheckedChange = { scope.launch { prefs.setAutoImmerseEnabled(it) } },
                                    title = "3 秒自动全黑沉浸模式",
                                    summary = "轻触任意位置即可恢复控制栏",
                                )
                                HorizontalDivider()
                                SwitchPreference(
                                    checked = settings.oledShiftEnabled,
                                    onCheckedChange = { scope.launch { prefs.setOledShiftEnabled(it) } },
                                    title = "OLED 防烧屏微移",
                                    summary = "每隔 35 秒轻微移动时钟位置",
                                )
                                HorizontalDivider()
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

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "专注计时与时钟",
                largeTitle = "专注计时与时钟",
                titleStartAligned = isTabletWidth(),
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
            )
        }
    }
}

/** 独立时钟预览舞台：仅在本组件内部按秒更新预览时间，避免每秒触发整页 500+ 行重组。 */
@Composable
private fun ClockStylePreviewStage(
    style: ClockStyle,
    flipFreqSeconds: Int,
    accentColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
    subtleColor: androidx.compose.ui.graphics.Color,
    isDark: Boolean,
    pageVisible: Boolean,
    contentFrozen: Boolean,
    modifier: Modifier = Modifier,
) {
    var previewSeconds by remember { mutableIntStateOf(24 * 60 + 55) }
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
