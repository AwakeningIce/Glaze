package com.snuff.glaze.star.badge

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.os.SystemClock
import android.util.Log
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
import com.snuff.glaze.data.model.BadgeMilestone
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.exp

/**
 * 7 枚 PBR 双层玻璃 3D 徽章渲染器（GLES 3.0 解析 SDF + 双层玻璃折射 + 金属蚀刻浮雕 + 扫光高光）。
 * 切离或后台立即 0 FPS 暂停。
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

    const val FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uTiltX;
uniform float uTiltY;
uniform vec3 uPrimary;
uniform vec3 uSecondary;
uniform int uBadgeIndex;
uniform float uUnlocked;

const float PI = 3.14159265359;

float sdHexagon(vec2 p, float r) {
    const vec3 k = vec3(-0.866025404, 0.5, 0.577350269);
    p = abs(p);
    p -= 2.0 * min(dot(k.xy, p), 0.0) * k.xy;
    p -= vec2(clamp(p.x, -k.z * r, k.z * r), r);
    return length(p) * sign(p.y);
}

float sdStar(vec2 p, float r, float n, float m) {
    float an = PI / n;
    float en = PI / m;
    vec2 acs = vec2(cos(an), sin(an));
    vec2 ecs = vec2(cos(en), sin(en));
    float bn = mod(atan(p.x, p.y), 2.0 * an) - an;
    p = length(p) * vec2(cos(bn), abs(sin(bn)));
    p -= r * acs;
    p += ecs * clamp(-dot(p, ecs), 0.0, r * acs.y / ecs.y);
    return length(p) * sign(p.x);
}

float sdShield(vec2 p, float s) {
    p /= s;
    float dCircle = length(p - vec2(0.0, 0.16)) - 0.58;
    vec2 q = vec2(abs(p.x), p.y + 0.12);
    float dBot = dot(q, normalize(vec2(0.82, -0.57))) - 0.36;
    float d = max(max(abs(p.x) - 0.54, p.y - 0.52), max(-p.y - 0.62, dBot));
    return min(d, dCircle) * s;
}

float badgeEmblem(vec2 p, int idx) {
    if (idx == 0) {
        return abs(length(p) - 0.24) - 0.032; // 启程之环
    } else if (idx == 1) {
        return sdStar(p, 0.27, 4.0, 2.5);     // 初燃四角星
    } else if (idx == 2) {
        return sdStar(p, 0.28, 6.0, 3.0);     // 成习六芒星
    } else if (idx == 3) {
        return min(sdStar(p - vec2(0.0, 0.06), 0.20, 5.0, 2.4), abs(p.x) - 0.035 + step(p.y, -0.26) + step(0.02, p.y)); // 火炬
    } else if (idx == 4) {
        return abs(sdHexagon(p, 0.25)) - 0.028; // 守望星盾
    } else if (idx == 5) {
        return min(sdStar(p, 0.30, 8.0, 3.2), abs(length(p) - 0.18) - 0.022); // 长燃太阳轮
    } else {
        return min(sdStar(p, 0.32, 12.0, 4.2), abs(length(p) - 0.22) - 0.025); // 时间之冠
    }
}

void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;

    // 背景深空柔光
    float bgD = length(p);
    vec3 bg = mix(vec3(0.015, 0.022, 0.052), vec3(0.008, 0.012, 0.028), clamp(vUv.y, 0.0, 1.0));
    bg += uPrimary * exp(-bgD * bgD * 3.8) * (uUnlocked > 0.5 ? 0.30 : 0.08);

    // 3D 倾斜投影视差
    vec2 tilt = vec2(uTiltX, uTiltY);
    vec2 q = p * vec2(1.0 + abs(tilt.x) * 0.08, 1.0 + abs(tilt.y) * 0.08) + tilt * 0.04;

    float dOuter = (uBadgeIndex % 2 == 0) ? sdHexagon(q, 0.60) - 0.06 : sdShield(q, 0.96);
    float maskOuter = smoothstep(0.018, -0.008, dOuter);

    if (maskOuter < 0.002) {
        fragColor = vec4(bg, 1.0);
        return;
    }

    // 外层玻璃穹顶法线（平滑斜面 + 弧顶）
    float bevel = smoothstep(-0.18, 0.0, dOuter);
    vec2 eps = vec2(0.01, 0.0);
    float dR = (uBadgeIndex % 2 == 0) ? sdHexagon(q + eps.xy, 0.60) - 0.06 : sdShield(q + eps.xy, 0.96);
    float dU = (uBadgeIndex % 2 == 0) ? sdHexagon(q + eps.yx, 0.60) - 0.06 : sdShield(q + eps.yx, 0.96);
    vec2 grad = normalize(vec2(dR - dOuter, dU - dOuter) + vec2(1e-5));
    vec3 normal = normalize(vec3(grad * bevel * 1.15 + q * 0.45 + tilt * 0.55, 1.0));

    vec3 viewDir = normalize(vec3(0.0, 0.0, 1.0));
    vec3 lightDir = normalize(vec3(0.45 + sin(uTime * 0.7) * 0.35, 0.62, 0.85));
    vec3 halfVec = normalize(lightDir + viewDir);

    // 内层玻璃厚度折射偏移采样金属蚀刻浮雕
    vec2 innerUv = q - normal.xy * 0.055;
    float dEmb = badgeEmblem(innerUv, uBadgeIndex);
    float embMask = smoothstep(0.016, -0.006, dEmb);
    float innerRim = smoothstep(0.025, 0.0, abs(dOuter + 0.095));

    vec3 baseTint = mix(vec3(0.32, 0.36, 0.44), uPrimary, uUnlocked);
    vec3 secTint = mix(vec3(0.55, 0.60, 0.68), uSecondary, uUnlocked);

    // 金属内核底板拉丝渐变
    float metalGrad = clamp(0.5 + innerUv.y * 0.8 + innerUv.x * 0.35, 0.0, 1.0);
    vec3 metal = mix(baseTint * 0.42, secTint * 0.78, metalGrad);

    // 浮雕金属高光
    float ndl = max(dot(normal, lightDir), 0.0);
    float spec = pow(max(dot(normal, halfVec), 0.0), 42.0) * 1.35;
    vec3 embCol = mix(secTint * 1.18, vec3(1.0), 0.45) * (0.65 + 0.8 * ndl) + vec3(spec);

    vec3 core = mix(metal, embCol, embMask * 0.92);
    core += secTint * innerRim * 0.48;

    // 外层双层玻璃菲涅尔反射与缓慢扫光
    float fresnel = pow(clamp(1.0 - max(dot(normal, viewDir), 0.0), 0.0, 1.0), 3.0);
    float sweepPos = fract(uTime * 0.22) * 3.2 - 1.6;
    float sweep = exp(-pow((q.x + q.y * 0.65 - sweepPos) / 0.16, 2.0)) * (uUnlocked > 0.5 ? 0.55 : 0.12);

    vec3 glass = mix(core, mix(secTint, vec3(1.0), 0.75), fresnel * 0.68)
               + vec3(1.0) * (spec * 0.58 + sweep);

    // 外缘柔光轮廓
    vec3 finalRgb = mix(bg, glass, maskOuter);
    finalRgb += mix(baseTint, vec3(1.0), 0.4) * exp(-abs(dOuter) * 34.0) * 0.28 * uUnlocked;
    fragColor = vec4(finalRgb, 1.0);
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
    @Volatile private var tiltX = 0f
    @Volatile private var tiltY = 0f
    @Volatile private var targetTiltX = 0f
    @Volatile private var targetTiltY = 0f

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
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (width > 0 && height > 0) {
                    targetTiltX = ((event.x / width) - 0.5f) * 1.15f
                    targetTiltY = (0.5f - (event.y / height)) * 1.15f
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                targetTiltX = 0f
                targetTiltY = 0f
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThread()
        thread = BadgeRenderThread(surface, width, height, sceneActive).also { it.start() }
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
            try { t.join(600) } catch (_: InterruptedException) {}
        }
        thread = null
    }

    private inner class BadgeRenderThread(
        private val st: SurfaceTexture,
        private var w: Int,
        private var h: Int,
        initialActive: Boolean,
    ) : Thread("GlazeBadgeEGL") {
        private val lock = ReentrantLock()
        private val cond = lock.newCondition()
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setActive(v: Boolean) = lock.withLock { active = v; cond.signalAll() }
        fun notifySize(nw: Int, nh: Int) = lock.withLock { w = nw.coerceAtLeast(1); h = nh.coerceAtLeast(1); sizeDirty = true; cond.signalAll() }
        fun requestStop() = lock.withLock { running = false; cond.signalAll() }

        override fun run() {
            if (!initEgl()) return
            var prog = 0
            val vao = IntArray(1)
            try {
                GLES30.glGenVertexArrays(1, vao, 0)
                prog = buildProgram(Badge3DShaders.VERT, Badge3DShaders.FRAG)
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
                    val startNs = SystemClock.elapsedRealtimeNanos()
                    val dt = ((startNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.08f)
                    lastNs = startNs
                    time += dt
                    val damp = 1f - exp(-dt * 6f)
                    tiltX += (targetTiltX - tiltX) * damp
                    tiltY += (targetTiltY - tiltY) * damp

                    val b = badge
                    val pR = ((b.primaryColorArgb shr 16) and 0xFF) / 255f
                    val pG = ((b.primaryColorArgb shr 8) and 0xFF) / 255f
                    val pB = (b.primaryColorArgb and 0xFF) / 255f
                    val sR = ((b.secondaryColorArgb shr 16) and 0xFF) / 255f
                    val sG = ((b.secondaryColorArgb shr 8) and 0xFF) / 255f
                    val sB = (b.secondaryColorArgb and 0xFF) / 255f

                    GLES30.glViewport(0, 0, w, h)
                    GLES30.glUseProgram(prog)
                    GLES30.glUniform2f(GLES30.glGetUniformLocation(prog, "uResolution"), w.toFloat(), h.toFloat())
                    GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uTime"), time)
                    GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uTiltX"), tiltX + kotlin.math.sin(time * 0.9f) * 0.14f)
                    GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uTiltY"), tiltY + kotlin.math.cos(time * 0.7f) * 0.08f)
                    GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uPrimary"), pR, pG, pB)
                    GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uSecondary"), sR, sG, sB)
                    GLES30.glUniform1i(GLES30.glGetUniformLocation(prog, "uBadgeIndex"), b.ordinal)
                    GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uUnlocked"), if (unlocked) 1f else 0f)
                    GLES30.glBindVertexArray(vao[0])
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
                    EGL14.eglSwapBuffers(disp, surf)

                    val sleepMs = 16L - (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L
                    if (sleepMs > 2L) lock.withLock {
                        if (running && active) {
                            try { cond.awaitNanos(sleepMs * 1_000_000L) } catch (_: InterruptedException) {}
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("GlazeBadgeEGL", "Badge render err", e)
            } finally {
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
            val v = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also { GLES30.glShaderSource(it, vs); GLES30.glCompileShader(it) }
            val f = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also { GLES30.glShaderSource(it, fs); GLES30.glCompileShader(it) }
            return GLES30.glCreateProgram().also {
                GLES30.glAttachShader(it, v); GLES30.glAttachShader(it, f); GLES30.glLinkProgram(it)
                GLES30.glDeleteShader(v); GLES30.glDeleteShader(f)
            }
        }
    }
}
