package com.snuff.glaze.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.UploadCloud
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.sync.CloudSyncUiState
import com.snuff.glaze.sync.SyncBackendType
import com.snuff.glaze.sync.SyncMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeNavIcons
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.RegisterSubPageDialogBackdrop
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.launch

private enum class CloudConfirmAction {
    FORCE_PUSH,
    FORCE_PULL,
    PUSH_ALL_PREFS,
    PULL_ALL_PREFS,
    LOGOUT,
}

private val SELECTABLE_BACKENDS = listOf(SyncBackendType.GITEE, SyncBackendType.GITHUB)

private fun SyncBackendType.routeShortLabel(): String = when (this) {
    SyncBackendType.GITEE -> "Gitee 直连"
    SyncBackendType.GITHUB -> "GitHub 国际"
    else -> "Gitee 直连"
}

private fun SyncBackendType.routeOptionTitle(): String = when (this) {
    SyncBackendType.GITEE -> "Gitee（国内直连）"
    SyncBackendType.GITHUB -> "GitHub（国际线路）"
    else -> "Gitee（国内直连）"
}

private fun SyncBackendType.routeOptionDesc(): String = when (this) {
    SyncBackendType.GITEE -> "国内网络直连稳定，推荐默认使用"
    SyncBackendType.GITHUB -> "适合海外或代理网络环境"
    else -> "国内网络直连稳定，推荐默认使用"
}

/** 提炼适合 Bento 大卡展示的短同步时间主标题。 */
private fun formatSyncHeadline(syncing: Boolean, lastSyncAt: Long, hasError: Boolean): String {
    if (syncing) return "同步中…"
    if (hasError) return "同步异常"
    if (lastSyncAt <= 0L) return "待同步"
    val diffSec = ((System.currentTimeMillis() - lastSyncAt) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "刚刚已同步"
        diffSec < 3600L -> "${diffSec / 60L} 分钟前"
        diffSec < 86_400L -> "${diffSec / 3600L} 小时前"
        else -> "${diffSec / 86_400L} 天前"
    }
}

/**
 * 账号与云同步管理页（HyperOS Bento 1+2 极简宫格排版，统一内置私有库，仅开放 Gitee / GitHub 线路切换）。
 */
@Composable
fun CloudSyncScreen(
    syncManager: CloudSyncManager,
    syncState: CloudSyncUiState,
    useDynamicBg: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = LocalGlazeSnackbar.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    // 双无环兄弟采样层：bgBackdrop 仅服务页面内玻璃分段栏/芯片，pageBackdrop 仅供顶栏与弹窗
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    RegisterSubPageDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()

    // 未登录表单状态：0=账号登录, 1=注册账号
    var authTab by remember { mutableIntStateOf(0) }
    var selectedBackend by remember(syncState.backend) {
        mutableStateOf(
            if (syncState.backend in SELECTABLE_BACKENDS) syncState.backend else SyncBackendType.GITEE,
        )
    }
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var actionBusy by remember { mutableStateOf(false) }

    // 已登录弹窗状态
    var showProfileDialog by remember { mutableStateOf(false) }
    var editingNickname by remember { mutableStateOf("") }
    var showRouteDialog by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<CloudConfirmAction?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            actionBusy = true
            runCatching {
                val b64 = CloudSyncManager.compressAvatarToBase64(context, uri)
                syncManager.updateProfile(newAvatarBase64 = b64).getOrThrow()
            }.onSuccess {
                snackbar?.show("头像已更新并同步至云端")
            }.onFailure { err ->
                snackbar?.show("头像更新失败：${err.message ?: "请重试"}")
            }
            actionBusy = false
        }
    }

    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val bgRecordKey = remember(isDark, useDynamicBg, auroraVersion) { listOf(isDark, useDynamicBg, auroraVersion) }
    val pageRecordKey = remember(
        isDark,
        useDynamicBg,
        auroraVersion,
        syncState.loggedIn,
        syncState.backend,
        syncState.syncing,
        syncState.syncPreferencesEnabled,
        syncState.lastPrefsSyncAt,
        syncState.lastSyncAt,
        syncState.lastSyncMessage,
        syncState.lastSyncError,
        syncState.nickname,
        syncState.avatarBase64,
        authTab,
        selectedBackend,
        actionBusy,
        settleTick,
    ) {
        listOf(
            isDark,
            useDynamicBg,
            auroraVersion,
            syncState.loggedIn,
            syncState.backend,
            syncState.syncing,
            syncState.syncPreferencesEnabled,
            syncState.lastPrefsSyncAt,
            syncState.lastSyncAt,
            syncState.lastSyncMessage,
            syncState.lastSyncError,
            syncState.nickname,
            syncState.avatarBase64.hashCode(),
            authTab,
            selectedBackend,
            actionBusy,
            settleTick,
        )
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 兄弟层 1：纯背景层（不透明底色位于 layerBackdrop 内部首个子节点）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = bgRecordKey,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // 兄弟层 2：页面主内容层，供顶部渐进模糊与弹窗采样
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
                        top = topBarContentTopPadding(scrollBehavior),
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 36.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!syncState.loggedIn) {
                        item(key = "auth_mode_tabs") {
                            SegmentedControl(
                                options = listOf("账号登录", "注册账号"),
                                selectedIndex = authTab,
                                onSelect = { authTab = it },
                                backdrop = bgBackdrop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        item(key = "backend_picker_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NexioText(
                                        text = "同步线路",
                                        style = NexioTheme.textStyles.headline2,
                                        color = scheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        SELECTABLE_BACKENDS.forEach { b ->
                                            GlazeChoiceChip(
                                                label = b.label,
                                                selected = selectedBackend == b,
                                                onClick = { selectedBackend = b },
                                                backdrop = bgBackdrop,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = "Gitee 国内直连更稳定，GitHub 适合海外网络环境，登录后仍可随时切换。",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                }
                            }
                        }

                        item(key = "account_form_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    NexioText(
                                        text = if (authTab == 1) "创建账号" else "登录账号",
                                        style = NexioTheme.textStyles.headline2,
                                        color = scheme.onSurface,
                                    )
                                    TextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        label = "用户名（2～24 位字母、数字、_ 或 -）",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (authTab == 1) {
                                        TextField(
                                            value = nickname,
                                            onValueChange = { nickname = it },
                                            label = "昵称（可选，跨设备展示）",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    TextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = if (authTab == 1) "账号密码（至少 4 位）" else "账号密码",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                if (actionBusy) return@Button
                                                scope.launch {
                                                    actionBusy = true
                                                    val res = syncManager.testConnection(selectedBackend)
                                                    actionBusy = false
                                                    res.onSuccess { msg ->
                                                        snackbar?.show(msg)
                                                    }.onFailure { err ->
                                                        snackbar?.show(err.message ?: "连接失败")
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(),
                                            enabled = !actionBusy,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            NexioText(
                                                text = "测试连接",
                                                style = NexioTheme.textStyles.button,
                                                color = scheme.onSecondaryVariant,
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (actionBusy || syncState.syncing) return@Button
                                                scope.launch {
                                                    actionBusy = true
                                                    val res = if (authTab == 1) {
                                                        syncManager.registerAccount(
                                                            backend = selectedBackend,
                                                            rawUsername = username,
                                                            rawNickname = nickname,
                                                            password = password,
                                                        )
                                                    } else {
                                                        syncManager.loginAccount(
                                                            backend = selectedBackend,
                                                            rawUsername = username,
                                                            password = password,
                                                        )
                                                    }
                                                    actionBusy = false
                                                    res.onSuccess { r ->
                                                        password = ""
                                                        snackbar?.show(r.summary)
                                                    }.onFailure { err ->
                                                        snackbar?.show(err.message ?: "操作失败")
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColorsPrimary(),
                                            enabled = !actionBusy && !syncState.syncing,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            NexioText(
                                                text = when {
                                                    actionBusy -> "处理中…"
                                                    authTab == 1 -> "注册并同步"
                                                    else -> "登录并同步"
                                                },
                                                style = NexioTheme.textStyles.button,
                                                color = scheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "sync_scope_hint") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                NexioText(
                                    text = "同步范围：待办与待办集、子步骤、标签、习惯打卡、倒计时、专注记录、作息打卡、提醒与格言、昵称头像，以及可选的跨端通用偏好。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    } else {
                        // === 已登录态：HyperOS Bento 1+2 极简宫格排版 ===

                        // 1. 顶部单行个人资料横卡
                        item(key = "profile_banner_card") {
                            Card(
                                onClick = {
                                    editingNickname = syncState.nickname.ifBlank { syncState.username }
                                    showProfileDialog = true
                                },
                                pressFeedbackType = PressFeedbackType.Sink,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    CloudAccountAvatar(
                                        avatarBase64 = syncState.avatarBase64,
                                        displayName = syncState.nickname.ifBlank { syncState.username },
                                        sizeDp = 52,
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        NexioText(
                                            text = syncState.nickname.ifBlank { syncState.username },
                                            style = NexioTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NexioText(
                                            text = "账号：@${syncState.username}",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = NexioIcons.ChevronForward,
                                        contentDescription = "编辑个人资料",
                                        tint = scheme.onSurfaceVariantActions,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // 2. 核心 1+2 非对称 Bento 宫格（左侧 176dp 大卡 + 右侧双 82dp 小卡，严格等高对齐）
                        item(key = "bento_sync_grid") {
                            val hasError = syncState.lastSyncError.isNotBlank()
                            val headline = formatSyncHeadline(syncState.syncing, syncState.lastSyncAt, hasError)
                            val subHint = when {
                                syncState.syncing -> "正在双向合并…"
                                hasError -> "点按重试同步"
                                syncState.lastSyncMessage.isNotBlank() -> syncState.lastSyncMessage
                                else -> "点按立即同步"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // 左侧大卡：云同步（点按立即双向同步）
                                Card(
                                    onClick = {
                                        if (syncState.syncing) return@Card
                                        scope.launch {
                                            val res = syncManager.syncNow(SyncMode.MERGE)
                                            res.onSuccess { snackbar?.show(it.summary) }
                                                .onFailure { snackbar?.show("同步失败：${it.message ?: "请检查网络"}") }
                                        }
                                    },
                                    pressFeedbackType = PressFeedbackType.Sink,
                                    insideMargin = PaddingValues(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(176.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            BentoIconBadge(
                                                icon = NexioIcons.CloudFill,
                                                startColor = Color(0xFF3395FF),
                                                endColor = Color(0xFF1E76F5),
                                                sizeDp = 34,
                                                cornerDp = 10,
                                            )
                                            NexioText(
                                                text = "云同步",
                                                style = NexioTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                            )
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            NexioText(
                                                text = when {
                                                    syncState.syncing -> "同步中"
                                                    hasError -> "需处理"
                                                    else -> "同步状态"
                                                },
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (hasError) scheme.error else scheme.onSurfaceVariantSummary,
                                                maxLines = 1,
                                            )
                                            NexioText(
                                                text = headline,
                                                style = NexioTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (hasError) scheme.error else scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (syncState.syncing) {
                                                Spacer(Modifier.height(2.dp))
                                                ProgressBar(
                                                    progress = 0.6f,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            } else {
                                                NexioText(
                                                    text = subHint,
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = scheme.onSurfaceVariantActions,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                // 右侧双小卡
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    BentoMiniCard(
                                        title = "同步线路",
                                        subtitle = syncState.backend.routeShortLabel(),
                                        icon = NexioIcons.UploadCloud,
                                        startColor = Color(0xFF6378FF),
                                        endColor = Color(0xFF4A5BF6),
                                        onClick = { showRouteDialog = true },
                                    )
                                    BentoMiniCard(
                                        title = "偏好同步",
                                        subtitle = if (syncState.syncPreferencesEnabled) "已开启" else "已关闭",
                                        icon = GlazeNavIcons.SettingsFilled,
                                        startColor = Color(0xFF2FD673),
                                        endColor = Color(0xFF18B85B),
                                        onClick = {
                                            val next = !syncState.syncPreferencesEnabled
                                            scope.launch {
                                                syncManager.setSyncPreferencesEnabled(next)
                                                snackbar?.show(if (next) "已开启跨端偏好同步" else "已关闭跨端偏好同步")
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // 3. 分组卡片 1：同步与偏好
                        item(key = "sync_and_prefs_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("同步与偏好")
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .cardContentSize(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    SwitchPreference(
                                        checked = syncState.autoSyncEnabled,
                                        onCheckedChange = { on -> scope.launch { syncManager.setAutoSyncEnabled(on) } },
                                        title = "智能自动同步",
                                        summary = "启动、切后台与改动后静默合并",
                                    )
                                    SwitchPreference(
                                        checked = syncState.wifiOnlyAutoSync,
                                        onCheckedChange = { on -> scope.launch { syncManager.setWifiOnlyAutoSync(on) } },
                                        title = "仅在 Wi-Fi 下自动同步",
                                        summary = "避免移动网络消耗流量",
                                        enabled = syncState.autoSyncEnabled,
                                    )
                                    CardExpand(visible = syncState.syncPreferencesEnabled) {
                                        Column(Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = "推送全部设置至云端",
                                                summary = "含材质、极光与侧栏等设备专属偏好",
                                                onClick = { confirmAction = CloudConfirmAction.PUSH_ALL_PREFS },
                                            )
                                            ArrowPreference(
                                                title = "从云端拉取全部设置",
                                                summary = "通用与设备专属设置一并应用到本机",
                                                onClick = { confirmAction = CloudConfirmAction.PULL_ALL_PREFS },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. 分组卡片 2：我的账号
                        item(key = "my_account_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("我的账号")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    ArrowPreference(
                                        title = "测试云端连接",
                                        endActions = {
                                            GlazeTag(text = syncState.backend.label)
                                        },
                                        onClick = {
                                            if (actionBusy) return@ArrowPreference
                                            scope.launch {
                                                actionBusy = true
                                                val res = syncManager.testCurrentConnection()
                                                actionBusy = false
                                                res.onSuccess { snackbar?.show(it) }
                                                    .onFailure { snackbar?.show("连接失败：${it.message ?: "请检查网络"}") }
                                            }
                                        },
                                    )
                                    ArrowPreference(
                                        title = "强制用本地覆盖云端",
                                        onClick = { confirmAction = CloudConfirmAction.FORCE_PUSH },
                                    )
                                    ArrowPreference(
                                        title = "强制用云端覆盖本地",
                                        onClick = { confirmAction = CloudConfirmAction.FORCE_PULL },
                                    )
                                    ArrowPreference(
                                        title = "退出当前账号",
                                        onClick = { confirmAction = CloudConfirmAction.LOGOUT },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (scrollBehavior.edge.scrolledPx > 0.5f || scrollBehavior.edge.overScrollPx < -0.5f) {
                ProgressiveBlurTopBar(
                    backdrop = pageBackdrop,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                ) {}
            }

            CollapsibleTopAppBar(
                title = "账号与云同步",
                largeTitle = "账号与云同步",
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

            val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)

            // 个人资料弹窗（点击头像换图 + 修改昵称）
            OverlayDialog(
                show = showProfileDialog,
                title = "个人资料",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showProfileDialog = false },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CloudAccountAvatar(
                        avatarBase64 = syncState.avatarBase64,
                        displayName = syncState.nickname.ifBlank { syncState.username },
                        sizeDp = 72,
                        modifier = Modifier.clickable(enabled = !actionBusy) {
                            avatarPicker.launch("image/*")
                        },
                    )
                    NexioText(
                        text = "点击头像可从相册更换",
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariantActions,
                    )
                    TextField(
                        value = editingNickname,
                        onValueChange = { editingNickname = it },
                        label = "昵称",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { showProfileDialog = false },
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
                                val nextName = editingNickname.trim()
                                if (nextName.isEmpty()) {
                                    snackbar?.show("昵称不能为空")
                                    return@Button
                                }
                                showProfileDialog = false
                                scope.launch {
                                    syncManager.updateProfile(newNickname = nextName)
                                        .onSuccess { snackbar?.show("昵称已更新并同步") }
                                        .onFailure { snackbar?.show("更新失败：${it.message ?: "请重试"}") }
                                }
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

            // 选择同步线路弹窗（Gitee / GitHub）
            OverlayDialog(
                show = showRouteDialog,
                title = "选择同步线路",
                summary = "切换时会先自动检测目标线路连通性",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showRouteDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SELECTABLE_BACKENDS.forEach { backend ->
                        val active = syncState.backend == backend
                        val rowShape = remember { ContinuousRoundedRectangle(14.dp) }
                        val rowInteraction = remember { MutableInteractionSource() }
                        val rowSink = remember { SinkFeedback() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .continuousBackground(
                                    if (active) scheme.tertiaryContainer else semantics.nestedSurface,
                                    14.dp,
                                )
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = rowSink,
                                    enabled = !actionBusy,
                                ) {
                                    showRouteDialog = false
                                    if (active) return@clickable
                                    scope.launch {
                                        actionBusy = true
                                        val res = syncManager.switchBackend(backend)
                                        actionBusy = false
                                        res.onSuccess { snackbar?.show(it) }
                                            .onFailure { snackbar?.show("切换失败：${it.message ?: "请检查网络"}") }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = backend.routeOptionTitle(),
                                    style = NexioTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = if (active) scheme.primary else scheme.onSurface,
                                )
                                NexioText(
                                    text = backend.routeOptionDesc(),
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                            if (active) {
                                Icon(
                                    imageVector = NexioIcons.Ok,
                                    contentDescription = "当前线路",
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 应急覆盖 / 退出确认弹窗
            val activeConfirm = confirmAction
            OverlayDialog(
                show = activeConfirm != null,
                title = when (activeConfirm) {
                    CloudConfirmAction.FORCE_PUSH -> "强制覆盖云端？"
                    CloudConfirmAction.FORCE_PULL -> "强制覆盖本地？"
                    CloudConfirmAction.PUSH_ALL_PREFS -> "推送全部设置至云端？"
                    CloudConfirmAction.PULL_ALL_PREFS -> "拉取全部设置到本机？"
                    CloudConfirmAction.LOGOUT -> "退出当前账号？"
                    null -> ""
                },
                summary = when (activeConfirm) {
                    CloudConfirmAction.FORCE_PUSH -> "将以本机当前全部业务数据直接覆写云端快照，其他设备的未合并改动可能会被覆盖。"
                    CloudConfirmAction.FORCE_PULL -> "将清空本机业务数据并以云端快照为准重建，此操作不可撤销。"
                    CloudConfirmAction.PUSH_ALL_PREFS -> "将以本机的全部设置（含玻璃材质、极光背景与平板侧栏等设备专属偏好）覆写云端偏好快照。"
                    CloudConfirmAction.PULL_ALL_PREFS -> "将云端的通用与设备专属设置一并应用到本机（本地私有音频与相册路径仍受保护）。"
                    CloudConfirmAction.LOGOUT -> "仅清除本机登录态，全部本地待办与专注记录会完整保留。"
                    null -> ""
                },
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { confirmAction = null },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { confirmAction = null },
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
                            val act = confirmAction ?: return@Button
                            confirmAction = null
                            scope.launch {
                                when (act) {
                                    CloudConfirmAction.FORCE_PUSH -> {
                                        syncManager.syncNow(SyncMode.FORCE_PUSH_LOCAL)
                                            .onSuccess { snackbar?.show(it.summary) }
                                            .onFailure { snackbar?.show("覆盖失败：${it.message ?: "请检查网络"}") }
                                    }
                                    CloudConfirmAction.FORCE_PULL -> {
                                        syncManager.syncNow(SyncMode.FORCE_PULL_REMOTE)
                                            .onSuccess { snackbar?.show(it.summary) }
                                            .onFailure { snackbar?.show("拉取失败：${it.message ?: "请检查网络"}") }
                                    }
                                    CloudConfirmAction.PUSH_ALL_PREFS -> {
                                        syncManager.pushAllPreferencesIncludingDevice()
                                            .onSuccess { snackbar?.show(it) }
                                            .onFailure { snackbar?.show("推送失败：${it.message ?: "请检查网络"}") }
                                    }
                                    CloudConfirmAction.PULL_ALL_PREFS -> {
                                        syncManager.pullAllPreferencesIncludingDevice()
                                            .onSuccess { snackbar?.show(it) }
                                            .onFailure { snackbar?.show("拉取失败：${it.message ?: "请检查网络"}") }
                                    }
                                    CloudConfirmAction.LOGOUT -> {
                                        syncManager.logout()
                                        snackbar?.show("已退出云同步账号")
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "确认执行",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoIconBadge(
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    sizeDp: Int = 36,
    cornerDp: Int = 11,
) {
    val shape = remember(cornerDp) { ContinuousRoundedRectangle(cornerDp.dp) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(startColor, endColor))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size((sizeDp * 0.54f).dp),
        )
    }
}

@Composable
private fun BentoMiniCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            BentoIconBadge(
                icon = icon,
                startColor = startColor,
                endColor = endColor,
                sizeDp = 36,
                cornerDp = 11,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 复用型 G2 胶囊圆形账号头像（零 CircleShape，支持 Base64 图片与主题渐变徽标兜底）。 */
@Composable
fun CloudAccountAvatar(
    avatarBase64: String,
    displayName: String,
    sizeDp: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val bitmap = remember(avatarBase64) { CloudSyncManager.decodeAvatarBitmap(avatarBase64) }
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(ContinuousCapsule())
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        scheme.primary.copy(alpha = 0.90f),
                        scheme.primaryContainer.copy(alpha = 0.78f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "账号头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val initial = displayName.trim().take(1).uppercase()
            if (initial.isNotEmpty()) {
                NexioText(
                    text = initial,
                    fontSize = (sizeDp * 0.40f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onPrimary,
                    textAlign = TextAlign.Center,
                )
            } else {
                Icon(
                    imageVector = NexioIcons.CloudFill,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size((sizeDp * 0.46f).dp),
                )
            }
        }
    }
}
