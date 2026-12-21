package com.snuff.glaze.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.data.model.ClockStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    modifier: Modifier = Modifier,
) {
    val freq = flipFreqSeconds.coerceAtLeast(1)
    val quantizedSec = if (style == ClockStyle.FLIP && freq > 1) {
        (seconds / freq) * freq
    } else seconds

    val h = quantizedSec / 3600
    val m = (quantizedSec % 3600) / 60
    val s = quantizedSec % 60
    val text = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (style) {
            ClockStyle.MODERN -> ModernClockFace(
                timeText = text,
                progress = progress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                showRing = showProgressRing,
                compact = compact,
            )
            ClockStyle.FLIP -> FlipClockFace(
                hours = h,
                minutes = m,
                seconds = s,
                textColor = textColor,
                subtleColor = subtleColor,
                isDark = isDark,
                compact = compact,
            )
            ClockStyle.DIAL -> DialClockFace(
                seconds = seconds,
                timeText = text,
                progress = progress,
                accentColor = accentColor,
                textColor = textColor,
                subtleColor = subtleColor,
                compact = compact,
            )
            ClockStyle.DIGITAL -> DigitalClockFace(
                timeText = text,
                accentColor = accentColor,
                inactiveColor = subtleColor.copy(alpha = 0.16f),
                compact = compact,
            )
        }
    }
}

/** 1. 现代数字：通透表盘内盘 + 60 刻度细环 + 1:1 正圆进度弧与指示端点。 */
@Composable
private fun ModernClockFace(
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    showRing: Boolean,
    compact: Boolean,
) {
    val diameter = if (compact) 156.dp else 256.dp
    val strokeDp = if (compact) 5.dp else 7.dp
    val clampedProgress = progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        if (showRing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokePx = strokeDp.toPx()
                        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                        val outerPad = if (compact) strokePx else strokePx * 2.2f
                        val side = (minOf(size.width, size.height) - outerPad * 2).coerceAtLeast(1f)
                        val topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f)
                        val arcSize = Size(side, side)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val ringRadius = side / 2f
                        val innerDiscRadius = (ringRadius - strokePx * 1.15f).coerceAtLeast(1f)
                        val tickOuter = ringRadius + strokePx * 1.35f
                        val majorLen = strokePx * 0.85f
                        val minorLen = strokePx * 0.45f
                        val tickAngles = (0 until 60).map { i ->
                            val rad = Math.toRadians((i * 6 - 90).toDouble())
                            val isMajor = i % 5 == 0
                            val r1 = tickOuter
                            val r0 = r1 - if (isMajor) majorLen else minorLen
                            Triple(
                                Offset(center.x + (r0 * cos(rad)).toFloat(), center.y + (r0 * sin(rad)).toFloat()),
                                Offset(center.x + (r1 * cos(rad)).toFloat(), center.y + (r1 * sin(rad)).toFloat()),
                                isMajor,
                            )
                        }
                        val trackColor = subtleColor.copy(alpha = 0.16f)
                        val innerFill = subtleColor.copy(alpha = 0.06f)
                        val innerBorder = subtleColor.copy(alpha = 0.14f)
                        val majorTickColor = subtleColor.copy(alpha = 0.34f)
                        val minorTickColor = subtleColor.copy(alpha = 0.14f)
                        val headDotRadius = strokePx * 0.72f

                        onDrawBehind {
                            // 1. 柔光内盘与极细内环
                            drawCircle(color = innerFill, radius = innerDiscRadius, center = center)
                            drawCircle(
                                color = innerBorder,
                                radius = innerDiscRadius,
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            // 2. 60 分度外圈刻度（非紧凑模式）
                            if (!compact) {
                                tickAngles.forEach { (p0, p1, isMajor) ->
                                    drawLine(
                                        color = if (isMajor) majorTickColor else minorTickColor,
                                        start = p0,
                                        end = p1,
                                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                            // 3. 底轨环
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                            // 4. 进度弧与指示端点
                            val sweep = if (clampedProgress > 0f) (clampedProgress * 360f).coerceAtLeast(3f) else 0f
                            if (sweep > 0f) {
                                drawArc(
                                    color = accentColor,
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke,
                                )
                                val endRad = Math.toRadians((-90f + sweep).toDouble())
                                val endPos = Offset(
                                    center.x + (ringRadius * cos(endRad)).toFloat(),
                                    center.y + (ringRadius * sin(endRad)).toFloat(),
                                )
                                drawCircle(
                                    color = accentColor.copy(alpha = 0.25f),
                                    radius = headDotRadius * 1.6f,
                                    center = endPos,
                                )
                                drawCircle(
                                    color = accentColor,
                                    radius = headDotRadius,
                                    center = endPos,
                                )
                            }
                        }
                    },
            )
        }
        NexioText(
            text = timeText,
            style = NexioTheme.textStyles.title1.copy(
                fontSize = if (compact) {
                    if (timeText.length > 5) 26.sp else 34.sp
                } else {
                    if (timeText.length > 5) 42.sp else 54.sp
                },
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
                letterSpacing = (-1.5).sp,
            ),
            color = textColor,
        )
    }
}

/** 2. 翻页时钟：拟物卡片 + 中线 + 柔和切换动效。 */
@Composable
private fun FlipClockFace(
    hours: Int,
    minutes: Int,
    seconds: Int,
    textColor: Color,
    subtleColor: Color,
    isDark: Boolean,
    compact: Boolean,
) {
    val scheme = NexioTheme.colorScheme
    val cardBg = if (isDark) scheme.surfaceContainer else scheme.surfaceContainer.copy(alpha = 0.92f)
    val border = subtleColor.copy(alpha = 0.22f)
    val cardWidth = when {
        compact && hours > 0 -> 56.dp
        compact -> 72.dp
        hours > 0 -> 82.dp
        else -> 108.dp
    }
    val cornerRadius = if (compact) 14.dp else 20.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        if (hours > 0) {
            FlipCardPair("%02d".format(hours), cardBg, border, textColor, cardWidth, cornerRadius, compact)
            NexioText(":", style = if (compact) NexioTheme.textStyles.title3 else NexioTheme.textStyles.title1, color = subtleColor)
        }
        FlipCardPair("%02d".format(minutes), cardBg, border, textColor, cardWidth, cornerRadius, compact)
        NexioText(":", style = if (compact) NexioTheme.textStyles.title3 else NexioTheme.textStyles.title1, color = subtleColor)
        FlipCardPair("%02d".format(seconds), cardBg, border, textColor, cardWidth, cornerRadius, compact)
    }
}

@Composable
private fun FlipCardPair(
    value: String,
    cardBg: Color,
    border: Color,
    textColor: Color,
    width: Dp,
    cornerRadius: Dp,
    compact: Boolean,
) {
    val height = width * 1.18f
    Box(
        modifier = Modifier
            .size(width, height)
            .continuousBackground(cardBg, cornerRadius)
            .glazeContinuousBorder(1.dp, border, cornerRadius),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
            },
            label = "FlipCard",
        ) { digit ->
            NexioText(
                text = digit,
                style = NexioTheme.textStyles.title1.copy(
                    fontSize = when {
                        compact && width >= 68.dp -> 38.sp
                        compact -> 32.sp
                        width >= 100.dp -> 58.sp
                        else -> 44.sp
                    },
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = textColor,
                modifier = Modifier.graphicsLayer { cameraDistance = 12f * density },
            )
        }
        // 中央翻页折缝
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = border.copy(alpha = 0.6f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.2.dp.toPx(),
            )
        }
    }
}

/** 3. 极简表盘：60 刻度 + 进度弧 + 柔和指针。 */
@Composable
private fun DialClockFace(
    seconds: Int,
    timeText: String,
    progress: Float,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    compact: Boolean,
) {
    val dialSize = if (compact) 126.dp else 224.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
    ) {
        Box(modifier = Modifier.size(dialSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 10.dp.toPx()

                // 刻度盘
                for (i in 0 until 60) {
                    val angle = (i * 6.0 - 90.0) * PI / 180.0
                    val isMajor = i % 5 == 0
                    val inner = radius - if (isMajor) 12.dp.toPx() else 6.dp.toPx()
                    val sx = center.x + (cos(angle) * inner).toFloat()
                    val sy = center.y + (sin(angle) * inner).toFloat()
                    val ex = center.x + (cos(angle) * radius).toFloat()
                    val ey = center.y + (sin(angle) * radius).toFloat()
                    drawLine(
                        color = if (isMajor) textColor.copy(alpha = 0.5f) else subtleColor.copy(alpha = 0.25f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // 进度弧（严格基于 size.minDimension 居中绘制正圆）
                val arcInset = if (compact) 16.dp.toPx() else 24.dp.toPx()
                val arcSide = (size.minDimension - arcInset * 2).coerceAtLeast(1f)
                val arcTopLeft = Offset((size.width - arcSide) / 2f, (size.height - arcSide) / 2f)
                drawArc(
                    color = accentColor.copy(alpha = 0.2f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcSide, arcSide),
                    style = Stroke(width = if (compact) 3.dp.toPx() else 4.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = (progress * 360f).coerceIn(0f, 360f),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcSide, arcSide),
                    style = Stroke(width = if (compact) 3.dp.toPx() else 4.dp.toPx(), cap = StrokeCap.Round),
                )

                // 分针与秒针
                val minAngle = (((seconds / 60f) % 60f) * 6f - 90f) * PI / 180.0
                val secAngle = ((seconds % 60) * 6f - 90f) * PI / 180.0
                drawLine(
                    color = textColor,
                    start = center,
                    end = Offset(
                        center.x + (cos(minAngle) * (radius * 0.56f)).toFloat(),
                        center.y + (sin(minAngle) * (radius * 0.56f)).toFloat(),
                    ),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accentColor,
                    start = center,
                    end = Offset(
                        center.x + (cos(secAngle) * (radius * 0.72f)).toFloat(),
                        center.y + (sin(secAngle) * (radius * 0.72f)).toFloat(),
                    ),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(color = accentColor, radius = 5.dp.toPx(), center = center)
            }
        }
        NexioText(
            text = timeText,
            style = (if (compact) NexioTheme.textStyles.headline2 else NexioTheme.textStyles.title2).copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
        )
    }
}

/** 4. 电子数码管：纯 Canvas 七段 LED 绘制。 */
@Composable
private fun DigitalClockFace(
    timeText: String,
    accentColor: Color,
    inactiveColor: Color,
    compact: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        val digitW = when {
            compact && timeText.length > 5 -> 22.dp
            compact -> 30.dp
            timeText.length > 5 -> 34.dp
            else -> 48.dp
        }
        val digitH = digitW * 1.75f
        timeText.forEach { ch ->
            if (ch == ':') {
                val dotSize = if (compact) 5.dp else 8.dp
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(if (compact) 8.dp else 12.dp),
                ) {
                    Spacer(Modifier.size(dotSize).continuousBackground(accentColor, dotSize / 2))
                    Spacer(Modifier.size(dotSize).continuousBackground(accentColor, dotSize / 2))
                }
            } else {
                SevenSegmentDigit(
                    digit = ch,
                    activeColor = accentColor,
                    inactiveColor = inactiveColor,
                    modifier = Modifier.size(digitW, digitH),
                )
            }
        }
    }
}

@Composable
private fun SevenSegmentDigit(
    digit: Char,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    // 顺序: a(上), b(右上), c(右下), d(下), e(左下), f(左上), g(中)
    val mask = when (digit) {
        '0' -> intArrayOf(1, 1, 1, 1, 1, 1, 0)
        '1' -> intArrayOf(0, 1, 1, 0, 0, 0, 0)
        '2' -> intArrayOf(1, 1, 0, 1, 1, 0, 1)
        '3' -> intArrayOf(1, 1, 1, 1, 0, 0, 1)
        '4' -> intArrayOf(0, 1, 1, 0, 0, 1, 1)
        '5' -> intArrayOf(1, 0, 1, 1, 0, 1, 1)
        '6' -> intArrayOf(1, 0, 1, 1, 1, 1, 1)
        '7' -> intArrayOf(1, 1, 1, 0, 0, 0, 0)
        '8' -> intArrayOf(1, 1, 1, 1, 1, 1, 1)
        '9' -> intArrayOf(1, 1, 1, 1, 0, 1, 1)
        else -> intArrayOf(0, 0, 0, 0, 0, 0, 0)
    }

    Canvas(modifier = modifier) {
        val t = size.width * 0.16f
        val halfT = t / 2f
        val gap = t * 0.45f
        val midY = size.height / 2f

        fun seg(on: Boolean, start: Offset, end: Offset) {
            drawLine(
                color = if (on) activeColor else inactiveColor,
                start = start,
                end = end,
                strokeWidth = t,
                cap = StrokeCap.Round,
            )
        }

        // 横向 a, g, d
        seg(mask[0] == 1, Offset(halfT + gap, halfT), Offset(size.width - halfT - gap, halfT))
        seg(mask[6] == 1, Offset(halfT + gap, midY), Offset(size.width - halfT - gap, midY))
        seg(mask[3] == 1, Offset(halfT + gap, size.height - halfT), Offset(size.width - halfT - gap, size.height - halfT))
        // 纵向 f, b, e, c
        seg(mask[5] == 1, Offset(halfT, halfT + gap), Offset(halfT, midY - gap))
        seg(mask[1] == 1, Offset(size.width - halfT, halfT + gap), Offset(size.width - halfT, midY - gap))
        seg(mask[4] == 1, Offset(halfT, midY + gap), Offset(halfT, size.height - halfT - gap))
        seg(mask[2] == 1, Offset(size.width - halfT, midY + gap), Offset(size.width - halfT, size.height - halfT - gap))
    }
}
