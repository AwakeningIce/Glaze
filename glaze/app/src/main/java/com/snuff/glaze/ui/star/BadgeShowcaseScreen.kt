package com.snuff.glaze.ui.star

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.snuff.glaze.data.model.BadgeMilestone
import com.snuff.glaze.data.model.StarMilestoneState
import com.snuff.glaze.star.badge.Badge3DSurface
import com.snuff.glaze.star.badge.BadgeAssetLoader
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 7 枚 PBR 双层玻璃 3D 徽章展厅。 */
@Composable
fun BadgeShowcaseScreen(
    milestoneState: StarMilestoneState,
    useDynamicBg: Boolean,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    var selectedBadge by remember {
        mutableStateOf(milestoneState.unlockedBadges.lastOrNull() ?: BadgeMilestone.DAY_0)
    }
    val selectedUnlocked = selectedBadge in milestoneState.unlockedBadges

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarH = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight

    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = scheme.surface) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, selectedBadge, settleTick),
                        mustRecord = { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f },
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .scrollEdge(listState, scrollBehavior)
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            top = topBarContentTopPadding(scrollBehavior),
                            start = 16.dp,
                            end = 16.dp,
                            bottom = navBottom + 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "badge_stage") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(256.dp)
                                    .continuousClip(24.dp)
                                    .continuousBackground(Color(0xFF070C1E), 24.dp),
                            ) {
                                Badge3DSurface(
                                    modifier = Modifier.fillMaxSize(),
                                    badge = selectedBadge,
                                    unlocked = selectedUnlocked,
                                    isActive = true,
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp),
                                ) {
                                    NexioText(
                                        text = "${selectedBadge.title} · 连续 ${selectedBadge.requiredDays} 天",
                                        style = NexioTheme.textStyles.body1,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                    )
                                    NexioText(
                                        text = if (selectedUnlocked) {
                                            "${selectedBadge.subtitle} · 拖动倾斜体验玻璃折射"
                                        } else {
                                            "尚未达成，保持连续打卡即可点亮双层玻璃徽章"
                                        },
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }

                        item(key = "streak_card") {
                            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        NexioText("当前总连胜", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariantSummary)
                                        NexioText(
                                            text = "${milestoneState.currentStreakDays} 天",
                                            style = NexioTheme.textStyles.title2,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.primary,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        NexioText("历史最佳 / 冻结缓冲", style = NexioTheme.textStyles.footnote2, color = scheme.onSurfaceVariantSummary)
                                        NexioText(
                                            text = "${milestoneState.bestStreakDays} 天 · ${if (milestoneState.isFrozen) "已触发冻结保护" else "缓冲就绪"}",
                                            style = NexioTheme.textStyles.body2,
                                            color = scheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        items(BadgeMilestone.entries, key = { it.name }) { badge ->
                            val unlocked = badge in milestoneState.unlockedBadges
                            val selected = badge == selectedBadge
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedBadge = badge },
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        BadgeStaticThumb(
                                            badge = badge,
                                            unlocked = unlocked,
                                            isDark = isDark,
                                            fallbackColor = if (unlocked) Color(badge.primaryColorArgb) else scheme.onSurfaceVariantSummary.copy(alpha = 0.25f),
                                        )
                                        Column {
                                            NexioText(
                                                text = "${badge.title}（${badge.requiredDays} 天）",
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                                color = scheme.onSurface,
                                            )
                                            NexioText(
                                                text = badge.subtitle,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = when {
                                            selected -> "展示中"
                                            unlocked -> "已解锁"
                                            else -> "未达成"
                                        },
                                        style = NexioTheme.textStyles.footnote2,
                                        color = if (selected || unlocked) scheme.primary else scheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                height = topBarH,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}
            CollapsibleTopAppBar(
                title = "3D 徽章展厅",
                scrollBehavior = scrollBehavior,
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            )
        }
    }
}

/** 列表用 512×512 HDR `.rgba.z` 静态玻璃徽章缩略图（零额外 EGL 上下文）。 */
@Composable
private fun BadgeStaticThumb(
    badge: BadgeMilestone,
    unlocked: Boolean,
    isDark: Boolean,
    fallbackColor: Color,
) {
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = badge.requiredDays) {
        value = withContext(Dispatchers.IO) {
            BadgeAssetLoader.loadStaticBadgeBitmap(context, badge.requiredDays)?.asImageBitmap()
        }
    }
    val lockedFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.18f) })
    }
    Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = imageBitmap
        if (bmp != null) {
            val imgModifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (unlocked) 1f else 0.38f }
            val filter = if (unlocked) null else lockedFilter
            Image(
                bitmap = bmp,
                contentDescription = badge.title,
                contentScale = ContentScale.Fit,
                colorFilter = filter,
                modifier = imgModifier,
            )
            // 深色模式按 StarPause 规范叠第二层 source-over，保持半透明玻璃高光通透
            if (isDark && unlocked) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = imgModifier,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .continuousBackground(color = fallbackColor, cornerRadius = 999.dp),
            )
        }
    }
}
