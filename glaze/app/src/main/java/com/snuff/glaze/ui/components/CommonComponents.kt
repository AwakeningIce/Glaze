package com.snuff.glaze.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.background.BgEffectBackgroundWithPreset
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.interaction.ProvideGlassPressLight
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textbutton.TextButtonDefaults
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.backdrop.shadow.glassShadow
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.melt.rememberGlassMeltBinding
import com.haooz.softglass.shape.Continuity
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.theme.LocalGlazeAccentKey
import com.snuff.glaze.ui.theme.LocalGlazeAuroraPreset
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private const val GLAZE_CAPSULE_SHADER_KEY = "GlazeFloatingGlassCapsule"

/**
 * 创建纯采样降分辨率玻璃背景层。
 *
 * 必须传入自定义 `onDraw`（`{ drawContent() }`）使 `contentOnlyCapture = false`，
 * 确保离屏采样纹理以 [recordScale]（默认 0.5f，省 75% blit 面积）录制，而屏幕上正文仍保持 1x 清晰度。
 *
 * 注意：禁止在 `onDraw` 内直接 `drawRect`（`LayerBackdropModifier` 会先缩放画布至 `recordScale`，
 * 直接 `drawRect` 仅覆盖左上角子区域）；所有使用 `.layerBackdrop(...)` 的页面必须确保其**内部**首个全屏子节点
 * 绘制不透明底色（例如 `GlazeStaticAuroraBackground` 保持默认 `drawBaseSurface = true`），
 * 避免关闭极光或列表不满屏时采样层 alpha 为 0 导致 SoftGlass 弹窗/顶栏透明破洞。
 */
@Composable
fun rememberGlazeSampleBackdrop(recordScale: Float = 0.5f): LayerBackdrop {
    val onDraw: ContentDrawScope.() -> Unit = remember { { drawContent() } }
    return rememberLayerBackdrop(recordScale = recordScale, onDraw = onDraw)
}

/**
 * 二级页弹窗采样层登记栈：避免二级页触发全局 `GlazeMainDialogs` 时误采被 `MainLayerTransition`
 * 左移 20% 的底层主页 `pageBackdrop` 而产生右侧 20% 垂直透明截断。
 */
class GlazeSubPageBackdropRegistry {
    private val stack = mutableStateListOf<GlassBackdrop>()
    val current: GlassBackdrop? get() = stack.lastOrNull()
    fun push(backdrop: GlassBackdrop) {
        stack.remove(backdrop)
        stack.add(backdrop)
    }
    fun remove(backdrop: GlassBackdrop) {
        stack.remove(backdrop)
    }
}

val LocalGlazeSubPageBackdropRegistry = staticCompositionLocalOf<GlazeSubPageBackdropRegistry?> { null }

@Composable
fun RegisterSubPageDialogBackdrop(backdrop: GlassBackdrop) {
    val registry = LocalGlazeSubPageBackdropRegistry.current ?: return
    val embedded = LocalEmbeddedInSplitPane.current
    val visible = LocalPageVisible.current
    DisposableEffect(registry, backdrop, embedded, visible) {
        if (!embedded && visible) {
            registry.push(backdrop)
            onDispose { registry.remove(backdrop) }
        } else {
            onDispose { }
        }
    }
}

private data class AuroraCacheKey(
    val isDark: Boolean,
    val isFullSize: Boolean,
    val surfaceArgb: Int,
    val accentKey: Long,
    val width: Int,
    val height: Int,
)

private object AuroraBitmapCache {
    private val cache = object : LinkedHashMap<AuroraCacheKey, ImageBitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<AuroraCacheKey, ImageBitmap>?): Boolean {
            return size > 4
        }
    }

    @Synchronized
    fun get(key: AuroraCacheKey): ImageBitmap? = cache[key]

    @Synchronized
    fun findCompatible(
        isDark: Boolean,
        isFullSize: Boolean,
        surfaceArgb: Int,
        accentKey: Long,
    ): ImageBitmap? = cache.entries.lastOrNull { (k, _) ->
        k.isDark == isDark &&
            k.isFullSize == isFullSize &&
            k.surfaceArgb == surfaceArgb &&
            k.accentKey == accentKey
    }?.value

    @Synchronized
    fun put(key: AuroraCacheKey, bitmap: ImageBitmap) {
        cache[key] = bitmap
    }

    @Synchronized
    fun clear() {
        cache.clear()
    }
}

private val auroraBitmapVersionState = mutableIntStateOf(0)

/** 极光位图首次光栅化完成或缓存更新时递增，供各页 layerBackdrop recordKey 自动补录 1 帧。 */
@Composable
fun rememberGlazeAuroraVersion(): Int = auroraBitmapVersionState.intValue

/** 释放进程级极光背景缓存位图（供系统低内存回调调用，不影响下次按需重建）。 */
fun clearGlazeAuroraCache() {
    AuroraBitmapCache.clear()
}

/**
 * 静态极光背景光栅化缓存层（进程级共享缓存 + 随主题配色平滑交叉淡入切换）。
 *
 * 将 NexioUI 的 `BgEffectBackgroundWithPreset(dynamicBackground = false)`（含 Perlin 噪声与 HSV 变换 AGSL 着色器）
 * 按深浅色、底色、主题配色键与尺寸首次离屏渲染并固化为 [ImageBitmap] 存入共享缓存；
 * 主页滚动、切 Tab 与打开/退出任意二级页面均直接命中缓存纹理贴图绘制，零 AGSL 着色器重算；
 * 切换主题配色或开关极光背景时，使用柔和的交叉淡入过渡动画，避免硬切闪烁。
 */
@Composable
fun GlazeStaticAuroraBackground(
    isDark: Boolean,
    effectBackground: Boolean,
    modifier: Modifier = Modifier,
    isFullSize: Boolean = true,
    drawBaseSurface: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val surfaceColor = NexioTheme.colorScheme.surface
    val auroraPreset = LocalGlazeAuroraPreset.current
    val accentKey = LocalGlazeAccentKey.current

    val effectAlpha by animateFloatAsState(
        targetValue = if (effectBackground) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "AuroraEffectAlpha",
    )

    val graphicsLayer = rememberGraphicsLayer()
    var layoutSize by remember { mutableStateOf(IntSize.Zero) }
    val cacheKey = remember(isDark, isFullSize, surfaceColor, accentKey, layoutSize) {
        if (layoutSize.width > 0 && layoutSize.height > 0) {
            AuroraCacheKey(
                isDark = isDark,
                isFullSize = isFullSize,
                surfaceArgb = surfaceColor.value.hashCode(),
                accentKey = accentKey,
                width = layoutSize.width,
                height = layoutSize.height,
            )
        } else {
            null
        }
    }

    val surfaceArgb = surfaceColor.value.hashCode()
    // 组合期同步命中兼容缓存，确保新打开二级页面首帧即为完整极光，避免 layerBackdrop 录到纯灰白旧帧
    var displayedBitmap by remember {
        mutableStateOf(
            if (effectBackground) {
                AuroraBitmapCache.findCompatible(isDark, isFullSize, surfaceArgb, accentKey)
            } else {
                null
            },
        )
    }
    var previousBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var pendingCaptureKey by remember { mutableStateOf<AuroraCacheKey?>(null) }
    var capturedDrawKey by remember { mutableStateOf<AuroraCacheKey?>(null) }
    val crossfadeAlpha = remember { Animatable(1f) }

    LaunchedEffect(cacheKey, effectBackground) {
        if (!effectBackground) return@LaunchedEffect
        val key = cacheKey ?: return@LaunchedEffect
        val existing = AuroraBitmapCache.get(key)
        if (existing != null) {
            pendingCaptureKey = null
            if (displayedBitmap !== existing) {
                val old = displayedBitmap
                displayedBitmap = existing
                if (old != null) {
                    previousBitmap = old
                    crossfadeAlpha.snapTo(0f)
                    crossfadeAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    )
                    previousBitmap = null
                } else {
                    crossfadeAlpha.snapTo(1f)
                }
                auroraBitmapVersionState.intValue++
            }
        } else {
            capturedDrawKey = null
            pendingCaptureKey = key
            snapshotFlow { capturedDrawKey == key }.first { it }
            withFrameNanos { }
            val bmp = runCatching { graphicsLayer.toImageBitmap() }.getOrNull()
            if (bmp != null) {
                AuroraBitmapCache.put(key, bmp)
                if (pendingCaptureKey == key) {
                    val old = displayedBitmap
                    displayedBitmap = bmp
                    pendingCaptureKey = null
                    if (old != null) {
                        previousBitmap = old
                        crossfadeAlpha.snapTo(0f)
                        crossfadeAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        )
                        previousBitmap = null
                    } else {
                        crossfadeAlpha.snapTo(1f)
                    }
                    auroraBitmapVersionState.intValue++
                }
            }
        }
    }

    Box(
        modifier = modifier
            .then(if (drawBaseSurface) Modifier.background(surfaceColor) else Modifier)
            .onSizeChanged { layoutSize = it },
    ) {
        if (effectAlpha > 0.001f) {
            val prevBmp = previousBitmap
            val currBmp = displayedBitmap
            val captureKey = pendingCaptureKey

            if (currBmp != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    if (prevBmp != null) {
                        drawImage(
                            image = prevBmp,
                            dstSize = dst,
                            alpha = effectAlpha,
                        )
                    }
                    drawImage(
                        image = currBmp,
                        dstSize = dst,
                        alpha = crossfadeAlpha.value * effectAlpha,
                    )
                }
            }
            if (captureKey != null && captureKey == cacheKey) {
                BgEffectBackgroundWithPreset(
                    dynamicBackground = false,
                    presetOverride = auroraPreset,
                    timeScale = 1f,
                    isFullSize = isFullSize,
                    isDark = isDark,
                    effectBackground = true,
                    alpha = { 1f },
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            graphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            if (capturedDrawKey != captureKey) {
                                capturedDrawKey = captureKey
                            }
                            if (currBmp == null && effectAlpha >= 0.99f) {
                                drawLayer(graphicsLayer)
                            }
                        },
                ) {}
            }
        }
        content()
    }
}

/**
 * 监听一个或多个 [LazyListState] 的滚动结束瞬间（`isScrollInProgress` 由 true 变为 false）。
 *
 * 配合 `layerBackdrop` 使用：滚动期间由 draw 阶段的 `mustRecord` 零重组实时录制玻璃折射，
 * 仅在惯性停稳那一帧递增返回值以触发 `recordKey` 精准补录 1 帧，彻底避免组合期订阅
 * `firstVisibleItemIndex / firstVisibleItemScrollOffset` 造成 120fps 全树重组。
 */
@Composable
fun rememberScrollSettleTick(vararg listStates: LazyListState): Int {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(*listStates) {
        var wasScrolling = false
        snapshotFlow { listStates.any { it.isScrollInProgress } }.collect { scrolling ->
            if (wasScrolling && !scrolling) {
                tick++
            }
            wasScrolling = scrolling
        }
    }
    return tick
}

/**
 * 安全版 G2 连续圆角描边。
 *
 * 规避上游 SoftGlass `ShapeModifiersKt.toPath()` 将 `Outline.Rounded` 强转为 `Outline.Generic`
 * 在正方形满圆角（如主题色圆点）高密度设备上触发 `ClassCastException` 的问题；
 * 同时在 `drawWithCache` 阶段缓存 `Path`，避免每帧重复构造路径。
 */
fun Modifier.glazeContinuousBorder(
    width: Dp,
    color: Color,
    cornerRadius: Dp,
    continuity: Continuity = Continuity.Default,
): Modifier = drawWithCache {
    val widthPx = width.toPx()
    val innerW = size.width - widthPx
    val innerH = size.height - widthPx
    val cachedPath = if (widthPx > 0f && innerW > 0f && innerH > 0f) {
        val maxRadius = minOf(innerW, innerH) * 0.5f
        val innerRadius = (cornerRadius.toPx() - widthPx / 2f).coerceIn(0f, maxRadius)
        val outline = continuity.createRoundedRectangleOutline(
            Size(innerW, innerH),
            innerRadius,
            innerRadius,
            innerRadius,
            innerRadius,
        )
        when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
    } else {
        null
    }
    onDrawBehind {
        if (cachedPath != null) {
            translate(widthPx / 2f, widthPx / 2f) {
                drawPath(path = cachedPath, color = color, style = Stroke(widthPx))
            }
        }
    }
}

/** 统一轻提示状态（调用 Android 系统原生 Toast，主线程安全且自动取消上一条防堆积）。 */
class GlazeSnackbarState(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeToast: Toast? = null

    fun show(message: String) {
        if (message.isBlank()) return
        val showBlock = {
            activeToast?.cancel()
            activeToast = Toast.makeText(appContext, message, Toast.LENGTH_SHORT).also { it.show() }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showBlock()
        } else {
            mainHandler.post(showBlock)
        }
    }
}

val LocalGlazeSnackbar = staticCompositionLocalOf<GlazeSnackbarState?> { null }
val LocalGlazeAuroraBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }
/** 标记页面正嵌入平板宽屏双栏右侧容器直展，自动隐藏左上角冗余返回按钮。 */
val LocalEmbeddedInSplitPane = staticCompositionLocalOf { false }

/** 兼容保留空宿主：轻提示已切换为系统原生 Toast。 */
@Composable
fun GlazeSnackbarHost(
    state: GlazeSnackbarState,
    modifier: Modifier = Modifier,
) = Unit

/** G2 连续圆角胶囊标签（绝不使用 RoundedCornerShape）。 */
@Composable
fun GlazeTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = NexioTheme.colorScheme.tertiaryContainer,
    contentColor: Color = NexioTheme.colorScheme.onTertiaryContainer,
    cornerRadius: Dp = 8.dp,
) {
    Box(
        modifier = modifier
            .continuousBackground(containerColor, cornerRadius)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * G2 无边框柔和胶囊筛选芯片（统一对齐 NexioUI + SoftGlass 体系）。
 *
 * - 当存在 [backdrop]（或 [LocalGlazeAuroraBackdrop]）且当前材质开启玻璃效果时，
 *   使用 SoftGlass `drawBackdrop` + `applySoftGlass` + [InteractiveHighlight] 渲染无描边液态玻璃胶囊；
 * - 否则（纯色底或白卡/弹窗内部）使用平滑过渡的无边框纯色胶囊：
 *   - 选中态：`tertiaryContainer` 柔和主题底 + `primary` 半粗字；
 *   - 未选中且 [elevated]=true（落于页面灰底 `scheme.surface`）：`surfaceContainer` 洁净白卡底；
 *   - 未选中且 [elevated]=false（落于白色 `Card`/弹窗内）：`secondaryVariant` 官方次级柔和底。
 */
@Composable
fun GlazeChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    elevated: Boolean = false,
    backdrop: GlassBackdrop? = null,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val effectiveBackdrop = backdrop ?: LocalGlazeAuroraBackdrop.current
    val materialLevel = NexioMaterial.level
    val targetFg = if (selected) scheme.primary else scheme.onSurfaceSecondary
    val animatedFg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(durationMillis = 180),
        label = "GlazeChoiceChipFg",
    )
    val fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
    val interactionSource = remember { MutableInteractionSource() }
    val chipShape: Shape = remember(cornerRadius) {
        if (cornerRadius == null) ContinuousCapsule() else ContinuousRoundedRectangle(cornerRadius)
    }

    if (NexioMaterial.glassEffectsEnabled() && effectiveBackdrop != null) {
        val animationScope = rememberCoroutineScope()
        val shapeBlock: () -> Shape = remember(chipShape) { { chipShape } }
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                isDark = { isDark },
                useGlassLight = { NexioMaterial.glassEffectsEnabled() },
            )
        }
        val glassStyle = remember(isDark, materialLevel) {
            NexioMaterial.chromeGlassStyle(
                isDark = isDark,
                fill = ThemeFill,
                tone = BrightTone,
            )
        }
        val effects: GlassEffectScope.() -> Unit = remember(glassStyle, cornerRadius) {
            {
                runtimeShaderEffect(
                    key = "GlazeChoiceChipShader",
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    val maxR = minOf(size.width, size.height) * 0.5f
                    val r = cornerRadius?.toPx()?.coerceAtMost(maxR) ?: maxR
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                        radiusPx = r,
                    )
                }
            }
        }
        val tintSurface: DrawScope.() -> Unit = remember(selected, isDark, scheme.primary) {
            {
                if (selected) {
                    drawRect(scheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f))
                }
            }
        }

        ProvideGlassPressLight(interactiveHighlight) {
            Box(
                modifier = modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(chipShape)
                    .drawBackdrop(
                        backdrop = effectiveBackdrop,
                        shadow = null,
                        shape = shapeBlock,
                        effects = effects,
                        onDrawSurface = tintSurface,
                        melt = false,
                        meltBinding = null,
                    )
                    .then(interactiveHighlight.modifier)
                    .then(interactiveHighlight.gestureModifier)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = onClick,
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = label,
                    style = NexioTheme.textStyles.footnote1.copy(fontWeight = fontWeight),
                    color = animatedFg,
                    maxLines = 1,
                )
            }
        }
    } else {
        val targetBg = when {
            selected -> scheme.tertiaryContainer
            elevated -> scheme.surfaceContainer
            else -> scheme.secondaryVariant
        }
        val animatedBg by animateColorAsState(
            targetValue = targetBg,
            animationSpec = tween(durationMillis = 180),
            label = "GlazeChoiceChipBg",
        )
        val sinkIndication = remember { SinkFeedback() }
        Box(
            modifier = modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(chipShape)
                .background(animatedBg, chipShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = sinkIndication,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.footnote1.copy(fontWeight = fontWeight),
                color = animatedFg,
                maxLines = 1,
            )
        }
    }
}

/** 统一空状态卡片（G2 圆角）。 */
@Composable
fun GlazeEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .continuousBackground(scheme.tertiaryContainer, 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            NexioText(
                text = title,
                style = NexioTheme.textStyles.headline2,
                color = scheme.onSurface,
            )
            NexioText(
                text = summary ?: subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            if (!actionText.isNullOrBlank() && onAction != null) {
                Spacer(Modifier.height(4.dp))
                com.haooz.nexioui.button.FlatTextButton(
                    text = actionText,
                    onClick = onAction,
                )
            }
        }
    }
}

/**
 * 悬浮柔光玻璃胶囊容器（严格复用 SoftGlass 公开 API，联动 NexioMaterial 四档材质）。
 * 用于 GlazeApp 底部后台计时迷你状态条，必须放置在录制层之外。
 */
@Composable
fun GlazeFloatingGlassCapsule(
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val animationScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val materialLevel = NexioMaterial.level
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            isDark = { isDark },
            useGlassLight = { NexioMaterial.glassEffectsEnabled() },
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val capsuleShape: Shape = remember { ContinuousCapsule() }
    val shapeBlock: () -> Shape = remember { { capsuleShape } }
    val glassBlur = NexioMaterial.glassBlurDp()
    val glassStyle = remember(isDark, materialLevel) {
        NexioMaterial.chromeGlassStyle(
            isDark = isDark,
            fill = ThemeFill,
            tone = BrightTone,
        )
    }
    val fallbackFill = if (!isDark) {
        Color.White.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.92f))
    } else {
        scheme.surfaceContainer.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.94f))
    }
    val effects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, glassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = GLAZE_CAPSULE_SHADER_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val fallbackSurface: DrawScope.() -> Unit = remember(fallbackFill, interactiveHighlight) {
        {
            drawRect(fallbackFill)
            drawRect(Color.Black.copy(alpha = 0.03f * interactiveHighlight.pressProgress))
        }
    }

    ProvideGlassPressLight(interactiveHighlight) {
        Box(
            modifier = modifier
                .glassShadow(
                    binding = null,
                    glassShape = shapeBlock,
                    radius = 10.dp,
                    color = scheme.onSurface.copy(alpha = 0.12f),
                    offset = DpOffset(0.dp, 4.dp),
                    padding = 20.dp,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            onClick()
                        },
                    )
                    .drawBackdrop(
                        backdrop = backdrop,
                        shadow = null,
                        shape = shapeBlock,
                        effects = effects,
                        onDrawSurface = if (glassEffectsOn) null else fallbackSurface,
                        melt = false,
                        meltBinding = null,
                    )
                    .then(interactiveHighlight.modifier)
                    .then(interactiveHighlight.gestureModifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                content = content,
            )
        }
    }
}

/**
 * 统一滚轮时间选择器（基于 NexioUI 官方 NumberPicker，取代手搓 +/- 与文本输入）。
 */
@Composable
fun GlazeTimeWheelPicker(
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hourRange: IntRange = 0..23,
    minuteStep: Int = 1,
) {
    val safeStep = minuteStep.coerceAtLeast(1)
    val minuteCount = 60 / safeStep
    val minuteIdx = (minute.coerceIn(0, 59) / safeStep).coerceIn(0, minuteCount - 1)
    val semantics = glazeSemanticColors()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .continuousBackground(semantics.nestedSurface, 16.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberPicker(
            value = hour.coerceIn(hourRange),
            onValueChange = onHourChange,
            range = hourRange,
            visibleItemCount = 3,
            itemHeight = 44.dp,
            wrapAround = hourRange == 0..23,
            label = { "%02d 时".format(it) },
            textStyle = NexioTheme.textStyles.title3,
            modifier = Modifier.weight(1f),
        )
        NexioText(
            text = ":",
            style = NexioTheme.textStyles.title3,
            color = NexioTheme.colorScheme.onSurfaceVariant,
        )
        NumberPicker(
            value = minuteIdx,
            onValueChange = { idx -> onMinuteChange((idx * safeStep).coerceIn(0, 59)) },
            range = 0 until minuteCount,
            visibleItemCount = 3,
            itemHeight = 44.dp,
            wrapAround = true,
            label = { "%02d 分".format(it * safeStep) },
            textStyle = NexioTheme.textStyles.title3,
            modifier = Modifier.weight(1f),
        )
    }
}

private val GLAZE_CALENDAR_WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")

/** 全站统一日历头部：清晰年月标题 + 轻盈连续圆角翻页按钮 + 右侧操作槽。 */
@Composable
fun GlazeCalendarHeader(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    nextEnabled: Boolean = true,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.headline1.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(ContinuousRoundedRectangle(9.dp))
                        .continuousBackground(semantics.nestedSurface, 9.dp)
                        .clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronBackward,
                        contentDescription = "上一周期",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(ContinuousRoundedRectangle(9.dp))
                        .continuousBackground(semantics.nestedSurface, 9.dp)
                        .clickable(enabled = nextEnabled, onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "下一周期",
                        tint = if (nextEnabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.32f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailing,
            )
        }
    }
}

/** 全站统一星期栏：周一至周五清晰可读，周末以柔和灰阶轻度区分。 */
@Composable
fun GlazeCalendarWeekRow(modifier: Modifier = Modifier) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        GLAZE_CALENDAR_WEEKDAYS.forEachIndexed { idx, wd ->
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = wd,
                    style = NexioTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                    color = if (idx >= 5) scheme.onSurfaceVariant.copy(alpha = 0.65f) else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 全站统一日历单元格：居中 36.dp 连续圆角徽章 + 柔底细描边今日态 + 底部状态圆点。
 *
 * 供时间轴周/月历、习惯详情打卡月历等全站日历复用。
 */
@Composable
fun GlazeCalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    hasIndicator: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = NexioTheme.colorScheme.primary,
) {
    val scheme = NexioTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val sink = remember { SinkFeedback() }
    val badgeShape = remember { ContinuousRoundedRectangle(11.dp) }

    val bg = when {
        isSelected -> accentColor
        isToday -> accentColor.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.35f)
        isSelected -> scheme.onPrimary
        isToday -> accentColor
        else -> scheme.onSurface
    }
    val borderMod = if (isToday && !isSelected) {
        Modifier.glazeContinuousBorder(1.dp, accentColor.copy(alpha = 0.55f), 11.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(badgeShape)
            .clickable(
                interactionSource = interactionSource,
                indication = sink,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .size(36.dp)
                .then(borderMod)
                .continuousBackground(bg, 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            NexioText(
                text = dayNumber.toString(),
                style = NexioTheme.textStyles.footnote1.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = fg,
            )
            if (hasIndicator) {
                Spacer(Modifier.height(1.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .continuousBackground(
                            if (isSelected) scheme.onPrimary else accentColor,
                            2.dp,
                        ),
                )
            }
        }
    }
}

/**
 * 轻盈次级悬浮液态玻璃按钮（统一复刻更新页底部晶莹白透胶囊质感）。
 *
 * NexioUI 的 `TextButton(primary = false)` 默认使用 `0.4f` 较重投影；
 * 显式传入柔和半透明 [fillColor] 会切换至库内 `0.06f` 极淡黑色投影，
 * 保留完整 SoftGlass 折射、按压高光与液态拖拽形变。
 */
@Composable
fun GlazeSecondaryGlassButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = TextButtonDefaults.MinHeight,
    textColor: Color? = null,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val lightFillColor = if (isDark) {
        scheme.surfaceContainer.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.84f))
    } else {
        Color.White.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.84f))
    }
    TextButton(
        text = text,
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier,
        enabled = enabled,
        minHeight = minHeight,
        primary = false,
        fillColor = lightFillColor,
        textColor = textColor ?: scheme.onSurface.copy(alpha = 0.88f),
    )
}

private const val GLAZE_DARK_GLASS_PILL_SHADER_KEY = "GlazeDarkGlassPillShader"

/**
 * 深空舞台专属 SoftGlass 液态玻璃胶囊（供星空主 Tab、稀有宝石展台等深色实时渲染舞台复用）。
 *
 * 严格复用 SoftGlass 公开 API：`drawBackdrop` + `blur` + `runtimeShaderEffect(SOFT_GLASS_LIVE_SHADER)`
 * + `applySoftGlass(chromeGlassStyle(isDark = true))` + `InteractiveHighlight` 按压高光；
 * 无 [backdrop] 或处于纯色档时平滑降级为带冰晶描边的深空透亮胶囊，保证视觉统一且零崩溃。
 */
@Composable
fun GlazeDarkGlassPill(
    onClick: () -> Unit,
    backdrop: GlassBackdrop?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentTint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val animationScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val materialLevel = NexioMaterial.level
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled() && backdrop != null
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            isDark = { true },
            useGlassLight = { NexioMaterial.glassEffectsEnabled() },
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val capsuleShape: Shape = remember { ContinuousCapsule() }
    val shapeBlock: () -> Shape = remember { { capsuleShape } }
    val glassBlur = (NexioMaterial.glassBlurDp() * 0.85f).coerceAtLeast(10f)
    val glassStyle = remember(materialLevel) {
        NexioMaterial.chromeGlassStyle(
            isDark = true,
            fill = ThemeFill,
            tone = BrightTone,
        )
    }
    val overlayTint = when {
        selected && accentTint != null -> accentTint.copy(alpha = if (glassEffectsOn) 0.34f else 0.50f)
        selected -> Color.White.copy(alpha = if (glassEffectsOn) 0.22f else 0.30f)
        accentTint != null -> accentTint.copy(alpha = if (glassEffectsOn) 0.16f else 0.32f)
        else -> Color(0xFF0A1228).copy(alpha = if (glassEffectsOn) 0.28f else 0.62f)
    }
    val borderColor = when {
        selected && accentTint != null -> accentTint.copy(alpha = 0.72f)
        selected -> Color.White.copy(alpha = 0.52f)
        else -> Color.White.copy(alpha = 0.22f)
    }
    val effects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, glassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = GLAZE_DARK_GLASS_PILL_SHADER_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val tintSurface: DrawScope.() -> Unit = remember(overlayTint, interactiveHighlight) {
        {
            drawRect(overlayTint)
            drawRect(Color.White.copy(alpha = 0.08f * interactiveHighlight.pressProgress))
        }
    }

    ProvideGlassPressLight(interactiveHighlight) {
        val surfaceMod = if (glassEffectsOn && backdrop != null) {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shadow = null,
                shape = shapeBlock,
                effects = effects,
                onDrawSurface = tintSurface,
                melt = false,
                meltBinding = null,
            )
        } else {
            Modifier
                .clip(capsuleShape)
                .background(overlayTint, capsuleShape)
        }
        Row(
            modifier = modifier
                .then(surfaceMod)
                .glazeContinuousBorder(
                    width = 0.65.dp,
                    color = borderColor,
                    cornerRadius = 999.dp,
                )
                .then(interactiveHighlight.modifier)
                .then(interactiveHighlight.gestureModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            content = content,
        )
    }
}
