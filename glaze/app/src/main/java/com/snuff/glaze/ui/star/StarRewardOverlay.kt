package com.snuff.glaze.ui.star

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousClip
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarCollectionRecord
import com.snuff.glaze.data.model.StarConstellationCatalog
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.audio.StarChimeSynth
import com.snuff.glaze.star.crystal.CrystalShowcaseSurface
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** 玻璃水晶星 5 组星辉高光色（对应 `stars-v2` 紫/黄/蓝/绿/粉）。 */
private val GLASS_STAR_HALO_COLORS = listOf(
    Color(0xFFDDD2EE),
    Color(0xFFF2E6C8),
    Color(0xFFD6E5F8),
    Color(0xFFCFE9DC),
    Color(0xFFF2D8E0),
)

/**
 * 三阶段飞星入空奖励仪式覆盖层（对齐 StarPause `starry_reward_frag` 缓动节奏）：
 * 1. 凝光破空入场（0–550ms）：外扩脉冲星环 + 四芒十字高光 + 水晶/稀有宝石弹性浮现；
 * 2. 互动把玩阶段：可 360° 拖转把玩高精 `stars-v2` 水晶星或 18 通道稀有宝石；
 * 3. 飞星入空收束（480ms）：信息卡淡出，水晶沿抛物弧线飞向上方星穹，尾迹散落星尘并在顶点绽放四芒星芒。
 */
@Composable
fun StarRewardOverlay(
    star: StarCollectionRecord?,
    qualityLevel: StarQualityLevel,
    onDismiss: () -> Unit,
    onOpenGemShowcase: (RareGemType) -> Unit,
) {
    val record = star ?: return
    val gem = record.rareGemType
    val colorSlot = ((record.ordinal - 1).coerceAtLeast(0)) % 5
    val accentColor = if (gem != null) Color(gem.accentArgb) else GLASS_STAR_HALO_COLORS[colorSlot]

    val scope = rememberCoroutineScope()
    val enterProgress = remember(record.id) { Animatable(0f) }
    val haloAge = remember(record.id) { Animatable(0f) }
    val flightProgress = remember(record.id) { Animatable(0f) }
    var dismissing by remember(record.id) { mutableStateOf(false) }

    LaunchedEffect(record.id) {
        when {
            gem != null -> StarChimeSynth.playRareGemFanfare(gem)
            record.ordinal % StarConstellationCatalog.STARS_PER_CONSTELLATION == 0 ->
                StarChimeSynth.playConstellationCompleteChord(
                    StarConstellationCatalog.constellationIndexForOrdinal(record.ordinal),
                )
            else -> StarChimeSynth.playStarLitChime(record.ordinal)
        }
        launch {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            )
        }
        launch {
            haloAge.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 1350, easing = LinearEasing),
            )
        }
    }

    fun startFlyOut(after: () -> Unit) {
        if (dismissing) return
        dismissing = true
        scope.launch {
            flightProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
            after()
        }
    }

    val enter = enterProgress.value
    val fly = flightProgress.value
    val overlayAlpha = (enter * (1f - (fly * 1.15f).coerceIn(0f, 1f))).coerceIn(0f, 1f)
    val cardAlpha = (enter * (1f - (fly * 2.6f).coerceIn(0f, 1f))).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2030716).copy(alpha = 0.76f * overlayAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !dismissing,
                onClick = { startFlyOut(onDismiss) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 阶段一/三的脉冲星环、四芒十字高光与飞星尾迹星尘
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.43f

            // 入场外扩星环（复刻 starry_reward_frag）
            val age = haloAge.value
            if (age < 1.25f) {
                val p = (age / 0.55f).coerceIn(0f, 1f)
                val ringRadius = (1f + 0.6f * (1f - (1f - p).pow(2f))) * (w * 0.24f)
                val ringAlpha = (1f - p) * 0.48f
                if (ringAlpha > 0.01f) {
                    drawCircle(
                        color = accentColor.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (3.5f - p * 1.8f).dp.toPx()),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = ringAlpha * 0.42f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = ringRadius * 1.4f,
                        ),
                        radius = ringRadius * 1.4f,
                        center = Offset(cx, cy),
                    )
                }

                // 四芒十字闪耀
                val flashIn = ((age - 0.10f) / 0.15f).coerceIn(0f, 1f)
                val flashOut = 1f - ((age - 0.45f) / 0.80f).coerceIn(0f, 1f)
                val flash = flashIn * flashOut
                if (flash > 0.01f) {
                    val rayLen = w * (0.24f + 0.12f * flashIn)
                    drawFourPointFlash(
                        center = Offset(cx, cy),
                        armLength = rayLen,
                        armThickness = 11.dp.toPx(),
                        color = accentColor.copy(alpha = flash * 0.72f),
                    )
                }
            }

            // 飞星入空尾迹星尘 + 顶点汇聚四芒星芒
            if (fly > 0.01f) {
                val startX = cx
                val startY = cy
                val endX = w * 0.5f
                val endY = h * 0.10f
                val ctrlX = w * 0.66f
                val ctrlY = h * 0.22f

                fun bezier(t: Float): Offset {
                    val mt = 1f - t
                    return Offset(
                        mt * mt * startX + 2f * mt * t * ctrlX + t * t * endX,
                        mt * mt * startY + 2f * mt * t * ctrlY + t * t * endY,
                    )
                }

                // 尾迹微光点
                val dustCount = 12
                for (i in 0 until dustCount) {
                    val lag = i * 0.045f
                    val t = (fly - lag).coerceIn(0f, 1f)
                    if (t <= 0.01f) continue
                    val pt = bezier(t)
                    val spreadAngle = i * 2.39996f
                    val spreadR = lag * 160f * (1f - t * 0.4f)
                    val dx = cos(spreadAngle) * spreadR
                    val dy = sin(spreadAngle) * spreadR * 0.6f
                    val alpha = (1f - i.toFloat() / dustCount) * (1f - (fly - 0.65f).coerceAtLeast(0f) / 0.35f) * 0.85f
                    if (alpha > 0.01f) {
                        val r = ((dustCount - i).toFloat() / dustCount * 5f + 1.5f).dp.toPx()
                        drawCircle(
                            color = accentColor.copy(alpha = alpha.coerceIn(0f, 1f)),
                            radius = r,
                            center = Offset(pt.x + dx, pt.y + dy),
                        )
                    }
                }

                // 汇聚点闪耀
                val arrive = ((fly - 0.58f) / 0.42f).coerceIn(0f, 1f)
                if (arrive > 0.01f) {
                    val starFlash = sin(arrive * PI.toFloat()).coerceIn(0f, 1f)
                    val endPt = bezier(1f)
                    drawFourPointFlash(
                        center = endPt,
                        armLength = (24f + 46f * starFlash).dp.toPx(),
                        armThickness = 7.dp.toPx(),
                        color = Color.White.copy(alpha = starFlash * 0.92f),
                    )
                }
            }
        }

        // 阶段二：主体水晶卡片（阶段三时卡片淡出、水晶独立沿抛物弧线飞向星穹）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部提示语
            NexioText(
                text = if (gem != null) "✨ 遇见稀有宝石星 · ${gem.title}" else "✦ 点亮了第 ${record.ordinal} 颗星",
                style = NexioTheme.textStyles.footnote1,
                color = accentColor,
                modifier = Modifier.graphicsLayer {
                    alpha = cardAlpha
                    translationY = (1f - enter) * 24f
                },
            )

            // 中心高精 3D 水晶/宝石舞台（飞行阶段独立沿抛物弧线收束）
            val crystalScale = when {
                fly > 0f -> (1f - fly * 0.88f).coerceAtLeast(0.08f)
                else -> 0.55f + 0.45f * (1f - exp(-enter * 4.6f) * cos(enter * PI.toFloat() * 1.15f))
            }
            val flyTx = if (fly > 0f) {
                val mt = 1f - fly
                (2f * mt * fly * 120f)
            } else 0f
            val flyTy = if (fly > 0f) {
                -fly * 620f
            } else {
                (1f - enter) * 140f
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .graphicsLayer {
                        scaleX = crystalScale
                        scaleY = crystalScale
                        translationX = flyTx
                        translationY = flyTy
                        alpha = if (fly > 0.72f) ((1f - fly) / 0.28f).coerceIn(0f, 1f) else enter.coerceIn(0f, 1f)
                    }
                    .continuousClip(24.dp),
            ) {
                CrystalShowcaseSurface(
                    modifier = Modifier.fillMaxSize(),
                    gem = gem,
                    useCutStar = gem == null,
                    locked = false,
                    qualityLevel = qualityLevel,
                    interactive = !dismissing,
                    transparentBackground = true,
                    playTapSound = true,
                    isActive = true,
                    colorIndex = colorSlot,
                )
            }

            // 底部玻璃信息与操作卡（飞星时先淡出）
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardAlpha
                        translationY = (1f - enter) * 42f + fly * 28f
                    }
                    .clickable(enabled = false) {},
                colors = CardDefaults.defaultColors(color = Color(0xCC0D1630)),
                insideMargin = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NexioText(
                        text = if (gem != null) "${gem.title} · ${gem.starName}" else record.constellationName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                    NexioText(
                        text = if (gem != null) gem.story else "来源：${record.sourceType.label} · ${record.sourceLabel}",
                        style = NexioTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.80f),
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (gem != null) {
                            Button(
                                onClick = {
                                    if (!dismissing) startFlyOut { onOpenGemShowcase(gem) }
                                },
                                colors = ButtonDefaults.buttonColors(),
                                modifier = Modifier.weight(1f),
                            ) {
                                NexioText("宝石展台", color = Color.White)
                            }
                        }
                        Button(
                            onClick = { startFlyOut(onDismiss) },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText("收进星空", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointFlash(
    center: Offset,
    armLength: Float,
    armThickness: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - armLength)
        quadraticTo(center.x + armThickness * 0.45f, center.y - armThickness * 0.45f, center.x + armLength, center.y)
        quadraticTo(center.x + armThickness * 0.45f, center.y + armThickness * 0.45f, center.x, center.y + armLength)
        quadraticTo(center.x - armThickness * 0.45f, center.y + armThickness * 0.45f, center.x - armLength, center.y)
        quadraticTo(center.x - armThickness * 0.45f, center.y - armThickness * 0.45f, center.x, center.y - armLength)
        close()
    }
    drawPath(path = path, color = color)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = color.alpha), Color.Transparent),
            center = center,
            radius = armThickness * 2.2f,
        ),
        radius = armThickness * 2.2f,
        center = center,
    )
}
