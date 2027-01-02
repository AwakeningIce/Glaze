package com.snuff.glaze.star.companion

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 陪伴星灵实时视频 GPU 软抠像与物理法线水波镜像倒影着色器（#version 300 es）。
 * 严格隔离纹理单元（Adreno GLES 3.00 铁律）：
 * - unit 0: uVideoTex (samplerExternalOES)
 * - unit 1: uLiftedTex (sampler2D)
 * - unit 2: uNormalTex (sampler2D)
 */
private object CompanionWaterShaders {
    const val VERT = """#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
"""

    const val FRAG = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform samplerExternalOES uVideoTex;
uniform sampler2D uLiftedTex;
uniform sampler2D uNormalTex;
uniform mat4 uVideoMatrix;
uniform vec2 uSize;
uniform float uTime;
uniform float uHasVideo;
uniform float uLiftBlend;
uniform float uSwingAngle;
uniform float uLiftOffset;
uniform vec3 uPrimary;
uniform vec3 uAccent;
uniform vec2 uRippleCenter;
uniform float uRippleAge;

const float kHorizon = 0.36;
const float kTanHalfFov = 0.83909963;
const float kCameraHeight = 2.0;
const float kWaveStrength = 4.2;

vec3 srgbToLinear(vec3 color) {
    return mix(color / 12.92, pow((max(color, 0.0) + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), color));
}

vec3 linearToSrgb(vec3 c) {
    c = max(c, 0.0);
    return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), c));
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec4 sampleVideoKeyed(vec2 uv) {
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return vec4(0.0);
    vec2 tUv = (uVideoMatrix * vec4(uv.x, uv.y, 0.0, 1.0)).xy;
    vec3 tex = texture(uVideoTex, tUv).rgb;
    float luminance = dot(tex, vec3(0.299, 0.587, 0.114));
    float alpha = smoothstep(0.05, 0.24, luminance);
    // 四边 2% 软羽化遮罩消除视频边线
    float edge = smoothstep(0.0, 0.02, uv.x) * (1.0 - smoothstep(0.98, 1.0, uv.x))
               * smoothstep(0.0, 0.02, uv.y) * (1.0 - smoothstep(0.98, 1.0, uv.y));
    alpha *= edge;
    if (alpha < 0.003) return vec4(0.0);
    // 复刻 StarPause 暗星夜柔光提亮
    vec3 col = mix(srgbToLinear(tex), vec3(1.0), 0.14 * alpha);
    return vec4(linearToSrgb(col), alpha);
}

vec4 sampleLifted(vec2 uv) {
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return vec4(0.0);
    // Android Bitmap GLUtils 上传后 Y 轴翻转
    return texture(uLiftedTex, vec2(uv.x, 1.0 - uv.y));
}

vec4 sampleCompanionFigure(vec2 uv, float bob) {
    float aspect = uSize.x / max(uSize.y, 1.0);
    float figureW = 0.62 / max(aspect * 0.62, 0.85);
    float figureH = 0.58;
    // 待机视频层
    vec2 videoCenter = vec2(0.5, kHorizon + figureH * 0.44 + bob);
    vec2 vUvLocal = (uv - videoCenter) / vec2(figureW, figureH) + 0.5;
    vec4 vid = uHasVideo > 0.5 ? sampleVideoKeyed(vUvLocal) : vec4(0.0);

    // 拎起立绘层（围绕顶部拎起点摆动）
    vec2 pivot = vec2(0.5, 0.90 + uLiftOffset * 0.04);
    vec2 rel = uv - pivot;
    rel.x *= aspect;
    float cs = cos(uSwingAngle);
    float sn = sin(uSwingAngle);
    vec2 rot = vec2(rel.x * cs - rel.y * sn, rel.x * sn + rel.y * cs);
    rot.x /= aspect;
    vec2 liftedUv = rot + pivot;
    vec2 lCenter = vec2(0.5, kHorizon + figureH * 0.46 + bob + uLiftOffset * 0.08);
    vec2 lUvLocal = (liftedUv - lCenter) / vec2(figureW * 0.88, figureH * 0.96) + 0.5;
    vec4 lifted = sampleLifted(lUvLocal);

    // 首帧视频未到时平滑展示静态立绘
    float mixToLifted = max(uLiftBlend, 1.0 - uHasVideo);
    return mix(vid, lifted, mixToLifted);
}

vec3 sampleSkyBackdrop(vec2 uv) {
    float t = clamp((uv.y - kHorizon) / (1.0 - kHorizon), 0.0, 1.0);
    vec3 skyBot = mix(vec3(0.045, 0.082, 0.195), uPrimary * 0.24, 0.40);
    vec3 skyMid = mix(vec3(0.024, 0.046, 0.120), uAccent * 0.09, 0.28);
    vec3 skyTop = vec3(0.012, 0.022, 0.062);
    vec3 col = mix(skyBot, skyMid, smoothstep(0.0, 0.55, t));
    col = mix(col, skyTop, smoothstep(0.45, 1.0, t));

    // 细腻星点点缀
    float aspect = uSize.x / max(uSize.y, 1.0);
    vec2 starGrid = vec2(uv.x * aspect, uv.y) * 26.0;
    vec2 id = floor(starGrid);
    vec2 f = fract(starGrid) - 0.5;
    float rnd = hash21(id);
    if (rnd > 0.88) {
        vec2 off = vec2(hash21(id + 3.1) - 0.5, hash21(id + 7.7) - 0.5) * 0.6;
        float d = length(f - off);
        float twinkle = 0.65 + 0.35 * sin(uTime * (1.2 + rnd * 2.0) + rnd * 30.0);
        float s = smoothstep(0.11, 0.015, d) * twinkle * smoothstep(0.0, 0.35, t);
        col += mix(vec3(0.85, 0.92, 1.0), uAccent, 0.35) * s * 0.72;
    }
    return col;
}

void main() {
    float bob = sin(uTime * 1.45) * 0.012 * (1.0 - uLiftBlend);
    vec2 haloCenter = vec2(0.5, kHorizon + 0.24 + bob + uLiftOffset * 0.06);
    float aspect = uSize.x / max(uSize.y, 1.0);

    if (vUv.y >= kHorizon) {
        vec3 sky = sampleSkyBackdrop(vUv);
        vec2 hd = (vUv - haloCenter) * vec2(aspect * 0.78, 1.0);
        float halo = exp(-dot(hd, hd) * 8.5) * (0.24 + 0.08 * uLiftBlend);
        sky += uAccent * halo;

        vec4 fig = sampleCompanionFigure(vUv, bob);
        vec3 col = mix(sky, fig.rgb, fig.a);
        fragColor = vec4(col, 1.0);
        return;
    }

    // 透视水面投影（复刻 companion_card_water_frag.glsl 核心公式）
    float downAngle = max((kHorizon - vUv.y) / kHorizon * 0.62, 0.018);
    float distance = kCameraHeight / tan(downAngle);
    float across = (2.0 * vUv.x - 1.0) * kTanHalfFov * aspect * distance / cos(downAngle);
    vec2 plane = vec2(across, -distance);
    vec3 direction = normalize(vec3(across, -kCameraHeight, -distance));

    // 双层时间演进四阶周期法线
    vec2 uv1 = plane * 0.05 + vec2(0.075, 0.0) * uTime;
    vec2 tilt = (texture(uNormalTex, uv1).xy * 2.0 - 1.0) * 0.50;
    vec2 uv3 = plane * 0.42 + vec2(0.32, 0.0) * uTime + tilt * 0.12;
    tilt += (texture(uNormalTex, uv3).xy * 2.0 - 1.0) * 0.14;

    // 交互径向同心圆涟漪叠加
    if (uRippleAge >= 0.0 && uRippleAge < 2.2) {
        vec2 rp = (vUv - uRippleCenter) * vec2(aspect, 1.0);
        float dist = length(rp);
        float ring = dist - uRippleAge * 0.34;
        float env = exp(-ring * ring * 180.0) * exp(-uRippleAge * 1.45);
        float wave = cos(ring * 52.0) * env;
        vec2 dir = dist > 0.0005 ? rp / dist : vec2(0.0);
        tilt += dir * wave * 0.85;
    }

    float attenuation = 1.0 / (1.0 + distance * 0.018);
    vec3 normal = normalize(vec3(tilt.x * kWaveStrength * attenuation, 1.0, tilt.y * kWaveStrength * attenuation));
    vec2 offset = clamp(vec2(normal.x, normal.z) * vec2(0.045, 0.032), vec2(-0.045), vec2(0.045));

    // 镜像天幕与星灵倒影
    float reflY = clamp(kHorizon + (kHorizon - vUv.y) * 1.35 + offset.y, kHorizon, 0.99);
    vec2 reflUv = vec2(clamp(vUv.x + offset.x, 0.01, 0.99), reflY);
    vec3 reflSky = sampleSkyBackdrop(reflUv);
    vec2 hd = (reflUv - haloCenter) * vec2(aspect * 0.78, 1.0);
    reflSky += uAccent * exp(-dot(hd, hd) * 8.5) * 0.18;
    vec4 reflFig = sampleCompanionFigure(reflUv, bob);
    vec3 reflColor = mix(reflSky, reflFig.rgb * 0.88, reflFig.a * 0.86);

    // 暗夜水面 Blinn-Phong 高光（azimuth 210°, elevation 45°）
    vec3 view = -direction;
    vec3 light = normalize(vec3(-0.6124, 0.7071, -0.3536));
    float specular = pow(max(dot(normal, normalize(light + view)), 0.0), 80.0) * 0.62;
    vec3 specColor = vec3(92.0, 86.0, 143.0) / 255.0 * specular;
    vec3 waterTint = vec3(0.018, 0.038, 0.088);
    float fresnel = mix(0.58, 0.94, pow(clamp(1.0 - max(dot(view, normal), 0.0), 0.0, 1.0), 3.0));
    vec3 col = mix(waterTint, reflColor, fresnel) + specColor;

    // 柔和地平线过渡
    float depthFade = smoothstep(0.0, 0.032, kHorizon - vUv.y);
    vec3 horizonSky = sampleSkyBackdrop(vec2(vUv.x, kHorizon + 0.002));
    col = mix(horizonSky, col, depthFade);
    fragColor = vec4(col, 1.0);
}
"""
}

@Composable
fun CompanionWaterCardSurface(
    modifier: Modifier = Modifier,
    companion: StarCompanionSpec,
    isActive: Boolean = true,
    onInteractionHint: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = remember(context) { CompanionWaterView(context) }

    DisposableEffect(lifecycleOwner, view, isActive) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.sceneActive = isActive
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> view.sceneActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        view.sceneActive = isActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            view.sceneActive = false
        }
    }

    AndroidView(
        factory = { view },
        modifier = modifier,
        update = { v ->
            v.onInteractionHint = onInteractionHint
            v.updateCompanion(companion)
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            v.sceneActive = isActive && resumed
        },
    )
}

private class CompanionWaterView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    @Volatile private var companion: StarCompanionSpec = CompanionCatalog.COMPANIONS.first()
    @Volatile private var pendingReload = true
    @Volatile var onInteractionHint: ((String) -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var thread: RenderThread? = null

    private var downTimeMs = 0L
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var isLifted = false
    private val touchSlopPx = 16f * resources.displayMetrics.density
    private var longPressRunnable: Runnable? = null

    @Volatile var sceneActive = true
        set(value) {
            if (field != value) {
                field = value
                thread?.setActive(value)
            }
        }

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun updateCompanion(spec: StarCompanionSpec) {
        if (companion.id != spec.id) {
            companion = spec
            pendingReload = true
            isLifted = false
        }
    }

    private fun performGentleHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            vibrator.vibrate(VibrationEffect.createOneShot(18L, 80))
        }
    }

    private fun emitHint(msg: String) {
        mainHandler.post { onInteractionHint?.invoke(msg) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        val uvX = (event.x / w).coerceIn(0f, 1f)
        val uvY = (1f - event.y / h).coerceIn(0f, 1f)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTimeMs = SystemClock.uptimeMillis()
                downX = event.x
                downY = event.y
                lastX = event.x
                isLifted = false
                longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                val r = Runnable {
                    isLifted = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    thread?.setLifted(true)
                    performGentleHaptic()
                    emitHint("轻轻拎起 ${companion.name}，左右晃动试试～")
                }
                longPressRunnable = r
                mainHandler.postDelayed(r, 220L)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (!isLifted) {
                    if (dy < -touchSlopPx * 1.15f && abs(dy) > abs(dx)) {
                        // 向上拖拽也触发拎起
                        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                        isLifted = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        thread?.setLifted(true)
                        performGentleHaptic()
                        emitHint("轻轻拎起 ${companion.name}，松手会落回湖畔")
                    } else if (abs(dy) > touchSlopPx * 1.4f && abs(dy) > abs(dx)) {
                        // 大幅纵向滚动交还父列表
                        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    }
                }
                if (isLifted) {
                    val deltaX = (event.x - lastX) / w
                    thread?.nudgeSwing(deltaX)
                    thread?.setLiftOffset(((-dy / h) * 1.2f).coerceIn(0f, 0.85f))
                }
                lastX = event.x
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                longPressRunnable = null
                parent?.requestDisallowInterceptTouchEvent(false)
                val duration = SystemClock.uptimeMillis() - downTimeMs
                val moved = abs(event.x - downX) + abs(event.y - downY)
                if (isLifted) {
                    isLifted = false
                    thread?.setLifted(false)
                    thread?.triggerRipple(0.5f, 0.28f)
                    val action = thread?.switchToRandomAction()
                    if (action != null) {
                        emitHint(companion.labelForAction(action))
                    }
                } else if (event.actionMasked == MotionEvent.ACTION_UP && duration < 240L && moved < touchSlopPx * 1.5f) {
                    performGentleHaptic()
                    thread?.triggerRipple(uvX, uvY.coerceAtMost(0.35f))
                    val action = thread?.switchToRandomAction()
                    emitHint(
                        if (action != null) companion.labelForAction(action)
                        else companion.greeting,
                    )
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThread()
        pendingReload = true
        thread = RenderThread(surface, width, height, sceneActive).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        thread?.notifySize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDetachedFromWindow() {
        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
        longPressRunnable = null
        stopThread()
        super.onDetachedFromWindow()
    }

    private fun stopThread() {
        thread?.requestStop()
        thread?.let { t -> try { t.join(800) } catch (_: InterruptedException) {} }
        thread = null
    }

    private inner class RenderThread(
        private val st: SurfaceTexture,
        private var w: Int,
        private var h: Int,
        initialActive: Boolean,
    ) : Thread("GlazeCompanionEGL") {
        private val lock = ReentrantLock()
        private val cond = lock.newCondition()
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var vsyncFlag = false

        @Volatile private var targetLift = 0f
        @Volatile private var targetLiftOffset = 0f
        @Volatile private var swingVel = 0f
        @Volatile private var swingAngle = 0f
        @Volatile private var liftBlend = 0f
        @Volatile private var liftOffset = 0f

        @Volatile private var rippleX = 0.5f
        @Volatile private var rippleY = 0.24f
        @Volatile private var rippleAge = -1f

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE

        private var mediaPlayer: MediaPlayer? = null
        private var videoSurface: Surface? = null
        private var videoSt: SurfaceTexture? = null
        private val frameAvailable = AtomicBoolean(false)
        @Volatile private var hasVideoFrame = false
        private var currentClipName: String = ""
        private val videoMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        private val mediaLock = Any()

        private val frameCallback: Choreographer.FrameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                lock.withLock {
                    vsyncFlag = true
                    cond.signalAll()
                }
                if (running && active) {
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        }

        fun setActive(v: Boolean) {
            lock.withLock {
                active = v
                vsyncFlag = true
                cond.signalAll()
            }
            mainHandler.post {
                val c = Choreographer.getInstance()
                c.removeFrameCallback(frameCallback)
                if (v && running) c.postFrameCallback(frameCallback)
            }
            synchronized(mediaLock) {
                runCatching {
                    val mp = mediaPlayer ?: return@runCatching
                    if (v) {
                        if (!mp.isPlaying) mp.start()
                    } else {
                        if (mp.isPlaying) mp.pause()
                    }
                }
            }
        }

        fun notifySize(nw: Int, nh: Int) = lock.withLock {
            w = nw.coerceAtLeast(1)
            h = nh.coerceAtLeast(1)
            vsyncFlag = true
            cond.signalAll()
        }

        fun requestStop() = lock.withLock {
            running = false
            vsyncFlag = true
            cond.signalAll()
        }

        fun setLifted(lifted: Boolean) {
            targetLift = if (lifted) 1f else 0f
            if (!lifted) targetLiftOffset = 0f
        }

        fun setLiftOffset(offset: Float) {
            targetLiftOffset = offset
        }

        fun nudgeSwing(deltaNormX: Float) {
            swingVel += deltaNormX * 4.8f
            swingVel = swingVel.coerceIn(-4.5f, 4.5f)
        }

        fun triggerRipple(x: Float, y: Float) {
            rippleX = x
            rippleY = y
            rippleAge = 0f
        }

        fun switchToRandomAction(): String? {
            val sp = companion
            val pool = sp.actionVideoAssets.filter { it != currentClipName }
            val next = if (pool.isNotEmpty()) pool.random() else sp.idleVideoAsset
            playClipAsync(sp, next)
            return next
        }

        private fun playClipAsync(spec: StarCompanionSpec, clipName: String) {
            if (!running) return
            val relPath = "companions/$clipName"
            currentClipName = clipName
            Thread({
                synchronized(mediaLock) {
                    if (!running || companion.id != spec.id) return@synchronized
                    val surface = videoSurface ?: return@synchronized
                    releasePlayerLocked()
                    if (!StarPauseAssetLocator.exists(context, relPath)) return@synchronized
                    runCatching {
                        val mp = MediaPlayer()
                        mp.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                .build(),
                        )
                        val ok = StarPauseAssetLocator.applyToMediaPlayer(context, relPath, mp)
                        if (!ok) {
                            mp.release()
                            return@runCatching
                        }
                        mp.setVolume(0f, 0f)
                        mp.setSurface(surface)
                        mp.isLooping = false
                        mp.setOnPreparedListener { prepared ->
                            synchronized(mediaLock) {
                                if (mediaPlayer === prepared && running && active) {
                                    runCatching { prepared.start() }
                                }
                            }
                        }
                        mp.setOnCompletionListener { finished ->
                            synchronized(mediaLock) {
                                if (mediaPlayer !== finished || !running || companion.id != spec.id) return@synchronized
                                val nextClip = if (Random.nextFloat() < 0.68f) {
                                    spec.idleVideoAsset
                                } else {
                                    spec.actionVideoAssets.randomOrNull() ?: spec.idleVideoAsset
                                }
                                playClipAsync(spec, nextClip)
                            }
                        }
                        mp.setOnErrorListener { failed, _, _ ->
                            Log.w("GlazeCompanionEGL", "视频解码异常: $clipName")
                            synchronized(mediaLock) {
                                if (mediaPlayer === failed) releasePlayerLocked()
                            }
                            true
                        }
                        mediaPlayer = mp
                        mp.prepareAsync()
                    }.onFailure { err ->
                        Log.w("GlazeCompanionEGL", "启动星灵视频失败: $clipName", err)
                    }
                }
            }, "GlazeCompanionVideo").start()
        }

        private fun releasePlayerLocked() {
            val mp = mediaPlayer
            mediaPlayer = null
            if (mp != null) {
                runCatching { mp.setSurface(null) }
                runCatching { mp.stop() }
                runCatching { mp.release() }
            }
        }

        override fun run() {
            if (!initEgl()) return
            var prog = 0
            val vao = IntArray(1)
            val oesTex = IntArray(1)
            val liftedTex = IntArray(1)
            val normalTex = IntArray(1)
            try {
                GLES30.glGenVertexArrays(1, vao, 0)
                GLES30.glGenTextures(1, oesTex, 0)
                GLES30.glGenTextures(1, liftedTex, 0)
                GLES30.glGenTextures(1, normalTex, 0)

                // unit 0: OES 视频纹理
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex[0])
                GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

                val stObj = SurfaceTexture(oesTex[0]).apply {
                    setOnFrameAvailableListener {
                        frameAvailable.set(true)
                        lock.withLock {
                            vsyncFlag = true
                            cond.signalAll()
                        }
                    }
                }
                videoSt = stObj
                videoSurface = Surface(stObj)

                // unit 2: 256×256 四阶周期海浪无缝法线纹理（与主星空引擎统一算法）
                uploadPeriodicWaveNormalTexture(normalTex[0])

                prog = buildProgram(CompanionWaterShaders.VERT, CompanionWaterShaders.FRAG)
                val locVideoTex = GLES30.glGetUniformLocation(prog, "uVideoTex")
                val locLiftedTex = GLES30.glGetUniformLocation(prog, "uLiftedTex")
                val locNormalTex = GLES30.glGetUniformLocation(prog, "uNormalTex")
                val locVideoMatrix = GLES30.glGetUniformLocation(prog, "uVideoMatrix")
                val locSize = GLES30.glGetUniformLocation(prog, "uSize")
                val locTime = GLES30.glGetUniformLocation(prog, "uTime")
                val locHasVideo = GLES30.glGetUniformLocation(prog, "uHasVideo")
                val locLiftBlend = GLES30.glGetUniformLocation(prog, "uLiftBlend")
                val locSwingAngle = GLES30.glGetUniformLocation(prog, "uSwingAngle")
                val locLiftOffset = GLES30.glGetUniformLocation(prog, "uLiftOffset")
                val locPrimary = GLES30.glGetUniformLocation(prog, "uPrimary")
                val locAccent = GLES30.glGetUniformLocation(prog, "uAccent")
                val locRippleCenter = GLES30.glGetUniformLocation(prog, "uRippleCenter")
                val locRippleAge = GLES30.glGetUniformLocation(prog, "uRippleAge")

                if (active) {
                    mainHandler.post { Choreographer.getInstance().postFrameCallback(frameCallback) }
                }

                var time = 0f
                var lastNs = SystemClock.elapsedRealtimeNanos()

                while (running) {
                    lock.withLock {
                        while (running && (!active || !vsyncFlag)) {
                            cond.await()
                            if (!active) lastNs = SystemClock.elapsedRealtimeNanos()
                        }
                        vsyncFlag = false
                    }
                    if (!running) break

                    if (pendingReload) {
                        pendingReload = false
                        val sp = companion
                        hasVideoFrame = false
                        frameAvailable.set(false)
                        Matrix.setIdentityM(videoMatrix, 0)
                        val liftedBmp = CompanionCatalog.loadLiftedBitmap(context, sp)
                        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, liftedTex[0])
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
                        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, liftedBmp, 0)
                        // 启动默认待机视频动作
                        playClipAsync(sp, sp.idleVideoAsset)
                    }

                    if (frameAvailable.compareAndSet(true, false)) {
                        runCatching {
                            videoSt?.updateTexImage()
                            videoSt?.getTransformMatrix(videoMatrix)
                            hasVideoFrame = true
                        }
                    }

                    val nowNs = SystemClock.elapsedRealtimeNanos()
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    lastNs = nowNs
                    time += dt

                    // 阻尼弹簧物理更新拎起态与钟摆摆角
                    liftBlend += (targetLift - liftBlend) * (dt * 10f).coerceAtMost(1f)
                    liftOffset += (targetLiftOffset - liftOffset) * (dt * 10f).coerceAtMost(1f)
                    val springAcc = -swingAngle * 28f - swingVel * 4.8f
                    swingVel += springAcc * dt
                    swingAngle += swingVel * dt
                    swingAngle = swingAngle.coerceIn(-0.48f, 0.48f)

                    if (rippleAge >= 0f) {
                        rippleAge += dt
                        if (rippleAge > 2.3f) rippleAge = -1f
                    }

                    val sp = companion
                    GLES30.glViewport(0, 0, w, h)
                    GLES30.glUseProgram(prog)

                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex[0])
                    GLES30.glUniform1i(locVideoTex, 0)

                    GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, liftedTex[0])
                    GLES30.glUniform1i(locLiftedTex, 1)

                    GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, normalTex[0])
                    GLES30.glUniform1i(locNormalTex, 2)

                    GLES30.glUniformMatrix4fv(locVideoMatrix, 1, false, videoMatrix, 0)
                    GLES30.glUniform2f(locSize, w.toFloat(), h.toFloat())
                    GLES30.glUniform1f(locTime, time)
                    GLES30.glUniform1f(locHasVideo, if (hasVideoFrame) 1f else 0f)
                    GLES30.glUniform1f(locLiftBlend, liftBlend)
                    GLES30.glUniform1f(locSwingAngle, swingAngle)
                    GLES30.glUniform1f(locLiftOffset, liftOffset)
                    GLES30.glUniform3f(
                        locPrimary,
                        ((sp.primaryArgb shr 16) and 0xFF) / 255f,
                        ((sp.primaryArgb shr 8) and 0xFF) / 255f,
                        (sp.primaryArgb and 0xFF) / 255f,
                    )
                    GLES30.glUniform3f(
                        locAccent,
                        ((sp.accentArgb shr 16) and 0xFF) / 255f,
                        ((sp.accentArgb shr 8) and 0xFF) / 255f,
                        (sp.accentArgb and 0xFF) / 255f,
                    )
                    GLES30.glUniform2f(locRippleCenter, rippleX, rippleY)
                    GLES30.glUniform1f(locRippleAge, rippleAge)

                    GLES30.glBindVertexArray(vao[0])
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
                    EGL14.eglSwapBuffers(disp, surf)
                }
            } catch (e: Throwable) {
                Log.e("GlazeCompanionEGL", "Companion render err", e)
            } finally {
                mainHandler.post { Choreographer.getInstance().removeFrameCallback(frameCallback) }
                synchronized(mediaLock) { releasePlayerLocked() }
                runCatching { videoSurface?.release() }
                runCatching { videoSt?.release() }
                videoSurface = null
                videoSt = null
                if (oesTex[0] != 0) GLES30.glDeleteTextures(1, oesTex, 0)
                if (liftedTex[0] != 0) GLES30.glDeleteTextures(1, liftedTex, 0)
                if (normalTex[0] != 0) GLES30.glDeleteTextures(1, normalTex, 0)
                if (vao[0] != 0) GLES30.glDeleteVertexArrays(1, vao, 0)
                if (prog != 0) GLES30.glDeleteProgram(prog)
                releaseEgl()
            }
        }

        private fun uploadPeriodicWaveNormalTexture(texId: Int) {
            val size = 256
            val octaves = listOf(4, 8, 16, 32).map { freq ->
                val grid = DoubleArray(freq * freq)
                for (idx in grid.indices) {
                    val y = idx / freq
                    val x = idx % freq
                    val v = sin(y * 311.7 + x * 127.1) * 43758.5453
                    grid[idx] = v - floor(v)
                }
                freq to grid
            }
            fun sampleOctave(freq: Int, grid: DoubleArray, u: Double, v: Double): Double {
                val fx = u * freq
                val fy = v * freq
                val ix = floor(fx).toInt()
                val iy = floor(fy).toInt()
                val tx = fx - ix
                val ty = fy - iy
                val sx = tx * tx * (3.0 - 2.0 * tx)
                val sy = ty * ty * (3.0 - 2.0 * ty)
                val x0 = ((ix % freq) + freq) % freq
                val x1 = (x0 + 1) % freq
                val y0 = ((iy % freq) + freq) % freq
                val y1 = (y0 + 1) % freq
                val top = grid[x0 + y0 * freq] + (grid[x1 + y0 * freq] - grid[x0 + y0 * freq]) * sx
                val bot = grid[x0 + y1 * freq] + (grid[x1 + y1 * freq] - grid[x0 + y1 * freq]) * sx
                return top + (bot - top) * sy
            }
            val heights = FloatArray(size * size)
            for (y in 0 until size) {
                val v = y.toDouble() / size
                for (x in 0 until size) {
                    val u = x.toDouble() / size
                    val hVal = sampleOctave(octaves[0].first, octaves[0].second, u, v) +
                        sampleOctave(octaves[1].first, octaves[1].second, u, v) * 0.5 +
                        sampleOctave(octaves[2].first, octaves[2].second, u, v) * 0.25 +
                        sampleOctave(octaves[3].first, octaves[3].second, u, v) * 0.125
                    heights[x + y * size] = (hVal / 1.875).toFloat()
                }
            }
            fun hAt(x: Int, y: Int): Float = heights[((x + size) % size) + (((y + size) % size) * size)]
            fun pack(v: Float): Byte = (((v * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)).toByte()
            val bytes = ByteBuffer.allocateDirect(size * size * 4)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val dx = (hAt(x + 1, y) - hAt(x - 1, y)) * 3.0f
                    val dy = (hAt(x, y + 1) - hAt(x, y - 1)) * 3.0f
                    val len = sqrt(dx * dx + dy * dy + 1.0f)
                    bytes.put(pack(-dx / len))
                    bytes.put(pack(-dy / len))
                    bytes.put(pack(1.0f / len))
                    bytes.put(255.toByte())
                }
            }
            bytes.flip()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        }

        private fun initEgl(): Boolean {
            disp = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (disp == EGL14.EGL_NO_DISPLAY) return false
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(disp, ver, 0, ver, 1)) return false
            val cfgs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x00000040,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE,
            )
            if (!EGL14.eglChooseConfig(disp, attribs, 0, cfgs, 0, 1, num, 0) || num[0] <= 0) return false
            val cfg = cfgs[0] ?: return false
            ctx = EGL14.eglCreateContext(disp, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            if (ctx == EGL14.EGL_NO_CONTEXT) return false
            surf = EGL14.eglCreateWindowSurface(disp, cfg, st, intArrayOf(EGL14.EGL_NONE), 0)
            return surf != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(disp, surf, surf, ctx)
        }

        private fun releaseEgl() {
            if (disp != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(disp, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surf != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(disp, surf)
                if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(disp, ctx)
                EGL14.eglTerminate(disp)
            }
        }

        private fun buildProgram(vs: String, fs: String): Int {
            val v = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also {
                GLES30.glShaderSource(it, vs)
                GLES30.glCompileShader(it)
                val status = IntArray(1)
                GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, status, 0)
                if (status[0] == 0) Log.e("GlazeCompanionEGL", "VS 编译失败: ${GLES30.glGetShaderInfoLog(it)}")
            }
            val f = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also {
                GLES30.glShaderSource(it, fs)
                GLES30.glCompileShader(it)
                val status = IntArray(1)
                GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, status, 0)
                if (status[0] == 0) Log.e("GlazeCompanionEGL", "FS 编译失败: ${GLES30.glGetShaderInfoLog(it)}")
            }
            return GLES30.glCreateProgram().also {
                GLES30.glAttachShader(it, v)
                GLES30.glAttachShader(it, f)
                GLES30.glLinkProgram(it)
                val status = IntArray(1)
                GLES30.glGetProgramiv(it, GLES30.GL_LINK_STATUS, status, 0)
                if (status[0] == 0) Log.e("GlazeCompanionEGL", "Program 链接失败: ${GLES30.glGetProgramInfoLog(it)}")
                GLES30.glDeleteShader(v)
                GLES30.glDeleteShader(f)
            }
        }
    }
}
