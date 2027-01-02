package com.snuff.glaze.star.companion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.runtime.Immutable

/**
 * 5 只陪伴星灵定义：含程序化高质感矢量绘图，无外部版权依赖；
 * 若本地星空扩展包提供覆盖图，则在 GPU 水波卡片中自动启用绿幕/暗底软抠像。
 */
@Immutable
data class StarCompanionSpec(
    val id: String,
    val name: String,
    val title: String,
    val primaryArgb: Long,
    val accentArgb: Long,
    val greeting: String,
    val nightLine: String,
)

object CompanionCatalog {
    val COMPANIONS: List<StarCompanionSpec> = listOf(
        StarCompanionSpec(
            id = "cat",
            name = "星夜橘猫",
            title = "蜷在银河边打盹的旅伴",
            primaryArgb = 0xFFFFB36B,
            accentArgb = 0xFFFFE1B3,
            greeting = "喵，今天也留了安静的十分钟给你。",
            nightLine = "别盯屏幕太久啦，看看今晚的星星吧。",
        ),
        StarCompanionSpec(
            id = "rabbit",
            name = "月光玉兔",
            title = "收集微光与好梦的信使",
            primaryArgb = 0xFFE6ECFF,
            accentArgb = 0xFFB8D4FF,
            greeting = "我把你点亮的每一颗星都记下来了。",
            nightLine = "月晕很温柔，早点休息也是一种自律。",
        ),
        StarCompanionSpec(
            id = "owl",
            name = "星图夜枭",
            title = "洞察长周期专注的守夜者",
            primaryArgb = 0xFF9E8CFF,
            accentArgb = 0xFFD9CFFF,
            greeting = "冷静、清晰，下一步就会更靠近目标。",
            nightLine = "真正的定力，是在想分心时多停顿三秒。",
        ),
        StarCompanionSpec(
            id = "fox",
            name = "极光星狐",
            title = "掠过北纬星河的灵动伙伴",
            primaryArgb = 0xFF4FD8C4,
            accentArgb = 0xFFB2FFF1,
            greeting = "刚才那次克制退出，像极光一样干净利落！",
            nightLine = "保持轻盈节奏，明天继续点亮下一座星座。",
        ),
        StarCompanionSpec(
            id = "whale",
            name = "星云小鲸",
            title = "在深空星海里缓慢呼吸",
            primaryArgb = 0xFF5FA8FF,
            accentArgb = 0xFFC4E2FF,
            greeting = "吸气，慢下来，这里没有急着催你的消息。",
            nightLine = "和星星一起浮沉，焦虑会慢慢沉到湖底。",
        ),
    )

    fun byId(id: String): StarCompanionSpec =
        COMPANIONS.firstOrNull { it.id == id } ?: COMPANIONS.first()

    /**
     * 程序化绘制 512×512 柔光水彩风透明 RGBA 星灵剪影位图，
     * 供 GPU 水波倒影卡片与湖岸浮标复用。
     */
    fun renderBuiltInBitmap(spec: StarCompanionSpec, size: Int = 512): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val pColor = spec.primaryArgb.toInt()
        val aColor = spec.accentArgb.toInt()

        // 背后柔光星晕
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.5f, s * 0.52f, s * 0.40f,
                intArrayOf(withAlpha(aColor, 170), withAlpha(pColor, 60), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(s * 0.5f, s * 0.52f, s * 0.40f, haloPaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                s * 0.3f, s * 0.2f, s * 0.7f, s * 0.85f,
                intArrayOf(aColor, pColor),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        val earPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pColor }
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 26, 36, 64) }
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(240, 255, 255, 255) }

        when (spec.id) {
            "cat" -> {
                // 猫耳
                val leftEar = Path().apply {
                    moveTo(s * 0.34f, s * 0.42f); lineTo(s * 0.31f, s * 0.24f); lineTo(s * 0.45f, s * 0.35f); close()
                }
                val rightEar = Path().apply {
                    moveTo(s * 0.66f, s * 0.42f); lineTo(s * 0.69f, s * 0.24f); lineTo(s * 0.55f, s * 0.35f); close()
                }
                c.drawPath(leftEar, earPaint); c.drawPath(rightEar, earPaint)
                // 身体与圆头
                c.drawOval(s * 0.30f, s * 0.48f, s * 0.70f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.44f, s * 0.16f, bodyPaint)
                // 蜷尾
                val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = s * 0.055f; strokeCap = Paint.Cap.ROUND; color = pColor
                }
                val tail = Path().apply {
                    moveTo(s * 0.67f, s * 0.74f)
                    cubicTo(s * 0.82f, s * 0.74f, s * 0.80f, s * 0.50f, s * 0.70f, s * 0.56f)
                }
                c.drawPath(tail, tailPaint)
            }
            "rabbit" -> {
                // 长耳
                c.drawOval(s * 0.35f, s * 0.14f, s * 0.46f, s * 0.44f, bodyPaint)
                c.drawOval(s * 0.54f, s * 0.14f, s * 0.65f, s * 0.44f, bodyPaint)
                c.drawOval(s * 0.32f, s * 0.50f, s * 0.68f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.44f, s * 0.16f, bodyPaint)
            }
            "owl" -> {
                // 圆润羽身与小耳羽
                val earL = Path().apply { moveTo(s * 0.36f, s * 0.38f); lineTo(s * 0.33f, s * 0.25f); lineTo(s * 0.44f, s * 0.34f); close() }
                val earR = Path().apply { moveTo(s * 0.64f, s * 0.38f); lineTo(s * 0.67f, s * 0.25f); lineTo(s * 0.56f, s * 0.34f); close() }
                c.drawPath(earL, earPaint); c.drawPath(earR, earPaint)
                c.drawOval(s * 0.29f, s * 0.36f, s * 0.71f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.42f, s * 0.16f, bodyPaint)
                val belly = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(aColor, 200) }
                c.drawOval(s * 0.38f, s * 0.53f, s * 0.62f, s * 0.78f, belly)
            }
            "fox" -> {
                val earL = Path().apply { moveTo(s * 0.34f, s * 0.44f); lineTo(s * 0.28f, s * 0.20f); lineTo(s * 0.46f, s * 0.36f); close() }
                val earR = Path().apply { moveTo(s * 0.66f, s * 0.44f); lineTo(s * 0.72f, s * 0.20f); lineTo(s * 0.54f, s * 0.36f); close() }
                c.drawPath(earL, earPaint); c.drawPath(earR, earPaint)
                c.drawOval(s * 0.31f, s * 0.50f, s * 0.69f, s * 0.84f, bodyPaint)
                val head = Path().apply {
                    moveTo(s * 0.50f, s * 0.57f)
                    lineTo(s * 0.31f, s * 0.40f)
                    quadTo(s * 0.50f, s * 0.28f, s * 0.69f, s * 0.40f)
                    close()
                }
                c.drawPath(head, bodyPaint)
                val tail = Path().apply {
                    moveTo(s * 0.64f, s * 0.78f)
                    cubicTo(s * 0.86f, s * 0.72f, s * 0.84f, s * 0.44f, s * 0.72f, s * 0.46f)
                    cubicTo(s * 0.68f, s * 0.58f, s * 0.64f, s * 0.70f, s * 0.64f, s * 0.78f)
                    close()
                }
                c.drawPath(tail, bodyPaint)
            }
            else -> {
                // 星云小鲸
                c.drawOval(s * 0.20f, s * 0.40f, s * 0.76f, s * 0.74f, bodyPaint)
                val fluke = Path().apply {
                    moveTo(s * 0.72f, s * 0.56f)
                    lineTo(s * 0.88f, s * 0.40f)
                    quadTo(s * 0.82f, s * 0.56f, s * 0.88f, s * 0.72f)
                    close()
                }
                c.drawPath(fluke, bodyPaint)
                // 头顶星芒喷泉
                c.drawCircle(s * 0.40f, s * 0.28f, s * 0.025f, sparklePaint)
                c.drawCircle(s * 0.46f, s * 0.22f, s * 0.018f, sparklePaint)
            }
        }

        // 统一柔和闭眼/微笑神态与高光点
        if (spec.id != "whale") {
            c.drawCircle(s * 0.44f, s * 0.43f, s * 0.022f, eyePaint)
            c.drawCircle(s * 0.56f, s * 0.43f, s * 0.022f, eyePaint)
            c.drawCircle(s * 0.433f, s * 0.423f, s * 0.008f, sparklePaint)
            c.drawCircle(s * 0.553f, s * 0.423f, s * 0.008f, sparklePaint)
        } else {
            c.drawCircle(s * 0.34f, s * 0.55f, s * 0.022f, eyePaint)
            c.drawCircle(s * 0.333f, s * 0.543f, s * 0.008f, sparklePaint)
        }

        // 身边漂浮的两颗小星尘
        drawTinyStar(c, s * 0.22f, s * 0.32f, s * 0.032f, sparklePaint)
        drawTinyStar(c, s * 0.78f, s * 0.28f, s * 0.024f, sparklePaint)
        return bmp
    }

    private fun drawTinyStar(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx, cy, cx + r, cy)
            quadTo(cx, cy, cx, cy + r)
            quadTo(cx, cy, cx - r, cy)
            quadTo(cx, cy, cx, cy - r)
            close()
        }
        c.drawPath(path, p)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
