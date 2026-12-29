package com.snuff.glaze.ui.settings

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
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
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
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
    "优化 主界面顶栏随页面切换像素级同步平移，消除切页瞬移感",
    "优化 禁用主界面手势左右滑切页，避免与待办左滑及图表滑动冲突",
    "重构 外观与材质页排版，新增浅色 / 深色双视觉预览与原位下拉材质选择",
    "精修 底部悬浮导航栏位置，与系统手势提示线保持上下视觉等距",
    "升级 更新页全新排版，支持原地展开查阅历史版本更新记录",
)

private val HISTORY_RELEASES = listOf(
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
    val clean = versionName.removePrefix("re-").removePrefix("beta-").removePrefix("v")
    val parts = clean.split('.')
    return if (parts.size >= 2) "${parts[0]}.${parts[1]}" else clean.ifBlank { versionName }
}

/** 独立「更新」页：对标 HyperOS 极简居中版本头、更新日志（可展开历史版本）、注意事项与底部渐变主操作区。 */
@Composable
fun UpdateScreen(
    useDynamicBg: Boolean,
    onBack: () -> Unit,
    updateChannel: UpdateChannel = UpdateChannel.GITEE,
    giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
    onUpdateChannelChange: (UpdateChannel, String) -> Unit = { _, _ -> },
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
    var updatePhase by remember { mutableStateOf(UpdatePhase.IDLE) }
    var latestRelease by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var updateErrorText by remember { mutableStateOf("") }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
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

            // 底部渐变遮罩 + 全宽圆角大按钮（对标参考图底部交互区）
            Box(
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
            ) {
                when (updatePhase) {
                    UpdatePhase.DOWNLOADING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val pct = (downloadProgress * 100).toInt().coerceIn(0, 100)
                                NexioText(
                                    text = "正在下载安装包 $pct%",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                                val progressSize = buildString {
                                    append(AppUpdater.formatBytes(downloadedBytes).ifBlank { "0 MB" })
                                    val totalStr = AppUpdater.formatBytes(totalBytes)
                                    if (totalStr.isNotBlank()) append(" / ").append(totalStr)
                                }
                                NexioText(
                                    text = progressSize,
                                    style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariantActions,
                                )
                            }
                            ProgressBar(
                                progress = downloadProgress.coerceIn(0.02f, 1f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Button(
                                    onClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        updatePhase = UpdatePhase.AVAILABLE
                                    },
                                    cornerRadius = 16.dp,
                                    minHeight = 52.dp,
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "取消下载",
                                        style = NexioTheme.textStyles.button.copy(fontSize = 15.5.sp),
                                        color = scheme.onSurface,
                                    )
                                }
                                Button(
                                    onClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        uriHandler.openUri(
                                            latestRelease?.releasePageUrl
                                                ?: AppUpdater.releasesPageUrl(updateChannel, giteeReleaseRepo),
                                        )
                                    },
                                    cornerRadius = 16.dp,
                                    minHeight = 52.dp,
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "浏览器下载",
                                        style = NexioTheme.textStyles.button.copy(fontSize = 15.5.sp),
                                        color = scheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    UpdatePhase.READY_TO_INSTALL -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (needInstallPermissionHint) {
                                NexioText(
                                    text = "请在系统设置中允许 Glaze 安装应用，完成后再点击「立即安装」。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Button(
                                onClick = {
                                    val file = downloadedApkFile
                                    if (file != null && file.exists()) {
                                        val launched = AppUpdater.installApkOrRequestPermission(context, file)
                                        needInstallPermissionHint = !launched
                                    }
                                },
                                cornerRadius = 16.dp,
                                minHeight = 52.dp,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NexioText(
                                    text = "立即安装",
                                    style = NexioTheme.textStyles.button.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = scheme.onPrimary,
                                )
                            }
                        }
                    }

                    UpdatePhase.AVAILABLE -> {
                        val rel = latestRelease
                        Button(
                            onClick = { startInAppDownload(rel) },
                            cornerRadius = 16.dp,
                            minHeight = 52.dp,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            NexioText(
                                text = if (rel == null || rel.apkDownloadUrl.isNullOrBlank()) {
                                    "前往发包页"
                                } else {
                                    "立即更新 (${rel.tagName})"
                                },
                                style = NexioTheme.textStyles.button.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onPrimary,
                            )
                        }
                    }

                    else -> {
                        Button(
                            onClick = { triggerCheckUpdate(updateChannel, giteeReleaseRepo) },
                            enabled = !checkingUpdate,
                            cornerRadius = 16.dp,
                            minHeight = 52.dp,
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            NexioText(
                                text = if (checkingUpdate) "正在检查更新…" else "检查更新",
                                style = NexioTheme.textStyles.button.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onSurface,
                            )
                        }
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
