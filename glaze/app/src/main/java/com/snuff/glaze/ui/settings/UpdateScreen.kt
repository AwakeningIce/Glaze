package com.snuff.glaze.ui.settings

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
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
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.R
import com.snuff.glaze.ui.components.GlazeMarkdownText
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import com.snuff.glaze.update.AppUpdater
import com.snuff.glaze.update.UpdateChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

private enum class UpdatePhase {
    IDLE,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

private const val CURRENT_VERSION_NOTES =
    "### Glaze re-0.4.0 正式版（vc55）\n" +
        "- **「今天 / 聚焦」核心视图与 `DB_VERSION = 4`**：待办顶部分段扩展为 `今天 | 待办 | 待办集 | 倒数日`，新增今日进度概览卡（已专注时长 + 完成度 + 快捷作息状态）及三分区（今日必做零闪烁拖拽排序 / 今日习惯 / 7 天内临近倒数），完整纳入跨端云同步与 JSON 备份并 100% 兼容 V3 旧数据。\n" +
        "- **平板宽屏双栏与桌面小组件聚焦联动**：「今天」接入宽屏主从双栏；桌面「今日待办」小组件新增「仅显示今日聚焦」开关并实时联动预览与自动刷新。\n" +
        "- **账户页 HyperOS Bento 排版焕新**：采用清爽的 1+2 非对称宫格布局，零技术配置、统一内置私有库并仅开放 Gitee / GitHub 线路切换。\n" +
        "- **视觉与细节全面升级**：重绘扁平极简加粗 `G × 三柱` 青蓝紫渐变图标、统一实心同源底栏与外观图标、封装轻盈次玻璃按钮、拆分独立「更新 / 关于应用」页、按组件库规范重做 OOBE 引导页、精简外观页移除全局极光背景（保留专注计时页动态流光），并根治 SoftGlass 弹窗透明破洞与视差右截断。"

private fun extractDisplayMajorMinor(versionName: String): String {
    val clean = versionName.removePrefix("re-").removePrefix("beta-").removePrefix("v")
    val parts = clean.split('.')
    return if (parts.size >= 2) "${parts[0]}.${parts[1]}" else clean.ifBlank { versionName }
}

/** 独立「更新」页：渐隐网格纸版本大卡 + 渠道菜单 + 底部悬浮轻盈次玻璃按钮。 */
@Composable
fun UpdateScreen(
    useDynamicBg: Boolean,
    onBack: () -> Unit,
    updateChannel: UpdateChannel = UpdateChannel.GITEE,
    giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
    onUpdateChannelChange: (UpdateChannel, String) -> Unit = { _, _ -> },
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val embedded = LocalEmbeddedInSplitPane.current
    val context = LocalContext.current
    val snackbar = LocalGlazeSnackbar.current
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val topBarMaterial = rememberTopBarMaterialState(scrollBehavior)
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val density = LocalDensity.current
    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val shadowPadPx = with(density) { MorphDropdownShadowPadding.toPx() }
    val fallbackOffsetX = with(density) { (MorphDropdownShadowPadding - 16.dp).toPx() }
    val fallbackOffsetY = with(density) {
        statusBarTopPx + (CollapsibleTopAppBarDefaults.CollapsedHeight - 42.dp).toPx() / 2f - shadowPadPx
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var rootTopLeft by remember { mutableStateOf(Offset.Zero) }
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var moreSlotTopRight by remember { mutableStateOf<Offset?>(null) }
    var showChannelDialog by remember { mutableStateOf(false) }
    var editingChannel by remember(updateChannel) { mutableStateOf(updateChannel) }
    var editingGiteeRepo by remember(giteeReleaseRepo) { mutableStateOf(giteeReleaseRepo) }

    var checkingUpdate by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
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
                    updatePhase = if (rel.hasNewVersion) {
                        UpdatePhase.AVAILABLE
                    } else {
                        UpdatePhase.UP_TO_DATE
                    }
                }
                .onFailure { err ->
                    latestRelease = null
                    val other = if (channel == UpdateChannel.GITHUB) UpdateChannel.GITEE else UpdateChannel.GITHUB
                    updateErrorText = "无法连接到 ${channel.label} 发包处（${err.javaClass.simpleName}），可一键切换至 ${other.label} 渠道重试。"
                    updatePhase = UpdatePhase.ERROR
                }
            checkingUpdate = false
            showUpdateDialog = true
        }
    }

    val pageRecordKey = remember(
        isDark,
        useDynamicBg,
        auroraVersion,
        updateChannel,
        checkingUpdate,
        updatePhase,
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
            (downloadProgress * 100).toInt(),
            settleTick,
        )
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    val displayMajor = remember { extractDisplayMajorMinor(BuildConfig.VERSION_NAME) }
    val todayLabel = remember { LocalDate.now().toString() }
    val statusDotColor = when {
        checkingUpdate -> scheme.primary
        updatePhase == UpdatePhase.AVAILABLE -> scheme.primary
        updatePhase == UpdatePhase.DOWNLOADING -> scheme.primary
        updatePhase == UpdatePhase.READY_TO_INSTALL -> semantics.positive
        updatePhase == UpdatePhase.ERROR -> scheme.error
        else -> scheme.onSurfaceVariantActions
    }
    val statusText = when {
        checkingUpdate -> "检查中…"
        updatePhase == UpdatePhase.AVAILABLE -> "发现新版本 ${latestRelease?.tagName.orEmpty()}"
        updatePhase == UpdatePhase.DOWNLOADING -> "下载中 ${(downloadProgress * 100).toInt().coerceIn(0, 100)}%"
        updatePhase == UpdatePhase.READY_TO_INSTALL -> "准备就绪"
        updatePhase == UpdatePhase.ERROR -> "网络异常"
        updatePhase == UpdatePhase.UP_TO_DATE -> "暂无更新"
        else -> "暂无更新"
    }
    val bottomBtnLabel = when {
        checkingUpdate -> "检查中…"
        updatePhase == UpdatePhase.AVAILABLE -> "查看新版本"
        updatePhase == UpdatePhase.DOWNLOADING -> "查看下载进度"
        updatePhase == UpdatePhase.READY_TO_INSTALL -> "立即安装"
        else -> "检查更新"
    }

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
            // 整页内容采样层（兄弟节点按钮绝不放入其中）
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
                        top = topBarContentTopPadding(scrollBehavior) + 8.dp,
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 112.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "update_hero_card") {
                        UpdateVersionHeroCard(
                            displayMajor = displayMajor,
                            subInfo = buildString {
                                append(todayLabel)
                                append(" · ")
                                append(updateChannel.label)
                                append(" 渠道")
                                if (updatePhase == UpdatePhase.AVAILABLE) {
                                    latestRelease?.let { rel ->
                                        val size = AppUpdater.formatBytes(rel.apkSizeBytes)
                                        if (size.isNotBlank()) append(" · ").append(size)
                                    }
                                }
                            },
                            statusText = statusText,
                            statusDotColor = statusDotColor,
                            onOpenChangelog = {
                                if (latestRelease != null && updatePhase == UpdatePhase.IDLE) {
                                    updatePhase = if (latestRelease!!.hasNewVersion) {
                                        UpdatePhase.AVAILABLE
                                    } else {
                                        UpdatePhase.UP_TO_DATE
                                    }
                                }
                                showUpdateDialog = true
                            },
                        )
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
                                moreSlotTopRight = Offset(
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
                            Offset(
                                x = slot.x - (rootWidthPx - shadowPadPx),
                                y = slot.y - shadowPadPx,
                            )
                        } else {
                            Offset(x = fallbackOffsetX, y = fallbackOffsetY)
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

            // 底部悬浮轻盈次玻璃按钮（兄弟层，零自采样，0.06f 极淡投影）
            GlazeSecondaryGlassButton(
                text = bottomBtnLabel,
                enabled = !checkingUpdate,
                backdrop = pageBackdrop,
                onClick = {
                    when (updatePhase) {
                        UpdatePhase.AVAILABLE,
                        UpdatePhase.DOWNLOADING,
                        UpdatePhase.READY_TO_INSTALL -> showUpdateDialog = true
                        else -> triggerCheckUpdate(updateChannel, giteeReleaseRepo)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 24.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 24.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 24.dp + innerPadding.calculateBottomPadding(),
                    ),
            )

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

            // 结构化更新日志与应用内下载弹窗
            val updateTitle = when (updatePhase) {
                UpdatePhase.AVAILABLE -> "发现新版本"
                UpdatePhase.DOWNLOADING -> "正在下载更新"
                UpdatePhase.READY_TO_INSTALL -> "准备就绪"
                UpdatePhase.UP_TO_DATE -> "已是最新版本"
                UpdatePhase.ERROR -> "更新异常"
                UpdatePhase.IDLE -> "更新日志"
            }
            OverlayDialog(
                show = showUpdateDialog,
                title = updateTitle,
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = {
                    if (updatePhase != UpdatePhase.DOWNLOADING) {
                        showUpdateDialog = false
                    }
                },
                onDismissFinished = {
                    if (updatePhase != UpdatePhase.DOWNLOADING) {
                        needInstallPermissionHint = false
                    }
                },
            ) {
                val rel = latestRelease
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (updatePhase) {
                        UpdatePhase.AVAILABLE,
                        UpdatePhase.DOWNLOADING,
                        UpdatePhase.READY_TO_INSTALL -> {
                            if (rel != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GlazeTag(text = BuildConfig.VERSION_NAME)
                                    NexioText(
                                        text = "→",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    GlazeTag(
                                        text = if (rel.versionCode != null) {
                                            "${rel.tagName} (${rel.versionCode})"
                                        } else {
                                            rel.tagName
                                        },
                                    )
                                    if (rel.isPrerelease) {
                                        GlazeTag(text = "Beta")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    val sizeLabel = AppUpdater.formatBytes(rel.apkSizeBytes)
                                    if (sizeLabel.isNotBlank()) {
                                        NexioText(
                                            text = sizeLabel,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    }
                                }

                                if (rel.notes.isNotBlank()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(14.dp),
                                        colors = CardDefaults.defaultColors(
                                            color = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                        ),
                                    ) {
                                        GlazeMarkdownText(
                                            markdown = rel.notes,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 240.dp)
                                                .verticalScroll(rememberScrollState()),
                                        )
                                    }
                                }

                                if (updatePhase == UpdatePhase.DOWNLOADING) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ProgressBar(
                                            progress = downloadProgress.coerceIn(0.02f, 1f),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            val pct = (downloadProgress * 100).toInt().coerceIn(0, 100)
                                            NexioText(
                                                text = "正在下载安装包 $pct%",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                            val progressSize = buildString {
                                                append(AppUpdater.formatBytes(downloadedBytes).ifBlank { "0 MB" })
                                                val totalStr = AppUpdater.formatBytes(totalBytes)
                                                if (totalStr.isNotBlank()) append(" / ").append(totalStr)
                                            }
                                            NexioText(
                                                text = progressSize,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        }
                                    }
                                } else if (updatePhase == UpdatePhase.READY_TO_INSTALL) {
                                    NexioText(
                                        text = if (needInstallPermissionHint) {
                                            "请在系统设置中允许 Glaze 安装应用，完成后再点击「立即安装」。"
                                        } else {
                                            "安装包已下载完成，点击「立即安装」即可直接覆盖升级。"
                                        },
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.primary,
                                    )
                                }
                            }
                        }

                        UpdatePhase.UP_TO_DATE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlazeTag(text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                NexioText(
                                    text = "当前已是最新版本",
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurface,
                                )
                            }
                            if (rel != null && rel.tagName.isNotBlank()) {
                                val vcText = if (rel.versionCode != null) " (${rel.versionCode})" else ""
                                val typeText = if (rel.isPrerelease) " · Beta" else " · 正式版"
                                NexioText(
                                    text = "远端最新：${rel.tagName}$vcText$typeText",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                            val notesText = rel?.notes?.takeIf { it.isNotBlank() } ?: CURRENT_VERSION_NOTES
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                                colors = CardDefaults.defaultColors(
                                    color = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                ),
                            ) {
                                GlazeMarkdownText(
                                    markdown = notesText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 200.dp)
                                        .verticalScroll(rememberScrollState()),
                                )
                            }
                        }

                        UpdatePhase.IDLE -> {
                            GlazeTag(text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                                colors = CardDefaults.defaultColors(
                                    color = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                ),
                            ) {
                                GlazeMarkdownText(
                                    markdown = CURRENT_VERSION_NOTES,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState()),
                                )
                            }
                        }

                        UpdatePhase.ERROR -> {
                            NexioText(
                                text = updateErrorText,
                                style = NexioTheme.textStyles.body2,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (updatePhase) {
                            UpdatePhase.AVAILABLE -> {
                                Button(
                                    onClick = { showUpdateDialog = false },
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "稍后再说",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onSecondaryVariant,
                                    )
                                }
                                Button(
                                    onClick = {
                                        val apkUrl = rel?.apkDownloadUrl
                                        if (apkUrl.isNullOrBlank()) {
                                            uriHandler.openUri(rel?.releasePageUrl ?: AppUpdater.GITHUB_RELEASES_URL)
                                            showUpdateDialog = false
                                            return@Button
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
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = if (rel?.apkDownloadUrl.isNullOrBlank()) "前往发包页" else "立即更新",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onPrimary,
                                    )
                                }
                            }

                            UpdatePhase.DOWNLOADING -> {
                                Button(
                                    onClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        updatePhase = UpdatePhase.AVAILABLE
                                    },
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "取消下载",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onSecondaryVariant,
                                    )
                                }
                                Button(
                                    onClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        showUpdateDialog = false
                                        uriHandler.openUri(rel?.releasePageUrl ?: AppUpdater.GITHUB_RELEASES_URL)
                                    },
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "浏览器下载",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onSecondaryVariant,
                                    )
                                }
                            }

                            UpdatePhase.READY_TO_INSTALL -> {
                                Button(
                                    onClick = { showUpdateDialog = false },
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "关闭",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onSecondaryVariant,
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
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "立即安装",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onPrimary,
                                    )
                                }
                            }

                            UpdatePhase.ERROR -> {
                                val otherChannel = if (updateChannel == UpdateChannel.GITHUB) {
                                    UpdateChannel.GITEE
                                } else {
                                    UpdateChannel.GITHUB
                                }
                                Button(
                                    onClick = {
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
                                    onClick = { showUpdateDialog = false },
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

                            UpdatePhase.UP_TO_DATE,
                            UpdatePhase.IDLE -> {
                                Button(
                                    onClick = {
                                        showUpdateDialog = false
                                        uriHandler.openUri(
                                            rel?.releasePageUrl ?: AppUpdater.releasesPageUrl(updateChannel, giteeReleaseRepo),
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    NexioText(
                                        text = "前往发包页",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onSecondaryVariant,
                                    )
                                }
                                Button(
                                    onClick = { showUpdateDialog = false },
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
    }
}

/** 复刻参考图「更新」页浅雾蓝渐隐网格纸质感版本大卡片。 */
@Composable
private fun UpdateVersionHeroCard(
    displayMajor: String,
    subInfo: String,
    statusText: String,
    statusDotColor: Color,
    onOpenChangelog: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val cardShape = remember { ContinuousRoundedRectangle(24.dp) }
    val pillShape = remember { ContinuousCapsule() }
    val baseTint = if (isDark) {
        scheme.surfaceContainer.copy(alpha = 0.88f)
    } else {
        Color(0xFFEFF4FA)
    }
    val edgeTint = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.9f)
    }
    val gridColor = if (isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0xFF9FB4CC).copy(alpha = 0.18f)
    }
    val logInteraction = remember { MutableInteractionSource() }
    val logSink = remember { SinkFeedback() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .glazeContinuousBorder(1.dp, edgeTint, 24.dp)
            .drawWithCache {
                val stepPx = 18.dp.toPx()
                val bgBrush = Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(baseTint, scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    } else {
                        listOf(Color(0xFFEEF4FB), Color(0xFFF6F9FC))
                    },
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                )
                onDrawBehind {
                    drawRect(bgBrush)
                    // 右侧渐隐细腻网格纸纹理
                    val fadeStartX = size.width * 0.34f
                    val colCount = (size.width / stepPx).toInt()
                    for (i in 0..colCount) {
                        val x = i * stepPx
                        if (x <= fadeStartX) continue
                        val t = ((x - fadeStartX) / (size.width - fadeStartX)).coerceIn(0f, 1f)
                        drawLine(
                            color = gridColor.copy(alpha = gridColor.alpha * t * 0.95f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f,
                        )
                    }
                    val rowCount = (size.height / stepPx).toInt()
                    for (j in 0..rowCount) {
                        val y = j * stepPx
                        val fadeBrush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.32f to Color.Transparent,
                                0.72f to gridColor.copy(alpha = gridColor.alpha * 0.65f),
                                1.0f to gridColor,
                            ),
                            startX = 0f,
                            endX = size.width,
                        )
                        drawLine(
                            brush = fadeBrush,
                            start = Offset(fadeStartX, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f,
                        )
                    }
                }
            }
            .padding(horizontal = 22.dp, vertical = 22.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 左上：新图标 + Glaze + 完整版本号
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ContinuousRoundedRectangle(12.dp)),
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
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = "Glaze",
                        style = NexioTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    NexioText(
                        text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariantSummary,
                    )
                }
            }

            Spacer(Modifier.height(34.dp))

            // 中部：大字主版本号
            Row(verticalAlignment = Alignment.Bottom) {
                NexioText(
                    text = "v",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Light,
                    color = scheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(bottom = 10.dp, end = 6.dp),
                )
                NexioText(
                    text = displayMajor,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Normal,
                    color = scheme.onSurface,
                    style = NexioTheme.textStyles.title1.copy(fontFeatureSettings = "tnum"),
                )
            }

            Spacer(Modifier.height(6.dp))

            NexioText(
                text = subInfo,
                style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariantSummary,
            )

            Spacer(Modifier.height(34.dp))

            // 底部：左侧轻盈状态胶囊 + 右侧「更新日志 >」
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .continuousBackground(
                            if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.90f),
                            99.dp,
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .continuousBackground(statusDotColor, 3.dp),
                    )
                    NexioText(
                        text = statusText,
                        style = NexioTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .clickable(
                            interactionSource = logInteraction,
                            indication = logSink,
                            onClick = onOpenChangelog,
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = "更新日志",
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurfaceSecondary,
                    )
                    Icon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "查看更新日志",
                        tint = scheme.onSurfaceVariantActions,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
