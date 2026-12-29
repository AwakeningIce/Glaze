package com.snuff.glaze.ui.breathe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeSecondaryGlassButton
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 1 分钟花瓣呼吸引导（12 秒一循环：4 秒吸气 / 2 秒屏息 / 6 秒呼气）。 */
@Composable
fun BreatheScreen(
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val bgBackdrop = rememberGlazeSampleBackdrop()
    val auroraVersion = rememberGlazeAuroraVersion()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current
    val bgMustRecord: (() -> Boolean)? = null

    var running by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    val totalSec = 60

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (elapsedSec < totalSec) {
            delay(1000L)
            elapsedSec++
        }
        running = false
    }

    val cyclePos = elapsedSec % 12
    val (guideText, targetScale, animDuration) = when {
        !running && elapsedSec >= totalSec -> Triple("小憩完成，感到放松了吗？", 0.55f, 900)
        !running -> Triple("放下手机，跟着花瓣深呼吸", 0.55f, 800)
        cyclePos in 0..3 -> Triple("慢慢吸气…", 1.0f, 3800)
        cyclePos in 4..5 -> Triple("轻轻屏息…", 1.0f, 600)
        else -> Triple("缓缓呼气…", 0.48f, 5600)
    }

    val petalScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = animDuration),
        label = "PetalScale",
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = bgBackdrop,
                        recordKey = listOf(isDark, auroraVersion),
                        mustRecord = bgMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = true,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            // 顶部标准顶栏（与全站二级页视觉完全一致）
            CollapsibleTopAppBar(
                title = "小憩呼吸",
                showLargeTitle = false,
                titleStartAligned = isTabletWidth(),
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = bgBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )

            // 中央花瓣呼吸动画
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Canvas(modifier = Modifier.size(260.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxOrbit = size.minDimension * 0.24f * petalScale
                    val petalRadius = size.minDimension * 0.22f * (0.72f + 0.28f * petalScale)
                    val count = 6
                    for (i in 0 until count) {
                        val angle = (i * (360.0 / count) + petalScale * 45.0) * PI / 180.0
                        val px = center.x + (cos(angle) * maxOrbit).toFloat()
                        val py = center.y + (sin(angle) * maxOrbit).toFloat()
                        drawCircle(
                            color = scheme.primary.copy(alpha = 0.22f),
                            radius = petalRadius,
                            center = Offset(px, py),
                        )
                    }
                    drawCircle(
                        color = scheme.primary.copy(alpha = 0.42f),
                        radius = size.minDimension * 0.14f * petalScale,
                        center = center,
                    )
                }

                NexioText(
                    text = guideText,
                    style = NexioTheme.textStyles.title3,
                    color = scheme.onSurface,
                )
                NexioText(
                    text = "剩余 ${(totalSec - elapsedSec).coerceAtLeast(0)} 秒",
                    style = NexioTheme.textStyles.body2,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 24.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 24.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding() + 28.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            ) {
                GlazeSecondaryGlassButton(
                    text = "重置",
                    onClick = {
                        running = false
                        elapsedSec = 0
                    },
                    backdrop = bgBackdrop,
                    modifier = Modifier.widthIn(min = 132.dp, max = 160.dp),
                )
                TextButton(
                    text = if (running) "暂停" else if (elapsedSec >= totalSec) "再来一次" else "开始小憩",
                    onClick = {
                        if (elapsedSec >= totalSec) elapsedSec = 0
                        running = !running
                    },
                    backdrop = bgBackdrop,
                    primary = true,
                    modifier = Modifier.widthIn(min = 132.dp, max = 160.dp),
                )
            }
        }
    }
}
