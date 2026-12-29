package com.snuff.glaze.ui.settings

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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackgroundWithPreset
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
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
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.LocalGlazeAuroraPreset
import com.snuff.glaze.update.AppUpdater
import com.snuff.glaze.update.UpdateChannel

private data class ThanksEntry(
    val name: String,
    val author: String,
    val url: String,
)

private val SPECIAL_THANKS = listOf(
    ThanksEntry("NexioUI", "HaoZai000", "https://github.com/HaoZai000/NexioUI"),
    ThanksEntry("SoftGlass", "HaoZai000", "https://github.com/HaoZai000/SoftGlass"),
    ThanksEntry("compose-miuix-ui", "Yukonga", "https://github.com/compose-miuix-ui/miuix"),
    ThanksEntry("Kotlinx Coroutines", "JetBrains", "https://github.com/Kotlin/kotlinx.coroutines"),
    ThanksEntry("Jetpack Compose", "Google", "https://developer.android.com/compose"),
)

/** 独立「关于应用」页：恒定动态极光背景 + 居中品牌 Hero + 精简信息卡 + 可折叠特别致谢 + 极简版权脚注。 */
@Composable
fun AboutScreen(
    @Suppress("UNUSED_PARAMETER") useDynamicBg: Boolean,
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
    updateChannel: UpdateChannel = UpdateChannel.GITEE,
    giteeReleaseRepo: String = AppUpdater.DEFAULT_GITEE_REPO,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val embedded = LocalEmbeddedInSplitPane.current
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current

    var showInfoDialog by remember { mutableStateOf(false) }
    var infoTitle by remember { mutableStateOf("") }
    var infoBody by remember { mutableStateOf("") }
    var thanksExpanded by remember { mutableStateOf(true) }

    val settleTick = rememberScrollSettleTick(listState)
    val topBarMaterial = rememberTopBarMaterialState(scrollBehavior)
    val showScrolledTitle by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    val pageRecordKey = remember(isDark, thanksExpanded, settleTick) {
        listOf(isDark, thanksExpanded, settleTick)
    }
    val pageMustRecord = remember(listState, scrollBehavior, topBarMaterial) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f || topBarMaterial.alpha() > 0.01f }
    }

    val aboutCardColors = CardDefaults.defaultColors(
        color = if (isDark) {
            scheme.surfaceContainer.copy(alpha = 0.80f)
        } else {
            scheme.surfaceContainer.copy(alpha = 0.88f)
        },
    )

    val repoUrl = remember(updateChannel, giteeReleaseRepo) {
        if (updateChannel == UpdateChannel.GITHUB) {
            "https://github.com/${AppUpdater.DEFAULT_GITHUB_REPO}"
        } else {
            val clean = giteeReleaseRepo.trim().trim('/').ifEmpty { AppUpdater.DEFAULT_GITEE_REPO }
            "https://gitee.com/$clean"
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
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
                        bottom = 36.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 居中品牌 Hero
                    item(key = "about_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp, bottom = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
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
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = 1.38f
                                            scaleY = 1.38f
                                        },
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
                                style = NexioTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    // 精简核心信息卡片
                    item(key = "about_info_card") {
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
                            ArrowPreference(
                                title = "项目仓库",
                                onClick = { uriHandler.openUri(repoUrl) },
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
                                    infoTitle = "开源协议"
                                    infoBody = "Glaze 遵循 GNU Affero General Public License v3.0 (AGPL-3.0) 开源协议，源代码托管于 GitHub 与 Gitee。\n\n公开版本严格不包含任何私有仓库令牌，可自行检阅构建。"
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
                                    infoBody = "Glaze 默认完全离线运行，所有待办、目标、习惯、专注记录、作息打卡与设置均保存在你的设备本地。\n\n登录「账号与云同步」后，仅同步至你本人指定的 GitHub / Gitee 私有仓库或 WebDAV；应用不包含任何广告、统计埋点或第三方托管服务。"
                                    showInfoDialog = true
                                },
                            )
                            ArrowPreference(
                                title = "欢迎引导",
                                onClick = onReplayOnboarding,
                            )
                        }
                    }

                    // 可折叠「特别致谢」卡片（左蓝字项目名 + 右灰字作者，点击跳转）
                    item(key = "about_thanks_card") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cardContentSize(),
                            insideMargin = PaddingValues(vertical = 4.dp),
                            colors = aboutCardColors,
                        ) {
                            val headerInteraction = remember { MutableInteractionSource() }
                            val headerSink = remember { SinkFeedback() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = headerInteraction,
                                        indication = headerSink,
                                    ) { thanksExpanded = !thanksExpanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NexioText(
                                    text = "特别致谢",
                                    style = NexioTheme.textStyles.headline2,
                                    color = scheme.onSurface,
                                )
                                Icon(
                                    imageVector = NexioIcons.ChevronForward,
                                    contentDescription = if (thanksExpanded) "收起特别致谢" else "展开特别致谢",
                                    tint = scheme.onSurfaceVariantActions,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(if (thanksExpanded) -90f else 90f),
                                )
                            }

                            CardExpand(visible = thanksExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                ) {
                                    SPECIAL_THANKS.forEach { item ->
                                        val rowInteraction = remember { MutableInteractionSource() }
                                        val rowSink = remember { SinkFeedback() }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(
                                                    interactionSource = rowInteraction,
                                                    indication = rowSink,
                                                ) { uriHandler.openUri(item.url) }
                                                .padding(horizontal = 16.dp, vertical = 11.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            NexioText(
                                                text = item.name,
                                                style = NexioTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                color = scheme.primary,
                                            )
                                            NexioText(
                                                text = item.author,
                                                style = NexioTheme.textStyles.body2,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 极简居中版权脚注
                    item(key = "about_footer") {
                        NexioText(
                            text = "© 2026 Glaze · Awakening_Ice\n通透、专注、克制的个人时间空间",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp),
                        )
                    }
                }
            }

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
                title = "关于应用",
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
        }
    }
}
