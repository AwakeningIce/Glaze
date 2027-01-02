package com.snuff.glaze.ui.star

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/**
 * 飞星入空奖励仪式覆盖层：
 * - 点亮普通星星或稀有宝石星时触发合成钟琴音效与 3D 物理折射切面水晶舞台；
 * - 遇到稀有宝石时提供「前往宝石展台」一键直达。
 */
@Composable
fun StarRewardOverlay(
    star: StarCollectionRecord?,
    qualityLevel: StarQualityLevel,
    onDismiss: () -> Unit,
    onOpenGemShowcase: (RareGemType) -> Unit,
) {
    val gem = star?.rareGemType

    LaunchedEffect(star?.id) {
        val current = star ?: return@LaunchedEffect
        when {
            current.rareGemType != null -> StarChimeSynth.playRareGemFanfare(current.rareGemType)
            current.ordinal % StarConstellationCatalog.STARS_PER_CONSTELLATION == 0 ->
                StarChimeSynth.playConstellationCompleteChord()
            else -> StarChimeSynth.playStarLitChime(current.ordinal)
        }
    }

    AnimatedVisibility(
        visible = star != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        val record = star ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA6030614))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clickable(enabled = false) {},
                colors = CardDefaults.defaultColors(color = Color(0xEB0B142C)),
                insideMargin = PaddingValues(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NexioText(
                        text = if (gem != null) "✨ 遇见稀有宝石星 · ${gem.title}" else "✦ 点亮了第 ${record.ordinal} 颗星",
                        style = NexioTheme.textStyles.footnote1,
                        color = if (gem != null) Color(gem.accentArgb) else Color(0xFFAAD8FF),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .continuousClip(20.dp),
                    ) {
                        CrystalShowcaseSurface(
                            modifier = Modifier.fillMaxSize(),
                            gem = gem,
                            useCutStar = gem == null,
                            locked = false,
                            qualityLevel = qualityLevel,
                            interactive = true,
                            transparentBackground = false,
                            playTapSound = true,
                            isActive = true,
                        )
                    }
                    NexioText(
                        text = if (gem != null) "${gem.title} · ${gem.starName}" else record.constellationName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                    NexioText(
                        text = if (gem != null) gem.story else "来源：${record.sourceType.label} · ${record.sourceLabel}",
                        style = NexioTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (gem != null) {
                            Button(
                                onClick = { onOpenGemShowcase(gem) },
                                colors = ButtonDefaults.buttonColors(),
                                modifier = Modifier.weight(1f),
                            ) {
                                NexioText("宝石展台", color = Color.White)
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText("收下星光", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
