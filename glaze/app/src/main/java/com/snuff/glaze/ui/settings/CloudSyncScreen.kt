package com.snuff.glaze.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.Copy
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Lock
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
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
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.sync.CloudSyncUiState
import com.snuff.glaze.sync.SyncBackendType
import com.snuff.glaze.sync.SyncMode
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.launch

private enum class CloudConfirmAction {
    FORCE_PUSH,
    FORCE_PULL,
    PUSH_ALL_PREFS,
    PULL_ALL_PREFS,
    LOGOUT,
}

/**
 * 账号与云同步管理页（严格遵循 NexioUI + SoftGlass 双无环兄弟层采样规范）。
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
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    // 双无环兄弟采样层：bgBackdrop 仅服务页面内 SegmentedControl / ChoiceChip，pageBackdrop 仅供顶栏与弹窗
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()

    // 未登录表单状态：0=账号登录, 1=注册账号, 2=口令直登
    var authTab by remember { mutableIntStateOf(0) }
    var selectedBackend by remember(syncState.backend) { mutableStateOf(syncState.backend) }
    var githubRepo by remember(syncState.githubRepo) { mutableStateOf(syncState.githubRepo) }
    var githubBranch by remember(syncState.githubBranch) { mutableStateOf(syncState.githubBranch) }
    var githubToken by remember { mutableStateOf("") }
    var giteeRepo by remember(syncState.giteeRepo) { mutableStateOf(syncState.giteeRepo) }
    var giteeBranch by remember(syncState.giteeBranch) { mutableStateOf(syncState.giteeBranch) }
    var giteeToken by remember { mutableStateOf("") }
    var webDavUrl by remember(syncState.webDavUrl) { mutableStateOf(syncState.webDavUrl) }
    var webDavUser by remember(syncState.webDavUser) { mutableStateOf(syncState.webDavUser) }
    var webDavPass by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var transferCodeInput by remember { mutableStateOf("") }
    var expandBuiltInConfig by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }
    val hasBuiltInGitHub = BuildConfig.BUILTIN_GITHUB_TOKEN.isNotBlank()
    val hasBuiltInGitee = BuildConfig.BUILTIN_GITEE_TOKEN.isNotBlank()

    // 已登录弹窗状态
    var showNicknameDialog by remember { mutableStateOf(false) }
    var editingNickname by remember { mutableStateOf("") }
    var showTransferDialog by remember { mutableStateOf(false) }
    var transferVerifyPwd by remember { mutableStateOf("") }
    var generatedTransferCode by remember { mutableStateOf("") }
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
            // 兄弟层 1：纯背景层，供页面内玻璃分段栏与芯片安全采样（零自采样）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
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
                                options = listOf("账号登录", "注册账号", "口令直登"),
                                selectedIndex = authTab,
                                onSelect = { authTab = it },
                                backdrop = bgBackdrop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (authTab == 2) {
                            item(key = "transfer_login_card") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(16.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        NexioText(
                                            text = "跨设备口令直登",
                                            style = NexioTheme.textStyles.headline2,
                                            color = scheme.onSurface,
                                        )
                                        NexioText(
                                            text = "在已登录设备中生成 GLAZE-AUTH-V1 口令串，粘贴到此处并输入账号密码即可自动配置并同步。",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                        TextField(
                                            value = transferCodeInput,
                                            onValueChange = { transferCodeInput = it },
                                            label = "登录口令串（GLAZE-AUTH-V1:...）",
                                            useLabelAsPlaceholder = true,
                                            minLines = 2,
                                            maxLines = 4,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        TextField(
                                            value = password,
                                            onValueChange = { password = it },
                                            label = "账号密码（用于解密口令）",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Button(
                                            onClick = {
                                                if (actionBusy || syncState.syncing) return@Button
                                                scope.launch {
                                                    actionBusy = true
                                                    val res = syncManager.loginWithTransferCode(transferCodeInput, password)
                                                    actionBusy = false
                                                    res.onSuccess { r ->
                                                        transferCodeInput = ""
                                                        password = ""
                                                        snackbar?.show("登录成功：${r.summary}")
                                                    }.onFailure { err ->
                                                        snackbar?.show(err.message ?: "口令登录失败")
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColorsPrimary(),
                                            enabled = !actionBusy && !syncState.syncing,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            NexioText(
                                                text = if (actionBusy) "正在验证并同步…" else "解析口令并登录",
                                                style = NexioTheme.textStyles.button,
                                                color = scheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "backend_picker_card") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(16.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        NexioText(
                                            text = "选择同步服务",
                                            style = NexioTheme.textStyles.headline2,
                                            color = scheme.onSurface,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            SyncBackendType.entries.forEach { b ->
                                                GlazeChoiceChip(
                                                    label = b.label,
                                                    selected = selectedBackend == b,
                                                    onClick = { selectedBackend = b },
                                                    backdrop = bgBackdrop,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        when (selectedBackend) {
                                            SyncBackendType.GITHUB -> {
                                                if (hasBuiltInGitHub && !expandBuiltInConfig) {
                                                    BuiltInBackendHintRow(
                                                        label = "已内置私有库 ${githubRepo.ifBlank { CloudSyncUiState.DEFAULT_GITHUB_REPO }}，免填令牌",
                                                        onCustomize = { expandBuiltInConfig = true },
                                                    )
                                                } else {
                                                    TextField(
                                                        value = githubRepo,
                                                        onValueChange = { githubRepo = it },
                                                        label = "GitHub 私有仓库（owner/repo）",
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    TextField(
                                                        value = githubBranch,
                                                        onValueChange = { githubBranch = it },
                                                        label = "分支",
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    TextField(
                                                        value = githubToken,
                                                        onValueChange = { githubToken = it },
                                                        label = if (hasBuiltInGitHub) "自定义 GitHub Token（留空沿用内置）" else "GitHub Token（需 Contents 读写权限）",
                                                        useLabelAsPlaceholder = true,
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    NexioText(
                                                        text = "私有库已为你预填 AwakeningIce/glaze-cloud，填入仅授权该仓库的 Fine-grained Token 即可免费使用；国内网络不佳时可切换至「Gitee」。",
                                                        style = NexioTheme.textStyles.footnote2,
                                                        color = scheme.onSurfaceVariantActions,
                                                    )
                                                }
                                            }
                                            SyncBackendType.GITEE -> {
                                                if (hasBuiltInGitee && !expandBuiltInConfig) {
                                                    BuiltInBackendHintRow(
                                                        label = "已内置 Gitee 私有库 ${giteeRepo.ifBlank { CloudSyncUiState.DEFAULT_GITEE_REPO }}，免填令牌",
                                                        onCustomize = { expandBuiltInConfig = true },
                                                    )
                                                } else {
                                                    TextField(
                                                        value = giteeRepo,
                                                        onValueChange = { giteeRepo = it },
                                                        label = "Gitee 私有仓库（owner/repo）",
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    TextField(
                                                        value = giteeBranch,
                                                        onValueChange = { giteeBranch = it },
                                                        label = "分支",
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    TextField(
                                                        value = giteeToken,
                                                        onValueChange = { giteeToken = it },
                                                        label = if (hasBuiltInGitee) "自定义 Gitee 私人令牌（留空沿用内置）" else "Gitee 私人令牌（需 projects 权限）",
                                                        useLabelAsPlaceholder = true,
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    NexioText(
                                                        text = "Gitee 国内直连高速稳定，适合国内网络环境；在 Gitee「设置 → 私人令牌」创建并填入即可。",
                                                        style = NexioTheme.textStyles.footnote2,
                                                        color = scheme.onSurfaceVariantActions,
                                                    )
                                                }
                                            }
                                            SyncBackendType.WEBDAV -> {
                                                TextField(
                                                    value = webDavUrl,
                                                    onValueChange = { webDavUrl = it },
                                                    label = "WebDAV 地址（https://...）",
                                                    useLabelAsPlaceholder = true,
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                TextField(
                                                    value = webDavUser,
                                                    onValueChange = { webDavUser = it },
                                                    label = "WebDAV 账号",
                                                    useLabelAsPlaceholder = true,
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                TextField(
                                                    value = webDavPass,
                                                    onValueChange = { webDavPass = it },
                                                    label = "WebDAV 密码 / 应用密码",
                                                    useLabelAsPlaceholder = true,
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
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
                                            text = if (authTab == 1) "创建云同步账号" else "登录云同步账号",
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
                                                        val res = syncManager.testConnection(
                                                            backend = selectedBackend,
                                                            githubRepo = githubRepo,
                                                            githubBranch = githubBranch,
                                                            githubToken = githubToken,
                                                            giteeRepo = giteeRepo,
                                                            giteeBranch = giteeBranch,
                                                            giteeToken = giteeToken,
                                                            webDavUrl = webDavUrl,
                                                            webDavUser = webDavUser,
                                                            webDavPass = webDavPass,
                                                        )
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
                                                                githubRepo = githubRepo,
                                                                githubBranch = githubBranch,
                                                                githubToken = githubToken,
                                                                giteeRepo = giteeRepo,
                                                                giteeBranch = giteeBranch,
                                                                giteeToken = giteeToken,
                                                                webDavUrl = webDavUrl,
                                                                webDavUser = webDavUser,
                                                                webDavPass = webDavPass,
                                                                rawUsername = username,
                                                                rawNickname = nickname,
                                                                password = password,
                                                            )
                                                        } else {
                                                            syncManager.loginAccount(
                                                                backend = selectedBackend,
                                                                githubRepo = githubRepo,
                                                                githubBranch = githubBranch,
                                                                githubToken = githubToken,
                                                                giteeRepo = giteeRepo,
                                                                giteeBranch = giteeBranch,
                                                                giteeToken = giteeToken,
                                                                webDavUrl = webDavUrl,
                                                                webDavUser = webDavUser,
                                                                webDavPass = webDavPass,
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
                                        text = "同步范围：待办集、待办 / 目标 / 习惯、子步骤、标签、习惯打卡、未来倒计时、专注记录、作息打卡、定时提醒与格言（共 10 张业务表）、昵称头像，以及可选分层同步的跨端通用偏好。凭证经 Android Keystore 加密存储。",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                        lineHeight = 19.sp,
                                    )
                                }
                            }
                        }
                    } else {
                        // === 已登录态 ===
                        item(key = "profile_header_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(18.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        CloudAccountAvatar(
                                            avatarBase64 = syncState.avatarBase64,
                                            displayName = syncState.nickname.ifBlank { syncState.username },
                                            sizeDp = 62,
                                            modifier = Modifier.clickable(enabled = !actionBusy) {
                                                avatarPicker.launch("image/*")
                                            },
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                NexioText(
                                                    text = syncState.nickname.ifBlank { syncState.username },
                                                    style = NexioTheme.textStyles.title3,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = scheme.onSurface,
                                                )
                                                Icon(
                                                    imageVector = NexioIcons.Edit,
                                                    contentDescription = "编辑昵称",
                                                    tint = scheme.onSurfaceVariantActions,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clickable {
                                                            editingNickname = syncState.nickname.ifBlank { syncState.username }
                                                            showNicknameDialog = true
                                                        },
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                NexioText(
                                                    text = "@${syncState.username}",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = scheme.onSurfaceVariantSummary,
                                                )
                                                GlazeTag(text = syncState.backend.label)
                                            }
                                            NexioText(
                                                text = "点击头像可更换并自动跨设备同步",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        }
                                    }

                                    // 同步状态摘要
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(ContinuousRoundedRectangle(14.dp))
                                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val timeText = if (syncState.syncing) {
                                                "正在与云端双向合并…"
                                            } else {
                                                CloudSyncManager.formatSyncTime(syncState.lastSyncAt)
                                            }
                                            NexioText(
                                                text = timeText,
                                                style = NexioTheme.textStyles.footnote1,
                                                fontWeight = FontWeight.Medium,
                                                color = if (syncState.lastSyncError.isNotBlank()) scheme.error else scheme.onSurface,
                                            )
                                            val detailText = when {
                                                syncState.lastSyncError.isNotBlank() -> syncState.lastSyncError
                                                syncState.lastSyncMessage.isNotBlank() -> syncState.lastSyncMessage
                                                else -> "云端与本地均已就绪"
                                            }
                                            NexioText(
                                                text = detailText,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (syncState.lastSyncError.isNotBlank()) scheme.error else scheme.onSurfaceVariantSummary,
                                            )
                                            if (syncState.syncing) {
                                                ProgressBar(
                                                    progress = 0.6f,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (syncState.syncing) return@Button
                                            scope.launch {
                                                val res = syncManager.syncNow(SyncMode.MERGE)
                                                res.onSuccess { snackbar?.show(it.summary) }
                                                    .onFailure { snackbar?.show("同步失败：${it.message ?: "请检查网络"}") }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                        enabled = !syncState.syncing,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.Refresh,
                                                contentDescription = null,
                                                tint = scheme.onPrimary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            NexioText(
                                                text = if (syncState.syncing) "正在同步…" else "立即双向同步",
                                                style = NexioTheme.textStyles.button,
                                                color = scheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "auto_sync_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("自动同步策略")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    SwitchPreference(
                                        checked = syncState.autoSyncEnabled,
                                        onCheckedChange = { on -> scope.launch { syncManager.setAutoSyncEnabled(on) } },
                                        title = "智能自动同步",
                                        summary = "启动、切后台与本地改动后自动静默合并",
                                    )
                                    SwitchPreference(
                                        checked = syncState.wifiOnlyAutoSync,
                                        onCheckedChange = { on -> scope.launch { syncManager.setWifiOnlyAutoSync(on) } },
                                        title = "仅在 Wi-Fi 下自动同步",
                                        summary = "避免移动网络消耗流量，手动同步不受限制",
                                        enabled = syncState.autoSyncEnabled,
                                    )
                                }
                            }
                        }

                        item(key = "layered_prefs_sync_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("偏好分层云同步")
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .cardContentSize(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    SwitchPreference(
                                        checked = syncState.syncPreferencesEnabled,
                                        onCheckedChange = { on -> scope.launch { syncManager.setSyncPreferencesEnabled(on) } },
                                        title = "同步跨端通用偏好",
                                        summary = "主题配色、DIY 时钟、计时规则、待办与统计自定义",
                                    )
                                    BasicComponent(
                                        title = "设备专属偏好保持独立",
                                        summary = "玻璃材质档位、极光背景与平板侧栏手机/平板各自保留",
                                    )
                                    CardExpand(visible = syncState.syncPreferencesEnabled) {
                                        Column(Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = "推送全部设置至云端",
                                                summary = "包含材质、极光与侧栏等设备专属偏好",
                                                onClick = { confirmAction = CloudConfirmAction.PUSH_ALL_PREFS },
                                            )
                                            ArrowPreference(
                                                title = "从云端拉取全部设置",
                                                summary = "将通用与设备专属设置一并应用到本机",
                                                onClick = { confirmAction = CloudConfirmAction.PULL_ALL_PREFS },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "device_and_endpoint_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("跨设备与云端配置")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    BasicComponent(
                                        title = "当前同步目标",
                                        endActions = {
                                            NexioText(
                                                text = when (syncState.backend) {
                                                    SyncBackendType.GITHUB -> syncState.githubRepo
                                                    SyncBackendType.GITEE -> syncState.giteeRepo
                                                    SyncBackendType.WEBDAV -> syncState.webDavUser.ifBlank { "WebDAV" }
                                                },
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        },
                                    )
                                    ArrowPreference(
                                        title = "生成跨设备登录口令",
                                        summary = "给平板或其他手机粘贴免配直登",
                                        onClick = {
                                            transferVerifyPwd = ""
                                            generatedTransferCode = ""
                                            showTransferDialog = true
                                        },
                                    )
                                    ArrowPreference(
                                        title = "测试云端连接",
                                        onClick = {
                                            scope.launch {
                                                val res = syncManager.testCurrentConnection()
                                                res.onSuccess { snackbar?.show(it) }
                                                    .onFailure { snackbar?.show("连接失败：${it.message ?: "请检查配置"}") }
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        item(key = "advanced_emergency_group") {
                            Column(Modifier.fillMaxWidth()) {
                                SmallTitle("冲突应急与账号")
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(vertical = 2.dp),
                                ) {
                                    ArrowPreference(
                                        title = "强制用本地覆盖云端",
                                        summary = "以当前设备 10 张业务表为准覆写远端快照",
                                        onClick = { confirmAction = CloudConfirmAction.FORCE_PUSH },
                                    )
                                    ArrowPreference(
                                        title = "强制用云端覆盖本地",
                                        summary = "清空当前本地业务表并拉取云端快照",
                                        onClick = { confirmAction = CloudConfirmAction.FORCE_PULL },
                                    )
                                    ArrowPreference(
                                        title = "退出当前账号",
                                        summary = "仅清除本机登录态与凭证，保留全部本地数据",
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

            // 编辑昵称弹窗
            OverlayDialog(
                show = showNicknameDialog,
                title = "修改昵称",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showNicknameDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = editingNickname,
                        onValueChange = { editingNickname = it },
                        label = "输入新昵称",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { showNicknameDialog = false },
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
                                showNicknameDialog = false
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

            // 生成跨设备登录口令弹窗
            OverlayDialog(
                show = showTransferDialog,
                title = "跨设备登录口令",
                summary = "输入当前账号密码，生成加密口令串（GLAZE-AUTH-V1）供平板或其他设备粘贴免配直登。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showTransferDialog = false },
                onDismissFinished = {
                    transferVerifyPwd = ""
                    generatedTransferCode = ""
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (generatedTransferCode.isEmpty()) {
                        TextField(
                            value = transferVerifyPwd,
                            onValueChange = { transferVerifyPwd = it },
                            label = "请输入当前账号密码",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = NexioIcons.Lock,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariantActions,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(12.dp),
                            colors = CardDefaults.defaultColors(
                                color = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
                            ),
                        ) {
                            NexioText(
                                text = generatedTransferCode,
                                style = NexioTheme.textStyles.footnote2,
                                color = scheme.onSurface,
                                maxLines = 6,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { showTransferDialog = false },
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = "关闭",
                                style = NexioTheme.textStyles.button,
                                color = scheme.onSecondaryVariant,
                            )
                        }
                        if (generatedTransferCode.isEmpty()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        syncManager.generateTransferCode(transferVerifyPwd)
                                            .onSuccess { generatedTransferCode = it }
                                            .onFailure { snackbar?.show(it.message ?: "生成失败") }
                                    }
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.weight(1f),
                            ) {
                                NexioText(
                                    text = "生成口令",
                                    style = NexioTheme.textStyles.button,
                                    color = scheme.onPrimary,
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("GlazeTransferCode", generatedTransferCode))
                                    snackbar?.show("已复制加密登录口令")
                                    showTransferDialog = false
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Copy,
                                        contentDescription = null,
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    NexioText(
                                        text = "复制口令",
                                        style = NexioTheme.textStyles.button,
                                        color = scheme.onPrimary,
                                    )
                                }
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
                    CloudConfirmAction.FORCE_PULL -> "将清空本机 10 张业务表并以云端快照为准重建，此操作不可撤销。"
                    CloudConfirmAction.PUSH_ALL_PREFS -> "将以本机的全部设置（含玻璃材质、极光背景与平板侧栏等设备专属偏好）覆写云端偏好快照。"
                    CloudConfirmAction.PULL_ALL_PREFS -> "将云端的通用与设备专属设置一并应用到本机（本地私有音频与相册路径仍受保护）。"
                    CloudConfirmAction.LOGOUT -> "仅清除本机登录态与加密凭证，全部本地待办与专注记录会完整保留。"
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

/** 自用免填变体下显示的紧凑内置配置提示行（可点击「自定义」展开输入框）。 */
@Composable
private fun BuiltInBackendHintRow(
    label: String,
    onCustomize: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(scheme.tertiaryContainer.copy(alpha = 0.65f))
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = scheme.primary,
            modifier = Modifier.weight(1f),
        )
        FlatTextButton(
            text = "自定义",
            onClick = onCustomize,
        )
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
