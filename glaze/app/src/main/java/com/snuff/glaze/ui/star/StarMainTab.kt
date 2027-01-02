package com.snuff.glaze.ui.star

import android.Manifest
import android.app.Activity
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import androidx.compose.material3.Icon
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ScreenMirroring
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.snuff.glaze.data.model.BadgeMilestone
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.astronomy.SkyTimeMode
import com.snuff.glaze.star.astronomy.SolarPlanetCatalog
import com.snuff.glaze.star.engine.StarCompanionMode
import com.snuff.glaze.star.engine.StarryGlSurface
import com.snuff.glaze.star.engine.rememberStarrySceneController
import com.snuff.glaze.star.wallpaper.StarryPhotoExporter
import com.snuff.glaze.star.audio.StarChimeSynth
import com.snuff.glaze.star.companion.CompanionCatalog
import com.snuff.glaze.star.wallpaper.StarryWallpaperService
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeDarkGlassIconButton
import com.snuff.glaze.ui.components.GlazeDarkGlassPill
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.components.glazeContinuousBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「星空」主 Tab（V5-M3：全屏实时 OpenGL ES 3.0 星空与八大行星舞台）。
 * - 严格保持 0 FPS 暂停：当 `isSceneActive == false` 时立即休眠 EGL 渲染线程。
 * - 所有 UI 壳层与控制按钮遵循 Glaze NexioUI + SoftGlass 规范。
 */
@Composable
fun StarMainTab(
    starRecords: List<StarCollectionRecord>,
    milestoneState: StarMilestoneState,
    qualityLevel: StarQualityLevel,
    syncRealLocation: Boolean,
    activeCompanionId: String = "cat",
    showCompanionOnStar: Boolean = true,
    isStageVisible: Boolean = true,
    isSceneActive: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    dialogBackdrop: GlassBackdrop,
    pendingFocusConstellationIdx: Int = -1,
    onConsumeFocusConstellation: () -> Unit = {},
    pendingPreviewPlanetId: String? = null,
    onConsumePreviewPlanet: () -> Unit = {},
    onQualityChange: (StarQualityLevel) -> Unit,
    onSyncRealLocationChange: (Boolean) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenPlanetArchive: () -> Unit,
    onOpenGemShowcase: (RareGemType?) -> Unit = {},
    onOpenBadgeShowcase: () -> Unit = {},
    onOpenCompanionPicker: () -> Unit = {},
    onOpenExpansionPacks: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = NexioTheme.colorScheme
    val controller = rememberStarrySceneController()
    var hideChrome by remember { mutableStateOf(false) }
    var showQuickControlSheet by remember { mutableStateOf(false) }
    var planetMode by remember { mutableStateOf(false) }
    var activePlanetId by remember { mutableStateOf("earth") }
    var skyTimeMode by remember { mutableStateOf(SkyTimeMode.REALTIME) }
    var showDrawer by remember { mutableStateOf(false) }
    var selectedGem by remember { mutableStateOf<RareGemType?>(null) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var companionMode by remember(showCompanionOnStar) {
        mutableStateOf(if (showCompanionOnStar) StarCompanionMode.SINGLE else StarCompanionMode.HIDDEN)
    }
    var companionGreeting by remember { mutableStateOf<String?>(null) }
    var companionTapCount by remember { mutableIntStateOf(0) }
    val activeCompanion = remember(activeCompanionId) { CompanionCatalog.byId(activeCompanionId) }
    val activeCompanionAvatar by produceState<ImageBitmap?>(initialValue = null, key1 = activeCompanion.id) {
        value = withContext(Dispatchers.IO) {
            CompanionCatalog.loadLiftedBitmap(context, activeCompanion).asImageBitmap()
        }
    }

    LaunchedEffect(isStageVisible) {
        if (!isStageVisible) showQuickControlSheet = false
    }

    // 状态栏图标颜色已统一上提至 GlazeApp.kt 顶层唯一事实源管理，避免页面转场 onDispose 互覆

    LaunchedEffect(companionGreeting) {
        if (companionGreeting != null) {
            delay(3600L)
            companionGreeting = null
        }
    }

    val totalStars = starRecords.size
    val currentConstIdx = StarConstellationCatalog.constellationIndexForOrdinal(totalStars + 1)
    val currentConstName = StarConstellationCatalog.nameAt(currentConstIdx)
    val litInCurrent = totalStars % StarConstellationCatalog.STARS_PER_CONSTELLATION
    val completedConstellations = totalStars / StarConstellationCatalog.STARS_PER_CONSTELLATION
    val ownedGems = remember(starRecords) { starRecords.mapNotNull { it.rareGemType }.toSet() }
    val activePlanet = remember(activePlanetId) { SolarPlanetCatalog.byId(activePlanetId) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSyncRealLocationChange(true)
            Toast.makeText(context, "已启用本地粗略定位同步真实日月", Toast.LENGTH_SHORT).show()
        } else {
            onSyncRealLocationChange(false)
            Toast.makeText(context, "未授权定位，继续使用默认北京天象", Toast.LENGTH_SHORT).show()
        }
    }

    // 响应从 88 星座档案页跳回并定位到指定星座
    LaunchedEffect(pendingFocusConstellationIdx) {
        if (pendingFocusConstellationIdx >= 0) {
            planetMode = false
            showDrawer = false
            controller.focusConstellation(pendingFocusConstellationIdx)
            controller.showConstellationLegend(pendingFocusConstellationIdx)
            onConsumeFocusConstellation()
        }
    }

    // 响应从八大行星档案页跳回并观赏指定行星
    LaunchedEffect(pendingPreviewPlanetId) {
        if (!pendingPreviewPlanetId.isNullOrBlank()) {
            activePlanetId = pendingPreviewPlanetId
            planetMode = true
            showDrawer = false
            controller.switchPlanet(pendingPreviewPlanetId, triggerArrival = true)
            StarChimeSynth.playPlanetArrival(pendingPreviewPlanetId)
            onConsumePreviewPlanet()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 底层全屏实时 OpenGL ES 3.0 星空渲染表面（独立于 pageBackdrop，零离屏模糊嵌套）
        StarryGlSurface(
            modifier = Modifier.fillMaxSize(),
            controller = controller,
            isActive = isSceneActive,
            isVisibleOnScreen = isStageVisible,
            interactive = isStageVisible && !showQuickControlSheet,
            qualityLevel = qualityLevel,
            skyTimeMode = skyTimeMode,
            litStarTotal = totalStars,
            syncRealLocation = syncRealLocation,
            focusTrailMode = false,
            planetMode = planetMode,
            activePlanetId = activePlanetId,
            focusedConstellationIdx = if (pendingFocusConstellationIdx >= 0) pendingFocusConstellationIdx else -1,
            activeCompanionId = activeCompanionId,
            companionMode = companionMode,
            onCompanionGreeting = { msg -> companionGreeting = msg },
        )

        if (!isStageVisible) return@Box

        // 顶部柔和暗渐变保障白色文字可读性（不阻挡触摸）
        if (!hideChrome) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topPadding + 78.dp)
                    .align(Alignment.TopCenter)
                    .continuousBackground(Color.Transparent, 0.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x88030816), Color.Transparent),
                        ),
                    )
                }
            }
        }

        // 2. 纯享隐藏 UI 模式：右上角仅留 1 枚轻巧恢复图标按钮
        if (hideChrome) {
            GlazeDarkGlassIconButton(
                onClick = { hideChrome = false },
                contentDescription = "显示控制",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topPadding + 10.dp, end = endPadding),
            ) {
                Icon(
                    imageVector = NexioIcons.ScreenMirroring,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 3. 极简悬浮控制层（把 90%+ 画面还给星空与星湖）
        AnimatedVisibility(
            visible = !hideChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 点击空白区域自动收起右上深空控制浮卡
                if (showQuickControlSheet) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { showQuickControlSheet = false },
                    )
                }

                // 左上轻量两行状态标题（当前星座/行星）
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = topPadding + 8.dp, start = startPadding, end = endPadding + 92.dp)
                        .clickable {
                            showQuickControlSheet = false
                            if (!planetMode) {
                                controller.focusConstellation(currentConstIdx)
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = if (planetMode) {
                            "${activePlanet.nameZh} · ${activePlanet.nameLatin}"
                        } else {
                            "第 ${currentConstIdx + 1} 座 · $currentConstName ($litInCurrent/${StarConstellationCatalog.STARS_PER_CONSTELLATION})"
                        },
                        style = NexioTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                    )
                    NexioText(
                        text = if (planetMode) activePlanet.subtitle else "$totalStars 颗星已点亮",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }

                // 右上角横向仅 2 枚精致 38dp 圆形深空冰晶图标按钮
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topPadding + 10.dp, end = endPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlazeDarkGlassIconButton(
                        onClick = { showQuickControlSheet = !showQuickControlSheet },
                        contentDescription = "星海控制台",
                        selected = showQuickControlSheet,
                    ) {
                        Icon(
                            imageVector = NexioIcons.Tune,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    GlazeDarkGlassIconButton(
                        onClick = {
                            showQuickControlSheet = false
                            hideChrome = true
                        },
                        contentDescription = "纯享模式",
                    ) {
                        Icon(
                            imageVector = NexioIcons.ScreenMirroring,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 右上角可展开的深空控制浮卡（收纳视图/天时/湖畔星灵/常用工具）
                AnimatedVisibility(
                    visible = showQuickControlSheet,
                    enter = fadeIn() + slideInVertically { -it / 4 },
                    exit = fadeOut() + slideOutVertically { -it / 4 },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topPadding + 58.dp, end = endPadding),
                ) {
                    Column(
                        modifier = Modifier
                            .width(276.dp)
                            .continuousClip(22.dp)
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xD8152042), Color(0xE80A1128)),
                                ),
                            )
                            .glazeContinuousBorder(
                                width = 0.75.dp,
                                color = Color.White.copy(alpha = 0.22f),
                                cornerRadius = 22.dp,
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 视图切换
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = "视图",
                                style = NexioTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.58f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlazeDarkGlassPill(
                                    onClick = {
                                        planetMode = false
                                        controller.exitPlanetMode()
                                    },
                                    backdrop = null,
                                    selected = !planetMode,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 7.dp),
                                ) {
                                    NexioText("星空漫游", style = NexioTheme.textStyles.footnote2, color = Color.White)
                                }
                                GlazeDarkGlassPill(
                                    onClick = {
                                        planetMode = true
                                        controller.switchPlanet(activePlanetId, triggerArrival = true)
                                        StarChimeSynth.playPlanetArrival(activePlanetId)
                                    },
                                    backdrop = null,
                                    selected = planetMode,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 7.dp),
                                ) {
                                    NexioText("八大行星", style = NexioTheme.textStyles.footnote2, color = Color.White)
                                }
                            }
                        }

                        // 天时切换
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = "天时",
                                style = NexioTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.58f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SkyTimeMode.entries.forEach { mode ->
                                    GlazeDarkGlassPill(
                                        onClick = { skyTimeMode = mode },
                                        backdrop = null,
                                        selected = skyTimeMode == mode,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 6.dp),
                                    ) {
                                        NexioText(mode.label, style = NexioTheme.textStyles.footnote2, color = Color.White)
                                    }
                                }
                            }
                        }

                        // 湖畔星灵模式
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = "湖畔星灵",
                                style = NexioTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.58f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StarCompanionMode.entries.forEach { mode ->
                                    val shortLabel = when (mode) {
                                        StarCompanionMode.SINGLE -> "单只"
                                        StarCompanionMode.PARADE -> "五灵"
                                        StarCompanionMode.HIDDEN -> "隐藏"
                                    }
                                    GlazeDarkGlassPill(
                                        onClick = {
                                            companionMode = mode
                                            companionGreeting = when (mode) {
                                                StarCompanionMode.SINGLE -> "${activeCompanion.name}已在湖畔自由漫步，轻触互动或长按拎起"
                                                StarCompanionMode.PARADE -> "五灵同游！5 只星灵已来到星空湖畔"
                                                StarCompanionMode.HIDDEN -> "已暂时隐藏湖畔星灵"
                                            }
                                        },
                                        backdrop = null,
                                        selected = companionMode == mode,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 6.dp),
                                    ) {
                                        NexioText(shortLabel, style = NexioTheme.textStyles.footnote2, color = Color.White)
                                    }
                                }
                            }
                        }

                        // 常用工具一行排布
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = "工具",
                                style = NexioTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.58f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlazeDarkGlassPill(
                                    onClick = {
                                        if (capturing) return@GlazeDarkGlassPill
                                        showQuickControlSheet = false
                                        capturing = true
                                        controller.captureFrame { bmp ->
                                            scope.launch(Dispatchers.IO) {
                                                val savedUri = if (bmp != null) {
                                                    val caption = if (planetMode) {
                                                        "${activePlanet.nameZh} · ${activePlanet.nameLatin}"
                                                    } else {
                                                        "$currentConstName · $totalStars 颗星"
                                                    }
                                                    val wm = StarryPhotoExporter.drawWatermarkCopy(bmp, caption)
                                                    val uri = StarryPhotoExporter.saveToGallery(context, wm)
                                                    wm.recycle()
                                                    bmp.recycle()
                                                    uri
                                                } else null
                                                withContext(Dispatchers.Main) {
                                                    capturing = false
                                                    Toast.makeText(
                                                        context,
                                                        if (savedUri != null) "已保存高清星空至相册 Glaze 目录" else "截图保存失败，请重试",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    backdrop = null,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                ) {
                                    NexioText(
                                        if (capturing) "保存中" else "拍星空",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                                GlazeDarkGlassPill(
                                    onClick = {
                                        showQuickControlSheet = false
                                        controller.captureFrame { bmp ->
                                            if (bmp == null) {
                                                Toast.makeText(context, "当前帧尚未就绪", Toast.LENGTH_SHORT).show()
                                                return@captureFrame
                                            }
                                            val caption = if (planetMode) {
                                                "${activePlanet.nameZh} · ${activePlanet.nameLatin}"
                                            } else {
                                                "$currentConstName · 已点亮 $totalStars 颗星"
                                            }
                                            val wm = StarryPhotoExporter.drawWatermarkCopy(bmp, caption)
                                            StarryPhotoExporter.shareBitmap(context, wm)
                                            bmp.recycle()
                                        }
                                    },
                                    backdrop = null,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                ) {
                                    NexioText("分享", style = NexioTheme.textStyles.footnote2, color = Color.White)
                                }
                                GlazeDarkGlassPill(
                                    onClick = {
                                        showQuickControlSheet = false
                                        StarryWallpaperService.openLiveWallpaperChooser(context)
                                    },
                                    backdrop = null,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                ) {
                                    NexioText("壁纸", style = NexioTheme.textStyles.footnote2, color = Color.White)
                                }
                                GlazeDarkGlassPill(
                                    onClick = {
                                        if (syncRealLocation) {
                                            onSyncRealLocationChange(false)
                                        } else if (AstronomyCalculator.hasCoarseLocationPermission(context)) {
                                            onSyncRealLocationChange(true)
                                        } else {
                                            showQuickControlSheet = false
                                            showLocationDialog = true
                                        }
                                    },
                                    backdrop = null,
                                    selected = syncRealLocation,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                ) {
                                    NexioText(
                                        if (syncRealLocation) "定位开" else "定位",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                // 底部悬浮栏：行星切换器 + 图鉴/档案展开入口
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = bottomPadding + 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (planetMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = startPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SolarPlanetCatalog.PLANETS.forEach { planet ->
                                val selected = planet.id == activePlanetId
                                GlazeDarkGlassPill(
                                    onClick = {
                                        activePlanetId = planet.id
                                        controller.switchPlanet(planet.id, triggerArrival = true)
                                        StarChimeSynth.playPlanetArrival(planet.id)
                                    },
                                    backdrop = null,
                                    selected = selected,
                                    accentTint = Color(planet.atmosphereColorArgb),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .continuousBackground(Color(planet.baseColorArgb), 999.dp),
                                    )
                                    NexioText(
                                        text = planet.nameZh,
                                        style = NexioTheme.textStyles.footnote1,
                                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                        color = Color.White.copy(alpha = if (selected) 1f else 0.82f),
                                    )
                                }
                            }
                        }
                    }

                    // 湖畔陪伴星灵互动浮标
                    if (showCompanionOnStar && !planetMode) {
                        Column(
                            modifier = Modifier.padding(start = startPadding, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            AnimatedVisibility(visible = companionGreeting != null, enter = fadeIn(), exit = fadeOut()) {
                                Box(
                                    modifier = Modifier
                                        .continuousClip(16.dp)
                                        .continuousBackground(Color(0xB80E1B3A), 16.dp)
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    NexioText(
                                        text = companionGreeting.orEmpty(),
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White.copy(alpha = 0.94f),
                                    )
                                }
                            }
                            GlazeDarkGlassPill(
                                onClick = {
                                    onOpenCompanionPicker()
                                },
                                backdrop = null,
                                contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .continuousClip(999.dp)
                                        .continuousBackground(
                                            Color(activeCompanion.primaryArgb).copy(alpha = 0.24f),
                                            999.dp,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val avatarImg = activeCompanionAvatar
                                    if (avatarImg != null) {
                                        Image(
                                            bitmap = avatarImg,
                                            contentDescription = activeCompanion.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(1.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .continuousBackground(Color(activeCompanion.primaryArgb), 999.dp),
                                        )
                                    }
                                }
                                NexioText(
                                    text = activeCompanion.name,
                                    style = NexioTheme.textStyles.footnote2,
                                    color = Color.White.copy(alpha = 0.94f),
                                )
                            }
                        }
                    }

                    // 底部快捷胶囊条
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = startPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlazeDarkGlassPill(
                            onClick = { showDrawer = true },
                            backdrop = null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            NexioText(
                                text = "星光图鉴 · 宝石 ${ownedGems.size}/5 · 徽章 ${milestoneState.unlockedBadges.size}/7",
                                style = NexioTheme.textStyles.footnote1,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                            )
                        }
                        StarFloatingPill(label = "宝石", backdrop = null, onClick = { onOpenGemShowcase(null) })
                        StarFloatingPill(label = "徽章", backdrop = null, onClick = onOpenBadgeShowcase)
                    }
                }
            }
        }

        // 4. 可展开的底部「星光图鉴与画质」玻璃面板
        AnimatedVisibility(
            visible = showDrawer && !hideChrome,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .continuousClip(28.dp)
                    .continuousBackground(
                        color = scheme.surface.copy(alpha = 0.96f),
                        cornerRadius = 28.dp,
                    )
                    .padding(top = 12.dp, bottom = bottomPadding),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "星光图鉴与渲染设置",
                            style = NexioTheme.textStyles.title3,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        FlatTextButton(text = "收起", onClick = { showDrawer = false })
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 渲染画质档位
                        item(key = "star_quality") {
                            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NexioText(
                                        text = "实时渲染画质",
                                        style = NexioTheme.textStyles.body1,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StarQualityLevel.entries.forEach { lv ->
                                            GlazeChoiceChip(
                                                label = lv.label,
                                                selected = qualityLevel == lv,
                                                onClick = { onQualityChange(lv) },
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = qualityLevel.summary,
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }

                        // 档案与 M4 3D 展厅快捷入口
                        item(key = "star_archives_row") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenArchive()
                                        },
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("88 星座档案", color = scheme.onPrimary)
                                    }
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenPlanetArchive()
                                        },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("八大行星档案", color = scheme.onSurface)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenGemShowcase(null)
                                        },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("宝石展台", color = scheme.onSurface)
                                    }
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenBadgeShowcase()
                                        },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("3D 徽章", color = scheme.onSurface)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenCompanionPicker()
                                        },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("陪伴星灵", color = scheme.onSurface)
                                    }
                                    Button(
                                        onClick = {
                                            showDrawer = false
                                            onOpenExpansionPacks()
                                        },
                                        colors = ButtonDefaults.buttonColors(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        NexioText("扩展资源包", color = scheme.onSurface)
                                    }
                                }
                            }
                        }

                        // 5 颗稀有宝石星
                        item(key = "star_gems") {
                            Column {
                                SmallTitle("稀有宝石星（${ownedGems.size}/5）")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.defaultColors(color = scheme.surfaceContainer),
                                    insideMargin = PaddingValues(14.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RareGemType.entries.forEach { gem ->
                                            val unlocked = gem in ownedGems
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .continuousBackground(
                                                        color = if (unlocked) Color(gem.colorArgb).copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
                                                        cornerRadius = 14.dp,
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .continuousBackground(
                                                                color = if (unlocked) Color(gem.colorArgb) else scheme.onSurfaceVariantSummary.copy(alpha = 0.28f),
                                                                cornerRadius = 999.dp,
                                                            ),
                                                    )
                                                    Column {
                                                        NexioText(
                                                            text = if (unlocked) "${gem.title} · ${gem.starName}" else "${gem.title}（未点亮）",
                                                            style = NexioTheme.textStyles.body2,
                                                            fontWeight = FontWeight.Medium,
                                                            color = scheme.onSurface,
                                                        )
                                                        NexioText(
                                                            text = if (unlocked) "点击查看天文故事" else "收获星星有 12% 概率遇见",
                                                            style = NexioTheme.textStyles.footnote2,
                                                            color = scheme.onSurfaceVariantSummary,
                                                        )
                                                    }
                                                }
                                                FlatTextButton(
                                                    text = if (unlocked) "3D 展台" else "预览",
                                                    onClick = {
                                                        showDrawer = false
                                                        onOpenGemShowcase(gem)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 7 枚里程碑徽章
                        item(key = "star_badges") {
                            Column {
                                SmallTitle("里程碑徽章（${milestoneState.unlockedBadges.size}/7）")
                                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BadgeMilestone.entries.forEach { badge ->
                                            val unlocked = badge in milestoneState.unlockedBadges
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .continuousBackground(
                                                                color = if (unlocked) Color(badge.primaryColorArgb) else scheme.onSurfaceVariantSummary.copy(alpha = 0.22f),
                                                                cornerRadius = 999.dp,
                                                            ),
                                                    )
                                                    Column {
                                                        NexioText(
                                                            text = "${badge.title} · 连续 ${badge.requiredDays} 天",
                                                            style = NexioTheme.textStyles.body2,
                                                            color = if (unlocked) scheme.onSurface else scheme.onSurfaceVariantSummary,
                                                        )
                                                        NexioText(
                                                            text = badge.subtitle,
                                                            style = NexioTheme.textStyles.footnote2,
                                                            color = scheme.onSurfaceVariantSummary,
                                                        )
                                                    }
                                                }
                                                NexioText(
                                                    text = if (unlocked) "已解锁" else "未达成",
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = if (unlocked) scheme.primary else scheme.onSurfaceVariantSummary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 最近点亮记录
                        item(key = "star_recent_header") {
                            SmallTitle("最近点亮的星星")
                        }
                        if (starRecords.isEmpty()) {
                            item(key = "star_recent_empty") {
                                GlazeEmptyCard(
                                    icon = NexioIcons.Tasks,
                                    title = "星空正在等待你的第一颗星",
                                    subtitle = "完成专注、待办打卡或在盾牌页克制退出，都会点亮属于你的星位。",
                                    actionText = "浏览 88 星座",
                                    onAction = onOpenArchive,
                                )
                            }
                        } else {
                            items(starRecords.take(15), key = { it.id }) { rec ->
                                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = "No.${rec.ordinal} · ${rec.sourceLabel}",
                                                style = NexioTheme.textStyles.body2,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            NexioText(
                                                text = "${rec.constellationName} · ${rec.sourceType.label} · ${rec.businessDate}",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        rec.rareGemType?.let { gem ->
                                            Spacer(Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .continuousBackground(
                                                        color = Color(gem.colorArgb).copy(alpha = 0.16f),
                                                        cornerRadius = 999.dp,
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                NexioText(
                                                    text = gem.title,
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = Color(gem.colorArgb),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 稀有宝石天文故事弹窗
        selectedGem?.let { gem ->
            OverlayDialog(
                show = true,
                title = "${gem.title} · ${gem.starName}",
                summary = gem.story,
                onDismissRequest = { selectedGem = null },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                FlatTextButton(
                    text = "收下这段星光",
                    onClick = { selectedGem = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 本地粗略定位隐私告知弹窗（遵循渐进按需授权原则）
        if (showLocationDialog) {
            OverlayDialog(
                show = true,
                title = "同步当地真实日月星相？",
                summary = "仅在设备本地读取一次粗略位置（城市级），用于离线计算你所在地的太阳高度角、暮光渐变与月升方位，绝不上传任何位置信息。不授权将默认使用北京天象。",
                onDismissRequest = { showLocationDialog = false },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showLocationDialog = false },
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText("暂不授权", color = scheme.onSurface)
                    }
                    Button(
                        onClick = {
                            showLocationDialog = false
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText("允许本地计算", color = scheme.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StarFloatingPill(
    label: String,
    backdrop: GlassBackdrop?,
    onClick: () -> Unit,
) {
    GlazeDarkGlassPill(
        onClick = onClick,
        backdrop = backdrop,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
        )
    }
}
