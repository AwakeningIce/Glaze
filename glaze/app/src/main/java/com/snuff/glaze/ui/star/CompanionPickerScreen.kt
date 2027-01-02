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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.snuff.glaze.star.companion.CompanionCatalog
import com.snuff.glaze.star.companion.CompanionWaterCardSurface
import com.snuff.glaze.star.companion.StarCompanionSpec
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 5 只陪伴星灵选择器（实时实拍视频 GPU 软抠像 + 周期法线水波倒影卡片 + 轻触/拎起交互）。 */
@Composable
fun CompanionPickerScreen(
    activeCompanionId: String,
    showOnStar: Boolean,
    useDynamicBg: Boolean,
    onSelectCompanion: (String) -> Unit,
    onToggleShowOnStar: (Boolean) -> Unit,
    onOpenExpansionPacks: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()
    val activeSpec = CompanionCatalog.byId(activeCompanionId)
    var interactionHint by remember(activeSpec.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(interactionHint) {
        if (interactionHint != null) {
            delay(3200L)
            interactionHint = null
        }
    }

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
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, activeSpec.id, showOnStar, settleTick),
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
                        item(key = "companion_water_stage") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(272.dp)
                                    .continuousClip(24.dp)
                                    .continuousBackground(Color(0xFF070C1E), 24.dp),
                            ) {
                                CompanionWaterCardSurface(
                                    modifier = Modifier.fillMaxSize(),
                                    companion = activeSpec,
                                    isActive = true,
                                    onInteractionHint = { msg -> interactionHint = msg },
                                )
                                // 底部柔和暗渐变确保文字清晰可读
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xA6040918)),
                                            ),
                                        ),
                                )
                                // 右上角轻量操作提示胶囊
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                        .continuousBackground(Color(0x7A09122B), 999.dp)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    NexioText(
                                        text = "轻触互动 · 长按拎起",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White.copy(alpha = 0.86f),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    NexioText(
                                        text = "${activeSpec.name} · ${activeSpec.title}",
                                        style = NexioTheme.textStyles.body1,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                    )
                                    NexioText(
                                        text = "「${interactionHint ?: activeSpec.greeting}」",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = Color.White.copy(alpha = 0.84f),
                                    )
                                }
                            }
                        }

                        item(key = "companion_controls") {
                            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                SwitchPreference(
                                    title = "在星空湖畔显示陪伴星灵",
                                    summary = "轻触星灵会泛起问候气泡、音符与湖面涟漪",
                                    checked = showOnStar,
                                    onCheckedChange = onToggleShowOnStar,
                                )
                                ArrowPreference(
                                    title = "本地星空扩展资源包",
                                    summary = "管理 37 段实拍星灵动作与本地扩展资源",
                                    onClick = onOpenExpansionPacks,
                                )
                            }
                        }

                        items(CompanionCatalog.COMPANIONS, key = { it.id }) { spec ->
                            val selected = spec.id == activeSpec.id
                            CompanionListRow(
                                spec = spec,
                                selected = selected,
                                onSelect = { onSelectCompanion(spec.id) },
                            )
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
                title = "陪伴星灵",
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

@Composable
private fun CompanionListRow(
    spec: StarCompanionSpec,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val avatar by produceState<ImageBitmap?>(initialValue = null, key1 = spec.id) {
        value = withContext(Dispatchers.IO) {
            CompanionCatalog.loadLiftedBitmap(context, spec).asImageBitmap()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .continuousClip(16.dp)
                    .continuousBackground(
                        color = Color(0xFF0E1730),
                        cornerRadius = 16.dp,
                    )
                    .then(
                        if (selected) {
                            Modifier.continuousBackground(
                                color = Color(spec.primaryArgb).copy(alpha = 0.28f),
                                cornerRadius = 16.dp,
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                avatar?.let { img ->
                    Image(
                        bitmap = img,
                        contentDescription = spec.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioText(
                        text = spec.name,
                        style = NexioTheme.textStyles.body1,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .continuousBackground(
                                color = Color(spec.primaryArgb).copy(alpha = 0.16f),
                                cornerRadius = 999.dp,
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = "${spec.actionVideoAssets.size} 种动作",
                            style = NexioTheme.textStyles.footnote2,
                            color = Color(spec.primaryArgb),
                        )
                    }
                }
                NexioText(
                    text = spec.title,
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .continuousBackground(
                        color = if (selected) Color(spec.primaryArgb).copy(alpha = 0.22f) else scheme.surfaceContainerHigh,
                        cornerRadius = 999.dp,
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = if (selected) "陪伴中" else "选择",
                    style = NexioTheme.textStyles.footnote2,
                    color = if (selected) Color(spec.primaryArgb) else scheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
