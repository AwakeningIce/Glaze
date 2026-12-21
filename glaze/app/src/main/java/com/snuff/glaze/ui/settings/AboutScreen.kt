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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackground
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.R
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

private const val GITHUB_RELEASES_URL = "https://github.com/AwakeningIce/Glaze/releases"
private const val GITHUB_LATEST_API_URL = "https://api.github.com/repos/AwakeningIce/Glaze/releases/latest"

private data class UpdateCheckResult(
    val title: String,
    val body: String,
    val releaseUrl: String,
    val hasNewVersion: Boolean,
)

private suspend fun fetchLatestRelease(): UpdateCheckResult = withContext(Dispatchers.IO) {
    val conn = (URL(GITHUB_LATEST_API_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "Glaze-Android/${BuildConfig.VERSION_NAME}")
    }
    try {
        val code = conn.responseCode
        if (code == 404) {
            return@withContext UpdateCheckResult(
                title = "暂无发行版本",
                body = "当前 GitHub 仓库尚未发布任何 Release，请前往发包页查看。",
                releaseUrl = GITHUB_RELEASES_URL,
                hasNewVersion = false,
            )
        }
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val obj = Json.parseToJsonElement(text).jsonObject
        val tagName = obj["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
        val htmlUrl = obj["html_url"]?.jsonPrimitive?.content?.trim()
            ?.takeIf { it.isNotEmpty() } ?: GITHUB_RELEASES_URL
        val notes = obj["body"]?.jsonPrimitive?.content?.trim().orEmpty()

        val newer = isRemoteVersionNewer(tagName, BuildConfig.VERSION_NAME)
        if (newer) {
            UpdateCheckResult(
                title = "发现新版本 $tagName",
                body = buildString {
                    append("当前版本：${BuildConfig.VERSION_NAME}\n最新版本：$tagName")
                    if (notes.isNotBlank()) {
                        append("\n\n").append(notes.take(400))
                    }
                },
                releaseUrl = htmlUrl,
                hasNewVersion = true,
            )
        } else {
            UpdateCheckResult(
                title = "已是最新版本",
                body = "当前版本 ${BuildConfig.VERSION_NAME} 已是最新发行版（远端最新：$tagName）。",
                releaseUrl = htmlUrl,
                hasNewVersion = false,
            )
        }
    } finally {
        conn.disconnect()
    }
}

private fun isRemoteVersionNewer(remote: String, local: String): Boolean {
    fun parseParts(v: String): Pair<Boolean, List<Int>> {
        val lower = v.lowercase().removePrefix("v")
        val isRelease = !lower.contains("beta")
        val nums = Regex("\\d+").findAll(lower).map { it.value.toIntOrNull() ?: 0 }.toList()
        return isRelease to nums
    }
    if (remote.isBlank()) return false
    val (rRel, rNums) = parseParts(remote)
    val (lRel, lNums) = parseParts(local)
    val len = maxOf(rNums.size, lNums.size)
    for (i in 0 until len) {
        val r = rNums.getOrElse(i) { 0 }
        val l = lNums.getOrElse(i) { 0 }
        if (r != l) return r > l
    }
    return rRel && !lRel
}

/** 独立「关于应用」页：居中极光品牌展示 + 恒定组件库动态流光背景（不受背景开关影响）。 */
@Composable
fun AboutScreen(
    @Suppress("UNUSED_PARAMETER") useDynamicBg: Boolean,
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current

    var showInfoDialog by remember { mutableStateOf(false) }
    var showDiagDialog by remember { mutableStateOf(false) }
    var infoTitle by remember { mutableStateOf("") }
    var infoBody by remember { mutableStateOf("") }
    var infoActionUrl by remember { mutableStateOf<String?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }

    val settleTick = rememberScrollSettleTick(listState)
    val pageRecordKey = remember(isDark, settleTick) {
        listOf(isDark, settleTick)
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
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
                BgEffectBackground(
                    dynamicBackground = dynamicOn,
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
                                onClick = {
                                    if (checkingUpdate) return@ArrowPreference
                                    checkingUpdate = true
                                    scope.launch {
                                        val res = runCatching { fetchLatestRelease() }.getOrElse { err ->
                                            UpdateCheckResult(
                                                title = "检查更新失败",
                                                body = "无法连接到 GitHub 发包处（${err.javaClass.simpleName}），你可以直接前往发包页查看。",
                                                releaseUrl = GITHUB_RELEASES_URL,
                                                hasNewVersion = false,
                                            )
                                        }
                                        checkingUpdate = false
                                        infoTitle = res.title
                                        infoBody = res.body
                                        infoActionUrl = res.releaseUrl
                                        showInfoDialog = true
                                    }
                                },
                            )
                            ArrowPreference(
                                title = "GitHub 发包页",
                                endActions = {
                                    NexioText(
                                        text = "AwakeningIce/Glaze",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { uriHandler.openUri(GITHUB_RELEASES_URL) },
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
                                    infoBody = "Glaze 当前版本完全离线运行，所有待办、目标、习惯、专注记录、作息打卡与设置均仅保存在你的设备本地。\n\n应用不包含任何广告、统计埋点或第三方账号体系；你可以随时在「数据备份与导出」中通过 JSON 全量备份或 CSV 表格导出数据。"
                                    showInfoDialog = true
                                },
                            )
                        }
                    }

                    // 诊断与日志卡片
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                            colors = aboutCardColors,
                        ) {
                            ArrowPreference(
                                title = "运行诊断日志",
                                onClick = { showDiagDialog = true },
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
                                    text = "${BuildConfig.VERSION_NAME}：首个正式发行版。基于 NexioUI 与 SoftGlass 构建，包含待办与习惯管理、四套专注时钟与离线白噪音、时间轴与周/多维统计、液态玻璃四档材质及 GitHub Releases 更新检测。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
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
                title = "",
                largeTitle = "",
                showLargeTitle = false,
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = { _, _ ->
                    FlatIconButton(onClick = onBack) {
                        Icon(
                            imageVector = NexioIcons.ChevronBackward,
                            contentDescription = "返回",
                            tint = scheme.onSurface,
                        )
                    }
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
                    infoActionUrl = null
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    val targetUrl = infoActionUrl
                    if (!targetUrl.isNullOrBlank()) {
                        FlatTextButton(
                            text = "前往发包页",
                            onClick = {
                                showInfoDialog = false
                                uriHandler.openUri(targetUrl)
                            },
                            textColor = scheme.primary,
                        )
                    }
                    FlatTextButton(
                        text = "知道了",
                        onClick = { showInfoDialog = false },
                        textColor = if (infoActionUrl.isNullOrBlank()) scheme.primary else scheme.onSurfaceVariantActions,
                    )
                }
            }

            DiagLogDialog(
                show = showDiagDialog,
                pageBackdrop = pageBackdrop,
                onDismiss = { showDiagDialog = false },
            )
        }
    }
}
