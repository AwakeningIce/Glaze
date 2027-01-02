package com.snuff.glaze.ui.star

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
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
import com.snuff.glaze.star.astronomy.SolarPlanetCatalog
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick

/** 太阳系八大行星档案页（展示科普指标对比、故事并支持一键跳转实时 3D 行星舞台）。 */
@Composable
fun PlanetArchiveScreen(
    totalStars: Int,
    useDynamicBg: Boolean,
    onPreviewPlanet: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarH = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, totalStars, settleTick),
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
                        items(SolarPlanetCatalog.PLANETS, key = { it.id }) { planet ->
                            val recommendedUnlocked = totalStars >= planet.unlockStarsRequired
                            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        // 星球球体渐变徽标预览
                                        Canvas(modifier = Modifier.size(46.dp)) {
                                            val r = size.minDimension * 0.44f
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        Color(planet.atmosphereColorArgb),
                                                        Color(planet.baseColorArgb),
                                                        Color(planet.bandColorArgb),
                                                    ),
                                                    center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
                                                    radius = r * 1.4f,
                                                ),
                                                radius = r,
                                                center = center,
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = "${planet.nameZh} · ${planet.nameLatin}",
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            NexioText(
                                                text = planet.subtitle,
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .continuousBackground(
                                                    color = if (recommendedUnlocked) {
                                                        Color(planet.baseColorArgb).copy(alpha = 0.16f)
                                                    } else {
                                                        scheme.surfaceContainerHigh
                                                    },
                                                    cornerRadius = 999.dp,
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            NexioText(
                                                text = if (recommendedUnlocked) "已抵达" else "${planet.unlockStarsRequired} 星推荐",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (recommendedUnlocked) Color(planet.baseColorArgb) else scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }

                                    // 关键天文参数网格
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PlanetMetricChip("直径", planet.diameterKm, Modifier.weight(1f))
                                        PlanetMetricChip("距日", planet.distanceAu, Modifier.weight(1f))
                                        PlanetMetricChip("卫星", planet.moonsCount, Modifier.weight(1f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PlanetMetricChip("公转周期", planet.orbitPeriod, Modifier.weight(1f))
                                        PlanetMetricChip("自转周期", planet.rotationPeriod, Modifier.weight(1f))
                                    }

                                    NexioText(
                                        text = planet.story,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        FlatTextButton(
                                            text = "在星空中观赏 →",
                                            onClick = { onPreviewPlanet(planet.id) },
                                        )
                                    }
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
                title = "八大行星档案",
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
private fun PlanetMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = modifier
            .continuousBackground(scheme.surfaceContainerHigh, 12.dp)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
    }
}
