package com.snuff.glaze.ui.star

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.BadgeMilestone
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.astronomy.SkyTimeMode
import com.snuff.glaze.star.astronomy.SolarPlanetCatalog
import com.snuff.glaze.star.audio.StarChimeSynth
import com.snuff.glaze.star.companion.CompanionCatalog
import com.snuff.glaze.star.engine.StarCompanionMode
import com.snuff.glaze.star.engine.StarryGlSurface
import com.snuff.glaze.star.engine.rememberStarrySceneController
import com.snuff.glaze.star.wallpaper.StarryPhotoExporter
import com.snuff.glaze.star.wallpaper.StarryWallpaperService
import com.snuff.glaze.ui.components.GlazeEmptyCard
import com.snuff.glaze.ui.todo.ResponsiveSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「星空」主 Tab（全屏实时 OpenGL ES 3.0 星空与八大行星舞台）。
 * - 已归位 `HorizontalPager` 内部，随底栏与顶栏 100% 像素级同步平移；
 * - 全部按钮、控制台与图鉴弹层均使用 NexioUI + SoftGlass 官方组件构建；
 * - 当 `isSceneActive == false` 时渲染线程立即暂停至 0 FPS。
 */
@Composable
fun StarMainTab(
    starRecords: List<StarCollectionRecord>,
    milestoneState: StarMilestoneState,
    qualityLevel: StarQualityLevel,
    syncRealLocation: Boolean,
    activeCompanionId: String = "cat",
    showCompanionOnStar: Boolean = true,
    hideChrome: Boolean = false,
    showControlSheet: Boolean = false,
    onDismissControlSheet: () -> Unit = {},
    isSceneActive: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    listState: LazyListState,
    scrollBehavior: SharedScrollBehavior,
    pageBackdrop: GlassBackdrop,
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
    val activeCompanion = remember(activeCompanionId) { CompanionCatalog.byId(activeCompanionId) }

    LaunchedEffect(hideChrome) {
        if (hideChrome) {
            showDrawer = false
            if (showControlSheet) onDismissControlSheet()
        }
    }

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

    // 根容器提供深空夜色渐变衬底：保证滑页首帧无缝过渡且为 pageBackdrop 提供深空玻璃采样色
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1026), Color(0xFF0D1433), Color(0xFF14183E)),
                ),
            ),
    ) {
        // 1. 底层全屏实时 OpenGL ES 3.0 星空渲染表面
        StarryGlSurface(
            modifier = Modifier.fillMaxSize(),
            controller = controller,
            isActive = isSceneActive,
            isVisibleOnScreen = true,
            interactive = !showControlSheet && !showDrawer && !showLocationDialog && selectedGem == null,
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

        // 顶部柔和暗渐变保障白色文字可读性（不阻挡触摸）
        if (!hideChrome) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topPadding + 78.dp)
                    .align(Alignment.TopCenter),
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x88030816), Color.Transparent),
                    ),
                )
            }
        }

        // 2. 极简画布悬浮层（统一包裹在深色 NexioTheme 上下文中，全部使用官方组件库）
        AnimatedVisibility(
            visible = !hideChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            NexioTheme(
                isDark = true,
                colorScheme = NexioDarkColorScheme.copy(primary = scheme.primary),
            ) {
                val darkScheme = NexioTheme.colorScheme
                Box(modifier = Modifier.fillMaxSize()) {
                    // 左上轻量两行状态副标（点击聚焦当前星座）
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = topPadding + 4.dp, start = startPadding, end = endPadding)
                            .clickable {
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

                    // 底部悬浮栏：星灵问候气泡 + 行星切换器 + 官方液态玻璃快捷按钮
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = bottomPadding + 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // 星灵轻触问候气泡（官方 Card）
                        AnimatedVisibility(
                            visible = companionGreeting != null && !planetMode,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.padding(horizontal = startPadding),
                        ) {
                            Card(
                                colors = CardDefaults.defaultColors(
                                    color = darkScheme.surfaceContainer.copy(alpha = 0.88f),
                                ),
                                cornerRadius = 16.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                NexioText(
                                    text = companionGreeting.orEmpty(),
                                    style = NexioTheme.textStyles.footnote2,
                                    color = Color.White.copy(alpha = 0.94f),
                                )
                            }
                        }

                        // 行星模式下横向行星切换条（官方 Button）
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
                                    Button(
                                        onClick = {
                                            activePlanetId = planet.id
                                            controller.switchPlanet(planet.id, triggerArrival = true)
                                            StarChimeSynth.playPlanetArrival(planet.id)
                                        },
                                        cornerRadius = 999.dp,
                                        minHeight = 36.dp,
                                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                        colors = if (selected) {
                                            ButtonDefaults.buttonColors(
                                                color = Color(planet.atmosphereColorArgb).copy(alpha = 0.42f),
                                                contentColor = Color.White,
                                            )
                                        } else {
                                            ButtonDefaults.buttonColors(
                                                color = Color(0xCC111936),
                                                contentColor = Color.White.copy(alpha = 0.85f),
                                            )
                                        },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                                color = Color.White.copy(alpha = if (selected) 1f else 0.85f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 底部 3 枚官方轻量胶囊 Button（零 AGSL 模糊开销，单行自适应绝不折行）
                        val pillColors = ButtonDefaults.buttonColors(
                            color = Color(0xCC121A34),
                            contentColor = Color.White.copy(alpha = 0.94f),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = startPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { showDrawer = true },
                                cornerRadius = 999.dp,
                                minHeight = 40.dp,
                                colors = pillColors,
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                NexioText(
                                    text = "星光图鉴 · ${ownedGems.size}/5 宝石 · ${milestoneState.unlockedBadges.size}/7 徽章",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Button(
                                onClick = { onOpenGemShowcase(null) },
                                cornerRadius = 999.dp,
                                minHeight = 40.dp,
                                colors = pillColors,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                NexioText(
                                    text = "宝石",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Button(
                                onClick = onOpenBadgeShowcase,
                                cornerRadius = 999.dp,
                                minHeight = 40.dp,
                                colors = pillColors,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                NexioText(
                                    text = "徽章",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. 官方响应式「星海控制台」底部弹层（BlurBottomSheet / BlurBottomSheetTablet）
        ResponsiveSheet(
            show = showControlSheet && !hideChrome,
            title = "星海控制台",
            pageBackdrop = dialogBackdrop,
            onDismiss = onDismissControlSheet,
        ) { tablet ->
            // 使用零环路纯色 CanvasBackdrop：彻底规避 BlurBottomSheet 内部 sheetContentBackdrop 自采样导致栈溢出
            val sheetSurfaceColor = scheme.surfaceContainer
            val sheetSegmentBackdrop = rememberCanvasBackdrop {
                drawRect(sheetSurfaceColor)
            }
            val companionModes = StarCompanionMode.entries
            val skyModes = SkyTimeMode.entries
            val qualityLevels = StarQualityLevel.entries

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 标题栏浮在正文上：顶部必须让位，彻底避免首项被标题栏遮挡
                Spacer(Modifier.height(if (tablet) 64.dp else 66.dp))

                // 视图模式
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallTitle("视图模式")
                    SegmentedControl(
                        options = listOf("星空漫游", "八大行星"),
                        selectedIndex = if (planetMode) 1 else 0,
                        onSelect = { idx ->
                            if (idx == 0) {
                                planetMode = false
                                controller.exitPlanetMode()
                            } else {
                                planetMode = true
                                controller.switchPlanet(activePlanetId, triggerArrival = true)
                                StarChimeSynth.playPlanetArrival(activePlanetId)
                            }
                        },
                        backdrop = sheetSegmentBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 天时氛围
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallTitle("天时氛围")
                    SegmentedControl(
                        options = skyModes.map { it.label },
                        selectedIndex = skyModes.indexOf(skyTimeMode).coerceAtLeast(0),
                        onSelect = { idx -> skyModes.getOrNull(idx)?.let { skyTimeMode = it } },
                        backdrop = sheetSegmentBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 湖畔星灵
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallTitle("湖畔星灵")
                    SegmentedControl(
                        options = listOf("单只陪伴", "五灵同游", "暂时隐藏"),
                        selectedIndex = companionModes.indexOf(companionMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            companionModes.getOrNull(idx)?.let { mode ->
                                companionMode = mode
                                companionGreeting = when (mode) {
                                    StarCompanionMode.SINGLE -> "${activeCompanion.name}已在湖畔自由漫步，轻触互动或长按拎起"
                                    StarCompanionMode.PARADE -> "五灵同游！5 只星灵已来到星空湖畔"
                                    StarCompanionMode.HIDDEN -> "已暂时隐藏湖畔星灵"
                                }
                            }
                        },
                        backdrop = sheetSegmentBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = "切换陪伴星灵",
                            summary = "当前：${activeCompanion.name} · 轻触互动、长按可拎起",
                            onClick = {
                                onDismissControlSheet()
                                onOpenCompanionPicker()
                            },
                        )
                    }
                }

                // 天象与画质
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallTitle("天象与画质")
                    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            checked = syncRealLocation,
                            onCheckedChange = { checked ->
                                if (!checked) {
                                    onSyncRealLocationChange(false)
                                } else if (AstronomyCalculator.hasCoarseLocationPermission(context)) {
                                    onSyncRealLocationChange(true)
                                } else {
                                    onDismissControlSheet()
                                    showLocationDialog = true
                                }
                            },
                            title = "同步本地真实日月",
                            summary = if (syncRealLocation) {
                                "已使用本地粗略定位实时计算日月方位"
                            } else {
                                "当前使用默认北京天象（不上传定位）"
                            },
                        )
                    }
                    SegmentedControl(
                        options = qualityLevels.map { it.label },
                        selectedIndex = qualityLevels.indexOf(qualityLevel).coerceAtLeast(0),
                        onSelect = { idx -> qualityLevels.getOrNull(idx)?.let(onQualityChange) },
                        backdrop = sheetSegmentBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    NexioText(
                        text = qualityLevel.summary,
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                // 星空工具
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallTitle("星空工具")
                    Button(
                        onClick = {
                            if (capturing) return@Button
                            onDismissControlSheet()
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
                        enabled = !capturing,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NexioText(
                            text = if (capturing) "正在保存高清星空…" else "拍摄高清星空（保存至相册）",
                            color = scheme.onPrimary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                onDismissControlSheet()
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
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText("分享星空图", color = scheme.onSurface)
                        }
                        Button(
                            onClick = {
                                onDismissControlSheet()
                                StarryWallpaperService.openLiveWallpaperChooser(context)
                            },
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText("设为动态壁纸", color = scheme.onSurface)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        // 4. 官方响应式「星光图鉴」底部弹层
        ResponsiveSheet(
            show = showDrawer && !hideChrome,
            title = "星光图鉴",
            pageBackdrop = dialogBackdrop,
            onDismiss = { showDrawer = false },
        ) { tablet ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = if (tablet) 64.dp else 66.dp,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 档案与 3D 展厅快捷入口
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
                            onAction = {
                                showDrawer = false
                                onOpenArchive()
                            },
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

                item(key = "star_drawer_bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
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
