package com.snuff.glaze.star.companion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.os.SystemClock
import android.util.Log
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
import com.snuff.glaze.star.pack.StarExpansionPackManager
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * 陪伴星灵 GPU 软抠像与水波镜像倒影卡片着色器（#version 300 es）。
 * - 上方 64%：深邃星空氛围 + 呼吸星灵（支持扩展包 green/dark 软抠像）；
 * - 下方 36%：双层时间演进水波法线扭曲 + 星灵实时镜像倒影 + 菲涅尔微蓝调色。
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
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uSpriteTex;
uniform float uTime;
uniform vec3 uPrimary;
uniform vec3 uAccent;
uniform int uSoftKeyMode; // 0=无抠像(透明PNG), 1=绿幕软抠像, 2=暗底软抠像

vec4 sampleKeyed(vec2 uv) {
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) return vec4(0.0);
    // Android GLUtils 纹理 Y 轴翻转
    vec4 t = texture(uSpriteTex, vec2(uv.x, 1.0 - uv.y));
    if (uSoftKeyMode == 1) {
        float excessG = t.g - max(t.r, t.b);
        float mask = 1.0 - smoothstep(0.08, 0.30, excessG);
        return vec4(t.rgb * mask, t.a * mask);
    } else if (uSoftKeyMode == 2) {
        float luma = dot(t.rgb, vec3(0.299, 0.587, 0.114));
        float mask = smoothstep(0.06, 0.24, luma);
        return vec4(t.rgb, t.a * mask);
    }
    return t;
}

void main() {
    float horizon = 0.34;
    vec3 skyBot = mix(vec3(0.04, 0.08, 0.18), uPrimary * 0.25, 0.45);
    vec3 skyTop = vec3(0.015, 0.028, 0.072);
    float bob = sin(uTime * 1.45) * 0.018;

    if (vUv.y >= horizon) {
        vec3 col = mix(skyBot, skyTop, clamp((vUv.y - horizon) / (1.0 - horizon), 0.0, 1.0));
        // 居中缩放星灵立绘
        vec2 sUv = (vUv - vec2(0.5, 0.59 + bob)) / vec2(0.54, 0.58) + 0.5;
        vec4 sp = sampleKeyed(sUv);
        // 柔和星灵背后光圈
        float halo = exp(-dot(vUv - vec2(0.5, 0.59 + bob), vUv - vec2(0.5, 0.59 + bob)) * 12.0) * 0.26;
        col += uAccent * halo;
        col = mix(col, sp.rgb, sp.a);
        fragColor = vec4(col, 1.0);
        return;
    }

    // 水面区域：双层时间演进正弦波纹法线
    float depth = clamp((horizon - vUv.y) / horizon, 0.0, 1.0);
    float waveX = sin(vUv.y * 54.0 / (0.28 + depth) - uTime * 2.2) * 0.014
                + cos(vUv.x * 28.0 + uTime * 1.3) * 0.008;
    float waveY = cos(vUv.y * 42.0 - uTime * 1.6) * 0.010;

    float reflY = horizon + (horizon - vUv.y);
    vec3 reflSky = mix(skyBot, skyTop, clamp((reflY - horizon) / (1.0 - horizon), 0.0, 1.0));
    vec2 rUv = vec2(vUv.x + waveX * (0.4 + depth), reflY + waveY);
    vec2 sUv = (rUv - vec2(0.5, 0.59 + bob)) / vec2(0.54, 0.58) + 0.5;
    vec4 spRefl = sampleKeyed(sUv);

    vec3 reflCol = mix(reflSky, spRefl.rgb * 0.85, spRefl.a * 0.82);
    vec3 waterTint = vec3(0.018, 0.044, 0.095);
    float fresnel = mix(0.45, 0.90, pow(1.0 - depth, 2.2));
    vec3 col = mix(waterTint, reflCol, fresnel);

    // 柔和波光高光带
    float shimmer = smoothstep(0.65, 1.0, sin(vUv.y * 92.0 - uTime * 3.0 + waveX * 40.0)) * (1.0 - depth * 0.65);
    col += uAccent * shimmer * 0.22;

    // 水平线轻柔融合
    col = mix(col, skyBot, smoothstep(horizon - 0.025, horizon, vUv.y) * 0.65);
    fragColor = vec4(col, 1.0);
}
"""
}

@Composable
fun CompanionWaterCardSurface(
    modifier: Modifier = Modifier,
    companion: StarCompanionSpec,
    isActive: Boolean = true,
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
            v.updateCompanion(companion)
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            v.sceneActive = isActive && resumed
        },
    )
}

private class CompanionWaterView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    @Volatile private var companion: StarCompanionSpec = CompanionCatalog.COMPANIONS.first()
    @Volatile private var pendingReload = true
    private var thread: RenderThread? = null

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
        }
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
        stopThread()
        super.onDetachedFromWindow()
    }

    private fun stopThread() {
        thread?.requestStop()
        thread?.let { t -> try { t.join(500) } catch (_: InterruptedException) {} }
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

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setActive(v: Boolean) = lock.withLock { active = v; cond.signalAll() }
        fun notifySize(nw: Int, nh: Int) = lock.withLock { w = nw.coerceAtLeast(1); h = nh.coerceAtLeast(1); cond.signalAll() }
        fun requestStop() = lock.withLock { running = false; cond.signalAll() }

        override fun run() {
            if (!initEgl()) return
            var prog = 0
            val vao = IntArray(1)
            val tex = IntArray(1)
            var softKeyMode = 0
            try {
                GLES30.glGenVertexArrays(1, vao, 0)
                GLES30.glGenTextures(1, tex, 0)
                prog = buildProgram(CompanionWaterShaders.VERT, CompanionWaterShaders.FRAG)
                var time = 0f
                var lastNs = SystemClock.elapsedRealtimeNanos()

                while (running) {
                    lock.withLock {
                        while (running && !active) {
                            cond.await()
                            lastNs = SystemClock.elapsedRealtimeNanos()
                        }
                    }
                    if (!running) break

                    if (pendingReload) {
                        pendingReload = false
                        val resolved = StarExpansionPackManager.resolveCompanionSprite(context, companion.id)
                        val bmp: Bitmap = resolved?.first ?: CompanionCatalog.renderBuiltInBitmap(companion, 384)
                        softKeyMode = resolved?.second ?: 0
                        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
                        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
                        bmp.recycle()
                    }

                    val startNs = SystemClock.elapsedRealtimeNanos()
                    val dt = ((startNs - lastNs) / 1_000_000_000f).coerceIn(0.01f, 0.1f)
                    lastNs = startNs
                    time += dt

                    val sp = companion
                    GLES30.glViewport(0, 0, w, h)
                    GLES30.glUseProgram(prog)
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
                    GLES30.glUniform1i(GLES30.glGetUniformLocation(prog, "uSpriteTex"), 0)
                    GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uTime"), time)
                    GLES30.glUniform3f(
                        GLES30.glGetUniformLocation(prog, "uPrimary"),
                        ((sp.primaryArgb shr 16) and 0xFF) / 255f,
                        ((sp.primaryArgb shr 8) and 0xFF) / 255f,
                        (sp.primaryArgb and 0xFF) / 255f,
                    )
                    GLES30.glUniform3f(
                        GLES30.glGetUniformLocation(prog, "uAccent"),
                        ((sp.accentArgb shr 16) and 0xFF) / 255f,
                        ((sp.accentArgb shr 8) and 0xFF) / 255f,
                        (sp.accentArgb and 0xFF) / 255f,
                    )
                    GLES30.glUniform1i(GLES30.glGetUniformLocation(prog, "uSoftKeyMode"), softKeyMode)
                    GLES30.glBindVertexArray(vao[0])
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
                    EGL14.eglSwapBuffers(disp, surf)

                    val sleepMs = 33L - (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L
                    if (sleepMs > 2L) lock.withLock {
                        if (running && active) {
                            try { cond.awaitNanos(sleepMs * 1_000_000L) } catch (_: InterruptedException) {}
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("GlazeCompanionEGL", "Companion render err", e)
            } finally {
                if (tex[0] != 0) GLES30.glDeleteTextures(1, tex, 0)
                if (vao[0] != 0) GLES30.glDeleteVertexArrays(1, vao, 0)
                if (prog != 0) GLES30.glDeleteProgram(prog)
                releaseEgl()
            }
        }

        private fun initEgl(): Boolean {
            disp = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (disp == EGL14.EGL_NO_DISPLAY) return false
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(disp, ver, 0, ver, 1)) return false
            val cfgs = arrayOfNulls<EGLConfig>(1); val num = IntArray(1)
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
            val v = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also { GLES30.glShaderSource(it, vs); GLES30.glCompileShader(it) }
            val f = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also { GLES30.glShaderSource(it, fs); GLES30.glCompileShader(it) }
            return GLES30.glCreateProgram().also {
                GLES30.glAttachShader(it, v); GLES30.glAttachShader(it, f); GLES30.glLinkProgram(it)
                GLES30.glDeleteShader(v); GLES30.glDeleteShader(f)
            }
        }
    }
}
