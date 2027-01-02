package com.snuff.glaze.ui.star

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.audio.StarChimeSynth
import com.snuff.glaze.star.crystal.CrystalShowcaseSurface
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop

/** 5 颗稀有宝石星 3D 物理折射展示台（6 次内部全内反射 + RGB 色散 + 点击火彩音阶）。 */
@Composable
fun GemShowcaseScreen(
    starRecords: List<StarCollectionRecord>,
    initialGemName: String,
    qualityLevel: StarQualityLevel,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val context = LocalContext.current
    val themeIsDark = scheme.background.red < 0.5f
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.25f)

    // 状态栏图标颜色已统一上提至 GlazeApp.kt 顶层唯一事实源管理，避免转场 onDispose 互相覆盖
    val scrollBehavior = rememberSharedScrollBehavior()
    val ownedGems = remember(starRecords) { starRecords.mapNotNull { it.rareGemType }.toSet() }

    val initialGem = remember(initialGemName) {
        runCatching { RareGemType.valueOf(initialGemName) }.getOrNull() ?: RareGemType.PARAIBA
    }
    var activeGem by remember { mutableStateOf(initialGem) }
    val unlocked = activeGem in ownedGems

    LaunchedEffect(activeGem) {
        if (unlocked) {
            StarChimeSynth.playRareGemFanfare(activeGem)
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFF060A18),
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 3D 全屏宝石舞台
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF060A18))
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(activeGem, unlocked),
                    ),
            ) {
                CrystalShowcaseSurface(
                    modifier = Modifier.fillMaxSize(),
                    gem = activeGem,
                    locked = !unlocked,
                    qualityLevel = qualityLevel,
                    interactive = true,
                    playTapSound = true,
                    isActive = true,
                )
            }

            // 顶栏（深色主题上下文确保深青绿宝石舞台上标题与返回箭头高对比度清晰）
            NexioTheme(
                isDark = true,
                colorScheme = NexioDarkColorScheme.copy(primary = scheme.primary),
            ) {
                CollapsibleTopAppBar(
                    title = "稀有宝石展台",
                    showLargeTitle = false,
                    scrollBehavior = scrollBehavior,
                    startAction = { backdropAlpha, shadowAlpha ->
                        IconButton(
                            onClick = onBack,
                            backdrop = pageBackdrop,
                            icon = NexioIcons.ChevronBackward,
                            contentDescription = "返回",
                            iconOffset = DpOffset((-2).dp, 0.dp),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                )
            }

            // 底部宝石信息卡与 5 颗宝石切换器
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = navBottom + 18.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTheme(
                    isDark = true,
                    colorScheme = NexioDarkColorScheme.copy(primary = scheme.primary),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RareGemType.entries.forEach { gem ->
                            val selected = gem == activeGem
                            val owned = gem in ownedGems
                            Button(
                                onClick = { activeGem = gem },
                                cornerRadius = 999.dp,
                                minHeight = 36.dp,
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                colors = if (selected) {
                                    ButtonDefaults.buttonColors(
                                        color = Color(gem.colorArgb).copy(alpha = 0.36f),
                                        contentColor = Color.White,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        color = Color(0xCC121B36),
                                        contentColor = Color.White.copy(alpha = 0.85f),
                                    )
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .continuousBackground(
                                                color = if (owned) Color(gem.colorArgb) else Color.White.copy(alpha = 0.42f),
                                                cornerRadius = 999.dp,
                                            ),
                                    )
                                    NexioText(
                                        text = gem.title,
                                        style = NexioTheme.textStyles.footnote1,
                                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                        color = Color.White.copy(alpha = if (selected) 1f else 0.85f),
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(color = Color(0xB80E1834)),
                    insideMargin = PaddingValues(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = "${activeGem.title} · ${activeGem.starName}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                            NexioText(
                                text = if (unlocked) "已点亮" else "预览中（未掉落）",
                                style = NexioTheme.textStyles.footnote2,
                                color = Color(activeGem.accentArgb),
                            )
                        }
                        NexioText(
                            text = activeGem.story,
                            style = NexioTheme.textStyles.footnote1,
                            color = Color.White.copy(alpha = 0.80f),
                        )
                        NexioText(
                            text = "拖动 360° 旋转切面观察火彩折射 · 轻触晶面演奏泛音",
                            style = NexioTheme.textStyles.footnote2,
                            color = Color.White.copy(alpha = 0.56f),
                        )
                    }
                }
            }

            // 顶部占位安全区提示高度参考
            Box(Modifier.padding(top = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight))
        }
    }
}
