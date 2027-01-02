package com.snuff.glaze.ui.timer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.snuff.glaze.audio.spectrum.OfflineSpectrumExtractor

/**
 * 专注页 6 频段离线频谱律动条（30fps 查表采样，零 FFT CPU 开销；暂停/静音/沉浸时自动停帧 0 FPS）。
 */
@Composable
fun FocusSpectrumVisualizer(
    isActive: Boolean,
    accentColor: Color,
    sampleBands: (FloatArray) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val bands = remember { FloatArray(OfflineSpectrumExtractor.BAND_COUNT) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive) {
        if (!isActive) {
            bands.fill(0f)
            frameTick++
            return@LaunchedEffect
        }
        var lastNs = 0L
        val frameIntervalNs = 33_000_000L // ~30 fps
        while (true) {
            withFrameNanos { nowNs ->
                if (nowNs - lastNs >= frameIntervalNs) {
                    lastNs = nowNs
                    if (sampleBands(bands)) {
                        frameTick++
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .width(126.dp)
            .height(28.dp),
    ) {
        // 读取 tick 触发重绘，零对象分配
        @Suppress("UNUSED_EXPRESSION")
        frameTick
        val count = OfflineSpectrumExtractor.BAND_COUNT
        val gap = 6.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
        val minH = 4.dp.toPx()
        val maxH = size.height
        val brush = Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.92f),
                accentColor.copy(alpha = 0.40f),
            ),
        )
        for (i in 0 until count) {
            val v = bands[i].coerceIn(0f, 1f)
            val h = minH + (maxH - minH) * v
            val x = i * (barW + gap)
            val y = (size.height - h) * 0.5f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
            )
        }
    }
}
