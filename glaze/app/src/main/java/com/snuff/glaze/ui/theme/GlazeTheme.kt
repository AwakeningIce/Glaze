package com.snuff.glaze.ui.theme

import android.app.Activity
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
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

    CompositionLocalProvider(
        LocalMaterialNoneEnabled provides (nexioLevel == NexioMaterialLevel.None),
        LocalNexioPredictiveBackEnabled provides false,
        LocalUseFakeProgressiveBlur provides true,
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
