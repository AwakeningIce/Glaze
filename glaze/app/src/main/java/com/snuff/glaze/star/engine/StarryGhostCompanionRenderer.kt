package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import com.snuff.glaze.R
import com.snuff.glaze.star.companion.CompanionCatalog
import com.snuff.glaze.star.companion.StarCompanionSpec
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** 星空湖畔活体动物呈现模式。 */
enum class StarCompanionMode(val label: String) {
    SINGLE("单只漫步"),
    PARADE("五灵同游"),
    HIDDEN("隐藏"),
    ;

    fun next(): StarCompanionMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

/**
 * 星空主舞台活体陪伴动物渲染器（1:1 对齐 StarPause `ghostcat/f0.java` + `a0.java` + `m0.java`）。
 *
 * 与 [StarryGlRenderer] 共享同一 EGL 上下文与 120Hz Choreographer 帧循环：
 * - 单只主星灵：OES 视频纹理 -> FBO Blit 到带 mipmap 的 `GL_TEXTURE_2D`，兼顾清晰度与海面阴影投影；
 * - 五灵同游：主星灵播放实时 `.mp4` 动作并可漫步，其余 4 只错落分布于湖畔，使用透明软抠像立绘呼吸浮动；
 * - 自主漫步状态机：在镜头前方湖畔随机漫步，脚步轻触海面注入真实色散小涟漪；
 * - 支持 3D 屏幕命中检测、轻触随机切换动作与长按拎起自由拖拽、松手重力落回湖面。
 */
class StarryGhostCompanionRenderer(private val context: Context) {

    private val tag = "StarryGhostCompanion"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val aspectRatio = 0.9183673f

    private var progCat = 0
    private var locCatForward = -1
    private var locCatRight = -1
    private var locCatUp = -1
    private var locCatProj = -1
    private var locCatFootAndSize = -1
    private var locCatRightAndAspect = -1
    private var locCatReflected = -1
    private var locCatFacesRight = -1
    private var locCatLightAppearance = -1
    private var locCatFade = -1
    private var locCatVideo = -1

    private var progBlit = 0
    private var locBlitSource = -1
    private var locBlitTransform = -1

    // 主星灵 OES -> 2D Blit 管线
    private var oesTex = 0
    private var video2dTex = 0
    private var blitFbo = 0
    private var videoWidth = 384
    private var videoHeight = 384
    private var videoSt: SurfaceTexture? = null
    private var videoSurface: Surface? = null
    private val frameAvailable = AtomicBoolean(false)
    @Volatile private var hasVideoFrame = false
    private val stMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    // 5 只星灵的软抠像 2D 立绘纹理缓存
    private val liftedTexMap = HashMap<String, Int>(5)

    // 视频播放器状态
    private val mediaLock = Any()
    private var mediaPlayer: MediaPlayer? = null
    @Volatile private var currentClipName: String = ""
    @Volatile private var released = false
    @Volatile private var isSceneActive = false

    // 对外配置
    @Volatile private var pendingAlignParadeToCamera = false
    @Volatile var companionMode: StarCompanionMode = StarCompanionMode.SINGLE
        set(value) {
            if (field != value) {
                field = value
                if (value == StarCompanionMode.PARADE) {
                    pendingAlignParadeToCamera = true
                }
            }
        }
    @Volatile var activeCompanionId: String = "cat"
        set(value) {
            val migrated = CompanionCatalog.byId(value).id
            if (field != migrated) {
                field = migrated
                pendingCompanionSwitch = true
            }
        }
    @Volatile private var pendingCompanionSwitch = false
    @Volatile var onGreetingCallback: ((String) -> Unit)? = null

    private var loadedCompanionId: String = ""
    private var activeSpec: StarCompanionSpec = CompanionCatalog.byId("cat")

    // 主星灵 3D 湖畔漫步与拎起物理状态
    private var initializedPose = false
    private var azimuthRad = 0.16f
    private var distance = 31.0f
    private var footHeight = 0.0f
    private var facesRight = false
    private var fade = 0.0f

    // 漫步目标
    private var walkWaitSec = 3.5f
    private var isWalking = false
    private var targetAzimuth = 0.16f
    private var targetDistance = 31.0f
    private var stepRippleTimer = 0f

    // 拎起拖拽与自由落体
    @Volatile var isLifted = false
        private set
    private var dropVelY = 0f
    private var liftTargetAzimuth = 0.16f
    private var liftTargetDistance = 31.0f
    private var liftTargetHeight = 3.2f
    private var tapCooldownSec = 0f

    // 供主引擎环境着色器投射海面接触阴影
    val casterFootVec = FloatArray(4)
    val casterAspectVec = FloatArray(4)
    val shadowTextureId: Int
        get() = if (isLifted || !hasVideoFrame) {
            liftedTexMap[activeSpec.id] ?: 0
        } else {
            video2dTex
        }

    // 五灵同游阵型偏移（对齐原版 m0.java 层次感）
    private data class ParadeOffset(
        val id: String,
        val dAzimuth: Float,
        val distance: Float,
        val sizeScale: Float,
        val phaseOffset: Float,
    )

    private val paradeSlots = listOf(
        ParadeOffset("penguin", -0.18f, 36.5f, 0.88f, 0.4f),
        ParadeOffset("bear", 0.18f, 35.5f, 0.92f, 1.7f),
        ParadeOffset("dog", -0.10f, 29.0f, 0.92f, 2.8f),
        ParadeOffset("otter", 0.11f, 28.0f, 0.86f, 4.1f),
        ParadeOffset("cat", 0.0f, 32.0f, 0.98f, 0.0f),
    )

    fun init() {
        released = false
        val vertSrc = loadRawText(R.raw.glaze_starry_ghost_cat_vert)
        val fragSrc = loadRawText(R.raw.glaze_starry_ghost_cat_frag)
        progCat = buildProgram(vertSrc, fragSrc)
        if (progCat != 0) {
            locCatForward = GLES30.glGetUniformLocation(progCat, "cameraForward")
            locCatRight = GLES30.glGetUniformLocation(progCat, "cameraRight")
            locCatUp = GLES30.glGetUniformLocation(progCat, "cameraUp")
            locCatProj = GLES30.glGetUniformLocation(progCat, "projectionScale")
            locCatFootAndSize = GLES30.glGetUniformLocation(progCat, "footAndSize")
            locCatRightAndAspect = GLES30.glGetUniformLocation(progCat, "rightAndAspect")
            locCatReflected = GLES30.glGetUniformLocation(progCat, "reflected")
            locCatFacesRight = GLES30.glGetUniformLocation(progCat, "facesRight")
            locCatLightAppearance = GLES30.glGetUniformLocation(progCat, "lightAppearance")
            locCatFade = GLES30.glGetUniformLocation(progCat, "fade")
            locCatVideo = GLES30.glGetUniformLocation(progCat, "video")
        }

        val blitVert = """#version 300 es
out vec2 uv;
void main() {
    vec2 p = vec2(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0);
    uv = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0.0, 1.0);
}
"""
        val blitFrag = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform samplerExternalOES source;
uniform mat4 transform;
in vec2 uv;
out vec4 color;
void main() {
    color = texture(source, (transform * vec4(uv.x, 1.0 - uv.y, 0.0, 1.0)).xy);
}
"""
        progBlit = buildProgram(blitVert, blitFrag)
        if (progBlit != 0) {
            locBlitSource = GLES30.glGetUniformLocation(progBlit, "source")
            locBlitTransform = GLES30.glGetUniformLocation(progBlit, "transform")
        }

        // 创建 OES 纹理与 2D Blit FBO
        val texIds = IntArray(2)
        GLES30.glGenTextures(2, texIds, 0)
        video2dTex = texIds[0]
        oesTex = texIds[1]

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, video2dTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, videoWidth, videoHeight, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        setupLinearTexParams(GLES30.GL_TEXTURE_2D, mipmap = true)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)

        val fboArr = IntArray(1)
        GLES30.glGenFramebuffers(1, fboArr, 0)
        blitFbo = fboArr[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, blitFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, video2dTex, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        setupLinearTexParams(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, mipmap = false)

        val stObj = SurfaceTexture(oesTex).apply {
            setOnFrameAvailableListener {
                if (!released) frameAvailable.set(true)
            }
        }
        videoSt = stObj
        videoSurface = Surface(stObj)

        // 预加载当前星灵及其余 4 只的透明软抠像立绘
        CompanionCatalog.COMPANIONS.forEach { spec ->
            ensureLiftedTexture(spec)
        }
        switchToCompanion(CompanionCatalog.byId(activeCompanionId))
    }

    private fun ensureLiftedTexture(spec: StarCompanionSpec): Int {
        liftedTexMap[spec.id]?.let { if (it != 0) return it }
        val bmp = CompanionCatalog.loadLiftedBitmap(context, spec)
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        setupLinearTexParams(GLES30.GL_TEXTURE_2D, mipmap = true)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        liftedTexMap[spec.id] = id[0]
        return id[0]
    }

    private fun switchToCompanion(spec: StarCompanionSpec) {
        activeSpec = spec
        loadedCompanionId = spec.id
        hasVideoFrame = false
        frameAvailable.set(false)
        ensureLiftedTexture(spec)
        if (companionMode != StarCompanionMode.HIDDEN && isSceneActive) {
            playClipAsync(spec, spec.idleVideoAsset)
        } else {
            currentClipName = spec.idleVideoAsset
        }
    }

    fun setSceneActive(active: Boolean) {
        isSceneActive = active
        var needStartClip = false
        synchronized(mediaLock) {
            runCatching {
                val mp = mediaPlayer
                if (active && companionMode != StarCompanionMode.HIDDEN) {
                    if (mp == null) {
                        needStartClip = true
                    } else if (!mp.isPlaying) {
                        mp.start()
                    }
                } else if (mp != null && mp.isPlaying) {
                    mp.pause()
                }
            }
        }
        if (needStartClip && !released && loadedCompanionId.isNotEmpty()) {
            playClipAsync(activeSpec, currentClipName.ifEmpty { activeSpec.idleVideoAsset })
        }
    }

    /** 每帧更新自主漫步、重力落回、视频 Blit 与阴影参数。 */
    fun update(
        dt: Float,
        cameraYaw: Float,
        visible: Boolean,
        emptyVao: Int,
        rippleSolver: StarryWaterRippleSolver,
    ) {
        if (released || progCat == 0) return

        if (pendingCompanionSwitch || loadedCompanionId != CompanionCatalog.byId(activeCompanionId).id) {
            pendingCompanionSwitch = false
            switchToCompanion(CompanionCatalog.byId(activeCompanionId))
        }

        if (!initializedPose) {
            initializedPose = true
            azimuthRad = cameraYaw + 0.16f
            distance = 31.0f
            targetAzimuth = azimuthRad
            targetDistance = distance
        }
        if (pendingAlignParadeToCamera) {
            pendingAlignParadeToCamera = false
            azimuthRad = cameraYaw
            distance = 32.0f
            targetAzimuth = cameraYaw
            targetDistance = 32.0f
            footHeight = 0f
            dropVelY = 0f
            isLifted = false
            isWalking = false
            walkWaitSec = 5.0f
        }

        val targetFade = if (visible && companionMode != StarCompanionMode.HIDDEN) 1.0f else 0.0f
        if (fade != targetFade) {
            val speed = if (targetFade > fade) 2.2f else 3.2f
            fade = if (targetFade > fade) {
                (fade + dt * speed).coerceAtMost(targetFade)
            } else {
                (fade - dt * speed).coerceAtLeast(targetFade)
            }
        }

        if (tapCooldownSec > 0f) tapCooldownSec = (tapCooldownSec - dt).coerceAtLeast(0f)

        // 更新 OES 视频帧到带 mipmap 的 2D 纹理
        if (fade > 0.01f && !isLifted && frameAvailable.compareAndSet(true, false)) {
            blitVideoFrame(emptyVao)
        }

        // 仅在可见时推进活体漫步与物理
        if (fade > 0.01f) {
            if (isLifted) {
                // 手指拎起期间平滑跟随目标坐标
                val follow = (dt * 14f).coerceIn(0f, 1f)
                azimuthRad += shortestAngleDiff(azimuthRad, liftTargetAzimuth) * follow
                distance += (liftTargetDistance - distance) * follow
                footHeight += (liftTargetHeight - footHeight) * follow
                isWalking = false
            } else if (footHeight > 0.01f) {
                // 松手后重力落回湖面
                dropVelY -= 26.0f * dt
                footHeight += dropVelY * dt
                if (footHeight <= 0f) {
                    footHeight = 0f
                    dropVelY = 0f
                    val fx = sin(azimuthRad) * distance
                    val fz = -cos(azimuthRad) * distance
                    rippleSolver.addWorldDrop(fx, fz, strength = 1.05f)
                    playRandomAction(emitGreeting = false)
                }
            } else {
                // 湖畔自主漫步状态机
                updateLakeStroll(dt, cameraYaw, rippleSolver)
            }
        }

        // 更新供环境着色器投射海面接触阴影的 uniform 数组
        val size = companionHeight(activeSpec)
        val fx = sin(azimuthRad) * distance
        val fz = -cos(azimuthRad) * distance
        casterFootVec[0] = fx
        casterFootVec[1] = footHeight
        casterFootVec[2] = fz
        casterFootVec[3] = size
        casterAspectVec[0] = aspectRatio
        casterAspectVec[1] = if (facesRight) 1f else 0f
        casterAspectVec[2] = fade * (if (isLifted) 0.55f else 1f)
        casterAspectVec[3] = 0f
    }

    private fun updateLakeStroll(dt: Float, cameraYaw: Float, rippleSolver: StarryWaterRippleSolver) {
        if (companionMode == StarCompanionMode.PARADE) return
        if (!isWalking) {
            // 镜头甩开太远时缩短等待，让动物自然走回当前湖畔视野
            if (kotlin.math.abs(shortestAngleDiff(azimuthRad, cameraYaw)) > 0.75f && walkWaitSec > 1.0f) {
                walkWaitSec = 1.0f
            }
            walkWaitSec -= dt
            if (walkWaitSec <= 0f) {
                // 在当前镜头前方可见湖面挑选下一个漫步目标
                val offset = (Random.nextFloat() * 0.78f - 0.39f)
                targetAzimuth = cameraYaw + offset
                targetDistance = 26.0f + Random.nextFloat() * 11.5f
                isWalking = true
                stepRippleTimer = 0f
            }
            return
        }

        val dAz = shortestAngleDiff(azimuthRad, targetAzimuth)
        val dDist = targetDistance - distance
        if (kotlin.math.abs(dAz) < 0.015f && kotlin.math.abs(dDist) < 0.35f) {
            isWalking = false
            walkWaitSec = 4.2f + Random.nextFloat() * 4.8f
            // 抵达新位置后偶发做一段活泼小动作
            if (Random.nextFloat() < 0.65f) {
                playRandomAction(emitGreeting = false)
            }
            return
        }

        // 沿湖面缓慢漫步，根据横向行进方向自动镜像朝向
        if (kotlin.math.abs(dAz) > 0.01f) {
            facesRight = dAz > 0f
        }
        val azStep = dAz.coerceIn(-0.095f * dt, 0.095f * dt)
        val distStep = dDist.coerceIn(-1.45f * dt, 1.45f * dt)
        azimuthRad += azStep
        distance += distStep

        // 行进期间每 0.48s 在脚下激起轻柔小涟漪
        stepRippleTimer += dt
        if (stepRippleTimer >= 0.48f) {
            stepRippleTimer = 0f
            val fx = sin(azimuthRad) * distance
            val fz = -cos(azimuthRad) * distance
            rippleSolver.addWorldDrop(fx, fz, strength = 0.28f)
        }
    }

    /** 绘制活体动物（主 Pass 或海面镜像反射 Pass 均可直接调用）。 */
    fun draw(
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        projX: Float,
        projY: Float,
        lightAppearance: Boolean,
        reflected: Boolean,
        elapsedSec: Float,
    ) {
        if (released || progCat == 0 || fade <= 0.005f) return

        val fy = if (reflected) -1f else 1f
        GLES30.glUseProgram(progCat)
        GLES30.glUniform3f(locCatForward, camForward[0], camForward[1] * fy, camForward[2])
        GLES30.glUniform3f(locCatRight, camRight[0], 0f, camRight[2])
        GLES30.glUniform3f(locCatUp, camUp[0], camUp[1] * fy, camUp[2])
        GLES30.glUniform2f(locCatProj, projX, projY)
        GLES30.glUniform1i(locCatReflected, if (reflected) 1 else 0)
        GLES30.glUniform1i(locCatLightAppearance, if (lightAppearance) 1 else 0)
        GLES30.glUniform1i(locCatVideo, 0)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendEquation(GLES30.GL_FUNC_ADD)
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        if (companionMode == StarCompanionMode.PARADE) {
            // 按远近排序固定排布 5 只星灵，永不重叠，主星灵使用实时视频纹理
            for (slot in paradeSlots) {
                val spec = CompanionCatalog.byId(slot.id)
                val isPrimary = spec.id == activeSpec.id
                val az = azimuthRad + slot.dAzimuth
                val bob = if (isPrimary) footHeight else (sin(elapsedSec * 1.4f + slot.phaseOffset) * 0.12f).coerceAtLeast(0f)
                val tex = if (isPrimary) shadowTextureId else (liftedTexMap[spec.id] ?: continue)
                drawSingleBillboard(
                    spec = spec,
                    az = az,
                    dist = slot.distance,
                    footY = bob,
                    sizeScale = slot.sizeScale,
                    rightFacing = slot.dAzimuth < 0f,
                    texId = tex,
                    opacity = if (isPrimary) fade else fade * 0.94f,
                )
            }
        } else {
            drawSingleBillboard(
                spec = activeSpec,
                az = azimuthRad,
                dist = distance,
                footY = footHeight,
                sizeScale = 1.0f,
                rightFacing = facesRight,
                texId = shadowTextureId,
                opacity = fade,
            )
        }

        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawSingleBillboard(
        spec: StarCompanionSpec,
        az: Float,
        dist: Float,
        footY: Float,
        sizeScale: Float,
        rightFacing: Boolean,
        texId: Int,
        opacity: Float,
    ) {
        if (texId == 0) return
        val fx = sin(az) * dist
        val fz = -cos(az) * dist
        val rx = -fx
        val rz = 0.01f - fz
        val rLen = max(sqrt(rx * rx + rz * rz), 1e-5f)
        val size = companionHeight(spec) * sizeScale

        GLES30.glUniform4f(locCatFootAndSize, fx, footY, fz, size)
        GLES30.glUniform3f(locCatRightAndAspect, rz / rLen, -rx / rLen, aspectRatio)
        GLES30.glUniform1i(locCatFacesRight, if (rightFacing) 1 else 0)
        GLES30.glUniform1f(locCatFade, opacity)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    /** 3D 屏幕命中检测：判断触摸点是否落在主星灵身上（外扩 22dp 舒适热区）。 */
    fun hitTestScreen(
        touchX: Float,
        touchY: Float,
        viewW: Int,
        viewH: Int,
        density: Float,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        projX: Float,
        projY: Float,
    ): Boolean {
        if (fade < 0.3f || companionMode == StarCompanionMode.HIDDEN || viewW <= 1 || viewH <= 1) return false
        val fx = sin(azimuthRad) * distance
        val fz = -cos(azimuthRad) * distance
        val rx = -fx
        val rz = 0.01f - fz
        val rLen = max(sqrt(rx * rx + rz * rz), 1e-5f)
        val rightX = rz / rLen
        val rightZ = -rx / rLen
        val size = companionHeight(activeSpec)
        val halfW = size * aspectRatio * 0.5f

        var minSx = Float.POSITIVE_INFINITY
        var maxSx = Float.NEGATIVE_INFINITY
        var minSy = Float.POSITIVE_INFINITY
        var maxSy = Float.NEGATIVE_INFINITY
        for (i in 0 until 4) {
            val side = if (i % 2 == 0) -halfW else halfW
            val py = if (i < 2) footHeight else footHeight + size
            val dx = fx + rightX * side
            val dy = py - 2.0f
            val dz = fz + rightZ * side - 0.01f
            val depth = dx * camForward[0] + dy * camForward[1] + dz * camForward[2]
            if (depth <= 0.1f) return false
            val ndcX = (dx * camRight[0] + dy * camRight[1] + dz * camRight[2]) / (depth * projX)
            val ndcY = (dx * camUp[0] + dy * camUp[1] + dz * camUp[2]) / (depth * projY)
            val sx = (ndcX + 1f) * 0.5f * viewW
            val sy = (1f - ndcY) * 0.5f * viewH
            if (sx < minSx) minSx = sx
            if (sx > maxSx) maxSx = sx
            if (sy < minSy) minSy = sy
            if (sy > maxSy) maxSy = sy
        }
        val pad = 22f * density
        return touchX in (minSx - pad)..(maxSx + pad) && touchY in (minSy - pad)..(maxSy + pad)
    }

    /** 轻触星灵互动：随机切换动作并激起脚下涟漪。 */
    fun onTapCompanion(rippleSolver: StarryWaterRippleSolver): String? {
        if (tapCooldownSec > 0f) return null
        tapCooldownSec = 0.25f
        val fx = sin(azimuthRad) * distance
        val fz = -cos(azimuthRad) * distance
        rippleSolver.addWorldDrop(fx, fz, strength = 0.92f)
        return playRandomAction(emitGreeting = true)
    }

    /** 长按拎起开始。 */
    fun beginLift() {
        isLifted = true
        isWalking = false
        dropVelY = 0f
        liftTargetAzimuth = azimuthRad
        liftTargetDistance = distance
        liftTargetHeight = footHeight.coerceAtLeast(1.8f)
        emitGreeting("拎起 ${activeSpec.name}，拖到喜欢的湖畔放下吧～")
    }

    /** 拎起拖拽时根据屏幕坐标反算目标湖畔 3D 位置（对齐 `m.java:d()`）。 */
    fun updateLiftTarget(
        touchX: Float,
        touchY: Float,
        viewW: Int,
        viewH: Int,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        projX: Float,
        projY: Float,
    ) {
        if (!isLifted || viewW <= 1 || viewH <= 1) return
        val px = (touchX / viewW * 2f - 1f) * projX
        val py = (1f - touchY / viewH * 2f) * projY
        val vx = camForward[0] + camRight[0] * px + camUp[0] * py
        val vy = camForward[1] + camRight[1] * px + camUp[1] * py
        val vz = camForward[2] + camRight[2] * px + camUp[2] * py
        val vLen = max(sqrt(vx * vx + vy * vy + vz * vz), 1e-5f)
        val dx = vx / vLen
        val dy = vy / vLen
        val dz = vz / vLen
        val horiz = hypot(dx, dz)
        if (horiz < 1e-4f) return
        liftTargetAzimuth = atan2(dx, -dz)
        val estDist = if (dy < -0.02f) (-2.0f / dy).coerceIn(22.0f, 44.0f) else 32.0f
        liftTargetDistance = estDist
        val targetY = ((estDist / max(horiz, 0.05f)) * dy + 2.0f).coerceIn(1.6f, 10.5f)
        liftTargetHeight = targetY
    }

    /** 松手放下星灵，开始重力抛物线落回湖面。 */
    fun endLift() {
        if (!isLifted) return
        isLifted = false
        dropVelY = 0f
        walkWaitSec = 5.0f
    }

    private fun playRandomAction(emitGreeting: Boolean): String? {
        val pool = activeSpec.actionVideoAssets.filter { it != currentClipName }
        val next = if (pool.isNotEmpty()) pool.random() else activeSpec.idleVideoAsset
        playClipAsync(activeSpec, next)
        val label = activeSpec.labelForAction(next)
        if (emitGreeting) emitGreeting(label)
        return label
    }

    private fun emitGreeting(text: String) {
        mainHandler.post { onGreetingCallback?.invoke(text) }
    }

    private fun playClipAsync(spec: StarCompanionSpec, clipName: String) {
        if (released) return
        currentClipName = clipName
        val relPath = "companions/$clipName"
        Thread({
            synchronized(mediaLock) {
                if (released || activeSpec.id != spec.id) return@synchronized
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
                    if (!StarPauseAssetLocator.applyToMediaPlayer(context, relPath, mp)) {
                        mp.release()
                        return@runCatching
                    }
                    mp.setVolume(0f, 0f)
                    mp.setSurface(surface)
                    mp.isLooping = false
                    mp.setOnPreparedListener { prepared ->
                        synchronized(mediaLock) {
                            if (mediaPlayer === prepared && !released && isSceneActive && companionMode != StarCompanionMode.HIDDEN) {
                                runCatching { prepared.start() }
                            }
                        }
                    }
                    mp.setOnCompletionListener { finished ->
                        synchronized(mediaLock) {
                            if (mediaPlayer !== finished || released || activeSpec.id != spec.id) return@synchronized
                            val nextClip = if (Random.nextFloat() < 0.65f) {
                                spec.idleVideoAsset
                            } else {
                                spec.actionVideoAssets.randomOrNull() ?: spec.idleVideoAsset
                            }
                            playClipAsync(spec, nextClip)
                        }
                    }
                    mp.setOnErrorListener { failed, _, _ ->
                        synchronized(mediaLock) {
                            if (mediaPlayer === failed) releasePlayerLocked()
                        }
                        true
                    }
                    mediaPlayer = mp
                    mp.prepareAsync()
                }.onFailure { err ->
                    Log.w(tag, "启动湖畔动物视频失败: $clipName", err)
                }
            }
        }, "GlazeLakeCatMedia").start()
    }

    private fun blitVideoFrame(emptyVao: Int) {
        val st = videoSt ?: return
        if (progBlit == 0 || blitFbo == 0) return
        runCatching {
            st.updateTexImage()
            st.getTransformMatrix(stMatrix)
        }.onFailure { return }

        val prevFbo = IntArray(1)
        val prevViewport = IntArray(4)
        GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
        GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, prevViewport, 0)

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, blitFbo)
        GLES30.glViewport(0, 0, videoWidth, videoHeight)
        GLES30.glUseProgram(progBlit)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glUniform1i(locBlitSource, 0)
        GLES30.glUniformMatrix4fv(locBlitTransform, 1, false, stMatrix, 0)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, video2dTex)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, prevFbo[0])
        GLES30.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])
        hasVideoFrame = true
    }

    private fun companionHeight(spec: StarCompanionSpec): Float {
        val mult = when (spec.id) {
            "dog" -> 1.4285715f
            "otter" -> 1.8666667f
            else -> 1.25f
        }
        return 2.68f * mult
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

    fun release() {
        released = true
        synchronized(mediaLock) { releasePlayerLocked() }
        runCatching { videoSurface?.release() }
        runCatching { videoSt?.release() }
        videoSurface = null
        videoSt = null
        if (blitFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(blitFbo), 0)
        if (video2dTex != 0) GLES30.glDeleteTextures(1, intArrayOf(video2dTex), 0)
        if (oesTex != 0) GLES30.glDeleteTextures(1, intArrayOf(oesTex), 0)
        liftedTexMap.values.filter { it != 0 }.forEach { GLES30.glDeleteTextures(1, intArrayOf(it), 0) }
        liftedTexMap.clear()
        if (progCat != 0) GLES30.glDeleteProgram(progCat)
        if (progBlit != 0) GLES30.glDeleteProgram(progBlit)
        blitFbo = 0; video2dTex = 0; oesTex = 0; progCat = 0; progBlit = 0
    }

    private fun setupLinearTexParams(target: Int, mipmap: Boolean) {
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MIN_FILTER, if (mipmap) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return diff
    }

    private fun loadRawText(resId: Int): String =
        context.resources.openRawResource(resId).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES30.glDeleteShader(vs)
            if (fs != 0) GLES30.glDeleteShader(fs)
            return 0
        }
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, ok, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (ok[0] == 0) {
            Log.e(tag, "Program link failed: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e(tag, "Shader compile failed: ${GLES30.glGetShaderInfoLog(s)}")
            GLES30.glDeleteShader(s)
            return 0
        }
        return s
    }
}
