package com.snuff.glaze.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.checkboxpreference.CheckboxLocation
import com.haooz.nexioui.checkboxpreference.CheckboxPreference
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
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.audio.GlazeAudioManager
import com.snuff.glaze.data.model.AudioPlayMode
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AudioSettingsScreen(
    settings: GlazeSettings,
    prefs: GlazePreferences,
    audioManager: GlazeAudioManager,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current && settings.useDynamicBg
    val starBgmPresets = remember(context) { GlazeAudioManager.availableStarBgmPresets(context) }
    var volumeDraft by remember(settings.bgmVolume) { mutableFloatStateOf(settings.bgmVolume) }
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val pageRecordKey = listOf(
        isDark,
        settings.useDynamicBg,
        settings.accentPresetId,
        settings.customAccentArgb,
        auroraVersion,
        settings.selectedBgmKey,
        settings.selectedRingKey,
        settings.customBgmUri,
        settings.customRingUri,
        settings.vibrateOnFinish,
        settleTick,
    )
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val pickBgmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.getOrNull()
            scope.launch { prefs.setCustomBgmUri(uri.toString()) }
        }
    }
    val pickRingLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.getOrNull()
            scope.launch { prefs.setCustomRingUri(uri.toString()) }
        }
    }

    DisposableEffect(Unit) {
        onDispose { audioManager.stopRing() }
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
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("播放与音量控制")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                CheckboxPreference(
                                    title = "无声",
                                    checked = settings.selectedBgmKey == "none",
                                    onCheckedChange = {
                                        scope.launch { prefs.setSelectedBgmKey("none") }
                                        audioManager.stopBgm()
                                    },
                                    checkboxLocation = CheckboxLocation.End,
                                )
                                if (settings.customBgmUri.isNotBlank()) {
                                    CheckboxPreference(
                                        title = "已导入本地白噪音",
                                        checked = settings.selectedBgmKey == "custom",
                                        onCheckedChange = {
                                            scope.launch { prefs.setSelectedBgmKey("custom") }
                                            audioManager.startBgm("custom", settings.customBgmUri, settings.bgmVolume)
                                        },
                                        checkboxLocation = CheckboxLocation.End,
                                    )
                                }
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        FlatTextButton(
                                            text = "导入本地音频",
                                            onClick = { pickBgmLauncher.launch(arrayOf("audio/*")) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        FlatTextButton(
                                            text = "停止试听",
                                            onClick = { audioManager.stopBgm() },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        NexioText("白噪音音量", style = NexioTheme.textStyles.body2)
                                        NexioText(
                                            "${(volumeDraft * 100).roundToInt()}%",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    }
                                    Slider(
                                        value = volumeDraft,
                                        onValueChange = { v ->
                                            volumeDraft = v
                                            audioManager.setBgmVolume(v)
                                        },
                                        onValueChangeFinished = {
                                            scope.launch { prefs.setBgmVolume(volumeDraft) }
                                        },
                                        valueRange = 0f..1f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    if (starBgmPresets.isNotEmpty()) {
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("星空精选氛围（${starBgmPresets.size} 首 · 预计算频谱）")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    starBgmPresets.forEach { preset ->
                                        CheckboxPreference(
                                            title = preset.label,
                                            summary = preset.subtitle.ifBlank { null },
                                            checked = settings.selectedBgmKey == preset.key,
                                            onCheckedChange = {
                                                scope.launch { prefs.setSelectedBgmKey(preset.key) }
                                                audioManager.startBgm(preset.key, "", settings.bgmVolume)
                                            },
                                            checkboxLocation = CheckboxLocation.End,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("经典白噪音（6 首 · 点击试听）")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                GlazeAudioManager.CLASSIC_BGM_PRESETS
                                    .filter { it.key != "none" }
                                    .forEach { preset ->
                                        CheckboxPreference(
                                            title = preset.label,
                                            checked = settings.selectedBgmKey == preset.key,
                                            onCheckedChange = {
                                                scope.launch { prefs.setSelectedBgmKey(preset.key) }
                                                audioManager.startBgm(preset.key, "", settings.bgmVolume)
                                            },
                                            checkboxLocation = CheckboxLocation.End,
                                        )
                                    }
                            }
                        }
                    }

                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("计时结束提示音（点击试听）")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                GlazeAudioManager.RING_PRESETS.forEachIndexed { idx, preset ->
                                    CheckboxPreference(
                                        title = preset.label,
                                        checked = settings.selectedRingKey == preset.key,
                                        onCheckedChange = {
                                            scope.launch { prefs.setSelectedRingKey(preset.key) }
                                            audioManager.previewRing(preset.key, "")
                                        },
                                        checkboxLocation = CheckboxLocation.End,
                                    )
                                }
                                if (settings.customRingUri.isNotBlank()) {
                                    CheckboxPreference(
                                        title = "已导入本地铃声",
                                        checked = settings.selectedRingKey == "custom",
                                        onCheckedChange = {
                                            scope.launch { prefs.setSelectedRingKey("custom") }
                                            audioManager.previewRing("custom", settings.customRingUri)
                                        },
                                        checkboxLocation = CheckboxLocation.End,
                                    )
                                }
                                Box(modifier = Modifier.padding(16.dp)) {
                                    FlatTextButton(
                                        text = "导入本地提示音",
                                        onClick = { pickRingLauncher.launch(arrayOf("audio/*")) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Column {
                                SwitchPreference(
                                    checked = settings.vibrateOnFinish,
                                    onCheckedChange = { scope.launch { prefs.setVibrateOnFinish(it) } },
                                    title = "计时结束时震动提醒",
                                )
                                SwitchPreference(
                                    checked = settings.showFocusSpectrum,
                                    onCheckedChange = { scope.launch { prefs.setShowFocusSpectrum(it) } },
                                    title = "专注页离线频谱律动",
                                    summary = "30fps 查表采样零 FFT 开销，暂停或沉浸自动停帧",
                                )
                                Column(
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NexioText(
                                        text = "白噪音播放模式",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AudioPlayMode.entries.forEach { mode ->
                                            GlazeChoiceChip(
                                                label = mode.label,
                                                selected = settings.bgmPlayMode == mode,
                                                onClick = {
                                                    audioManager.setPlayMode(mode)
                                                    scope.launch { prefs.setBgmPlayMode(mode) }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "白噪音与提示音",
                largeTitle = "白噪音与提示音",
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = if (LocalEmbeddedInSplitPane.current) null else { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = {
                            audioManager.stopRing()
                            onBack()
                        },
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
