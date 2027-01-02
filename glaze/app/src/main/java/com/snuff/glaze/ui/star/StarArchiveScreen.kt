package com.snuff.glaze.ui.star

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.star.astronomy.StarryCatalog
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick

/** 88 星座完整图鉴档案页（支持搜索、季节筛选、天文简介展开与一键在星空中定位）。 */
@Composable
fun StarArchiveScreen(
    starRecords: List<StarCollectionRecord>,
    useDynamicBg: Boolean,
    onFocusInSky: (Int) -> Unit = {},
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    var query by remember { mutableStateOf("") }
    var selectedSeason by remember { mutableStateOf("全部") }

    val countByIndex = remember(starRecords) {
        starRecords.groupingBy { it.constellationIndex }.eachCount()
    }
    val completedCount = remember(countByIndex) {
        countByIndex.values.count { it >= StarConstellationCatalog.STARS_PER_CONSTELLATION }
    }
    val seasons = listOf("全部", "春", "夏", "秋", "冬", "南")

    val filtered = remember(query, selectedSeason) {
        val q = query.trim().lowercase()
        StarryCatalog.CONSTELLATIONS.filter { c ->
            val matchSeason = selectedSeason == "全部" || c.seasonGroup == selectedSeason
            val matchQuery = q.isEmpty() ||
                c.nameZh.lowercase().contains(q) ||
                c.nameLatin.lowercase().contains(q) ||
                c.summary.lowercase().contains(q)
            matchSeason && matchQuery
        }
    }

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
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, query, selectedSeason, completedCount, settleTick),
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "archive_summary") {
                            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NexioText(
                                            text = "已完成 $completedCount / 88 座星座",
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                        )
                                        NexioText(
                                            text = "共 ${starRecords.size} 颗星",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.primary,
                                        )
                                    }
                                    TextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        label = "搜索星座中文名、拉丁名或简介",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        seasons.forEach { season ->
                                            GlazeChoiceChip(
                                                label = if (season == "南") "南天" else season,
                                                selected = selectedSeason == season,
                                                onClick = { selectedSeason = season },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(filtered, key = { it.index }) { info ->
                            val lit = (countByIndex[info.index] ?: 0)
                                .coerceAtMost(StarConstellationCatalog.STARS_PER_CONSTELLATION)
                            val done = lit >= StarConstellationCatalog.STARS_PER_CONSTELLATION
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            NexioText(
                                                text = "${info.index + 1}. ${info.nameZh} · ${info.nameLatin}",
                                                style = NexioTheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                            )
                                            NexioText(
                                                text = "${if (info.seasonGroup == "南") "南天" else "${info.seasonGroup}季"} · 已点亮 $lit/${StarConstellationCatalog.STARS_PER_CONSTELLATION}",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .continuousBackground(
                                                    color = if (done) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                                                    cornerRadius = 999.dp,
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            NexioText(
                                                text = if (done) "已点亮" else if (lit > 0) "进行中" else "待解锁",
                                                style = NexioTheme.textStyles.footnote2,
                                                color = if (done) scheme.primary else scheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                    NexioText(
                                        text = info.summary,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        FlatTextButton(
                                            text = "在星空中定位 →",
                                            onClick = { onFocusInSky(info.index) },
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
                title = "88 星座档案",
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
