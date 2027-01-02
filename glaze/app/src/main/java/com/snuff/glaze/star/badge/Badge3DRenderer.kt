package com.snuff.glaze.star.badge

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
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
import com.snuff.glaze.R
import com.snuff.glaze.data.model.BadgeMilestone
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 7 枚高精度 `.mesh` PBR 双层玻璃 3D 徽章渲染器（1:1 对齐 StarPause `i.java` + `b.java`）。
 *
 * - 资产就绪时：懒加载当前选中的 `.mesh` + `lightingChart` `Texture2DArray` + 4x MSAA HDR FBO + 深度排序双层玻璃 + HDR Bloom（360 天时间之冠含金色闪烁粒子）；
 * - 切徽章时在 GL 线程释放上一枚徽章的 VBO 与纹理数组，控制显存峰值；
 * - 资产缺失时无缝回退原有程序化 SDF 着色器，保证零崩溃；
 * - 渲染线程采用原生 120Hz `Looper + Choreographer` VSync 节拍。
 */
object Badge3DShaders {
    const val VERT = """#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
"""

    const val BLOOM_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 color;
uniform float modelOpacity, alphaBoost, backgroundOpacity, lockedDim;
uniform vec3 backgroundTop, backgroundBottom;
uniform sampler2D source, bloom;
uniform int pass;
uniform vec2 texel, axis, offsets;
uniform vec3 weights;
void main() {
    if (pass == 0) {
        vec4 value = (
            texture(source, vUv + texel * vec2(-0.5, -0.5)) +
            texture(source, vUv + texel * vec2( 0.5, -0.5)) +
            texture(source, vUv + texel * vec2(-0.5,  0.5)) +
            texture(source, vUv + texel * vec2( 0.5,  0.5))
        ) * 0.25;
        float brightness = max(value.r, max(value.g, value.b));
        color = vec4(value.rgb * max(brightness - 0.8, 0.0) / max(brightness, 0.0001), 1.0);
    } else if (pass == 1) {
        vec3 sum = texture(source, vUv).rgb * weights.x;
        sum += (texture(source, vUv + axis * texel * offsets.x).rgb + texture(source, vUv - axis * texel * offsets.x).rgb) * weights.y;
        sum += (texture(source, vUv + axis * texel * offsets.y).rgb + texture(source, vUv - axis * texel * offsets.y).rgb) * weights.z;
        color = vec4(sum, 1.0);
    } else {
        vec4 scene = texture(source, vUv);
        vec3 glow = texture(bloom, vUv).rgb * 0.14;
        float alpha = clamp(max(scene.a, max(glow.r, max(glow.g, glow.b))), 0.0, 1.0);
        vec3 linearColor = max(scene.rgb + glow, vec3(0.0));
        if (lockedDim < 0.99) {
            float luma = dot(linearColor, vec3(0.2126, 0.7152, 0.0722));
            linearColor = mix(vec3(luma), linearColor, 0.35) * lockedDim;
        }
        vec3 associated = mix(12.92 * linearColor, 1.055 * pow(max(linearColor, vec3(0.0)), vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), linearColor));
        float coverage = clamp(alpha * alphaBoost, 0.0, 1.0) * modelOpacity;
        float bgA = backgroundOpacity * (1.0 - coverage);
        vec3 backdrop = mix(backgroundBottom, backgroundTop, vUv.y);
        color = vec4(associated * (coverage / max(alpha, 0.0001)) + backdrop * bgA, coverage + bgA);
    }
}
"""

    const val SPARKLE_VERT = """#version 300 es
layout(location = 0) in vec3 position;
layout(location = 1) in vec3 data;
uniform mat4 model, projectionView;
uniform float viewportHeight, modelScale;
out float opacity, rotation;
void main() {
    gl_Position = projectionView * model * vec4(position, 1.0);
    gl_PointSize = max(2.0, data.x * modelScale * viewportHeight * 0.8660254 / max(gl_Position.w, 0.001));
    opacity = data.y;
    rotation = data.z;
}
"""

    const val SPARKLE_FRAG = """#version 300 es
precision highp float;
uniform sampler2D sparkleTexture;
in float opacity, rotation;
out vec4 color;
void main() {
    vec2 p = gl_PointCoord - 0.5;
    float c = cos(rotation), s = sin(rotation);
    p = mat2(c, -s, s, c) * p + 0.5;
    if (any(lessThan(p, vec2(0.0))) || any(greaterThan(p, vec2(1.0)))) discard;
    vec4 sparkle = texture(sparkleTexture, p);
    color = vec4(pow(sparkle.rgb / max(sparkle.a, 0.001), vec3(2.2)) * 3.0, sparkle.a * opacity);
}
"""

    // 程序化 SDF 兜底着色器（仅当无 starpause_pack 时启用）
    const val FALLBACK_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform vec2 uResolution;
uniform float uTime, uTiltX, uTiltY, uUnlocked;
uniform vec3 uPrimary, uSecondary;
uniform int uBadgeIndex;
const float PI = 3.14159265359;
float sdHexagon(vec2 p, float r) {
    const vec3 k = vec3(-0.866025404, 0.5, 0.577350269);
    p = abs(p);
    p -= 2.0 * min(dot(k.xy, p), 0.0) * k.xy;
    p -= vec2(clamp(p.x, -k.z * r, k.z * r), r);
    return length(p) * sign(p.y);
}
void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;
    vec3 bg = mix(vec3(0.015, 0.022, 0.052), vec3(0.008, 0.012, 0.028), clamp(vUv.y, 0.0, 1.0));
    bg += uPrimary * exp(-dot(p, p) * 3.8) * (uUnlocked > 0.5 ? 0.30 : 0.08);
    vec2 q = p + vec2(uTiltX, uTiltY) * 0.04;
    float dOuter = sdHexagon(q, 0.60) - 0.06;
    float maskOuter = smoothstep(0.018, -0.008, dOuter);
    vec3 baseTint = mix(vec3(0.32, 0.36, 0.44), uPrimary, uUnlocked);
    vec3 secTint = mix(vec3(0.55, 0.60, 0.68), uSecondary, uUnlocked);
    vec3 metal = mix(baseTint * 0.42, secTint * 0.85, clamp(0.5 + q.y * 0.8, 0.0, 1.0));
    fragColor = vec4(mix(bg, metal, maskOuter), 1.0);
}
"""
}

@Composable
fun Badge3DSurface(
    modifier: Modifier = Modifier,
    badge: BadgeMilestone,
    unlocked: Boolean,
    isActive: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = remember(context) { BadgeEglView(context) }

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
            v.badge = badge
            v.unlocked = unlocked
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            v.sceneActive = isActive && resumed
        },
    )
}

private class BadgeEglView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    @Volatile var badge: BadgeMilestone = BadgeMilestone.DAY_0
    @Volatile var unlocked: Boolean = true
    @Volatile private var yaw = 0f
    @Volatile private var pitch = 0f
    @Volatile private var velYaw = 0f
    @Volatile private var velPitch = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    private var thread: BadgeRenderThread? = null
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

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                dragging = true
                velYaw = 0f
                velPitch = 0f
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                yaw += dx * 0.6f
                pitch = (pitch + dy * 0.45f).coerceIn(-36f, 36f)
                velYaw = dx * 0.42f
                velPitch = dy * 0.25f
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                dragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThread()
        thread = BadgeRenderThread(context.applicationContext, surface, width, height, sceneActive).also { it.start() }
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
        stopThread()
        super.onDetachedFromWindow()
    }

    private fun stopThread() {
        thread?.requestStop()
        thread?.let { t ->
            try { t.join(800) } catch (_: InterruptedException) {}
        }
        thread = null
    }

    private data class SparkleSpec(
        val fx: Float, val fy: Float, val size: Float, val phase: Float,
        val freq1: Float, val freq2: Float, val amp: Float,
        val rotSpeed: Float, val peakAlpha: Float, val baseRot: Float,
    )

    private inner class BadgeRenderThread(
        private val appContext: Context,
        private val st: SurfaceTexture,
        @Volatile private var w: Int,
        @Volatile private var h: Int,
        initialActive: Boolean,
    ) : Thread("GlazeBadgeEGL"), Choreographer.FrameCallback {
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false
        @Volatile private var looper: Looper? = null
        @Volatile private var handler: Handler? = null
        private var choreographer: Choreographer? = null

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE

        // PBR 管线资源
        private var progMesh = 0
        private var progPost = 0
        private var progSparkle = 0
        private var progFallback = 0
        private var emptyVao = 0
        private var activeModelDays = -1
        private var activeModel: Badge3DModelData? = null
        private var meshVbos = IntArray(0)
        private var lightingArrayTex = 0
        private var goldFacetTex = 0
        private var goldNormalTex = 0
        private var goldSparkleTex = 0
        private var dummy2DTex = 0
        private var loggedGlErrorForDays = Int.MIN_VALUE

        // 离屏 HDR MSAA + Bloom FBO
        private var hdrFbo = 0
        private var hdrTex = 0
        private var hdrDepthRb = 0
        private var msaaFbo = 0
        private var msaaColorRb = 0
        private var msaaDepthRb = 0
        private var bloomFboA = 0
        private var bloomTexA = 0
        private var bloomFboB = 0
        private var bloomTexB = 0
        private var msaaSamples = 0
        private var fboW = 0
        private var fboH = 0

        private val modelMat = FloatArray(16)
        private val viewMat = FloatArray(16)
        private val projMat = FloatArray(16)
        private val pvMat = FloatArray(16)
        private val mvMat = FloatArray(16)
        private val sparkleSpecs: List<SparkleSpec> by lazy { buildSparkleSpecs() }
        private val sparkleBuf: FloatBuffer = ByteBuffer.allocateDirect(20 * 6 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()

        private var time = 0f
        private var lastFrameNs = 0L

        fun setActive(v: Boolean) {
            active = v
            handler?.post {
                val ch = choreographer ?: return@post
                ch.removeFrameCallback(this)
                if (running && active) {
                    lastFrameNs = 0L
                    ch.postFrameCallback(this)
                }
            }
        }

        fun notifySize(nw: Int, nh: Int) {
            w = nw.coerceAtLeast(1)
            h = nh.coerceAtLeast(1)
            sizeDirty = true
        }

        fun requestStop() {
            running = false
            handler?.post {
                choreographer?.removeFrameCallback(this)
                looper?.quitSafely()
            }
        }

        override fun run() {
            Looper.prepare()
            val myLooper = Looper.myLooper() ?: return
            looper = myLooper
            handler = Handler(myLooper)

            if (!initEgl()) {
                releaseEgl()
                return
            }
            try {
                val maxSamplesArr = IntArray(1)
                GLES20.glGetIntegerv(GLES30.GL_MAX_SAMPLES, maxSamplesArr, 0)
                msaaSamples = maxSamplesArr[0].coerceIn(1, 4)

                val vaoArr = IntArray(1)
                GLES30.glGenVertexArrays(1, vaoArr, 0)
                emptyVao = vaoArr[0]
                dummy2DTex = createWhiteDummy2DTexture()

                progMesh = linkProgram(readRaw(R.raw.glaze_badge_mesh_vert), readRaw(R.raw.glaze_badge_mesh_frag))
                progPost = linkProgram(Badge3DShaders.VERT, Badge3DShaders.BLOOM_FRAG)
                GLES20.glUseProgram(progPost)
                GLES20.glUniform3f(GLES20.glGetUniformLocation(progPost, "weights"), 0.37297297f, 0.30540523f, 0.008108f)
                GLES20.glUniform2f(GLES20.glGetUniformLocation(progPost, "offsets"), 1.2809731f, 3.0f)

                progSparkle = linkProgram(Badge3DShaders.SPARKLE_VERT, Badge3DShaders.SPARKLE_FRAG)
                progFallback = linkProgram(Badge3DShaders.VERT, Badge3DShaders.FALLBACK_FRAG)

                choreographer = Choreographer.getInstance()
                if (running && active) {
                    choreographer?.postFrameCallback(this)
                }
                Looper.loop()
            } catch (e: Throwable) {
                Log.e("GlazeBadge", "Badge render loop err", e)
            } finally {
                choreographer?.removeFrameCallback(this)
                releaseModelResources()
                releaseFbos()
                intArrayOf(goldFacetTex, goldNormalTex, goldSparkleTex, dummy2DTex).filter { it != 0 }.forEach {
                    GLES20.glDeleteTextures(1, intArrayOf(it), 0)
                }
                if (emptyVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(emptyVao), 0)
                intArrayOf(progMesh, progPost, progSparkle, progFallback).filter { it != 0 }.forEach {
                    GLES20.glDeleteProgram(it)
                }
                releaseEgl()
            }
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running || !active) return
            val ch = choreographer ?: return

            val dt = if (lastFrameNs == 0L) 0.016f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.06f)
            lastFrameNs = frameTimeNanos
            time += dt

            if (!dragging) {
                yaw += velYaw
                pitch = (pitch + velPitch).coerceIn(-36f, 36f)
                val damp = exp(-dt * 4.5f)
                velYaw *= damp
                velPitch *= damp
                if (abs(velYaw) < 0.03f) {
                    yaw += dt * 16f
                }
                pitch += (0f - pitch) * (1f - exp(-dt * 2.2f))
            }

            if (sizeDirty || fboW != w || fboH != h) {
                sizeDirty = false
                rebuildFbos(w, h)
            }

            val b = badge
            if (activeModelDays != b.requiredDays) {
                loadModelOnGlThread(b.requiredDays)
            }

            val model = activeModel
            try {
                if (model != null && progMesh != 0 && hdrFbo != 0) {
                    drawPbrBadge(model, b, unlocked)
                } else {
                    drawFallbackBadge(b, unlocked)
                }
                EGL14.eglSwapBuffers(disp, surf)
            } catch (e: Throwable) {
                Log.e("GlazeBadge", "Badge frame err", e)
            }

            if (running && active) {
                ch.postFrameCallback(this)
            }
        }

        private fun loadModelOnGlThread(requiredDays: Int) {
            releaseModelResources()
            activeModelDays = requiredDays
            val loaded = BadgeAssetLoader.loadBadge3DModel(appContext, requiredDays) ?: return
            activeModel = loaded

            // 上传 lightingChart Texture2DArray
            val texArr = IntArray(1)
            GLES20.glGenTextures(1, texArr, 0)
            lightingArrayTex = texArr[0]
            GLES20.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, lightingArrayTex)
            GLES20.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage3D(
                GLES30.GL_TEXTURE_2D_ARRAY, 0, GLES30.GL_RGBA8,
                BadgeAssetLoader.LIGHTING_WIDTH, BadgeAssetLoader.LIGHTING_HEIGHT, loaded.layerCount,
                0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, loaded.lightingChartBytes,
            )

            // 360 天时间之冠按需上传金色切面与星芒纹理
            if (requiredDays == 360 && goldFacetTex == 0) {
                goldFacetTex = uploadWebpTexture("gold_facets")
                goldNormalTex = uploadWebpTexture("gold_normals")
                goldSparkleTex = uploadWebpTexture("gold_sparkle")
            }

            // 上传所有 subMesh VBO
            meshVbos = IntArray(loaded.subMeshes.size)
            GLES20.glGenBuffers(meshVbos.size, meshVbos, 0)
            loaded.subMeshes.forEachIndexed { idx, sub ->
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, meshVbos[idx])
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, sub.vertexCount shl 5, sub.vertices, GLES20.GL_STATIC_DRAW)
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }

        private fun uploadWebpTexture(name: String): Int {
            val bmp = BadgeAssetLoader.loadGoldTexture(appContext, name) ?: return 0
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            return ids[0]
        }

        private fun drawPbrBadge(model: Badge3DModelData, badge: BadgeMilestone, isUnlocked: Boolean) {
            val aspect = w.toFloat() / h.coerceAtLeast(1)
            Matrix.perspectiveM(projMat, 0, 32f, aspect, 0.5f, 16f)
            Matrix.setLookAtM(viewMat, 0, 0f, 0f, 3.65f, 0f, 0f, 0f, 0f, 1f, 0f)
            Matrix.multiplyMM(pvMat, 0, projMat, 0, viewMat, 0)

            val swayYaw = yaw + sin(time * 0.65f) * 8f
            val swayPitch = pitch + cos(time * 0.52f) * 4f
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, 0f, 0.18f + sin(time * 1.1f) * 0.022f, 0f)
            Matrix.rotateM(modelMat, 0, swayPitch, 1f, 0f, 0f)
            Matrix.rotateM(modelMat, 0, swayYaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, model.boundsScale, model.boundsScale, model.boundsScale)
            Matrix.translateM(modelMat, 0, -model.boundsCenter[0], -model.boundsCenter[1], -model.boundsCenter[2])

            Matrix.multiplyMM(mvMat, 0, viewMat, 0, modelMat, 0)

            val useMsaa = msaaFbo != 0
            val targetFbo = if (useMsaa) msaaFbo else hdrFbo
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, targetFbo)
            GLES20.glViewport(0, 0, w, h)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            GLES20.glUseProgram(progMesh)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progMesh, "model"), 1, false, modelMat, 0)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progMesh, "projectionView"), 1, false, pvMat, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, lightingArrayTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progMesh, "lightingChart"), 0)

            // 必须始终把 sampler2D 绑到与 sampler2DArray 不同的纹理单元，避免 GL_INVALID_OPERATION
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (goldFacetTex != 0) goldFacetTex else dummy2DTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progMesh, "facetTexture"), 1)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (goldNormalTex != 0) goldNormalTex else dummy2DTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progMesh, "normalTexture"), 2)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)

            GLES30.glBindVertexArray(emptyVao)
            GLES20.glEnableVertexAttribArray(0)
            GLES20.glEnableVertexAttribArray(1)
            GLES20.glEnableVertexAttribArray(2)

            val layerLoc = GLES20.glGetUniformLocation(progMesh, "lightingLayer")
            val gemLoc = GLES20.glGetUniformLocation(progMesh, "isGem")
            val hlModeLoc = GLES20.glGetUniformLocation(progMesh, "highlightMode")
            val hlLimitLoc = GLES20.glGetUniformLocation(progMesh, "highlightLimit")

            fun drawSub(idx: Int, sub: BadgeSubMeshData) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, meshVbos[idx])
                GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 32, 0)
                GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, 32, 12)
                GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, 32, 24)
                GLES20.glUniform1f(layerLoc, sub.lightingLayer.toFloat())
                GLES20.glUniform1i(gemLoc, if (sub.isGem) 1 else 0)
                GLES20.glUniform1i(hlModeLoc, sub.highlightMode)
                GLES20.glUniform1f(hlLimitLoc, sub.highlightLimit)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sub.vertexCount)
            }

            // Pass 1：不透明金属与宝石
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            model.subMeshes.forEachIndexed { idx, sub ->
                if (!sub.isGlass) drawSub(idx, sub)
            }

            // Pass 2：按视图空间深度由远及近绘制半透明玻璃（双层玻璃先内壁再外壁）
            val glassOrder = model.subMeshes.indices
                .filter { model.subMeshes[it].isGlass }
                .sortedBy { idx ->
                    val c = model.subMeshes[idx].center
                    mvMat[2] * c[0] + mvMat[6] * c[1] + mvMat[10] * c[2] + mvMat[14]
                }
            GLES20.glDepthMask(false)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(
                GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA,
                GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA,
            )
            for (idx in glassOrder) {
                val sub = model.subMeshes[idx]
                if (sub.dualLayer) {
                    GLES20.glEnable(GLES20.GL_CULL_FACE)
                    GLES20.glCullFace(GLES20.GL_FRONT)
                    drawSub(idx, sub)
                    GLES20.glCullFace(GLES20.GL_BACK)
                    drawSub(idx, sub)
                    GLES20.glDisable(GLES20.GL_CULL_FACE)
                } else {
                    GLES20.glDisable(GLES20.GL_CULL_FACE)
                    drawSub(idx, sub)
                }
            }

            // Pass 3：360 天时间之冠金色星芒闪烁粒子
            val gMin = model.gemBoundsMin
            val gMax = model.gemBoundsMax
            if (isUnlocked && model.requiredDays == 360 && gMin != null && gMax != null && goldSparkleTex != 0) {
                sparkleBuf.clear()
                for (sp in sparkleSpecs) {
                    val x = gMin[0] + (gMax[0] - gMin[0]) * sp.fx
                    val y = gMin[1] + (gMax[1] - gMin[1]) * sp.fy
                    val z = gMax[2] + 0.03f
                    val pulse = 0.5f + 0.5f * sin(time * sp.freq1 + sp.phase)
                    val twinkle = (0.5f + 0.5f * sin(time * sp.freq2 + sp.phase * 1.7f)) * pulse
                    val alpha = (twinkle * twinkle * sp.peakAlpha).coerceIn(0f, 1f)
                    sparkleBuf.put(x); sparkleBuf.put(y); sparkleBuf.put(z)
                    sparkleBuf.put(sp.size * (0.7f + 0.5f * twinkle))
                    sparkleBuf.put(alpha)
                    sparkleBuf.put(sp.baseRot + time * sp.rotSpeed)
                }
                sparkleBuf.flip()
                GLES20.glUseProgram(progSparkle)
                GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progSparkle, "model"), 1, false, modelMat, 0)
                GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progSparkle, "projectionView"), 1, false, pvMat, 0)
                GLES20.glUniform1f(GLES20.glGetUniformLocation(progSparkle, "viewportHeight"), h.toFloat())
                GLES20.glUniform1f(GLES20.glGetUniformLocation(progSparkle, "modelScale"), model.boundsScale)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, goldSparkleTex)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(progSparkle, "sparkleTexture"), 0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glDisableVertexAttribArray(2)
                sparkleBuf.position(0)
                GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 24, sparkleBuf)
                sparkleBuf.position(3)
                GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, 24, sparkleBuf)
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
                GLES20.glDrawArrays(GLES20.GL_POINTS, 0, sparkleSpecs.size)
                GLES20.glEnableVertexAttribArray(2)
            }

            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisableVertexAttribArray(0)
            GLES20.glDisableVertexAttribArray(1)
            GLES20.glDisableVertexAttribArray(2)

            if (useMsaa) {
                GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, msaaFbo)
                GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, hdrFbo)
                GLES30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GLES20.GL_COLOR_BUFFER_BIT, GLES20.GL_NEAREST)
            }

            // Pass 4：双通道可分离高斯 Bloom（1/2 分辨率）
            val bw = (w / 2).coerceAtLeast(32)
            val bh = (h / 2).coerceAtLeast(32)
            GLES20.glUseProgram(progPost)
            GLES30.glBindVertexArray(emptyVao)
            val passLoc = GLES20.glGetUniformLocation(progPost, "pass")
            val texelLoc = GLES20.glGetUniformLocation(progPost, "texel")
            val axisLoc = GLES20.glGetUniformLocation(progPost, "axis")

            // 提取亮部
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboA)
            GLES20.glViewport(0, 0, bw, bh)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hdrTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progPost, "source"), 0)
            GLES20.glUniform1i(passLoc, 0)
            GLES20.glUniform2f(texelLoc, 1f / w, 1f / h)
            GLES20.glUniform2f(axisLoc, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

            // 水平模糊
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboB)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexA)
            GLES20.glUniform1i(passLoc, 1)
            GLES20.glUniform2f(texelLoc, 1f / bw, 1f / bh)
            GLES20.glUniform2f(axisLoc, 1f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

            // 垂直模糊
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bloomFboA)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexB)
            GLES20.glUniform2f(axisLoc, 0f, 1f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

            // 合成输出（融合徽章主题深空柔光渐变底）
            val pR = ((badge.primaryColorArgb shr 16) and 0xFF) / 255f
            val pG = ((badge.primaryColorArgb shr 8) and 0xFF) / 255f
            val pB = (badge.primaryColorArgb and 0xFF) / 255f
            val glowMul = if (isUnlocked) 0.14f else 0.04f

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, w, h)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hdrTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexA)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progPost, "source"), 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progPost, "bloom"), 1)
            GLES20.glUniform1i(passLoc, 2)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progPost, "modelOpacity"), 1.0f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progPost, "alphaBoost"), 1.0f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progPost, "backgroundOpacity"), 1.0f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progPost, "lockedDim"), if (isUnlocked) 1.0f else 0.44f)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(progPost, "backgroundTop"), 0.03f + pR * glowMul, 0.04f + pG * glowMul, 0.09f + pB * glowMul)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(progPost, "backgroundBottom"), 0.015f, 0.024f, 0.055f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
            GLES30.glBindVertexArray(0)

            if (loggedGlErrorForDays != model.requiredDays) {
                loggedGlErrorForDays = model.requiredDays
                val err = GLES20.glGetError()
                if (err != GLES20.GL_NO_ERROR) {
                    Log.e("GlazeBadge", "Badge ${model.requiredDays} GL error=0x${err.toString(16)}")
                }
            }
        }

        private fun drawFallbackBadge(b: BadgeMilestone, isUnlocked: Boolean) {
            val pR = ((b.primaryColorArgb shr 16) and 0xFF) / 255f
            val pG = ((b.primaryColorArgb shr 8) and 0xFF) / 255f
            val pB = (b.primaryColorArgb and 0xFF) / 255f
            val sR = ((b.secondaryColorArgb shr 16) and 0xFF) / 255f
            val sG = ((b.secondaryColorArgb shr 8) and 0xFF) / 255f
            val sB = (b.secondaryColorArgb and 0xFF) / 255f

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, w, h)
            GLES20.glUseProgram(progFallback)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(progFallback, "uResolution"), w.toFloat(), h.toFloat())
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progFallback, "uTime"), time)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progFallback, "uTiltX"), yaw * 0.02f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progFallback, "uTiltY"), pitch * 0.02f)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(progFallback, "uPrimary"), pR, pG, pB)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(progFallback, "uSecondary"), sR, sG, sB)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progFallback, "uBadgeIndex"), b.ordinal)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progFallback, "uUnlocked"), if (isUnlocked) 1f else 0f)
            GLES30.glBindVertexArray(emptyVao)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
            GLES30.glBindVertexArray(0)
        }

        private fun rebuildFbos(nw: Int, nh: Int) {
            releaseFbos()
            fboW = nw; fboH = nh

            // 主 HDR FBO（含 24-bit 深度附件）
            val (hf, ht, hd) = createHdrFbo(nw, nh, withDepth = true)
            hdrFbo = hf; hdrTex = ht; hdrDepthRb = hd

            if (msaaSamples > 1) {
                val fboArr = IntArray(1)
                val rbs = IntArray(2)
                GLES20.glGenFramebuffers(1, fboArr, 0)
                GLES20.glGenRenderbuffers(2, rbs, 0)
                GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, rbs[0])
                GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, msaaSamples, GLES30.GL_RGBA16F, nw, nh)
                GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, rbs[1])
                GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, msaaSamples, GLES30.GL_DEPTH_COMPONENT24, nw, nh)
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboArr[0])
                GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_RENDERBUFFER, rbs[0])
                GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, rbs[1])
                if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                    msaaFbo = fboArr[0]; msaaColorRb = rbs[0]; msaaDepthRb = rbs[1]
                } else {
                    GLES20.glDeleteFramebuffers(1, fboArr, 0)
                    GLES20.glDeleteRenderbuffers(2, rbs, 0)
                }
            }

            val bw = (nw / 2).coerceAtLeast(32)
            val bh = (nh / 2).coerceAtLeast(32)
            val (ba, bta, _) = createHdrFbo(bw, bh, withDepth = false)
            val (bb, btb, _) = createHdrFbo(bw, bh, withDepth = false)
            bloomFboA = ba; bloomTexA = bta
            bloomFboB = bb; bloomTexB = btb
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        }

        private fun createHdrFbo(w: Int, h: Int, withDepth: Boolean): Triple<Int, Int, Int> {
            val fbo = IntArray(1); val tex = IntArray(1)
            GLES20.glGenFramebuffers(1, fbo, 0)
            GLES20.glGenTextures(1, tex, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES30.GL_RGBA16F, w, h, 0, GLES20.GL_RGBA, GLES30.GL_HALF_FLOAT, null)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
            var depthRb = 0
            if (withDepth) {
                val rb = IntArray(1)
                GLES20.glGenRenderbuffers(1, rb, 0)
                depthRb = rb[0]
                GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depthRb)
                GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, w, h)
                GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depthRb)
            }
            return Triple(fbo[0], tex[0], depthRb)
        }

        private fun releaseModelResources() {
            if (meshVbos.isNotEmpty()) {
                GLES20.glDeleteBuffers(meshVbos.size, meshVbos, 0)
                meshVbos = IntArray(0)
            }
            if (lightingArrayTex != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(lightingArrayTex), 0)
                lightingArrayTex = 0
            }
            activeModel = null
        }

        private fun releaseFbos() {
            intArrayOf(hdrFbo, msaaFbo, bloomFboA, bloomFboB).filter { it != 0 }.forEach {
                GLES20.glDeleteFramebuffers(1, intArrayOf(it), 0)
            }
            intArrayOf(hdrTex, bloomTexA, bloomTexB).filter { it != 0 }.forEach {
                GLES20.glDeleteTextures(1, intArrayOf(it), 0)
            }
            intArrayOf(hdrDepthRb, msaaColorRb, msaaDepthRb).filter { it != 0 }.forEach {
                GLES20.glDeleteRenderbuffers(1, intArrayOf(it), 0)
            }
            hdrFbo = 0; msaaFbo = 0; bloomFboA = 0; bloomFboB = 0
            hdrTex = 0; bloomTexA = 0; bloomTexB = 0
            hdrDepthRb = 0; msaaColorRb = 0; msaaDepthRb = 0
        }

        private fun buildSparkleSpecs(): List<SparkleSpec> {
            var seed = 3602L
            fun next(): Float {
                seed = (seed * 16807L) % 2147483647L
                return (seed - 1L) / 2.1474836E9f
            }
            return List(20) {
                SparkleSpec(
                    fx = next() * 0.84f + 0.08f,
                    fy = next() * 0.84f + 0.08f,
                    size = next() * 0.025f + 0.028f,
                    phase = next() * 2.2f,
                    freq1 = next() * 2.2f + 0.8f,
                    freq2 = next() * 0.35f + 0.45f,
                    amp = next() * 0.12f + 0.05f,
                    rotSpeed = next() * 0.28f + 0.18f,
                    peakAlpha = next() * 0.18f + 0.1f,
                    baseRot = next() * 6.2831855f,
                )
            }
        }

        private fun createWhiteDummy2DTexture(): Int {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            val tex = ids[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            val px = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).apply {
                put(0xFF.toByte()); put(0xFF.toByte()); put(0xFF.toByte()); put(0xFF.toByte())
                flip()
            }
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, px)
            return tex
        }

        private fun readRaw(resId: Int): String =
            appContext.resources.openRawResource(resId).use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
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
                EGL14.EGL_DEPTH_SIZE, 0,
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
            disp = EGL14.EGL_NO_DISPLAY
            surf = EGL14.EGL_NO_SURFACE
            ctx = EGL14.EGL_NO_CONTEXT
        }

        private fun linkProgram(vs: String, fs: String): Int {
            val v = compile(GLES20.GL_VERTEX_SHADER, vs)
            val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, v)
            GLES20.glAttachShader(p, f)
            GLES20.glLinkProgram(p)
            val ok = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
            if (ok[0] == 0) Log.e("GlazeBadge", "Badge program link 失败: ${GLES20.glGetProgramInfoLog(p)}")
            GLES20.glDeleteShader(v)
            GLES20.glDeleteShader(f)
            return p
        }

        private fun compile(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            val ok = IntArray(1)
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) Log.e("GlazeBadge", "Badge shader compile 失败: ${GLES20.glGetShaderInfoLog(s)}")
            return s
        }
    }
}
