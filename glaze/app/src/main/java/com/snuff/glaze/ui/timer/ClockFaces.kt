package com.snuff.glaze.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.backdrop.shadow.glassShadow
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockColorModule
import com.snuff.glaze.data.model.ClockDiyConfig
import com.snuff.glaze.data.model.ClockFontModule
import com.snuff.glaze.data.model.ClockFrameModule
import com.snuff.glaze.data.model.ClockLayoutModule
import com.snuff.glaze.data.model.ClockProgressModule
import com.snuff.glaze.data.model.ClockStyle
import com.snuff.glaze.ui.components.glazeContinuousBorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val CLOCK_GLASS_SHADER_KEY = "GlazeClockGlassSurfaceShader"

/**
 * 统一 SoftGlass 时钟玻璃底座。
 *
 * - 当存在 [backdrop] 且当前材质档位开启玻璃效果时，使用 `drawBackdrop` + `blur` + `applySoftGlass`
 *   真实折射背后的极光或相册壁纸，并自动随柔光 / 液态 / 磨砂 / 纯色档位实时切换；
 * - 无 [backdrop] 或处于纯色档时，优雅降级为通透多层渐变底 + 轻柔冰晶描边。
 */
@Composable
fun GlazeClockGlassSurface(
    shape: Shape,
    cornerRadius: Dp,
    isDark: Boolean,
    backdrop: GlassBackdrop?,
    modifier: Modifier = Modifier,
    smoked: Boolean = false,
    shadowRadius: Dp = 14.dp,
    shadowOffsetY: Dp = 6.dp,
    shadowAlpha: Float = 0.12f,
    surfaceTint: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val materialLevel = NexioMaterial.level
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled() && backdrop != null
    val effectiveDark = isDark || smoked
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val glassBlur = NexioMaterial.glassBlurDp()
    val glassStyle = remember(effectiveDark, materialLevel) {
        NexioMaterial.chromeGlassStyle(
            isDark = effectiveDark,
            fill = ThemeFill,
            tone = BrightTone,
        )
    }
    val overlayColor = surfaceTint ?: when {
        smoked -> Color(0xFF10131A).copy(alpha = if (glassEffectsOn) 0.54f else 0.90f)
        isDark -> Color.White.copy(alpha = if (glassEffectsOn) 0.05f else 0.08f)
        else -> Color.White.copy(alpha = if (glassEffectsOn) 0.16f else 0.78f)
    }
    val highlightAlpha = when {
        smoked -> 0.16f
        isDark -> 0.14f
        else -> 0.62f
    }
    val effects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, glassStyle, cornerRadius) {
        {
            if (glassEffectsOn) {
                blur((glassBlur * 0.85f).dp.toPx())
                runtimeShaderEffect(
                    key = CLOCK_GLASS_SHADER_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                        radiusPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f),
                    )
                }
            }
        }
    }
    val highlightGradient = remember(highlightAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = highlightAlpha * 0.35f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.04f),
            ),
        )
    }
    val tintDraw: DrawScope.() -> Unit = remember(overlayColor, highlightGradient) {
        {
            drawRect(overlayColor)
            drawRect(brush = highlightGradient)
        }
    }

    val shadowColor = if (effectiveDark) {
        Color.Black.copy(alpha = (shadowAlpha * 2.2f).coerceAtMost(0.42f))
    } else {
        Color(0xFF1A2438).copy(alpha = shadowAlpha)
    }

    Box(
        modifier = modifier.glassShadow(
            binding = null,
            glassShape = shapeBlock,
            radius = shadowRadius,
            color = shadowColor,
            offset = DpOffset(0.dp, shadowOffsetY),
            padding = shadowRadius + 8.dp,
        ),
    ) {
        if (NexioMaterial.glassEffectsEnabled() && backdrop != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBackdrop(
                        backdrop = backdrop,
                        shadow = null,
                        shape = shapeBlock,
                        effects = effects,
                        onDrawSurface = tintDraw,
                        melt = false,
                        meltBinding = null,
                    )
                    .glazeContinuousBorder(
                        width = 0.7.dp,
                        color = Color.White.copy(alpha = highlightAlpha),
                        cornerRadius = cornerRadius,
                    ),
                contentAlignment = contentAlignment,
                content = content,
            )
        } else {
            val fallbackBg = when {
                smoked -> Color(0xFF161922).copy(alpha = 0.90f)
                isDark -> Color(0xFF222630).copy(alpha = 0.86f)
                else -> Color.White.copy(alpha = 0.82f)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                fallbackBg,
                                lerp(fallbackBg, if (effectiveDark) Color.Black else Color(0xFFEEF1F7), 0.18f),
                            ),
                        ),
                    )
                    .glazeContinuousBorder(
                        width = 0.9.dp,
                        color = if (effectiveDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.88f),
                        cornerRadius = cornerRadius,
                    ),
                contentAlignment = contentAlignment,
                content = content,
            )
        }
    }
}

@Composable
fun ClockFaceDisplay(
    style: ClockStyle,
    seconds: Int,
    progress: Float,
    flipFreqSeconds: Int,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    showProgressRing: Boolean = true,
    compact: Boolean = false,
    diyConfig: ClockDiyConfig = ClockDiyConfig(),
    backdrop: GlassBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    val freq = flipFreqSeconds.coerceAtLeast(1)
    val quantizedSec = if (style == ClockStyle.FLIP && freq > 1) {
        (seconds / freq) * freq
    } else seconds

    val h = quantizedSec / 3600
    val m = (quantizedSec % 3600) / 60
    val s = quantizedSec % 60
    val timeText = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    val clampedProgress = progress.coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (style) {
            ClockStyle.MODERN -> ModernGlassClockFace(
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                showRing = showProgressRing,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.FLIP -> FlipGlassClockFace(
                hours = h,
                minutes = m,
                seconds = s,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.DIAL -> DialGlassClockFace(
                seconds = seconds,
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.DIGITAL -> DigitalSmokedClockFace(
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.ORBIT -> OrbitGlassClockFace(
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.TYPO -> TypoGlassClockFace(
                hours = h,
                minutes = m,
                seconds = s,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.CAPSULE -> CapsuleGlassClockFace(
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.STACKED -> StackedGlassClockFace(
                hours = h,
                minutes = m,
                seconds = s,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.DOT_MATRIX -> DotMatrixGlassClockFace(
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.GLASS_PILL -> GlassPillSplitClockFace(
                hours = h,
                minutes = m,
                seconds = s,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
            ClockStyle.CUSTOM -> DiyClockFace(
                config = diyConfig,
                hours = h,
                minutes = m,
                seconds = s,
                rawSeconds = seconds,
                timeText = timeText,
                progress = clampedProgress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                backdrop = backdrop,
            )
        }
    }
}

// ============================================================================
// 10 套深度结合 SoftGlass 的高定预设
// ============================================================================

/** 1. 柔光光环：大尺寸玻璃圆盘 + 内部径向极光高光 + 双层渐变进度弧 + 优雅等宽大字。 */
@Composable
private fun ModernGlassClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    showRing: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val diameter = if (compact) 172.dp else 258.dp
    val capsule = remember { ContinuousCapsule() }

    Box(modifier = Modifier.size(diameter), contentAlignment = Alignment.Center) {
        GlazeClockGlassSurface(
            shape = capsule,
            cornerRadius = diameter / 2,
            isDark = isDark,
            backdrop = backdrop,
            shadowRadius = if (compact) 14.dp else 22.dp,
            shadowOffsetY = if (compact) 6.dp else 10.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (showRing) {
                HaloProgressRing(
                    progress = progress,
                    accentColor = accentColor,
                    subtleColor = subtleColor,
                    isDark = isDark,
                    strokeDp = if (compact) 4.dp else 5.5.dp,
                    insetDp = if (compact) 11.dp else 16.dp,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NexioText(
                    text = timeText,
                    style = NexioTheme.textStyles.title1.copy(
                        fontSize = if (compact) {
                            if (timeText.length > 5) 26.sp else 36.sp
                        } else {
                            if (timeText.length > 5) 42.sp else 58.sp
                        },
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-1).sp,
                    ),
                    color = textColor,
                )
                Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
                PercentBadge(progress = progress, accentColor = accentColor, compact = compact)
            }
        }
    }
}

/** 2. 液态翻页：两枚独立 SoftGlass 玻璃翻页卡 + 镜面高光上半叶 + 精致铰链凹口。 */
@Composable
private fun FlipGlassClockFace(
    hours: Int,
    minutes: Int,
    seconds: Int,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val cardW = if (hours > 0) (if (compact) 64.dp else 94.dp) else (if (compact) 84.dp else 124.dp)
    val cardH = if (hours > 0) (if (compact) 80.dp else 118.dp) else (if (compact) 104.dp else 150.dp)
    val corner = if (compact) 20.dp else 26.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            if (hours > 0) {
                GlassFlipCard(
                    value = "%02d".format(hours),
                    width = cardW,
                    height = cardH,
                    corner = corner,
                    textColor = textColor,
                    isDark = isDark,
                    backdrop = backdrop,
                    compact = compact,
                )
                ColonDots(seconds = seconds, color = accentColor, pulse = true, compact = compact)
            }
            GlassFlipCard(
                value = "%02d".format(minutes),
                width = cardW,
                height = cardH,
                corner = corner,
                textColor = textColor,
                isDark = isDark,
                backdrop = backdrop,
                compact = compact,
            )
            ColonDots(seconds = seconds, color = accentColor, pulse = true, compact = compact)
            GlassFlipCard(
                value = "%02d".format(seconds),
                width = cardW,
                height = cardH,
                corner = corner,
                textColor = textColor,
                isDark = isDark,
                backdrop = backdrop,
                compact = compact,
            )
        }
        SlimProgressBar(
            progress = progress,
            accentColor = accentColor,
            subtleColor = subtleColor,
            width = if (compact) 148.dp else 220.dp,
        )
    }
}

@Composable
private fun GlassFlipCard(
    value: String,
    width: Dp,
    height: Dp,
    corner: Dp,
    textColor: Color,
    isDark: Boolean,
    backdrop: GlassBackdrop?,
    compact: Boolean,
) {
    val shape = remember(corner) { ContinuousRoundedRectangle(corner) }
    val hingeColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)

    GlazeClockGlassSurface(
        shape = shape,
        cornerRadius = corner,
        isDark = isDark,
        backdrop = backdrop,
        shadowRadius = if (compact) 10.dp else 16.dp,
        shadowOffsetY = if (compact) 5.dp else 8.dp,
        modifier = Modifier.size(width, height),
    ) {
        // 下半叶微深阴影营造真实机械翻页层次
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .align(Alignment.BottomCenter)
                .background(if (isDark) Color.Black.copy(alpha = 0.18f) else Color(0xFF1A2438).copy(alpha = 0.04f)),
        )
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 5 }) togetherWith
                    (fadeOut(tween(180)) +
                        slideOutVertically(tween(180)) { it / 5 })
            },
            label = "GlassFlipCard",
        ) { digit ->
            NexioText(
                text = digit,
                style = NexioTheme.textStyles.title1.copy(
                    fontSize = when {
                        compact && width >= 76.dp -> 40.sp
                        compact -> 31.sp
                        width >= 112.dp -> 62.sp
                        else -> 46.sp
                    },
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-1.5).sp,
                ),
                color = textColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val midY = size.height / 2f
                    val seamColor = if (isDark) Color.Black.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.11f)
                    val seamHighlight = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.65f)
                    val seamStroke = 1.2.dp.toPx()
                    val highlightOffset = 1.1.dp.toPx()
                    val highlightStroke = 0.8.dp.toPx()
                    val notchW = 3.5.dp.toPx()
                    val notchH = if (compact) 8.dp.toPx() else 12.dp.toPx()
                    val notchSize = Size(notchW, notchH)
                    val notchRadius = CornerRadius(2.dp.toPx())
                    val notchTop = midY - notchH / 2f
                    onDrawBehind {
                        drawLine(
                            color = seamColor,
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = seamStroke,
                        )
                        drawLine(
                            color = seamHighlight,
                            start = Offset(0f, midY + highlightOffset),
                            end = Offset(size.width, midY + highlightOffset),
                            strokeWidth = highlightStroke,
                        )
                        drawRoundRect(
                            color = hingeColor,
                            topLeft = Offset(0f, notchTop),
                            size = notchSize,
                            cornerRadius = notchRadius,
                        )
                        drawRoundRect(
                            color = hingeColor,
                            topLeft = Offset(size.width - notchW, notchTop),
                            size = notchSize,
                            cornerRadius = notchRadius,
                        )
                    }
                },
        )
    }
}

/** 3. 琉璃表盘：全通透 SoftGlass 琉璃表盘 + 60 刻度 + 锥形分针 + 尾针秒针 + 底部玻璃胶囊。 */
@Composable
private fun DialGlassClockFace(
    seconds: Int,
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val dialSize = if (compact) 142.dp else 238.dp
    val capsule = remember { ContinuousCapsule() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
    ) {
        GlazeClockGlassSurface(
            shape = capsule,
            cornerRadius = dialSize / 2,
            isDark = isDark,
            backdrop = backdrop,
            shadowRadius = if (compact) 14.dp else 20.dp,
            shadowOffsetY = if (compact) 6.dp else 9.dp,
            modifier = Modifier.size(dialSize),
        ) {
            DialTicksAndHands(
                seconds = seconds,
                progress = progress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
                showHands = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        GlazeClockGlassSurface(
            shape = capsule,
            cornerRadius = 99.dp,
            isDark = isDark,
            backdrop = backdrop,
            shadowRadius = 8.dp,
            shadowOffsetY = 3.dp,
            shadowAlpha = 0.08f,
            modifier = Modifier
                .width(if (compact) 78.dp else 108.dp)
                .height(if (compact) 28.dp else 34.dp),
        ) {
            NexioText(
                text = timeText,
                style = NexioTheme.textStyles.footnote1.copy(
                    fontSize = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = textColor,
            )
        }
    }
}

/** 4. 烟熏辉光：半透明烟熏暗玻面板 + 双层柔光七段 LED 数字管。 */
@Composable
private fun DigitalSmokedClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val panelW = if (timeText.length > 5) (if (compact) 232.dp else 326.dp) else (if (compact) 202.dp else 288.dp)
    val panelH = if (compact) 94.dp else 134.dp
    val corner = if (compact) 24.dp else 30.dp
    val shape = remember(corner) { ContinuousRoundedRectangle(corner) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        GlazeClockGlassSurface(
            shape = shape,
            cornerRadius = corner,
            isDark = true,
            smoked = true,
            backdrop = backdrop,
            shadowRadius = if (compact) 16.dp else 24.dp,
            shadowOffsetY = if (compact) 8.dp else 12.dp,
            shadowAlpha = 0.22f,
            modifier = Modifier.size(panelW, panelH),
        ) {
            // 极微细水平光栅线增加烟熏仪表的精致感（drawWithCache 静态缓存，零每帧分配）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val step = 4.dp.toPx()
                        val lineColor = Color.White.copy(alpha = 0.025f)
                        val lineStroke = 0.8.dp.toPx()
                        onDrawBehind {
                            var y = step
                            while (y < size.height) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = lineStroke,
                                )
                                y += step
                            }
                        }
                    },
            )
            SevenSegmentDisplay(
                timeText = timeText,
                activeColor = lerp(accentColor, Color.White, if (isDark) 0.14f else 0.22f),
                glowColor = accentColor,
                dimColor = Color.White.copy(alpha = 0.06f),
                compact = compact,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 18.dp else 24.dp),
            )
        }
        SlimProgressBar(
            progress = progress,
            accentColor = accentColor,
            subtleColor = if (isDark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.2f),
            width = if (compact) 144.dp else 210.dp,
        )
    }
}

/** 5. 星轨日晷：内嵌 SoftGlass 核心玻璃圆盘 + 双同心星轨 + 渐变彗星尾迹 + 绕轨发光星体。 */
@Composable
private fun OrbitGlassClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val sizeDp = if (compact) 184.dp else 272.dp
    val coreDp = if (compact) 128.dp else 192.dp
    val capsule = remember { ContinuousCapsule() }

    Box(modifier = Modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        OrbitRingOverlay(
            progress = progress,
            accentColor = accentColor,
            subtleColor = subtleColor,
            isDark = isDark,
            compact = compact,
            modifier = Modifier.fillMaxSize(),
        )
        GlazeClockGlassSurface(
            shape = capsule,
            cornerRadius = coreDp / 2,
            isDark = isDark,
            backdrop = backdrop,
            shadowRadius = 12.dp,
            shadowOffsetY = 4.dp,
            shadowAlpha = 0.10f,
            modifier = Modifier.size(coreDp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NexioText(
                    text = timeText,
                    style = NexioTheme.textStyles.title1.copy(
                        fontSize = if (compact) {
                            if (timeText.length > 5) 23.sp else 32.sp
                        } else {
                            if (timeText.length > 5) 38.sp else 50.sp
                        },
                        fontWeight = FontWeight.Light,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.5.sp,
                    ),
                    color = textColor,
                )
                Spacer(Modifier.height(4.dp))
                PercentBadge(progress = progress, accentColor = accentColor, compact = compact)
            }
        }
    }
}

/** 6. 海报大字：瑞士杂志重黑排版 + 独立悬浮小玻璃卡秒数与百分比 + 底部极细流光进度条。 */
@Composable
private fun TypoGlassClockFace(
    hours: Int,
    minutes: Int,
    seconds: Int,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val mainText = if (hours > 0) "%d:%02d".format(hours, minutes) else "%02d".format(minutes)
    val secText = "%02d".format(seconds)
    val cardCorner = if (compact) 16.dp else 20.dp
    val secShape = remember(cardCorner) { ContinuousRoundedRectangle(cardCorner) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
        ) {
            NexioText(
                text = mainText,
                style = NexioTheme.textStyles.title1.copy(
                    fontSize = if (compact) {
                        if (hours > 0) 62.sp else 86.sp
                    } else {
                        if (hours > 0) 88.sp else 124.sp
                    },
                    fontWeight = FontWeight.Black,
                    lineHeight = if (compact) 78.sp else 114.sp,
                    letterSpacing = (-4).sp,
                    fontFeatureSettings = "tnum",
                ),
                color = textColor,
            )
            GlazeClockGlassSurface(
                shape = secShape,
                cornerRadius = cardCorner,
                isDark = isDark,
                backdrop = backdrop,
                shadowRadius = 10.dp,
                shadowOffsetY = 5.dp,
                shadowAlpha = 0.11f,
                modifier = Modifier.size(
                    width = if (compact) 58.dp else 78.dp,
                    height = if (compact) 74.dp else 98.dp,
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = secText,
                        style = NexioTheme.textStyles.title2.copy(
                            fontSize = if (compact) 26.sp else 36.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = accentColor,
                    )
                    NexioText(
                        text = "${(progress * 100).toInt()}%",
                        style = NexioTheme.textStyles.footnote2.copy(
                            fontSize = if (compact) 9.sp else 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = subtleColor,
                    )
                }
            }
        }
        SlimProgressBar(
            progress = progress,
            accentColor = accentColor,
            subtleColor = subtleColor,
            width = if (compact) 186.dp else 268.dp,
        )
    }
}

/** 7. 液态胶囊：宽体 SoftGlass 长胶囊 + 内部柔和极光液位（低进度圆润无硬切）。 */
@Composable
private fun CapsuleGlassClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val capsuleW = if (compact) 228.dp else 314.dp
    val capsuleH = if (compact) 92.dp else 124.dp
    val capsule = remember { ContinuousCapsule() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        GlazeClockGlassSurface(
            shape = capsule,
            cornerRadius = capsuleH / 2,
            isDark = isDark,
            backdrop = backdrop,
            shadowRadius = if (compact) 14.dp else 20.dp,
            shadowOffsetY = if (compact) 6.dp else 9.dp,
            modifier = Modifier.size(capsuleW, capsuleH),
        ) {
            FluidFillOverlay(
                progress = progress,
                accentColor = accentColor,
                isDark = isDark,
                shape = capsule,
                modifier = Modifier.fillMaxSize(),
            )
            NexioText(
                text = timeText,
                style = NexioTheme.textStyles.title1.copy(
                    fontSize = if (compact) {
                        if (timeText.length > 5) 29.sp else 38.sp
                    } else {
                        if (timeText.length > 5) 42.sp else 54.sp
                    },
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-1).sp,
                ),
                color = textColor,
            )
        }
        PercentBadge(
            progress = progress,
            accentColor = accentColor,
            compact = compact,
            prefix = "已完成 ",
        )
    }
}

/** 8. 双行堆叠（新增）：杂志衬线双行错落堆叠 + SoftGlass 方卡底座 + 主题流光渐变秒数。 */
@Composable
private fun StackedGlassClockFace(
    hours: Int,
    minutes: Int,
    seconds: Int,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val cardW = if (compact) 168.dp else 238.dp
    val cardH = if (compact) 166.dp else 236.dp
    val corner = if (compact) 34.dp else 44.dp
    val shape = remember(corner) { ContinuousRoundedRectangle(corner) }
    val topText = if (hours > 0) "%02d:%02d".format(hours, minutes) else "%02d".format(minutes)
    val botText = "%02d".format(seconds)
    val accentBrush = remember(accentColor, isDark) {
        Brush.linearGradient(
            colors = listOf(
                accentColor,
                lerp(accentColor, if (isDark) Color.White else Color(0xFF8B5CF6), 0.35f),
            ),
        )
    }

    GlazeClockGlassSurface(
        shape = shape,
        cornerRadius = corner,
        isDark = isDark,
        backdrop = backdrop,
        shadowRadius = if (compact) 14.dp else 22.dp,
        shadowOffsetY = if (compact) 6.dp else 10.dp,
        modifier = Modifier.size(cardW, cardH),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 18.dp else 26.dp, vertical = if (compact) 16.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NexioText(
                    text = topText,
                    style = NexioTheme.textStyles.title1.copy(
                        fontSize = if (compact) (if (hours > 0) 40.sp else 58.sp) else (if (hours > 0) 56.sp else 82.sp),
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif,
                        lineHeight = if (compact) 54.sp else 76.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-2).sp,
                    ),
                    color = textColor,
                )
                NexioText(
                    text = botText,
                    style = NexioTheme.textStyles.title1.copy(
                        fontSize = if (compact) 50.sp else 72.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        lineHeight = if (compact) 48.sp else 68.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-2).sp,
                        brush = accentBrush,
                    ),
                    color = accentColor,
                )
            }
            SlimProgressBar(
                progress = progress,
                accentColor = accentColor,
                subtleColor = subtleColor,
                width = if (compact) 96.dp else 142.dp,
            )
        }
    }
}

/** 9. 点阵像素（新增）：烟熏暗玻面板 + 精密 5×7 圆点矩阵 LED 数字 + 底部点阵进度灯带。 */
@Composable
private fun DotMatrixGlassClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val panelW = if (timeText.length > 5) (if (compact) 244.dp else 334.dp) else (if (compact) 214.dp else 296.dp)
    val panelH = if (compact) 104.dp else 142.dp
    val corner = if (compact) 26.dp else 32.dp
    val shape = remember(corner) { ContinuousRoundedRectangle(corner) }
    val activeDot = lerp(accentColor, Color.White, if (isDark) 0.16f else 0.28f)

    GlazeClockGlassSurface(
        shape = shape,
        cornerRadius = corner,
        isDark = true,
        smoked = true,
        backdrop = backdrop,
        shadowRadius = if (compact) 16.dp else 24.dp,
        shadowOffsetY = if (compact) 8.dp else 12.dp,
        shadowAlpha = 0.22f,
        modifier = Modifier.size(panelW, panelH),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 16.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            DotMatrixDisplay(
                timeText = timeText,
                activeColor = activeDot,
                glowColor = accentColor,
                dimColor = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
            DotProgressStrip(
                progress = progress,
                activeColor = activeDot,
                dimColor = Color.White.copy(alpha = 0.12f),
                dotCount = 16,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(if (compact) 6.dp else 8.dp),
            )
        }
    }
}

/** 10. 分体晶块（新增）：每位数字独立 SoftGlass 方晶块，极致展现液态玻璃折射层次。 */
@Composable
private fun GlassPillSplitClockFace(
    hours: Int,
    minutes: Int,
    seconds: Int,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val tileW = if (hours > 0) (if (compact) 34.dp else 48.dp) else (if (compact) 46.dp else 66.dp)
    val tileH = if (hours > 0) (if (compact) 54.dp else 76.dp) else (if (compact) 72.dp else 104.dp)
    val corner = if (compact) 14.dp else 20.dp
    val digits = buildList {
        if (hours > 0) {
            add("%02d".format(hours))
        }
        add("%02d".format(minutes))
        add("%02d".format(seconds))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
        ) {
            digits.forEachIndexed { groupIdx, pair ->
                if (groupIdx > 0) {
                    ColonDots(seconds = seconds, color = accentColor, pulse = true, compact = compact)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
                    pair.forEach { ch ->
                        GlassDigitTile(
                            digit = ch.toString(),
                            width = tileW,
                            height = tileH,
                            corner = corner,
                            textColor = textColor,
                            isDark = isDark,
                            backdrop = backdrop,
                            compact = compact,
                            font = ClockFontModule.MODERN_SANS,
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SlimProgressBar(
                progress = progress,
                accentColor = accentColor,
                subtleColor = subtleColor,
                width = if (compact) 124.dp else 182.dp,
            )
            PercentBadge(progress = progress, accentColor = accentColor, compact = compact)
        }
    }
}

// ============================================================================
// 自由 DIY 模块化组装引擎（6 维积木任意组合）
// ============================================================================

@Composable
private fun DiyClockFace(
    config: ClockDiyConfig,
    hours: Int,
    minutes: Int,
    seconds: Int,
    rawSeconds: Int,
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    backdrop: GlassBackdrop?,
) {
    val smoked = config.frame == ClockFrameModule.SMOKED_PANEL
    val effectiveDark = isDark || smoked
    val fontFamily = when (config.font) {
        ClockFontModule.MODERN_SANS -> FontFamily.SansSerif
        ClockFontModule.LIGHT_ELEGANT -> FontFamily.SansSerif
        ClockFontModule.MONO_TECH -> FontFamily.Monospace
        ClockFontModule.EDITORIAL_SERIF -> FontFamily.Serif
        ClockFontModule.BOLD_POSTER -> FontFamily.SansSerif
    }
    val fontWeight = when (config.font) {
        ClockFontModule.MODERN_SANS -> FontWeight.SemiBold
        ClockFontModule.LIGHT_ELEGANT -> FontWeight.Light
        ClockFontModule.MONO_TECH -> FontWeight.Medium
        ClockFontModule.EDITORIAL_SERIF -> FontWeight.SemiBold
        ClockFontModule.BOLD_POSTER -> FontWeight.Black
    }
    val primaryInk = when (config.color) {
        ClockColorModule.AUTO_INK -> if (smoked) Color.White else textColor
        ClockColorModule.ACCENT_GRADIENT -> accentColor
        ClockColorModule.DUOTONE -> if (smoked) Color.White else textColor
        ClockColorModule.GLASS_FROST -> if (effectiveDark) Color.White.copy(alpha = 0.94f) else lerp(textColor, Color.White, 0.25f)
        ClockColorModule.NEON_GLOW -> lerp(accentColor, Color.White, 0.22f)
    }
    val secondaryInk = when (config.color) {
        ClockColorModule.AUTO_INK -> if (smoked) Color.White.copy(alpha = 0.85f) else textColor
        ClockColorModule.ACCENT_GRADIENT -> lerp(accentColor, if (effectiveDark) Color.White else Color(0xFF7C3AED), 0.35f)
        ClockColorModule.DUOTONE -> accentColor
        ClockColorModule.GLASS_FROST -> primaryInk
        ClockColorModule.NEON_GLOW -> lerp(accentColor, Color.White, 0.14f)
    }
    val gradientBrush = remember(config.color, accentColor, effectiveDark) {
        if (config.color == ClockColorModule.ACCENT_GRADIENT) {
            Brush.linearGradient(
                colors = listOf(
                    accentColor,
                    lerp(accentColor, if (effectiveDark) Color.White else Color(0xFF8B5CF6), 0.40f),
                ),
            )
        } else {
            null
        }
    }
    val scaleFactor = config.scale.coerceIn(0.85f, 1.20f)
    val dimDotColor = if (effectiveDark) Color.White.copy(alpha = 0.08f) else textColor.copy(alpha = 0.08f)
    val hasCircleFrame = config.frame == ClockFrameModule.GLASS_CIRCLE
    val useSlimBar = config.progress == ClockProgressModule.SLIM_BAR
    val useRingOverlay = config.progress == ClockProgressModule.HALO_RING ||
        config.progress == ClockProgressModule.ORBIT_STAR ||
        config.progress == ClockProgressModule.DIAL_TICKS

    val mainBody: @Composable () -> Unit = {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scaleFactor
                scaleY = scaleFactor
            },
            contentAlignment = Alignment.Center,
        ) {
            when (config.layout) {
                ClockLayoutModule.INLINE -> {
                    val baseSize = if (compact) {
                        if (timeText.length > 5) 24.sp else (if (hasCircleFrame) 34.sp else 40.sp)
                    } else {
                        if (timeText.length > 5) 38.sp else (if (hasCircleFrame) 52.sp else 62.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hMin = if (hours > 0) "%d:%02d".format(hours, minutes) else "%02d".format(minutes)
                        NexioText(
                            text = hMin,
                            style = buildDiyTextStyle(baseSize, fontFamily, fontWeight, gradientBrush),
                            color = primaryInk,
                        )
                        if (config.colonPulse) {
                            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                            ColonDots(seconds = rawSeconds, color = secondaryInk, pulse = true, compact = compact)
                            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                        } else {
                            NexioText(
                                text = ":",
                                style = buildDiyTextStyle(baseSize, fontFamily, fontWeight, gradientBrush),
                                color = secondaryInk,
                            )
                        }
                        NexioText(
                            text = "%02d".format(seconds),
                            style = buildDiyTextStyle(baseSize, fontFamily, fontWeight, gradientBrush),
                            color = secondaryInk,
                        )
                    }
                }
                ClockLayoutModule.STACKED -> {
                    val topStr = if (hours > 0) "%02d:%02d".format(hours, minutes) else "%02d".format(minutes)
                    val topSize = if (compact) (if (hours > 0) 32.sp else 46.sp) else (if (hours > 0) 48.sp else 68.sp)
                    val botSize = if (compact) 44.sp else 64.sp
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NexioText(
                            text = topStr,
                            style = buildDiyTextStyle(topSize, fontFamily, fontWeight, gradientBrush).copy(
                                lineHeight = topSize * 0.96f,
                            ),
                            color = primaryInk,
                        )
                        NexioText(
                            text = "%02d".format(seconds),
                            style = buildDiyTextStyle(botSize, fontFamily, fontWeight, gradientBrush).copy(
                                lineHeight = botSize * 0.96f,
                            ),
                            color = secondaryInk,
                        )
                    }
                }
                ClockLayoutModule.HERO_SEC -> {
                    val hMin = if (hours > 0) "%d:%02d".format(hours, minutes) else "%02d".format(minutes)
                    val heroSize = if (compact) (if (hours > 0) 36.sp else 54.sp) else (if (hours > 0) 56.sp else 82.sp)
                    val secSize = if (compact) 22.sp else 32.sp
                    Row(verticalAlignment = Alignment.Bottom) {
                        NexioText(
                            text = hMin,
                            style = buildDiyTextStyle(heroSize, fontFamily, fontWeight, gradientBrush).copy(
                                lineHeight = heroSize * 0.95f,
                            ),
                            color = primaryInk,
                        )
                        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                        NexioText(
                            text = "%02d".format(seconds),
                            style = buildDiyTextStyle(secSize, fontFamily, FontWeight.SemiBold, gradientBrush),
                            color = secondaryInk,
                            modifier = Modifier.padding(bottom = if (compact) 6.dp else 10.dp),
                        )
                    }
                }
                ClockLayoutModule.FLIP_CARDS -> {
                    val w = if (hours > 0) (if (compact) 52.dp else 74.dp) else (if (compact) 66.dp else 94.dp)
                    val h = if (hours > 0) (if (compact) 64.dp else 92.dp) else (if (compact) 80.dp else 114.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                    ) {
                        if (hours > 0) {
                            GlassFlipCard("%02d".format(hours), w, h, 16.dp, primaryInk, effectiveDark, backdrop, compact = true)
                            ColonDots(rawSeconds, secondaryInk, config.colonPulse, compact = true)
                        }
                        GlassFlipCard("%02d".format(minutes), w, h, 16.dp, primaryInk, effectiveDark, backdrop, compact = true)
                        ColonDots(rawSeconds, secondaryInk, config.colonPulse, compact = true)
                        GlassFlipCard("%02d".format(seconds), w, h, 16.dp, secondaryInk, effectiveDark, backdrop, compact = true)
                    }
                }
                ClockLayoutModule.DOT_MATRIX -> {
                    DotMatrixDisplay(
                        timeText = timeText,
                        activeColor = primaryInk,
                        glowColor = if (config.color == ClockColorModule.NEON_GLOW) accentColor else Color.Transparent,
                        dimColor = dimDotColor,
                        modifier = Modifier
                            .width(if (compact) 168.dp else 238.dp)
                            .height(if (compact) 56.dp else 78.dp),
                    )
                }
                ClockLayoutModule.SEVEN_SEG -> {
                    SevenSegmentDisplay(
                        timeText = timeText,
                        activeColor = primaryInk,
                        glowColor = if (config.color == ClockColorModule.NEON_GLOW) accentColor else Color.Transparent,
                        dimColor = dimDotColor,
                        compact = compact,
                        modifier = Modifier
                            .width(if (compact) 168.dp else 238.dp)
                            .height(if (compact) 58.dp else 82.dp),
                    )
                }
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        when (config.frame) {
            ClockFrameModule.NONE -> {
                val boxSize = if (compact) 174.dp else 258.dp
                if (useRingOverlay) {
                    Box(modifier = Modifier.size(boxSize), contentAlignment = Alignment.Center) {
                        DiyProgressLayer(
                            mode = config.progress,
                            progress = progress,
                            rawSeconds = rawSeconds,
                            accentColor = accentColor,
                            textColor = textColor,
                            subtleColor = subtleColor,
                            isDark = effectiveDark,
                            compact = compact,
                        )
                        mainBody()
                    }
                } else {
                    mainBody()
                }
            }
            ClockFrameModule.GLASS_CIRCLE -> {
                val diameter = if (compact) 176.dp else 260.dp
                val capsule = remember { ContinuousCapsule() }
                Box(modifier = Modifier.size(diameter), contentAlignment = Alignment.Center) {
                    if (config.progress == ClockProgressModule.ORBIT_STAR) {
                        OrbitRingOverlay(progress, accentColor, subtleColor, effectiveDark, compact, Modifier.fillMaxSize())
                    }
                    val innerDp = if (config.progress == ClockProgressModule.ORBIT_STAR) {
                        if (compact) 132.dp else 198.dp
                    } else diameter
                    GlazeClockGlassSurface(
                        shape = capsule,
                        cornerRadius = innerDp / 2,
                        isDark = effectiveDark,
                        backdrop = backdrop,
                        shadowRadius = if (compact) 14.dp else 22.dp,
                        shadowOffsetY = if (compact) 6.dp else 10.dp,
                        modifier = Modifier.size(innerDp),
                    ) {
                        if (config.progress == ClockProgressModule.FLUID_FILL) {
                            FluidFillOverlay(progress, accentColor, effectiveDark, capsule, Modifier.fillMaxSize())
                        } else if (config.progress != ClockProgressModule.ORBIT_STAR) {
                            DiyProgressLayer(config.progress, progress, rawSeconds, accentColor, textColor, subtleColor, effectiveDark, compact)
                        }
                        mainBody()
                    }
                }
            }
            ClockFrameModule.GLASS_CARD, ClockFrameModule.SMOKED_PANEL -> {
                val cardW = if (config.layout == ClockLayoutModule.STACKED) {
                    if (compact) 174.dp else 244.dp
                } else {
                    if (compact) 222.dp else 310.dp
                }
                val cardH = if (config.layout == ClockLayoutModule.STACKED) {
                    if (compact) 158.dp else 222.dp
                } else {
                    if (compact) 108.dp else 150.dp
                }
                val corner = if (compact) 28.dp else 36.dp
                val shape = remember(corner) { ContinuousRoundedRectangle(corner) }
                GlazeClockGlassSurface(
                    shape = shape,
                    cornerRadius = corner,
                    isDark = effectiveDark,
                    smoked = smoked,
                    backdrop = backdrop,
                    shadowRadius = if (compact) 14.dp else 22.dp,
                    shadowOffsetY = if (compact) 6.dp else 10.dp,
                    modifier = Modifier.size(cardW, cardH),
                ) {
                    if (config.progress == ClockProgressModule.FLUID_FILL) {
                        FluidFillOverlay(progress, accentColor, effectiveDark, shape, Modifier.fillMaxSize())
                    }
                    mainBody()
                }
            }
            ClockFrameModule.GLASS_CAPSULE -> {
                val w = if (compact) 232.dp else 318.dp
                val h = if (compact) 98.dp else 132.dp
                val capsule = remember { ContinuousCapsule() }
                GlazeClockGlassSurface(
                    shape = capsule,
                    cornerRadius = h / 2,
                    isDark = effectiveDark,
                    backdrop = backdrop,
                    shadowRadius = if (compact) 14.dp else 20.dp,
                    shadowOffsetY = if (compact) 6.dp else 9.dp,
                    modifier = Modifier.size(w, h),
                ) {
                    if (config.progress == ClockProgressModule.FLUID_FILL) {
                        FluidFillOverlay(progress, accentColor, effectiveDark, capsule, Modifier.fillMaxSize())
                    }
                    mainBody()
                }
            }
            ClockFrameModule.SPLIT_TILES -> {
                val tileW = if (hours > 0) (if (compact) 34.dp else 48.dp) else (if (compact) 46.dp else 66.dp)
                val tileH = if (hours > 0) (if (compact) 54.dp else 76.dp) else (if (compact) 72.dp else 104.dp)
                val corner = if (compact) 14.dp else 20.dp
                val pairs = buildList {
                    if (hours > 0) add("%02d".format(hours))
                    add("%02d".format(minutes))
                    add("%02d".format(seconds))
                }
                Row(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
                ) {
                    pairs.forEachIndexed { idx, pair ->
                        if (idx > 0) {
                            ColonDots(rawSeconds, secondaryInk, config.colonPulse, compact)
                        }
                        val ink = if (idx == pairs.lastIndex) secondaryInk else primaryInk
                        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
                            pair.forEach { ch ->
                                GlassDigitTile(
                                    digit = ch.toString(),
                                    width = tileW,
                                    height = tileH,
                                    corner = corner,
                                    textColor = ink,
                                    isDark = effectiveDark,
                                    backdrop = backdrop,
                                    compact = compact,
                                    font = config.font,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (useSlimBar || config.showPercent) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (useSlimBar) {
                    SlimProgressBar(
                        progress = progress,
                        accentColor = accentColor,
                        subtleColor = if (smoked) Color.White.copy(alpha = 0.25f) else subtleColor,
                        width = if (compact) 128.dp else 186.dp,
                    )
                }
                if (config.showPercent) {
                    PercentBadge(progress = progress, accentColor = accentColor, compact = compact)
                }
            }
        }
    }
}

private fun buildDiyTextStyle(
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    brush: Brush?,
): TextStyle = TextStyle(
    fontSize = fontSize,
    fontFamily = fontFamily,
    fontWeight = fontWeight,
    fontFeatureSettings = "tnum",
    letterSpacing = (-1).sp,
    brush = brush,
)

// ============================================================================
// 可复用视觉积木原语（圆环 / 星轨 / 刻度表圈 / 液态水位 / 辉光七段 / 点阵）
// ============================================================================

@Composable
private fun DiyProgressLayer(
    mode: ClockProgressModule,
    progress: Float,
    rawSeconds: Int,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
) {
    when (mode) {
        ClockProgressModule.HALO_RING -> HaloProgressRing(
            progress = progress,
            accentColor = accentColor,
            subtleColor = subtleColor,
            isDark = isDark,
            strokeDp = if (compact) 4.dp else 5.5.dp,
            insetDp = if (compact) 11.dp else 16.dp,
            modifier = Modifier.fillMaxSize(),
        )
        ClockProgressModule.ORBIT_STAR -> OrbitRingOverlay(
            progress = progress,
            accentColor = accentColor,
            subtleColor = subtleColor,
            isDark = isDark,
            compact = compact,
            modifier = Modifier.fillMaxSize(),
        )
        ClockProgressModule.DIAL_TICKS -> DialTicksAndHands(
            seconds = rawSeconds,
            progress = progress,
            accentColor = accentColor,
            textColor = textColor,
            subtleColor = subtleColor,
            isDark = isDark,
            compact = compact,
            showHands = false,
            modifier = Modifier.fillMaxSize(),
        )
        else -> Unit
    }
}

@Composable
private fun HaloProgressRing(
    progress: Float,
    accentColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    strokeDp: Dp,
    insetDp: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawWithCache {
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = strokeDp.toPx()
            val insetPx = insetDp.toPx()
            val radius = (minOf(size.width, size.height) / 2f - insetPx).coerceAtLeast(1f)
            val arcSize = Size(radius * 2f, radius * 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val trackColor = subtleColor.copy(alpha = if (isDark) 0.16f else 0.13f)
            val sweepBrush = Brush.sweepGradient(
                0f to accentColor.copy(alpha = 0.25f),
                0.5f to accentColor.copy(alpha = 0.78f),
                1f to accentColor,
                center = center,
            )
            val trackStroke = Stroke(width = strokePx)
            val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val haloGlowColor = accentColor.copy(alpha = 0.24f)
            onDrawBehind {
                drawCircle(
                    color = trackColor,
                    radius = radius,
                    center = center,
                    style = trackStroke,
                )
                val sweep = (progress * 360f).coerceIn(0f, 360f)
                if (sweep > 0f) {
                    rotate(-90f, center) {
                        drawArc(
                            brush = sweepBrush,
                            startAngle = 0f,
                            sweepAngle = sweep.coerceAtLeast(3f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = arcStroke,
                        )
                    }
                }
                val rad = Math.toRadians((-90f + sweep).toDouble())
                val dot = Offset(
                    center.x + (cos(rad) * radius).toFloat(),
                    center.y + (sin(rad) * radius).toFloat(),
                )
                drawCircle(haloGlowColor, radius = strokePx * 2.1f, center = dot)
                drawCircle(accentColor, radius = strokePx * 1.0f, center = dot)
                drawCircle(Color.White, radius = strokePx * 0.44f, center = dot)
            }
        },
    )
}

@Composable
private fun OrbitRingOverlay(
    progress: Float,
    accentColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawWithCache {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = minOf(size.width, size.height) / 2f
            val outerR = (maxR - 8.dp.toPx()).coerceAtLeast(1f)
            val innerR = (outerR - if (compact) 11.dp.toPx() else 16.dp.toPx()).coerceAtLeast(1f)
            val ringColor = subtleColor.copy(alpha = if (isDark) 0.22f else 0.16f)
            val trailBrush = Brush.sweepGradient(
                0f to accentColor.copy(alpha = 0f),
                0.6f to accentColor.copy(alpha = 0.22f),
                1f to accentColor,
                center = center,
            )
            val starR = if (compact) 4.6.dp.toPx() else 6.dp.toPx()
            val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)

            val outerRingStroke = Stroke(width = 1.dp.toPx())
            val innerRingStroke = Stroke(width = 0.8.dp.toPx())
            val innerRingColor = ringColor.copy(alpha = ringColor.alpha * 0.7f)
            val trailStroke = Stroke(width = if (compact) 2.2.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round)
            val starHaloColor = accentColor.copy(alpha = 0.22f)
            val starMidColor = accentColor.copy(alpha = 0.6f)
            val subDotColor = accentColor.copy(alpha = 0.55f)
            val subDotRadius = 2.8.dp.toPx()

            onDrawBehind {
                drawCircle(ringColor, outerR, center, style = outerRingStroke)
                drawCircle(innerRingColor, innerR, center, style = innerRingStroke)
                val sweep = (progress * 360f).coerceIn(0f, 360f)
                if (sweep > 0f) {
                    rotate(-90f, center) {
                        drawArc(
                            brush = trailBrush,
                            startAngle = 0f,
                            sweepAngle = sweep.coerceAtLeast(4f),
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = trailStroke,
                        )
                    }
                }
                val starRad = Math.toRadians((-90f + sweep).toDouble())
                val pos = Offset(
                    center.x + (cos(starRad) * outerR).toFloat(),
                    center.y + (sin(starRad) * outerR).toFloat(),
                )
                drawCircle(starHaloColor, starR * 2.2f, pos)
                drawCircle(starMidColor, starR * 1.3f, pos)
                drawCircle(Color.White, starR * 0.6f, pos)
                val subRad = Math.toRadians((90f + sweep * 0.5f).toDouble())
                val subPos = Offset(
                    center.x + (cos(subRad) * innerR).toFloat(),
                    center.y + (sin(subRad) * innerR).toFloat(),
                )
                drawCircle(subDotColor, subDotRadius, subPos)
            }
        },
    )
}

@Composable
private fun DialTicksAndHands(
    seconds: Int,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
    showHands: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawWithCache {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width, size.height) / 2f - 8.dp.toPx()).coerceAtLeast(1f)
            val ringRadius = radius - if (compact) 14.dp.toPx() else 20.dp.toPx()
            val ringSize = Size((ringRadius * 2f).coerceAtLeast(1f), (ringRadius * 2f).coerceAtLeast(1f))
            val ringTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val majorColor = textColor.copy(alpha = if (isDark) 0.78f else 0.70f)
            val minorColor = subtleColor.copy(alpha = 0.24f)
            val ringTrackColor = accentColor.copy(alpha = 0.24f)
            val ringTrackStroke = Stroke(width = 2.dp.toPx())
            val ringProgStroke = Stroke(width = if (compact) 2.4.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round)
            val quarterStrokeW = 2.6.dp.toPx()
            val majorStrokeW = 1.8.dp.toPx()
            val minorStrokeW = 0.9.dp.toPx()
            val quarterLen = if (compact) 9.dp.toPx() else 13.dp.toPx()
            val majorLen = if (compact) 6.5.dp.toPx() else 10.dp.toPx()
            val minorLen = if (compact) 3.dp.toPx() else 4.5.dp.toPx()

            // 预计算 60 根刻度线坐标（sx, sy, ex, ey），每秒跳秒零三角函数与 Offset 分配
            val tickCoords = FloatArray(60 * 4)
            for (i in 0 until 60) {
                val angle = (i * 6.0 - 90.0) * PI / 180.0
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val inner = radius - when {
                    i % 15 == 0 -> quarterLen
                    i % 5 == 0 -> majorLen
                    else -> minorLen
                }
                val base = i * 4
                tickCoords[base] = center.x + cosA * inner
                tickCoords[base + 1] = center.y + sinA * inner
                tickCoords[base + 2] = center.x + cosA * radius
                tickCoords[base + 3] = center.y + sinA * radius
            }

            // 预计算分针 Path 与秒针参数
            val minLen = radius * 0.62f
            val halfW = if (compact) 2.6.dp.toPx() else 3.4.dp.toPx()
            val bladePath = Path().apply {
                moveTo(center.x, center.y - minLen)
                lineTo(center.x + halfW, center.y - minLen * 0.2f)
                lineTo(center.x + halfW * 0.6f, center.y + radius * 0.12f)
                lineTo(center.x - halfW * 0.6f, center.y + radius * 0.12f)
                lineTo(center.x - halfW, center.y - minLen * 0.2f)
                close()
            }
            val secStart = Offset(center.x, center.y + radius * 0.20f)
            val secEnd = Offset(center.x, center.y - radius * 0.78f)
            val secStrokeW = if (compact) 1.5.dp.toPx() else 2.dp.toPx()
            val capOuterR = if (compact) 4.4.dp.toPx() else 5.6.dp.toPx()
            val capInnerR = if (compact) 1.9.dp.toPx() else 2.4.dp.toPx()
            val capInnerColor = if (isDark) Color(0xFF1A1E26) else Color.White

            onDrawBehind {
                for (i in 0 until 60) {
                    val base = i * 4
                    val isMajor = i % 5 == 0
                    val isQuarter = i % 15 == 0
                    drawLine(
                        color = if (isQuarter) accentColor else if (isMajor) majorColor else minorColor,
                        start = Offset(tickCoords[base], tickCoords[base + 1]),
                        end = Offset(tickCoords[base + 2], tickCoords[base + 3]),
                        strokeWidth = if (isQuarter) quarterStrokeW else if (isMajor) majorStrokeW else minorStrokeW,
                        cap = StrokeCap.Round,
                    )
                }
                if (progress > 0f) {
                    drawArc(
                        color = ringTrackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = ringTrackStroke,
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = (progress * 360f).coerceIn(2f, 360f),
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = ringProgStroke,
                    )
                }
                if (showHands) {
                    val minDeg = ((seconds / 60f) % 60f) * 6f
                    rotate(minDeg, center) {
                        drawPath(bladePath, textColor)
                    }
                    val secDeg = (seconds % 60) * 6f
                    rotate(secDeg, center) {
                        drawLine(
                            color = accentColor,
                            start = secStart,
                            end = secEnd,
                            strokeWidth = secStrokeW,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawCircle(accentColor, capOuterR, center)
                    drawCircle(capInnerColor, capInnerR, center)
                }
            }
        },
    )
}

@Composable
private fun FluidFillOverlay(
    progress: Float,
    accentColor: Color,
    isDark: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val fillBrush = remember(accentColor, isDark) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                accentColor.copy(alpha = if (isDark) 0.56f else 0.34f),
                accentColor.copy(alpha = if (isDark) 0.72f else 0.46f),
            ),
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val bandW = 8.dp.toPx()
                val peakAlpha = if (isDark) 0.36f else 0.58f
                val bandBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0f),
                        Color.White.copy(alpha = peakAlpha),
                        Color.White.copy(alpha = 0f),
                    ),
                    startX = 0f,
                    endX = bandW,
                )
                val bandSize = Size(bandW, size.height)
                onDrawBehind {
                    val p = progress.coerceIn(0f, 1f)
                    val fillW = size.width * p
                    if (fillW > 1f) {
                        drawRect(brush = fillBrush, size = Size(fillW, size.height))
                        val edgeAlpha = ((p - 0.06f) / 0.08f).coerceIn(0f, 1f) *
                            ((0.98f - p) / 0.06f).coerceIn(0f, 1f)
                        if (edgeAlpha > 0.01f) {
                            val left = (fillW - bandW / 2f).coerceIn(0f, (size.width - bandW).coerceAtLeast(0f))
                            drawContext.canvas.save()
                            drawContext.canvas.translate(left, 0f)
                            drawRect(brush = bandBrush, size = bandSize, alpha = edgeAlpha)
                            drawContext.canvas.restore()
                        }
                    }
                }
            },
    )
}

@Composable
private fun GlassDigitTile(
    digit: String,
    width: Dp,
    height: Dp,
    corner: Dp,
    textColor: Color,
    isDark: Boolean,
    backdrop: GlassBackdrop?,
    compact: Boolean,
    font: ClockFontModule,
) {
    val shape = remember(corner) { ContinuousRoundedRectangle(corner) }
    val fontFamily = when (font) {
        ClockFontModule.MONO_TECH -> FontFamily.Monospace
        ClockFontModule.EDITORIAL_SERIF -> FontFamily.Serif
        else -> FontFamily.SansSerif
    }
    val fontWeight = when (font) {
        ClockFontModule.LIGHT_ELEGANT -> FontWeight.Light
        ClockFontModule.BOLD_POSTER -> FontWeight.Black
        else -> FontWeight.SemiBold
    }

    GlazeClockGlassSurface(
        shape = shape,
        cornerRadius = corner,
        isDark = isDark,
        backdrop = backdrop,
        shadowRadius = if (compact) 8.dp else 12.dp,
        shadowOffsetY = if (compact) 4.dp else 6.dp,
        shadowAlpha = 0.10f,
        modifier = Modifier.size(width, height),
    ) {
        NexioText(
            text = digit,
            style = NexioTheme.textStyles.title1.copy(
                fontSize = when {
                    compact && width >= 42.dp -> 34.sp
                    compact -> 24.sp
                    width >= 56.dp -> 48.sp
                    else -> 34.sp
                },
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
        )
    }
}

@Composable
private fun ColonDots(
    seconds: Int,
    color: Color,
    pulse: Boolean,
    compact: Boolean,
) {
    val dotAlpha = if (pulse && seconds % 2 == 1) 0.35f else 0.92f
    val dotSize = if (compact) 5.dp else 7.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(dotSize).continuousBackground(color.copy(alpha = dotAlpha), 99.dp))
        Box(Modifier.size(dotSize).continuousBackground(color.copy(alpha = dotAlpha), 99.dp))
    }
}

@Composable
private fun PercentBadge(
    progress: Float,
    accentColor: Color,
    compact: Boolean,
    prefix: String = "",
) {
    Box(
        modifier = Modifier
            .continuousBackground(accentColor.copy(alpha = 0.13f), 99.dp)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 2.dp else 3.dp),
    ) {
        NexioText(
            text = "$prefix${(progress * 100).toInt()}%",
            style = NexioTheme.textStyles.footnote2.copy(
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = accentColor,
        )
    }
}

@Composable
private fun SlimProgressBar(
    progress: Float,
    accentColor: Color,
    subtleColor: Color,
    width: Dp,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(4.dp)
            .continuousBackground(subtleColor.copy(alpha = 0.18f), 99.dp),
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                    .fillMaxHeight()
                    .continuousBackground(accentColor, 99.dp),
            )
        }
    }
}

@Composable
private fun DotProgressStrip(
    progress: Float,
    activeColor: Color,
    dimColor: Color,
    dotCount: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val lit = (progress * dotCount).toInt().coerceIn(0, dotCount)
        val step = size.width / dotCount
        val r = minOf(step * 0.28f, size.height * 0.42f)
        for (i in 0 until dotCount) {
            val cx = step * i + step / 2f
            drawCircle(
                color = if (i < lit) activeColor else dimColor,
                radius = r,
                center = Offset(cx, size.height / 2f),
            )
        }
    }
}

// ============================================================================
// 双层辉光七段数码管 & 5×7 点阵像素矩阵
// ============================================================================

private val EMPTY_SEG_MASK = IntArray(7)

private val SEVEN_SEG_MAP = mapOf(
    '0' to intArrayOf(1, 1, 1, 1, 1, 1, 0),
    '1' to intArrayOf(0, 1, 1, 0, 0, 0, 0),
    '2' to intArrayOf(1, 1, 0, 1, 1, 0, 1),
    '3' to intArrayOf(1, 1, 1, 1, 0, 0, 1),
    '4' to intArrayOf(0, 1, 1, 0, 0, 1, 1),
    '5' to intArrayOf(1, 0, 1, 1, 0, 1, 1),
    '6' to intArrayOf(1, 0, 1, 1, 1, 1, 1),
    '7' to intArrayOf(1, 1, 1, 0, 0, 0, 0),
    '8' to intArrayOf(1, 1, 1, 1, 1, 1, 1),
    '9' to intArrayOf(1, 1, 1, 1, 0, 1, 1),
)

@Composable
private fun SevenSegmentDisplay(
    timeText: String,
    activeColor: Color,
    glowColor: Color,
    dimColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val count = timeText.length
        val colGap = if (compact) 6.dp.toPx() else 9.dp.toPx()
        val colonW = if (compact) 10.dp.toPx() else 14.dp.toPx()
        val digitCount = timeText.count { it != ':' }
        val colonCount = timeText.count { it == ':' }
        val availW = size.width - colonW * colonCount - colGap * (count - 1).coerceAtLeast(0)
        val digitW = (availW / digitCount.coerceAtLeast(1)).coerceAtLeast(12f)
        val digitH = size.height
        val t = (digitW * 0.17f).coerceIn(3f, if (compact) 6.5.dp.toPx() else 9.dp.toPx())
        val g = t * 0.30f

        var cursorX = 0f
        timeText.forEach { ch ->
            if (ch == ':') {
                val cx = cursorX + colonW / 2f
                val r = t * 0.56f
                if (glowColor != Color.Transparent) {
                    drawCircle(glowColor.copy(alpha = 0.28f), r * 2.0f, Offset(cx, digitH * 0.32f))
                    drawCircle(glowColor.copy(alpha = 0.28f), r * 2.0f, Offset(cx, digitH * 0.68f))
                }
                drawCircle(activeColor, r, Offset(cx, digitH * 0.32f))
                drawCircle(activeColor, r, Offset(cx, digitH * 0.68f))
                cursorX += colonW + colGap
            } else {
                val mask = SEVEN_SEG_MAP[ch] ?: EMPTY_SEG_MASK
                drawSingleSevenSeg(cursorX, 0f, digitW, digitH, t, g, mask, activeColor, glowColor, dimColor)
                cursorX += digitW + colGap
            }
        }
    }
}

private fun DrawScope.drawSingleSevenSeg(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    t: Float,
    g: Float,
    mask: IntArray,
    activeColor: Color,
    glowColor: Color,
    dimColor: Color,
) {
    val halfH = h / 2f
    val cr = CornerRadius(t / 2f, t / 2f)
    fun seg(on: Boolean, topLeft: Offset, size: Size) {
        if (on && glowColor != Color.Transparent) {
            val pad = t * 0.55f
            drawRoundRect(
                color = glowColor.copy(alpha = 0.20f),
                topLeft = Offset(topLeft.x - pad, topLeft.y - pad),
                size = Size(size.width + pad * 2f, size.height + pad * 2f),
                cornerRadius = CornerRadius(t, t),
            )
        }
        drawRoundRect(
            color = if (on) activeColor else dimColor,
            topLeft = topLeft,
            size = size,
            cornerRadius = cr,
        )
    }
    // A, B, C, D, E, F, G
    seg(mask[0] == 1, Offset(x + t * 0.55f, y), Size((w - t * 1.1f).coerceAtLeast(1f), t))
    seg(mask[1] == 1, Offset(x + w - t, y + t * 0.55f + g), Size(t, (halfH - t * 0.9f - g).coerceAtLeast(1f)))
    seg(mask[2] == 1, Offset(x + w - t, y + halfH + g * 0.5f), Size(t, (halfH - t * 0.9f - g).coerceAtLeast(1f)))
    seg(mask[3] == 1, Offset(x + t * 0.55f, y + h - t), Size((w - t * 1.1f).coerceAtLeast(1f), t))
    seg(mask[4] == 1, Offset(x, y + halfH + g * 0.5f), Size(t, (halfH - t * 0.9f - g).coerceAtLeast(1f)))
    seg(mask[5] == 1, Offset(x, y + t * 0.55f + g), Size(t, (halfH - t * 0.9f - g).coerceAtLeast(1f)))
    seg(mask[6] == 1, Offset(x + t * 0.55f, y + halfH - t / 2f), Size((w - t * 1.1f).coerceAtLeast(1f), t))
}

private val DOT_MATRIX_FONT = mapOf(
    '0' to arrayOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to arrayOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to arrayOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to arrayOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to arrayOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to arrayOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to arrayOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to arrayOf("0", "0", "1", "0", "1", "0", "0"),
)

@Composable
private fun DotMatrixDisplay(
    timeText: String,
    activeColor: Color,
    glowColor: Color,
    dimColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val totalCols = timeText.sumOf { (DOT_MATRIX_FONT[it]?.firstOrNull()?.length ?: 5) } +
            (timeText.length - 1).coerceAtLeast(0)
        val rows = 7
        val cell = minOf(size.width / totalCols.coerceAtLeast(1), size.height / rows)
        val startX = (size.width - cell * totalCols) / 2f
        val startY = (size.height - cell * rows) / 2f
        val r = cell * 0.36f

        var colOffset = 0
        timeText.forEach { ch ->
            val glyph = DOT_MATRIX_FONT[ch] ?: DOT_MATRIX_FONT['0']!!
            val glyphW = glyph[0].length
            for (row in 0 until rows) {
                val line = glyph[row]
                for (col in 0 until glyphW) {
                    val on = line[col] == '1'
                    val center = Offset(
                        startX + (colOffset + col + 0.5f) * cell,
                        startY + (row + 0.5f) * cell,
                    )
                    if (on && glowColor != Color.Transparent) {
                        drawCircle(glowColor.copy(alpha = 0.25f), r * 1.9f, center)
                    }
                    drawCircle(
                        color = if (on) activeColor else dimColor,
                        radius = r,
                        center = center,
                    )
                }
            }
            colOffset += glyphW + 1
        }
    }
}
