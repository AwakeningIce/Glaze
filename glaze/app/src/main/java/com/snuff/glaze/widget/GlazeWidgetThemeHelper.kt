package com.snuff.glaze.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import com.snuff.glaze.R
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.data.model.WidgetTransparencyStyle
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.theme.resolveAccentColor

/** 小组件视觉调色板（随深浅色、Glaze 主题色与通透材质档位动态派生）。 */
data class WidgetVisualPalette(
    val isDark: Boolean,
    val accentColor: Int,
    val accentSoftColor: Int,
    val titleColor: Int,
    val subtitleColor: Int,
    val mutedColor: Int,
    @DrawableRes val bgDrawableRes: Int,
    @DrawableRes val itemBgDrawableRes: Int,
    @DrawableRes val pillBgDrawableRes: Int,
)

object GlazeWidgetThemeHelper {

    fun resolvePalette(context: Context, settings: GlazeSettings): WidgetVisualPalette {
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (settings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        val accent = resolveAccentColor(settings, isDark).toArgb()
        val accentSoft = Color.argb(
            if (isDark) 58 else 32,
            Color.red(accent),
            Color.green(accent),
            Color.blue(accent),
        )
        val bgRes = when (settings.widgetTransparency) {
            WidgetTransparencyStyle.GLASS -> if (isDark) R.drawable.widget_bg_glass_dark else R.drawable.widget_bg_glass_light
            WidgetTransparencyStyle.FROSTED -> if (isDark) R.drawable.widget_bg_frosted_dark else R.drawable.widget_bg_frosted_light
            WidgetTransparencyStyle.SOLID -> if (isDark) R.drawable.widget_bg_solid_dark else R.drawable.widget_bg_solid_light
        }
        return WidgetVisualPalette(
            isDark = isDark,
            accentColor = accent,
            accentSoftColor = accentSoft,
            titleColor = if (isDark) Color.parseColor("#F3F4F6") else Color.parseColor("#111827"),
            subtitleColor = if (isDark) Color.parseColor("#CBD5E1") else Color.parseColor("#4B5563"),
            mutedColor = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#6B7280"),
            bgDrawableRes = bgRes,
            itemBgDrawableRes = if (isDark) R.drawable.widget_item_bg_dark else R.drawable.widget_item_bg_light,
            pillBgDrawableRes = if (isDark) R.drawable.widget_pill_dark else R.drawable.widget_pill_light,
        )
    }

    /** 绘制抗锯齿圆角进度条（带轻柔渐变高亮）。 */
    fun renderFocusProgressBar(
        widthPx: Int = 260,
        heightPx: Int = 14,
        ratio: Float,
        accentColor: Int,
        isDark: Boolean,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(26, 15, 23, 42)
        }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, trackPaint)

        val clamped = ratio.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val fillWidth = (widthPx * clamped).coerceAtLeast(heightPx.toFloat())
            val lighter = lightenColor(accentColor, 0.22f)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, fillWidth, 0f,
                    accentColor, lighter,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(RectF(0f, 0f, fillWidth, heightPx.toFloat()), radius, radius, fillPaint)
        }
        return bitmap
    }

    /** 绘制抗锯齿圆形专注进度环（尺寸克制，避免 RemoteViews 内存超限）。 */
    fun renderFocusRing(
        sizePx: Int = 144,
        ratio: Float,
        accentColor: Int,
        isDark: Boolean,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeWidth = sizePx * 0.11f
        val pad = strokeWidth / 2f + 2f
        val oval = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            color = if (isDark) Color.argb(52, 255, 255, 255) else Color.argb(28, 15, 23, 42)
        }
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        val fillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(
                if (isDark) 36 else 22,
                Color.red(accentColor),
                Color.green(accentColor),
                Color.blue(accentColor),
            )
        }
        val innerR = (sizePx / 2f) - strokeWidth - 2f
        if (innerR > 0f) {
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, innerR, fillBgPaint)
        }

        val clamped = ratio.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val sweep = 360f * clamped
            val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
                color = accentColor
            }
            canvas.drawArc(oval, -90f, sweep, false, progressPaint)
        }
        return bitmap
    }

    /** 绘制主题色圆角胶囊按钮底图。 */
    fun renderAccentPill(
        widthPx: Int = 240,
        heightPx: Int = 72,
        accentColor: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f
        val lighter = lightenColor(accentColor, 0.14f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                accentColor, lighter,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, paint)
        return bitmap
    }

    /** 绘制抗锯齿主题色圆底 + 白色对勾图标（避免 setColorFilter 把白勾染成实心圆点）。 */
    fun renderCheckedCircle(
        sizePx: Int = 54,
        accentColor: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = sizePx / 2f
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentColor
        }
        canvas.drawCircle(radius, radius, radius - 1f, circlePaint)

        val checkPath = Path().apply {
            moveTo(sizePx * 0.28f, sizePx * 0.52f)
            lineTo(sizePx * 0.44f, sizePx * 0.68f)
            lineTo(sizePx * 0.73f, sizePx * 0.36f)
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = sizePx * 0.11f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(checkPath, checkPaint)
        return bitmap
    }

    /** 绘制星座 7 星连线与已点亮星芒光晕位图（用于 4×2 星座进度桌面小组件）。 */
    fun renderConstellationBitmap(
        widthPx: Int = 224,
        heightPx: Int = 176,
        litCount: Int,
        accentColor: Int,
        isDark: Boolean,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()

        // 7 颗星优雅弧形布局
        val pts = listOf(
            w * 0.12f to h * 0.62f,
            w * 0.25f to h * 0.36f,
            w * 0.40f to h * 0.50f,
            w * 0.54f to h * 0.28f,
            w * 0.68f to h * 0.54f,
            w * 0.80f to h * 0.30f,
            w * 0.90f to h * 0.62f,
        )
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            color = if (isDark) Color.argb(95, 160, 210, 255) else Color.argb(90, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        val path = Path().apply {
            pts.forEachIndexed { idx, (x, y) ->
                if (idx == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        canvas.drawPath(path, linePaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        pts.forEachIndexed { idx, (x, y) ->
            val lit = idx < litCount
            if (lit) {
                glowPaint.color = Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                canvas.drawCircle(x, y, 16f, glowPaint)
                glowPaint.color = Color.argb(140, 255, 255, 255)
                canvas.drawCircle(x, y, 9f, glowPaint)
                dotPaint.color = if (isDark) Color.WHITE else accentColor
                canvas.drawCircle(x, y, 5.2f, dotPaint)
            } else {
                dotPaint.color = if (isDark) Color.argb(85, 255, 255, 255) else Color.argb(75, 15, 23, 42)
                canvas.drawCircle(x, y, 4.0f, dotPaint)
            }
        }
        return bitmap
    }

    private fun lightenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }
}
