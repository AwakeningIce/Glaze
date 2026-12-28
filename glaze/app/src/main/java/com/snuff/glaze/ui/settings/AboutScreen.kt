package com.snuff.glaze.ui.settings

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackgroundWithPreset
import com.snuff.glaze.ui.theme.LocalGlazeAuroraPreset
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.R
import com.snuff.glaze.ui.components.GlazeMarkdownText
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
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

/** 独立「关于应用」页：居中极光品牌展示 + 恒定组件库动态流光背景（不受背景开关影响）。 */
@Composable
fun AboutScreen(
    @Suppress("UNUSED_PARAMETER") useDynamicBg: Boolean,
    onReplayOnboarding: () -> Unit,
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
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current

    var showInfoDialog by remember { mutableStateOf(false) }
    var infoTitle by remember { mutableStateOf("") }
    var infoBody by remember { mutableStateOf("") }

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

    val settleTick = rememberScrollSettleTick(listState)
    val topBarMaterial = rememberTopBarMaterialState(scrollBehavior)
    // 等居中品牌图标与标题整块滚出可视区后，再在顶栏中央浮现小标题，防止重叠蓝色图标
    val showScrolledTitle by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    val pageRecordKey = remember(isDark, settleTick) {
        listOf(isDark, settleTick)
    }
    val pageMustRecord = remember(listState, scrollBehavior, topBarMaterial) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f || topBarMaterial.alpha() > 0.01f }
    }

    val aboutCardColors = CardDefaults.defaultColors(
        color = if (isDark) {
            scheme.surfaceContainer.copy(alpha = 0.80f)
        } else {
            scheme.surfaceContainer.copy(alpha = 0.86f)
        },
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 统一背景与列表内容采样层：恒定启用 NexioUI 动态流光背景，不随设置开关改变
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = pageRecordKey,
                        mustRecord = pageMustRecord,
                    ),
            ) {
                BgEffectBackgroundWithPreset(
                    dynamicBackground = dynamicOn,
                    presetOverride = LocalGlazeAuroraPreset.current,
                    timeScale = 1f,
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = true,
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
                        bottom = 32.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 居中品牌展示区（直接置于动态极光背景之上）
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp, bottom = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(ContinuousRoundedRectangle(22.dp)),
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
                            Spacer(Modifier.height(18.dp))
                            NexioText(
                                text = "Glaze",
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            NexioText(
                                text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    // 核心信息与协议卡片（严格使用 NexioUI CardDefaults.defaultColors）
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                            colors = aboutCardColors,
                        ) {
                            BasicComponent(
                                title = "作者",
                                endActions = {
                                    NexioText(
                                        text = "Awakening_Ice",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                            )
                            BasicComponent(
                                title = "设计系统",
                                endActions = {
                                    NexioText(
                                        text = "NexioUI · SoftGlass",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                            )
                            ArrowPreference(
                                title = "检查更新",
                                endActions = {
                                    NexioText(
                                        text = if (checkingUpdate) "检查中…" else BuildConfig.VERSION_NAME,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { triggerCheckUpdate(updateChannel, giteeReleaseRepo) },
                            )
                            ArrowPreference(
                                title = "更新渠道",
                                endActions = {
                                    NexioText(
                                        text = updateChannel.label,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    editingChannel = updateChannel
                                    editingGiteeRepo = giteeReleaseRepo
                                    showChannelDialog = true
                                },
                            )
                            ArrowPreference(
                                title = if (updateChannel == UpdateChannel.GITHUB) "GitHub 发包页" else "Gitee 发包页",
                                endActions = {
                                    NexioText(
                                        text = if (updateChannel == UpdateChannel.GITHUB) {
                                            AppUpdater.DEFAULT_GITHUB_REPO
                                        } else {
                                            giteeReleaseRepo
                                        },
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { uriHandler.openUri(AppUpdater.releasesPageUrl(updateChannel, giteeReleaseRepo)) },
                            )
                            ArrowPreference(
                                title = "欢迎引导",
                                onClick = onReplayOnboarding,
                            )
                            ArrowPreference(
                                title = "开源协议",
                                endActions = {
                                    NexioText(
                                        text = "AGPL-3.0",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    infoTitle = "开源许可"
                                    infoBody = "Glaze 基于以下开源项目构建：\n\n• NexioUI / SoftGlass（液态玻璃与界面组件库）\n• AndroidX Core / Activity / Lifecycle / DataStore（Apache-2.0）\n• Kotlin 标准库、Coroutines、Datetime 与 Serialization（Apache-2.0）"
                                    showInfoDialog = true
                                },
                            )
                            ArrowPreference(
                                title = "隐私与本地数据",
                                endActions = {
                                    NexioText(
                                        text = "纯本地存储",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    infoTitle = "隐私与本地数据"
                                    infoBody = "Glaze 默认完全离线运行，所有待办、目标、习惯、专注记录、作息打卡与设置均保存在你的设备本地。\n\n登录「账号与云同步」后，仅将 10 张业务表同步至你本人指定的 GitHub / Gitee 私有仓库或 WebDAV；应用不包含任何广告、统计埋点或第三方托管服务。"
                                    showInfoDialog = true
                                },
                            )
                        }
                    }

                    // 更新说明卡片
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                            colors = aboutCardColors,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                NexioText(
                                    text = "更新说明",
                                    style = NexioTheme.textStyles.headline2,
                                    color = scheme.onSurface,
                                )
                                NexioText(
                                    text = "${BuildConfig.VERSION_NAME} (V3-M4)：全特效硬核流畅度与系统级省电总攻——前台计时通知改用系统原生 Chronometer（后台唤醒与 IPC 降 98%）、专注页跳秒重组隔离与时钟表盘全量绘制缓存、统计 10 大模块异步下沉后台快照计算、根层原子快照与无重组大标题让位、接入 Baseline / Startup Profiles AOT 预编译。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            // 顶栏渐进模糊：随 topBarMaterial 同步淡入淡出，tintIntensity = 0f 避免在极光背景上产生灰白横带
            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                tintIntensity = 0f,
                maskAlpha = topBarMaterial.alpha,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = topBarMaterial.alpha() },
            ) {}

            CollapsibleTopAppBar(
                title = "关于 Glaze",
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
            )

            val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
            OverlayDialog(
                show = showInfoDialog,
                title = infoTitle,
                summary = infoBody,
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showInfoDialog = false },
                onDismissFinished = {
                    infoTitle = ""
                    infoBody = ""
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { showInfoDialog = false },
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

            // 更新渠道切换弹窗（GitHub / Gitee，保障国内网络畅通下载）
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

            // 结构化应用内更新弹窗（版本胶囊对比 + 卡片日志 + NexioUI 锥光进度条 + 等宽主次按钮）
            val updateTitle = when (updatePhase) {
                UpdatePhase.AVAILABLE -> "发现新版本"
                UpdatePhase.DOWNLOADING -> "正在下载更新"
                UpdatePhase.READY_TO_INSTALL -> "准备就绪"
                UpdatePhase.UP_TO_DATE -> "已是最新版本"
                UpdatePhase.ERROR -> "更新异常"
                UpdatePhase.IDLE -> ""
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
                        updatePhase = UpdatePhase.IDLE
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
                                // 1. 版本对比胶囊行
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

                                // 2. 更新说明卡片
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

                                // 3. 下载进度或安装提示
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
                            if (rel != null && rel.notes.isNotBlank()) {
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
                                            .heightIn(max = 180.dp)
                                            .verticalScroll(rememberScrollState()),
                                    )
                                }
                            }
                        }

                        UpdatePhase.ERROR -> {
                            NexioText(
                                text = updateErrorText,
                                style = NexioTheme.textStyles.body2,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }

                        UpdatePhase.IDLE -> Unit
                    }

                    // 4. 底部等宽主次按钮（对齐 NexioUI Dialog 标准排版）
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
