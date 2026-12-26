package com.snuff.glaze.ui.theme

import android.app.Activity
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.haooz.nexioui.background.BgEffectConfig
import com.haooz.nexioui.card.CardColors
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.diag.GlazeDiagnostics

data class AccentPreset(
    val id: Int,
    val name: String,
    val lightColor: Color,
    val darkColor: Color,
)

/**
 * 统一语义扩展色板（随 NexioTheme.isDark 动态切换），
 * 集中收敛业务状态色、嵌套容器色与图表系列色，杜绝业务页面散落硬编码色值。
 */
data class GlazeSemanticColors(
    val positive: Color,
    val warning: Color,
    val sleepAccent: Color,
    val nestedSurface: Color,
    val nestedCardColor: Color,
    val onAccentSurface: Color,
    val immersiveBackground: Color,
    val immersiveText: Color,
    val immersiveScrim: Color,
    val chartPalette: List<Color>,
)

private val GlazeLightSemanticColors = GlazeSemanticColors(
    positive = Color(0xFF10B981),
    warning = Color(0xFFF59E0B),
    sleepAccent = Color(0xFF6366F1),
    nestedSurface = Color.Black.copy(alpha = 0.045f),
    nestedCardColor = Color.Black.copy(alpha = 0.06f),
    onAccentSurface = Color.White,
    immersiveBackground = Color.Black,
    immersiveText = Color.White,
    immersiveScrim = Color.Black.copy(alpha = 0.35f),
    chartPalette = listOf(
        Color(0xFF3482FF),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFF06B6D4),
        Color(0xFFEF4444),
        Color(0xFF64748B),
    ),
)

private val GlazeDarkSemanticColors = GlazeSemanticColors(
    positive = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    sleepAccent = Color(0xFF818CF8),
    nestedSurface = Color.White.copy(alpha = 0.08f),
    nestedCardColor = Color.White.copy(alpha = 0.10f),
    onAccentSurface = Color.White,
    immersiveBackground = Color.Black,
    immersiveText = Color.White,
    immersiveScrim = Color.Black.copy(alpha = 0.45f),
    chartPalette = listOf(
        Color(0xFF4D94FF),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFF472B6),
        Color(0xFF22D3EE),
        Color(0xFFF87171),
        Color(0xFF94A3B8),
    ),
)

/** 获取与当前深浅色匹配的 Glaze 语义扩展色。 */
@Composable
fun glazeSemanticColors(): GlazeSemanticColors =
    if (NexioTheme.isDark) GlazeDarkSemanticColors else GlazeLightSemanticColors

/** 卡片/弹层内嵌套子卡片的统一底色（严格对齐 NexioUI Gallery nestedCardColors）。 */
@Composable
fun glazeNestedCardColors(): CardColors =
    CardDefaults.defaultColors(color = glazeSemanticColors().nestedCardColor)

/** 当前主题对应的极光背景预设（null 时沿用组件库默认经典极光）。 */
val LocalGlazeAuroraPreset = staticCompositionLocalOf<BgEffectConfig.Config?> { null }

/** 当前主题配色缓存键，供极光位图缓存与玻璃层精准失效。 */
val LocalGlazeAccentKey = staticCompositionLocalOf { 0L }

/** NexioUI 默认主题色 + 6 套柔和主题色预设。 */
val GlazeAccentPresets = listOf(
    AccentPreset(0, "默认蓝", Color(0xFF3482FF), Color(0xFF277AF7)),
    AccentPreset(1, "天空蓝", Color(0xFF0EA5E9), Color(0xFF38BDF8)),
    AccentPreset(2, "清新粉", Color(0xFFEC4899), Color(0xFFF472B6)),
    AccentPreset(3, "养眼绿", Color(0xFF10B981), Color(0xFF34D399)),
    AccentPreset(4, "浪漫紫", Color(0xFF8B5CF6), Color(0xFFA78BFA)),
    AccentPreset(5, "活力橙", Color(0xFFF97316), Color(0xFFFB923C)),
    AccentPreset(6, "悠然棕", Color(0xFFA16207), Color(0xFFD97706)),
)

fun AppMaterialLevel.toNexioLevel(): NexioMaterialLevel = when (this) {
    AppMaterialLevel.SOFT -> NexioMaterialLevel.Soft
    AppMaterialLevel.LIQUID -> NexioMaterialLevel.Liquid
    AppMaterialLevel.FROSTED -> NexioMaterialLevel.Frosted
    AppMaterialLevel.NONE -> NexioMaterialLevel.None
}

fun resolveAccentColor(settings: GlazeSettings, isDark: Boolean): Color {
    if (settings.accentPresetId == -1) {
        return Color(settings.customAccentArgb.toInt()).copy(alpha = 1f)
    }
    val preset = GlazeAccentPresets.firstOrNull { it.id == settings.accentPresetId }
        ?: GlazeAccentPresets.first()
    return if (isDark) preset.darkColor else preset.lightColor
}

private val AURORA_POINTS = floatArrayOf(
    0.8f, 0.2f, 1.0f,
    0.8f, 0.9f, 1.0f,
    0.2f, 0.9f, 1.0f,
    0.2f, 0.2f, 1.0f,
)

private fun auroraColors(
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    alphaOverride: Float? = null,
): FloatArray {
    val out = FloatArray(16)
    listOf(c1, c2, c3, c4).forEachIndexed { idx, c ->
        val base = idx * 4
        out[base] = c.red
        out[base + 1] = c.green
        out[base + 2] = c.blue
        out[base + 3] = alphaOverride ?: c.alpha
    }
    return out
}

/**
 * 为 6 套预设色与自定义取色生成对应的通透极光背景配置（浅色清透水彩感，深色深邃柔和光晕）。
 * 默认蓝（presetId == 0）返回 null，保留组件库原生经典极光。
 */
fun buildGlazeAuroraPreset(settings: GlazeSettings, isDark: Boolean): BgEffectConfig.Config? {
    if (settings.accentPresetId == 0) return null

    fun lightConfig(c1: Color, c2: Color, c3: Color, c4: Color, b1: Color, b2: Color, b3: Color, b4: Color): BgEffectConfig.Config {
        val g1 = auroraColors(c1, c2, c3, c4, alphaOverride = 1.0f)
        val g2 = auroraColors(b1, b2, b3, b4, alphaOverride = 1.0f)
        val g3 = auroraColors(c2, c4, c1, c3, alphaOverride = 1.0f)
        return BgEffectConfig.Config(
            points = AURORA_POINTS,
            colors1 = g1,
            colors2 = g2,
            colors3 = g3,
            colorInterpPeriod = 5.5f,
            lightOffset = 0.1f,
            saturateOffset = 0.2f,
            pointOffset = 0.2f,
        )
    }

    fun darkConfig(c1: Color, c2: Color, c3: Color, c4: Color, b1: Color, b2: Color, b3: Color, b4: Color): BgEffectConfig.Config {
        val g1 = auroraColors(c1, c2, c3, c4, alphaOverride = 0.48f)
        val g2 = auroraColors(b1, b2, b3, b4, alphaOverride = 0.52f)
        val g3 = auroraColors(c3, c1, c4, c2, alphaOverride = 0.50f)
        return BgEffectConfig.Config(
            points = AURORA_POINTS,
            colors1 = g1,
            colors2 = g2,
            colors3 = g3,
            colorInterpPeriod = 8.0f,
            lightOffset = 0.0f,
            saturateOffset = 0.17f,
            pointOffset = 0.35f,
        )
    }

    return when (settings.accentPresetId) {
        1 -> if (!isDark) { // 天空蓝
            lightConfig(
                Color(0xFFBDE6FF), Color(0xFFD6F1FF), Color(0xFFA7D8FF), Color(0xFFC2CEFF),
                Color(0xFF9EE7F5), Color(0xFFDCF2FF), Color(0xFFB5DAFF), Color(0xFFD1ECFA),
            )
        } else {
            darkConfig(
                Color(0xFF0A4E8A), Color(0xFF086E8C), Color(0xFF143C78), Color(0xFF0B5A7A),
                Color(0xFF073E73), Color(0xFF0E6E9E), Color(0xFF18366B), Color(0xFF0D4E6E),
            )
        }
        2 -> if (!isDark) { // 清新粉
            lightConfig(
                Color(0xFFFFD6E8), Color(0xFFFFE5F0), Color(0xFFFBBAD6), Color(0xFFE4C6FF),
                Color(0xFFFFC4DC), Color(0xFFFFEAF2), Color(0xFFF5B8E4), Color(0xFFD9C7FF),
            )
        } else {
            darkConfig(
                Color(0xFF8C245A), Color(0xFF6B2668), Color(0xFFA32E63), Color(0xFF4F2470),
                Color(0xFF7D1F4F), Color(0xFF8E2F76), Color(0xFF5D2162), Color(0xFF963465),
            )
        }
        3 -> if (!isDark) { // 养眼绿
            lightConfig(
                Color(0xFFC3F2DF), Color(0xFFE0FAEE), Color(0xFFA8E9D0), Color(0xFFC2ECFA),
                Color(0xFFB4F0C8), Color(0xFFE2F7F0), Color(0xFFA9E4DF), Color(0xFFCEF2CC),
            )
        } else {
            darkConfig(
                Color(0xFF0D6B4F), Color(0xFF0B5B5E), Color(0xFF167346), Color(0xFF0E4F6B),
                Color(0xFF095944), Color(0xFF146E62), Color(0xFF135E3F), Color(0xFF0B4E5C),
            )
        }
        4 -> if (!isDark) { // 浪漫紫
            lightConfig(
                Color(0xFFE0D1FF), Color(0xFFEDE4FF), Color(0xFFCBB6FF), Color(0xFFF2C8F0),
                Color(0xFFC8CEFF), Color(0xFFF0E6FF), Color(0xFFD9B8FF), Color(0xFFDAC4F7),
            )
        } else {
            darkConfig(
                Color(0xFF4A288C), Color(0xFF622684), Color(0xFF33267C), Color(0xFF732B82),
                Color(0xFF3D227A), Color(0xFF6C298C), Color(0xFF4C2E8F), Color(0xFF2B226E),
            )
        }
        5 -> if (!isDark) { // 活力橙
            lightConfig(
                Color(0xFFFFE1C2), Color(0xFFFFEFE0), Color(0xFFFFCCA0), Color(0xFFFFC9CC),
                Color(0xFFFFDDA8), Color(0xFFFFF2E2), Color(0xFFFFD0B5), Color(0xFFFEE1B6),
            )
        } else {
            darkConfig(
                Color(0xFF8C3E14), Color(0xFF8A2C22), Color(0xFF805012), Color(0xFF7A2D36),
                Color(0xFF7A3510), Color(0xFF8F4918), Color(0xFF7D2E28), Color(0xFF6E4312),
            )
        }
        6 -> if (!isDark) { // 悠然棕
            lightConfig(
                Color(0xFFEDE0CC), Color(0xFFF6EFE3), Color(0xFFE0CEB2), Color(0xFFD6DDD0),
                Color(0xFFE6D5B8), Color(0xFFF4ECDE), Color(0xFFDCCBB0), Color(0xFFE5DBCA),
            )
        } else {
            darkConfig(
                Color(0xFF5C421C), Color(0xFF4E3D26), Color(0xFF66491E), Color(0xFF3D382B),
                Color(0xFF523918), Color(0xFF5E4725), Color(0xFF45341B), Color(0xFF4D3E28),
            )
        }
        else -> { // 自定义取色：按色相偏移自动生成协调的四点极光配色
            val baseColor = android.graphics.Color.valueOf(settings.customAccentArgb.toInt())
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(baseColor.toArgb(), hsv)
            fun shifted(hueOffset: Float, sat: Float, value: Float): Color {
                val h = (hsv[0] + hueOffset + 360f) % 360f
                val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
                return Color(argb)
            }
            if (!isDark) {
                lightConfig(
                    shifted(-28f, (hsv[1] * 0.34f).coerceIn(0.14f, 0.34f), 0.99f),
                    shifted(0f, (hsv[1] * 0.20f).coerceIn(0.08f, 0.24f), 0.99f),
                    shifted(26f, (hsv[1] * 0.36f).coerceIn(0.14f, 0.36f), 0.98f),
                    shifted(54f, (hsv[1] * 0.30f).coerceIn(0.12f, 0.30f), 0.98f),
                    shifted(-14f, (hsv[1] * 0.32f).coerceIn(0.14f, 0.32f), 0.99f),
                    shifted(12f, (hsv[1] * 0.16f).coerceIn(0.07f, 0.22f), 1.0f),
                    shifted(38f, (hsv[1] * 0.34f).coerceIn(0.12f, 0.34f), 0.98f),
                    shifted(-42f, (hsv[1] * 0.26f).coerceIn(0.10f, 0.28f), 0.99f),
                )
            } else {
                darkConfig(
                    shifted(-28f, (hsv[1] * 0.78f).coerceIn(0.35f, 0.85f), 0.56f),
                    shifted(0f, (hsv[1] * 0.70f).coerceIn(0.30f, 0.78f), 0.50f),
                    shifted(26f, (hsv[1] * 0.75f).coerceIn(0.32f, 0.82f), 0.52f),
                    shifted(54f, (hsv[1] * 0.68f).coerceIn(0.28f, 0.75f), 0.46f),
                    shifted(-14f, (hsv[1] * 0.76f).coerceIn(0.32f, 0.82f), 0.48f),
                    shifted(12f, (hsv[1] * 0.72f).coerceIn(0.30f, 0.80f), 0.56f),
                    shifted(38f, (hsv[1] * 0.74f).coerceIn(0.32f, 0.80f), 0.44f),
                    shifted(-42f, (hsv[1] * 0.66f).coerceIn(0.28f, 0.76f), 0.46f),
                )
            }
        }
    }
}

/** 从 NexioUI 标准语义色板派生主题色，确保所有角色色协调一致。 */
fun buildGlazeColorScheme(settings: GlazeSettings, isDark: Boolean): NexioColorScheme {
    val base = if (isDark) NexioDarkColorScheme else NexioLightColorScheme
    if (settings.accentPresetId == 0) return base
    val accent = resolveAccentColor(settings, isDark)
    val containerBase = if (isDark) Color(0xFF1E1E1E) else Color.White
    return base.copy(
        primary = accent,
        primaryContainer = lerp(accent, Color.White, if (isDark) 0.14f else 0.22f),
        tertiaryContainer = lerp(containerBase, accent, if (isDark) 0.24f else 0.12f),
        onTertiaryContainer = accent,
        disabledPrimarySlider = lerp(containerBase, accent, if (isDark) 0.35f else 0.32f),
        disabledPrimaryButton = lerp(containerBase, accent, if (isDark) 0.28f else 0.25f),
        sliderKeyPointForeground = lerp(accent, Color.White, 0.25f),
    )
}

@Composable
fun GlazeTheme(
    settings: GlazeSettings,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = buildGlazeColorScheme(settings, isDark)
    val nexioLevel = settings.materialLevel.toNexioLevel()
    val view = LocalView.current

    SideEffect {
        if (NexioMaterial.level != nexioLevel) {
            GlazeDiagnostics.log("THEME", "NexioMaterial.level ${NexioMaterial.level} -> $nexioLevel")
            NexioMaterial.level = nexioLevel
        }
        if (!view.isInEditMode) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val auroraPreset = remember(settings.accentPresetId, settings.customAccentArgb, isDark) {
        buildGlazeAuroraPreset(settings, isDark)
    }
    val accentKey = remember(settings.accentPresetId, settings.customAccentArgb) {
        (settings.accentPresetId.toLong() shl 32) xor settings.customAccentArgb
    }

    CompositionLocalProvider(
        LocalMaterialNoneEnabled provides (nexioLevel == NexioMaterialLevel.None),
        LocalNexioPredictiveBackEnabled provides false,
        LocalUseFakeProgressiveBlur provides true,
        LocalGlazeAuroraPreset provides auroraPreset,
        LocalGlazeAccentKey provides accentKey,
    ) {
        NexioTheme(
            isDark = isDark,
            colorScheme = scheme,
            content = content,
        )
    }
}

/** 读取 Android 12+ 真实屏幕物理四角圆角（像素），并做安全范围钳制以防厂商异常值。 */
fun readScreenCornerRadiiPx(view: View): ScreenCornerRadiiPx {
    val result = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@runCatching ScreenCornerRadiiPx.Zero
        val insets = view.rootWindowInsets ?: return@runCatching ScreenCornerRadiiPx.Zero
        val maxSafe = (minOf(view.width, view.height).takeIf { it > 0 }?.times(0.25f) ?: 180f)
            .coerceIn(0f, 220f)
        fun clampCorner(position: Int): Float {
            val raw = insets.getRoundedCorner(position)?.radius?.toFloat() ?: 0f
            return if (raw.isFinite()) raw.coerceIn(0f, maxSafe) else 0f
        }
        ScreenCornerRadiiPx(
            topLeft = clampCorner(RoundedCorner.POSITION_TOP_LEFT),
            topRight = clampCorner(RoundedCorner.POSITION_TOP_RIGHT),
            bottomRight = clampCorner(RoundedCorner.POSITION_BOTTOM_RIGHT),
            bottomLeft = clampCorner(RoundedCorner.POSITION_BOTTOM_LEFT),
        )
    }.onFailure { err ->
        GlazeDiagnostics.log("CORNER", "readScreenCornerRadiiPx failed: ${err.javaClass.simpleName}: ${err.message}")
    }.getOrDefault(ScreenCornerRadiiPx.Zero)
    GlazeDiagnostics.log(
        "CORNER",
        "size=${view.width}x${view.height} radii=[${result.topLeft},${result.topRight},${result.bottomRight},${result.bottomLeft}]",
    )
    return result
}
