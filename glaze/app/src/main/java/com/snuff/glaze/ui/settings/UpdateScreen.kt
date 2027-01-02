package com.snuff.glaze.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.dropdown.MorphDropdownMenu
import com.haooz.nexioui.dropdown.MorphDropdownMenuItem
import com.haooz.nexioui.dropdown.MorphDropdownShadowPadding
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.interaction.ProvideGlassPressLight
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.backdrop.shadow.glassShadow
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.CustomizeFill
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.melt.glassTransform
import com.haooz.softglass.melt.rememberGlassMeltBinding
import com.haooz.softglass.shape.ContinuousCapsule
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.ui.components.GlazeMarkdownText
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.RegisterSubPageDialogBackdrop
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.update.AppUpdater
import com.snuff.glaze.update.UpdateChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private enum class UpdatePhase {
    IDLE,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

private data class HistoryRelease(
    val versionTag: String,
    val buildLabel: String,
    val items: List<String>,
)

private val CURRENT_VERSION_ITEMS = listOf(
    "升级 更新按钮内流光进度填充，下载时主色蓝由白到蓝流动覆盖并双层反色显示进度",
    "升级 专注计时页接入双层硬件快照 MorphTransition 原位形变，两阶段源排除消除重影，满帧丝滑",
    "新增 启动时自动静默检查更新，发现新版本主动弹窗提醒，无更新或离线保持静默",
    "优化 外观与材质页深浅色双预览大按钮，等外廓严格对齐下方卡片并丝滑内缩浮出主色环",
)

private val HISTORY_RELEASES = listOf(
    HistoryRelease(
        versionTag = "re-0.4.1",
        buildLabel = "Build 57 · 正式版",
        items = listOf(
            "主界面顶栏随切页像素级同步平移，禁用主页手势左右滑避免冲突",
            "外观与材质页按 HyperOS 风格重排，材质风格改用极简原位玻璃下拉",
            "精修底部悬浮导航栏与手势线上下等距，更新页重做并支持展开历史记录",
        ),
    ),
    HistoryRelease(
        versionTag = "re-0.4.0",
        buildLabel = "Build 55 · 正式版",
        items = listOf(
            "新增「今天 / 聚焦」视图与平板宽屏双栏适配，升级数据库结构并兼容旧备份",
            "账号与云同步精简为零配置双渠道，账户页升级为非对称宫格排版",
            "重绘扁平极简新图标、重做 OOBE 引导页，精简外观全局极光开关",
        ),
    ),
    HistoryRelease(
        versionTag = "re-0.3.0",
        buildLabel = "Build 50 · 正式版",
        items = listOf(
            "新增待办子步骤、轻量彩色标签与可定制快捷滑动手势",
            "新增四维度界面自定义与零闪烁拖拽排序，支持多端偏好分层云同步",
            "完成全特效流畅度与系统级省电优化，整理数据备份与导出页面",
        ),
    ),
    HistoryRelease(
        versionTag = "re-0.2.0",
        buildLabel = "Build 45 · 正式版",
        items = listOf(
            "上线 GitHub / Gitee 双渠道云同步与更新检测，统一按 versionCode 比对",
            "新增桌面小组件与 Xiaomi HyperOS 适配，补齐统计与复盘增强",
            "完成全 4 个主 Tab 平板宽屏双栏适配与无损性能优化",
        ),
    ),
    HistoryRelease(
        versionTag = "re-0.1.0",
        buildLabel = "Build 37 · 正式版",
        items = listOf(
            "上线 SoftGlass 玻璃时钟、专注计时工坊与基础待办 / 时间轴 / 统计闭环",
            "统一 beta-0.xx / re-0.x.x 版本号规范，支持更新日志 Markdown 渲染",
        ),
    ),
)

private val UPDATE_NOTICES = listOf(
    "应用覆盖更新不会删除任何本地待办、专注记录与偏好设置，但建议更新前先做好云同步或本地备份",
    "应用内下载的新版本安装包在完成安装后会自动清理缓存，不会长期占用您的存储空间",
    "支持 Gitee 与 GitHub 双渠道检测更新，若当前网络较慢可点击右上角菜单一键切换更新线路",
)

private fun extractDisplayMajorMinor(versionName: String): String {
    val clean = versionName.removePrefix("re-").removePrefix("beta-").removePrefix("v").trim()
    return clean.ifBlank { versionName }
}

/** 独立「更新」页：对标 HyperOS 极简居中版本头、更新日志（可展开历史版本）、注意事项与底部渐变主操作区。 */
@Composable
fun UpdateScreen(
    useDynamicBg: Boolean,
    onBack: () -> Unit,
    updateChannel: UpdateChannel = UpdateChannel.GITEE,
    giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
    onUpdateChannelChange: (UpdateChannel, String) -> Unit = { _, _ -> },
    preloadedRelease: AppUpdater.ReleaseInfo? = null,
    autoStartDownload: Boolean = false,
    onConsumeAutoStartDownload: () -> Unit = {},
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val embedded = LocalEmbeddedInSplitPane.current
    val context = LocalContext.current
    val snackbar = LocalGlazeSnackbar.current
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    RegisterSubPageDialogBackdrop(pageBackdrop)
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val topBarMaterial = rememberTopBarMaterialState(scrollBehavior)
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarTopPx = with(density) { statusBarTop.toPx() }
    val shadowPadPx = with(density) { MorphDropdownShadowPadding.toPx() }
    val fallbackOffsetX = with(density) { (MorphDropdownShadowPadding - 16.dp).toPx() }
    val fallbackOffsetY = with(density) {
        statusBarTopPx + (CollapsibleTopAppBarDefaults.CollapsedHeight - 42.dp).toPx() / 2f - shadowPadPx
    }

    val showScrolledTitle by remember(density) {
        val thresholdPx = with(density) { 110.dp.toPx() }
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > thresholdPx
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var rootTopLeft by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var moreSlotTopRight by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    var showChannelDialog by remember { mutableStateOf(false) }
    var editingChannel by remember(updateChannel) { mutableStateOf(updateChannel) }
    var editingGiteeRepo by remember(giteeReleaseRepo) { mutableStateOf(giteeReleaseRepo) }
    var showHistory by remember { mutableStateOf(false) }

    var checkingUpdate by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var updatePhase by remember(preloadedRelease) {
        mutableStateOf(
            if (preloadedRelease?.hasNewVersion == true) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
        )
    }
    var latestRelease by remember(preloadedRelease) {
        mutableStateOf(preloadedRelease?.takeIf { it.hasNewVersion })
    }
    var updateErrorText by remember { mutableStateOf("") }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember(preloadedRelease) { mutableLongStateOf(preloadedRelease?.apkSizeBytes ?: 0L) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var needInstallPermissionHint by remember { mutableStateOf(false) }

    fun triggerCheckUpdate(channel: UpdateChannel, repo: String = giteeReleaseRepo) {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            runCatching { AppUpdater.fetchLatestRelease(channel, repo) }
                .onSuccess { rel ->
                    latestRelease = rel
                    downloadedApkFile = null
                    downloadProgress = 0f
                    downloadedBytes = 0L
                    totalBytes = rel.apkSizeBytes
                    needInstallPermissionHint = false
                    updateErrorText = ""
                    if (rel.hasNewVersion) {
                        updatePhase = UpdatePhase.AVAILABLE
                        snackbar?.show("发现新版本 ${rel.tagName}")
                    } else {
                        updatePhase = UpdatePhase.UP_TO_DATE
                        snackbar?.show("当前已是最新版本")
                    }
                }
                .onFailure { err ->
                    latestRelease = null
                    val other = if (channel == UpdateChannel.GITHUB) UpdateChannel.GITEE else UpdateChannel.GITHUB
                    updateErrorText = "无法连接到 ${channel.label} 发包处（${err.javaClass.simpleName}），可一键切换至 ${other.label} 渠道重试。"
                    updatePhase = UpdatePhase.ERROR
                    showErrorDialog = true
                }
            checkingUpdate = false
        }
    }

    fun startInAppDownload(rel: AppUpdater.ReleaseInfo?) {
        val apkUrl = rel?.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            uriHandler.openUri(rel?.releasePageUrl ?: AppUpdater.releasesPageUrl(updateChannel, giteeReleaseRepo))
            return
        }
        updatePhase = UpdatePhase.DOWNLOADING
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = rel.apkSizeBytes
        downloadJob = scope.launch {
            try {
                val file = AppUpdater.downloadApk(
                    context = context,
                    downloadUrl = apkUrl,
                    expectedSize = rel.apkSizeBytes,
                ) { p, dl, tot ->
                    downloadProgress = p
                    downloadedBytes = dl
                    if (tot > 0L) totalBytes = tot
                }
                downloadedApkFile = file
                updatePhase = UpdatePhase.READY_TO_INSTALL
                val launched = AppUpdater.installApkOrRequestPermission(context, file)
                needInstallPermissionHint = !launched
            } catch (_: CancellationException) {
                updatePhase = UpdatePhase.AVAILABLE
            } catch (err: Exception) {
                val other = if (updateChannel == UpdateChannel.GITHUB) UpdateChannel.GITEE else UpdateChannel.GITHUB
                updateErrorText = "应用内下载失败（${err.javaClass.simpleName}），可一键切换至 ${other.label} 渠道重试或改用浏览器下载。"
                updatePhase = UpdatePhase.ERROR
                showErrorDialog = true
            }
        }
    }

    LaunchedEffect(preloadedRelease, autoStartDownload) {
        if (autoStartDownload && preloadedRelease != null && preloadedRelease.hasNewVersion) {
            onConsumeAutoStartDownload()
            if (updatePhase != UpdatePhase.DOWNLOADING && updatePhase != UpdatePhase.READY_TO_INSTALL) {
                startInAppDownload(preloadedRelease)
            }
        }
    }

    val pageRecordKey = remember(
        isDark,
        useDynamicBg,
        auroraVersion,
        updateChannel,
        checkingUpdate,
        updatePhase,
        showHistory,
        downloadProgress,
        settleTick,
    ) {
        listOf(
            isDark,
            useDynamicBg,
            auroraVersion,
            updateChannel,
            checkingUpdate,
            updatePhase,
            showHistory,
            (downloadProgress * 100).toInt(),
            settleTick,
        )
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val displayMajor = remember { extractDisplayMajorMinor(BuildConfig.VERSION_NAME) }
    val historyChevronRotation by animateFloatAsState(
        targetValue = if (showHistory) -90f else 90f,
        animationSpec = folmeSpring(damping = 1.0f, response = 0.28f),
        label = "HistoryChevronRotation",
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootTopLeft = coords.positionInRoot()
                    rootWidthPx = coords.size.width.toFloat()
                },
        ) {
            // 整页内容采样层（底色置于 layerBackdrop 内部，兄弟浮层按钮绝不放入其中）
            Box(
                modifier = Modifier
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
                    effectBackground = useDynamicBg,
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
                        top = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp,
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 120.dp + navBarBottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 1. 居中双色品牌主标题 + 柔和版本号副标
                    item(key = "update_brand_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp, bottom = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = scheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    ) {
                                        append("Glaze ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = scheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    ) {
                                        append(displayMajor)
                                    }
                                },
                                fontSize = 38.sp,
                                lineHeight = 44.sp,
                                letterSpacing = (-0.6).sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            NexioText(
                                text = "${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE} · ${updateChannel.label}",
                                style = NexioTheme.textStyles.body2.copy(
                                    fontSize = 14.5.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = scheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                            if (updatePhase == UpdatePhase.AVAILABLE || updatePhase == UpdatePhase.READY_TO_INSTALL) {
                                val rel = latestRelease
                                if (rel != null) {
                                    Spacer(Modifier.height(10.dp))
                                    val sizeLabel = AppUpdater.formatBytes(rel.apkSizeBytes)
                                    GlazeTag(
                                        text = buildString {
                                            append("发现新版本 ")
                                            append(rel.tagName)
                                            if (sizeLabel.isNotBlank()) append(" · ").append(sizeLabel)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 2. 更新日志卡片（支持原地展开查阅历史版本更新记录）
                    item(key = "update_changelog_card") {
                        val rel = latestRelease
                        val showRemoteNew =
                            (updatePhase == UpdatePhase.AVAILABLE ||
                                updatePhase == UpdatePhase.DOWNLOADING ||
                                updatePhase == UpdatePhase.READY_TO_INSTALL) &&
                                rel != null &&
                                rel.notes.isNotBlank()
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cardContentSize(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 20.dp)
                                    .padding(bottom = 0.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NexioText(
                                        text = if (showRemoteNew) "新版本 ${rel.tagName}" else "本次更新",
                                        style = NexioTheme.textStyles.headline2.copy(
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = scheme.onSurface,
                                    )
                                    NexioText(
                                        text = if (showRemoteNew) {
                                            if (rel.versionCode != null) "Build ${rel.versionCode}" else rel.tagName
                                        } else {
                                            BuildConfig.VERSION_NAME
                                        },
                                        style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                if (showRemoteNew) {
                                    GlazeMarkdownText(
                                        markdown = rel.notes,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 320.dp)
                                            .verticalScroll(rememberScrollState()),
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CURRENT_VERSION_ITEMS.forEach { line ->
                                            NexioText(
                                                text = line,
                                                style = NexioTheme.textStyles.body2.copy(
                                                    fontSize = 14.5.sp,
                                                    lineHeight = 21.sp,
                                                ),
                                                color = scheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            // 淡色内部分隔线（严禁使用 Material3 HorizontalDivider）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .height(0.5.dp)
                                    .background(scheme.onSurface.copy(alpha = 0.08f)),
                            )

                            val historyInteraction = remember { MutableInteractionSource() }
                            val historySink = remember { SinkFeedback() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = historyInteraction,
                                        indication = historySink,
                                    ) { showHistory = !showHistory }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                NexioText(
                                    text = "历史版本记录",
                                    style = NexioTheme.textStyles.body2.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = scheme.onSurfaceSecondary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    NexioText(
                                        text = if (showHistory) "收起" else "${HISTORY_RELEASES.size} 个版本",
                                        style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                    Icon(
                                        imageVector = NexioIcons.ChevronForward,
                                        contentDescription = if (showHistory) "收起历史版本" else "展开历史版本",
                                        tint = scheme.onSurfaceVariantActions,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .graphicsLayer { rotationZ = historyChevronRotation },
                                    )
                                }
                            }

                            CardExpand(visible = showHistory) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    HISTORY_RELEASES.forEach { history ->
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                NexioText(
                                                    text = history.versionTag,
                                                    style = NexioTheme.textStyles.body2.copy(
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = scheme.onSurface,
                                                )
                                                NexioText(
                                                    text = history.buildLabel,
                                                    style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                                                    color = scheme.onSurfaceVariantActions,
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                history.items.forEach { bullet ->
                                                    NexioText(
                                                        text = "· $bullet",
                                                        style = NexioTheme.textStyles.footnote1.copy(
                                                            fontSize = 13.5.sp,
                                                            lineHeight = 20.sp,
                                                        ),
                                                        color = scheme.onSurfaceVariantSummary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. 注意事项卡片（1:1 对标参考图第二张白卡）
                    item(key = "update_notice_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(20.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                NexioText(
                                    text = "注意事项",
                                    style = NexioTheme.textStyles.headline2.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = scheme.onSurface,
                                )
                                UPDATE_NOTICES.forEach { notice ->
                                    NexioText(
                                        text = "· $notice",
                                        style = NexioTheme.textStyles.body2.copy(
                                            fontSize = 14.5.sp,
                                            lineHeight = 22.sp,
                                        ),
                                        color = scheme.onSurface,
                                    )
                                }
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
                title = "更新",
                largeTitle = "更新",
                showLargeTitle = false,
                showSmallTitle = showScrolledTitle,
                materialState = topBarMaterial,
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = if (embedded) null else { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
                endAction = { _, _ ->
                    // 占位槽：实际「更多」圆按钮由下方 MorphDropdownMenu 承接，实现原位液态变形张开
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                moreSlotTopRight = androidx.compose.ui.geometry.Offset(
                                    x = pos.x + coords.size.width - rootTopLeft.x,
                                    y = pos.y - rootTopLeft.y,
                                )
                            },
                    )
                },
            )

            if (showMoreMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { showMoreMenu = false }
                        },
                )
            }

            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                MorphDropdownMenu(
                    show = showMoreMenu,
                    backdrop = pageBackdrop,
                    triggerIcon = NexioIcons.More,
                    triggerContentDescription = "更多选项",
                    offsetPx = {
                        val slot = moreSlotTopRight
                        if (slot != null && rootWidthPx > 0f) {
                            androidx.compose.ui.geometry.Offset(
                                x = slot.x - (rootWidthPx - shadowPadPx),
                                y = slot.y - shadowPadPx,
                            )
                        } else {
                            androidx.compose.ui.geometry.Offset(x = fallbackOffsetX, y = fallbackOffsetY)
                        }
                    },
                    materialAlpha = topBarMaterial.alpha(),
                    onExpand = { showMoreMenu = true },
                    onDismiss = { showMoreMenu = false },
                ) {
                    MorphDropdownMenuItem(
                        text = "切换更新渠道",
                        summary = updateChannel.label,
                        onClick = {
                            showMoreMenu = false
                            editingChannel = updateChannel
                            editingGiteeRepo = giteeReleaseRepo
                            showChannelDialog = true
                        },
                    )
                    MorphDropdownMenuItem(
                        text = "前往发包页",
                        summary = updateChannel.label,
                        onClick = {
                            showMoreMenu = false
                            uriHandler.openUri(AppUpdater.releasesPageUrl(updateChannel, giteeReleaseRepo))
                        },
                    )
                }
            }

            // 底部渐变遮罩 + 单行液态玻璃主操作胶囊（下载时按钮内白→蓝流动覆盖进度）
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.32f to scheme.surface.copy(alpha = 0.92f),
                                1.0f to scheme.surface,
                            ),
                        ),
                    )
                    .padding(
                        start = 20.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 20.dp + innerPadding.calculateEndPadding(layoutDirection),
                        top = 24.dp,
                        bottom = navBarBottom.coerceAtLeast(12.dp) + 8.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (updatePhase == UpdatePhase.READY_TO_INSTALL && needInstallPermissionHint) {
                    NexioText(
                        text = "请在系统设置中允许 Glaze 安装应用，完成后再点击「立即安装」。",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                val isDownloading = updatePhase == UpdatePhase.DOWNLOADING
                val rel = latestRelease
                val progressPct = (downloadProgress * 100).toInt().coerceIn(0, 100)
                val progressSize = buildString {
                    val dlStr = AppUpdater.formatBytes(downloadedBytes)
                    val totStr = AppUpdater.formatBytes(totalBytes)
                    if (dlStr.isNotBlank() && totStr.isNotBlank()) {
                        append(dlStr).append(" / ").append(totStr)
                    }
                }
                val actionLabel = when (updatePhase) {
                    UpdatePhase.DOWNLOADING -> if (progressSize.isNotBlank()) {
                        "下载中 $progressPct% · $progressSize"
                    } else {
                        "下载中 $progressPct%"
                    }
                    UpdatePhase.READY_TO_INSTALL -> "立即安装"
                    UpdatePhase.AVAILABLE -> if (rel == null || rel.apkDownloadUrl.isNullOrBlank()) {
                        "前往发包页"
                    } else {
                        "立即更新 (${rel.tagName})"
                    }
                    else -> if (checkingUpdate) "正在检查更新…" else "检查更新"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlazeUpdateActionButton(
                        text = actionLabel,
                        backdrop = pageBackdrop,
                        isPrimaryFilled = updatePhase == UpdatePhase.AVAILABLE ||
                            updatePhase == UpdatePhase.READY_TO_INSTALL,
                        isChecking = checkingUpdate,
                        downloadProgress = if (isDownloading) downloadProgress.coerceIn(0.02f, 1f) else null,
                        enabled = !checkingUpdate && !isDownloading,
                        onClick = {
                            when (updatePhase) {
                                UpdatePhase.AVAILABLE -> startInAppDownload(rel)
                                UpdatePhase.READY_TO_INSTALL -> {
                                    val file = downloadedApkFile
                                    if (file != null && file.exists()) {
                                        val launched = AppUpdater.installApkOrRequestPermission(context, file)
                                        needInstallPermissionHint = !launched
                                    }
                                }
                                UpdatePhase.DOWNLOADING -> Unit
                                else -> triggerCheckUpdate(updateChannel, giteeReleaseRepo)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AnimatedVisibility(
                        visible = isDownloading,
                        enter = fadeIn(tween(180)) + expandHorizontally(folmeSpring(damping = 0.95f, response = 0.28f)),
                        exit = fadeOut(tween(140)) + shrinkHorizontally(folmeSpring(damping = 0.95f, response = 0.24f)),
                    ) {
                        IconButton(
                            onClick = {
                                downloadJob?.cancel()
                                downloadJob = null
                                updatePhase = UpdatePhase.AVAILABLE
                            },
                            backdrop = pageBackdrop,
                            icon = NexioIcons.Basic.Close,
                            contentDescription = "取消下载",
                            modifier = Modifier.size(52.dp),
                        )
                    }
                }
            }

            // 更新渠道切换弹窗
            OverlayDialog(
                show = showChannelDialog,
                title = "选择更新渠道",
                summary = "国内网络访问 GitHub 不稳定时，可切换至 Gitee 镜像仓库检查并下载更新。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showChannelDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UpdateChannel.entries.forEach { ch ->
                            val selected = editingChannel == ch
                            Button(
                                onClick = { editingChannel = ch },
                                cornerRadius = 14.dp,
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = if (selected) {
                                    ButtonDefaults.buttonColors(
                                        color = scheme.tertiaryContainer,
                                        contentColor = scheme.primary,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        color = scheme.surfaceContainerHigh,
                                        contentColor = scheme.onSurfaceSecondary,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                NexioText(
                                    text = ch.label,
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) scheme.primary else scheme.onSurfaceSecondary,
                                )
                            }
                        }
                    }
                    if (editingChannel == UpdateChannel.GITEE) {
                        TextField(
                            value = editingGiteeRepo,
                            onValueChange = { editingGiteeRepo = it },
                            label = "Gitee 发包仓库（owner/repo）",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { showChannelDialog = false },
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = "取消",
                                style = NexioTheme.textStyles.button,
                                color = scheme.onSecondaryVariant,
                            )
                        }
                        Button(
                            onClick = {
                                val cleaned = editingGiteeRepo.trim().trim('/').ifEmpty { AppUpdater.DEFAULT_GITEE_REPO }
                                onUpdateChannelChange(editingChannel, cleaned)
                                showChannelDialog = false
                                snackbar?.show("已切换更新渠道为 ${editingChannel.label}")
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = "保存",
                                style = NexioTheme.textStyles.button,
                                color = scheme.onPrimary,
                            )
                        }
                    }
                }
            }

            // 轻量网络错误重试弹窗
            OverlayDialog(
                show = showErrorDialog,
                title = "更新异常",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showErrorDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    NexioText(
                        text = updateErrorText,
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    val otherChannel = if (updateChannel == UpdateChannel.GITHUB) {
                        UpdateChannel.GITEE
                    } else {
                        UpdateChannel.GITHUB
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = {
                                showErrorDialog = false
                                onUpdateChannelChange(otherChannel, giteeReleaseRepo)
                                triggerCheckUpdate(otherChannel, giteeReleaseRepo)
                            },
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = "切到 ${otherChannel.label} 重试",
                                style = NexioTheme.textStyles.button,
                                color = scheme.onSecondaryVariant,
                            )
                        }
                        Button(
                            onClick = { showErrorDialog = false },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = "知道了",
                                style = NexioTheme.textStyles.button,
                                color = scheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val UPDATE_ACTION_GLASS_KEY = "GlazeUpdateActionButtonGlass"

/**
 * 更新页底部液态玻璃主操作胶囊（对标 Nexio 课程表 `NexioUpdateActionButton`）：
 * - 常态：白透轻盈玻璃胶囊（「检查更新」）；
 * - 检查中：循环横扫淡主色微光带；
 * - 可更新 / 就绪：主色蓝液态玻璃胶囊；
 * - 下载中：按钮内由白到蓝流动填充覆盖进度（含循环白色扫光带），并采用双层裁剪反色文字确保任意进度下高对比度。
 */
@Composable
private fun GlazeUpdateActionButton(
    text: String,
    backdrop: GlassBackdrop,
    isPrimaryFilled: Boolean,
    isChecking: Boolean,
    downloadProgress: Float?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val glassBlur = NexioMaterial.glassBlurDp()
    val meltBinding = rememberGlassMeltBinding(enabled = glassEffectsOn)
    val interactiveHighlight = remember(scope) {
        InteractiveHighlight(
            animationScope = scope,
            isDark = { isDark },
            useGlassLight = { NexioMaterial.glassEffectsEnabled() },
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val capsuleShape: Shape = remember { ContinuousCapsule() }
    val shapeBlock: () -> Shape = remember { { capsuleShape } }

    val isDownloading = downloadProgress != null
    val animatedProgress by animateFloatAsState(
        targetValue = downloadProgress?.coerceIn(0f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
        label = "UpdateButtonProgress",
    )

    // 检查中微光 / 下载中白色流光扫过进度头（仅在需要时挂载无限动画，静止态零功耗）
    val shimmerOffset = if (isChecking || isDownloading) {
        val transition = rememberInfiniteTransition(label = "UpdateButtonShimmer")
        val value by transition.animateFloat(
            initialValue = -0.45f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isDownloading) 1450 else 1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "UpdateButtonShimmerX",
        )
        value
    } else {
        -1f
    }

    val baseFillColor = when {
        isPrimaryFilled -> scheme.primary.copy(alpha = NexioMaterial.solidSurfaceAlpha(if (isDark) 0.78f else 0.88f))
        isDark -> scheme.surfaceContainer.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.84f))
        else -> Color.White.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.88f))
    }
    val baseGlassStyle = NexioMaterial.chromeGlassStyle(
        isDark = isDark,
        fill = CustomizeFill(baseFillColor),
        tone = BrightTone,
    )
    val shadowColor = if (isPrimaryFilled) scheme.primary else Color.Black
    val shadowAlpha = if (isPrimaryFilled) 0.28f else 0.06f

    val buttonEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, baseGlassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = UPDATE_ACTION_GLASS_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = baseGlassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val fallbackSurface: DrawScope.() -> Unit = remember(baseFillColor, interactiveHighlight) {
        {
            drawRect(baseFillColor)
            drawRect(Color.Black.copy(alpha = 0.03f * interactiveHighlight.pressProgress))
        }
    }

    val progressStartColor = scheme.primary
    val progressEndColor = lerp(scheme.primary, Color.White, 0.20f)
    val progressLeadingGlow = lerp(scheme.primary, Color.White, 0.52f)
    val baseTextColor = when {
        isPrimaryFilled -> Color.White
        isDownloading -> scheme.primary
        else -> scheme.onSurface.copy(alpha = 0.88f)
    }

    ProvideGlassPressLight(interactiveHighlight) {
        Box(
            modifier = modifier
                .glassTransform(meltBinding) {
                    clip = false
                    translationX = interactiveHighlight.offset.x * 0.04f
                    translationY = interactiveHighlight.offset.y * 0.04f
                }
                .glassShadow(
                    binding = meltBinding,
                    glassShape = shapeBlock,
                    radius = 10.dp,
                    color = shadowColor.copy(alpha = shadowAlpha),
                    offset = DpOffset(0.dp, 4.dp),
                    padding = 18.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        enabled = enabled,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onClick()
                        },
                    )
                    .drawBackdrop(
                        backdrop = backdrop,
                        shadow = null,
                        shape = shapeBlock,
                        effects = buttonEffects,
                        layerBlock = {
                            val pressScale = 1f + 0.02f * interactiveHighlight.pressProgress
                            scaleX = pressScale
                            scaleY = pressScale
                        },
                        onDrawSurface = if (glassEffectsOn) null else fallbackSurface,
                        melt = glassEffectsOn,
                        meltBinding = meltBinding,
                    )
                    .clip(capsuleShape)
                    .drawWithContent {
                        drawContent()
                    }
                    .then(interactiveHighlight.modifier)
                    .then(if (enabled) interactiveHighlight.gestureModifier else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                // 进度覆盖与流光带（在胶囊内部绘制，零自采样，跟随进度从白向蓝流动覆盖）
                if (isDownloading || isChecking) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawWithContent {
                                if (isDownloading) {
                                    val fillW = (size.width * animatedProgress).coerceIn(0f, size.width)
                                    if (fillW > 0f) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(progressStartColor, progressEndColor),
                                                startX = 0f,
                                                endX = fillW.coerceAtLeast(1f),
                                            ),
                                            size = size.copy(width = fillW),
                                        )
                                        // 已填充区域内的循环白光扫动
                                        val bandW = size.width * 0.34f
                                        val cx = fillW * shimmerOffset
                                        clipRect(right = fillW) {
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        progressLeadingGlow.copy(alpha = 0.42f),
                                                        Color.White.copy(alpha = 0.24f),
                                                        Color.Transparent,
                                                    ),
                                                    startX = cx - bandW / 2f,
                                                    endX = cx + bandW / 2f,
                                                ),
                                                size = size.copy(width = fillW),
                                            )
                                        }
                                        // 进度前沿柔和高光缘
                                        val edgeW = (size.width * 0.08f).coerceAtMost(fillW)
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.White.copy(alpha = 0.45f),
                                                ),
                                                startX = fillW - edgeW,
                                                endX = fillW,
                                            ),
                                            topLeft = Offset(fillW - edgeW, 0f),
                                            size = size.copy(width = edgeW),
                                        )
                                    }
                                } else if (isChecking) {
                                    val bandW = size.width * 0.48f
                                    val cx = size.width * shimmerOffset
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                progressStartColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                                                Color.Transparent,
                                            ),
                                            startX = cx - bandW / 2f,
                                            endX = cx + bandW / 2f,
                                        ),
                                        size = size,
                                    )
                                }
                            },
                    )
                }

                // 底层文字
                NexioText(
                    text = text,
                    style = NexioTheme.textStyles.button.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = baseTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                // 上层裁剪反色文字（蓝色覆盖扫过文字时实时由蓝变白）
                if (isDownloading) {
                    NexioText(
                        text = text,
                        style = NexioTheme.textStyles.button.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawWithContent {
                                val fillW = (size.width * animatedProgress).coerceIn(0f, size.width)
                                if (fillW > 0f) {
                                    clipRect(right = fillW) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                            .padding(horizontal = 20.dp),
                    )
                }
            }
        }
    }
}
