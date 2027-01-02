package com.snuff.glaze.star.companion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Immutable
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * 5 只陪伴星灵定义：
 * - 完整对齐 37 段动作实拍视频（`.mp4`）与 5 张拎起立绘（`ghost-<id>-lifted.webp`）；
 * - 若本地星空资产包缺失，自动回退为程序化柔光水彩位图，保证零崩溃。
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
    val idleVideoAsset: String,
    val actionVideoAssets: List<String>,
    val liftedAsset: String,
    val actionLabelMap: Map<String, String> = emptyMap(),
) {
    /** 根据动作文件名获取中文互动短句。 */
    fun labelForAction(assetName: String): String =
        actionLabelMap[assetName] ?: "正安静陪着你"
}

object CompanionCatalog {
    private val liftedCache = ConcurrentHashMap<String, Bitmap>()

    val COMPANIONS: List<StarCompanionSpec> = listOf(
        StarCompanionSpec(
            id = "cat",
            name = "星夜小猫",
            title = "蜷在银河边打盹的旅伴",
            primaryArgb = 0xFFFFB36B,
            accentArgb = 0xFFFFE1B3,
            greeting = "喵，今天也留了安静的十分钟给你。",
            nightLine = "别盯屏幕太久啦，看看今晚的星星吧。",
            idleVideoAsset = "ghost-cat-side.mp4",
            actionVideoAssets = listOf(
                "ghost-cat-side.mp4",
                "ghost-cat-side-hop.mp4",
                "ghost-cat-side-loaf.mp4",
                "ghost-cat-side-loaf-up.mp4",
                "ghost-cat-side-reach.mp4",
                "ghost-cat-side-scratch.mp4",
                "ghost-cat-side-stretch.mp4",
                "ghost-cat-side-sway.mp4",
            ),
            liftedAsset = "ghost-cat-lifted.webp",
            actionLabelMap = mapOf(
                "ghost-cat-side.mp4" to "喵，静静望着湖面星光",
                "ghost-cat-side-hop.mp4" to "开心地轻盈跳了一下！",
                "ghost-cat-side-loaf.mp4" to "揣起小手趴成了猫猫面包",
                "ghost-cat-side-loaf-up.mp4" to "伸个小脑袋打招呼",
                "ghost-cat-side-reach.mp4" to "想伸手够一够天上的星星",
                "ghost-cat-side-scratch.mp4" to "挠挠耳朵，放松一下",
                "ghost-cat-side-stretch.mp4" to "舒舒服服伸了个大懒腰",
                "ghost-cat-side-sway.mp4" to "跟着晚风轻轻摇晃尾巴",
            ),
        ),
        StarCompanionSpec(
            id = "dog",
            name = "追星小狗",
            title = "摇着尾巴守护专注的小跟班",
            primaryArgb = 0xFFFFCF7D,
            accentArgb = 0xFFFFECC4,
            greeting = "汪！只要你在专注，我就在湖边守着你。",
            nightLine = "今天也很棒，早点休息蓄满活力吧。",
            idleVideoAsset = "ghost-dog-wag.mp4",
            actionVideoAssets = listOf(
                "ghost-dog-wag.mp4",
                "ghost-dog-beg.mp4",
                "ghost-dog-dig.mp4",
                "ghost-dog-hop.mp4",
                "ghost-dog-lie.mp4",
                "ghost-dog-lie-up.mp4",
                "ghost-dog-pounce.mp4",
                "ghost-dog-reach.mp4",
                "ghost-dog-shake.mp4",
            ),
            liftedAsset = "ghost-dog-lifted.webp",
            actionLabelMap = mapOf(
                "ghost-dog-wag.mp4" to "摇着尾巴等你一起出发",
                "ghost-dog-beg.mp4" to "乖乖坐好求摸头",
                "ghost-dog-dig.mp4" to "在星砂边好奇地刨了刨",
                "ghost-dog-hop.mp4" to "雀跃地蹦了一下！",
                "ghost-dog-lie.mp4" to "安静趴在湖畔陪你计时",
                "ghost-dog-lie-up.mp4" to "听见声音立刻抬头看你",
                "ghost-dog-pounce.mp4" to "扑向一缕飘过的萤火星光",
                "ghost-dog-reach.mp4" to "抬起前爪跟你击个掌",
                "ghost-dog-shake.mp4" to "抖抖毛发甩掉所有疲惫",
            ),
        ),
        StarCompanionSpec(
            id = "otter",
            name = "银河水獭",
            title = "在静谧星湖边漂浮的伙伴",
            primaryArgb = 0xFF7FD1FF,
            accentArgb = 0xFFCDEEFF,
            greeting = "我把你点亮的每一颗星都轻轻捧在手心。",
            nightLine = "像水面一样平静，思绪自然会清澈。",
            idleVideoAsset = "ghost-otter-pat.mp4",
            actionVideoAssets = listOf(
                "ghost-otter-pat.mp4",
                "ghost-otter-hug.mp4",
                "ghost-otter-kick.mp4",
                "ghost-otter-reach.mp4",
                "ghost-otter-rub.mp4",
                "ghost-otter-stretch.mp4",
            ),
            liftedAsset = "ghost-otter-lifted.webp",
            actionLabelMap = mapOf(
                "ghost-otter-pat.mp4" to "轻轻拍拍圆滚滚的肚皮",
                "ghost-otter-hug.mp4" to "抱住一颗小小的星光贝壳",
                "ghost-otter-kick.mp4" to "在水边悠闲晃着小脚丫",
                "ghost-otter-reach.mp4" to "向湖对岸轻轻招手",
                "ghost-otter-rub.mp4" to "揉揉脸颊，保持清醒",
                "ghost-otter-stretch.mp4" to "舒展身体深呼吸一口",
            ),
        ),
        StarCompanionSpec(
            id = "bear",
            name = "星云小熊",
            title = "温柔沉稳的长周期守夜者",
            primaryArgb = 0xFFA99BFF,
            accentArgb = 0xFFE0D9FF,
            greeting = "慢一点没关系，稳稳走完这一段就好。",
            nightLine = "有我在背后托底，安心把今天收尾吧。",
            idleVideoAsset = "ghost-bear-wave.mp4",
            actionVideoAssets = listOf(
                "ghost-bear-wave.mp4",
                "ghost-bear-feet.mp4",
                "ghost-bear-kick.mp4",
                "ghost-bear-reach.mp4",
                "ghost-bear-shake.mp4",
                "ghost-bear-stretch.mp4",
            ),
            liftedAsset = "ghost-bear-lifted.webp",
            actionLabelMap = mapOf(
                "ghost-bear-wave.mp4" to "慢悠悠朝你挥挥熊掌",
                "ghost-bear-feet.mp4" to "晃晃脚丫享受宁静夜色",
                "ghost-bear-kick.mp4" to "轻轻踢了踢湖边的星影",
                "ghost-bear-reach.mp4" to "探出爪子给你一份鼓励",
                "ghost-bear-shake.mp4" to "抖落肩上细碎的星尘",
                "ghost-bear-stretch.mp4" to "伸个踏实满足的懒腰",
            ),
        ),
        StarCompanionSpec(
            id = "penguin",
            name = "极光企鹅",
            title = "摇摆穿梭在极光与星海之间",
            primaryArgb = 0xFF56DFCE,
            accentArgb = 0xFFB8FFF4,
            greeting = "啪嗒啪嗒，今天也一起保持轻盈节奏！",
            nightLine = "极光很柔，闭眼休息也是在蓄能哦。",
            idleVideoAsset = "ghost-penguin-waddle.mp4",
            actionVideoAssets = listOf(
                "ghost-penguin-waddle.mp4",
                "ghost-penguin-balance.mp4",
                "ghost-penguin-flap.mp4",
                "ghost-penguin-hop.mp4",
                "ghost-penguin-reach.mp4",
                "ghost-penguin-stomp.mp4",
                "ghost-penguin-stretch.mp4",
                "ghost-penguin-wave.mp4",
            ),
            liftedAsset = "ghost-penguin-lifted.webp",
            actionLabelMap = mapOf(
                "ghost-penguin-waddle.mp4" to "一摇一摆踱着小方步",
                "ghost-penguin-balance.mp4" to "认真练习单脚保持平衡",
                "ghost-penguin-flap.mp4" to "扑腾着圆圆的小翅膀！",
                "ghost-penguin-hop.mp4" to "开心得原地蹦高高",
                "ghost-penguin-reach.mp4" to "踮起脚尖够一够极光",
                "ghost-penguin-stomp.mp4" to "啪嗒啪嗒跺脚给你打气",
                "ghost-penguin-stretch.mp4" to "仰望夜空放松一下肩颈",
                "ghost-penguin-wave.mp4" to "挥舞小鳍向你道声晚安",
            ),
        ),
    )

    /** 兼容旧版 ID 映射（rabbit -> dog, owl -> otter, fox -> bear, whale -> penguin）。 */
    fun byId(id: String): StarCompanionSpec {
        val migrated = when (id) {
            "rabbit" -> "dog"
            "owl" -> "otter"
            "fox" -> "bear"
            "whale" -> "penguin"
            else -> id
        }
        return COMPANIONS.firstOrNull { it.id == migrated } ?: COMPANIONS.first()
    }

    /**
     * 加载并进程内缓存星灵拎起立绘（`starpause_pack/companions/ghost-<id>-lifted.webp`），
     * 自动执行亮度软抠像消除黑底并按非透明包围盒居中缩放，确保 5 只星灵大小协调通透。
     * 缺失资产时自动回退程序化柔光水彩位图；调用方严禁 recycle 返回的共享 Bitmap。
     */
    fun loadLiftedBitmap(context: Context, spec: StarCompanionSpec): Bitmap {
        liftedCache[spec.id]?.let { if (!it.isRecycled) return it }
        val appCtx = context.applicationContext
        val decoded = StarPauseAssetLocator.openStreamOrNull(appCtx, "companions/${spec.liftedAsset}")
            ?.use { stream -> runCatching { BitmapFactory.decodeStream(stream) }.getOrNull() }
        val result = if (decoded != null) {
            softKeyAndCenterBitmap(decoded, targetSize = 320).also { keyed ->
                if (keyed !== decoded) decoded.recycle()
            }
        } else {
            renderBuiltInBitmap(spec, 320)
        }
        liftedCache[spec.id] = result
        return result
    }

    /**
     * 对纯黑底立绘执行与着色器一致的 `smoothstep(0.05, 0.24, luma)` 软抠像并微提亮星夜辉光，
     * 再按有效像素包围盒等比居中绘制至留有 12% 边距的正方形透明画布。
     */
    private fun softKeyAndCenterBitmap(src: Bitmap, targetSize: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val t = ((luma - 0.05f) / (0.24f - 0.05f)).coerceIn(0f, 1f)
                val alphaF = t * t * (3f - 2f * t)
                if (alphaF < 0.004f) {
                    pixels[rowOffset + x] = 0
                } else {
                    val nr = (r + (255 - r) * (0.14f * alphaF)).toInt().coerceIn(0, 255)
                    val ng = (g + (255 - g) * (0.14f * alphaF)).toInt().coerceIn(0, 255)
                    val nb = (b + (255 - b) * (0.14f * alphaF)).toInt().coerceIn(0, 255)
                    val na = (alphaF * 255f).toInt().coerceIn(0, 255)
                    pixels[rowOffset + x] = (na shl 24) or (nr shl 16) or (ng shl 8) or nb
                    if (alphaF > 0.08f) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
        }

        val keyed = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        if (maxX <= minX || maxY <= minY) return keyed

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val srcRect = Rect(minX, minY, maxX + 1, maxY + 1)
        val boxW = (maxX - minX + 1).toFloat()
        val boxH = (maxY - minY + 1).toFloat()
        val maxSide = max(boxW, boxH)
        val usable = targetSize * 0.76f
        val scale = usable / maxSide
        val dstW = boxW * scale
        val dstH = boxH * scale
        val left = (targetSize - dstW) * 0.5f
        val top = (targetSize - dstH) * 0.5f
        canvas.drawBitmap(keyed, srcRect, RectF(left, top, left + dstW, top + dstH), paint)
        keyed.recycle()
        return out
    }

    /**
     * 程序化绘制 512×512 柔光水彩风透明 RGBA 星灵剪影位图，
     * 供缺失资产包时的水波倒影卡片与湖畔浮标兜底复用。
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
        val bellyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(aColor, 220) }
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 26, 36, 64) }
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(240, 255, 255, 255) }

        when (spec.id) {
            "cat" -> {
                val leftEar = Path().apply {
                    moveTo(s * 0.34f, s * 0.42f); lineTo(s * 0.31f, s * 0.24f); lineTo(s * 0.45f, s * 0.35f); close()
                }
                val rightEar = Path().apply {
                    moveTo(s * 0.66f, s * 0.42f); lineTo(s * 0.69f, s * 0.24f); lineTo(s * 0.55f, s * 0.35f); close()
                }
                c.drawPath(leftEar, earPaint); c.drawPath(rightEar, earPaint)
                c.drawOval(s * 0.30f, s * 0.48f, s * 0.70f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.44f, s * 0.16f, bodyPaint)
                val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = s * 0.055f; strokeCap = Paint.Cap.ROUND; color = pColor
                }
                val tail = Path().apply {
                    moveTo(s * 0.67f, s * 0.74f)
                    cubicTo(s * 0.82f, s * 0.74f, s * 0.80f, s * 0.50f, s * 0.70f, s * 0.56f)
                }
                c.drawPath(tail, tailPaint)
            }
            "dog" -> {
                // 垂耳小狗
                c.drawOval(s * 0.25f, s * 0.34f, s * 0.39f, s * 0.58f, earPaint)
                c.drawOval(s * 0.61f, s * 0.34f, s * 0.75f, s * 0.58f, earPaint)
                c.drawOval(s * 0.31f, s * 0.49f, s * 0.69f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.43f, s * 0.165f, bodyPaint)
                c.drawOval(s * 0.42f, s * 0.45f, s * 0.58f, s * 0.54f, bellyPaint)
            }
            "otter" -> {
                c.drawCircle(s * 0.36f, s * 0.32f, s * 0.05f, earPaint)
                c.drawCircle(s * 0.64f, s * 0.32f, s * 0.05f, earPaint)
                c.drawOval(s * 0.31f, s * 0.46f, s * 0.69f, s * 0.84f, bodyPaint)
                c.drawOval(s * 0.39f, s * 0.54f, s * 0.61f, s * 0.78f, bellyPaint)
                c.drawOval(s * 0.33f, s * 0.29f, s * 0.67f, s * 0.56f, bodyPaint)
            }
            "bear" -> {
                c.drawCircle(s * 0.36f, s * 0.29f, s * 0.068f, earPaint)
                c.drawCircle(s * 0.64f, s * 0.29f, s * 0.068f, earPaint)
                c.drawOval(s * 0.28f, s * 0.45f, s * 0.72f, s * 0.84f, bodyPaint)
                c.drawCircle(s * 0.50f, s * 0.42f, s * 0.175f, bodyPaint)
                c.drawOval(s * 0.39f, s * 0.56f, s * 0.61f, s * 0.78f, bellyPaint)
            }
            else -> {
                // 极光企鹅
                c.drawOval(s * 0.29f, s * 0.26f, s * 0.71f, s * 0.84f, bodyPaint)
                c.drawOval(s * 0.36f, s * 0.42f, s * 0.64f, s * 0.79f, bellyPaint)
                val beak = Path().apply {
                    moveTo(s * 0.46f, s * 0.44f); lineTo(s * 0.54f, s * 0.44f); lineTo(s * 0.50f, s * 0.50f); close()
                }
                c.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 196, 110) })
            }
        }

        c.drawCircle(s * 0.44f, s * 0.41f, s * 0.022f, eyePaint)
        c.drawCircle(s * 0.56f, s * 0.41f, s * 0.022f, eyePaint)
        c.drawCircle(s * 0.433f, s * 0.403f, s * 0.008f, sparklePaint)
        c.drawCircle(s * 0.553f, s * 0.403f, s * 0.008f, sparklePaint)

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
