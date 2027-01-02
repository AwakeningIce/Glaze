package com.snuff.glaze.star.engine

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.astronomy.SkyTimeMode
import kotlinx.coroutines.delay

/** 供 Compose UI 线程安全操控 GLES 3.0 星空场景的控制器。 */
@Stable
class StarrySceneController {
    internal var textureView: StarryEglTextureView? = null

    fun focusConstellation(index: Int) {
        textureView?.renderer?.focusConstellation(index)
    }

    fun showConstellationLegend(index: Int) {
        textureView?.renderer?.showConstellationLegend(index)
    }

    fun switchPlanet(planetId: String, triggerArrival: Boolean = true) {
        textureView?.renderer?.switchPlanet(planetId, triggerArrival)
    }

    fun exitPlanetMode() {
        textureView?.renderer?.planetMode = false
    }

    fun triggerRipple(normX: Float = 0.5f, normY: Float = 0.72f, strength: Float = 0.8f) {
        textureView?.renderer?.triggerRipple(normX, normY, strength)
    }

    fun captureFrame(callback: (Bitmap?) -> Unit) {
        val view = textureView
        if (view == null) {
            callback(null)
        } else {
            view.renderer.captureNextFrame(callback)
        }
    }
}

@Composable
fun rememberStarrySceneController(): StarrySceneController = remember { StarrySceneController() }

/**
 * 统一 OpenGL ES 3.0 星空渲染表面。
 * - 在 `isActive == false` 或宿主进入后台时立即暂停渲染线程至 0 FPS。
 * - 每 60 秒本地刷新一次天文星历（零网络）。
 */
@Composable
fun StarryGlSurface(
    modifier: Modifier = Modifier,
    controller: StarrySceneController = rememberStarrySceneController(),
    isActive: Boolean = true,
    isVisibleOnScreen: Boolean = true,
    interactive: Boolean = true,
    qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA,
    skyTimeMode: SkyTimeMode = SkyTimeMode.REALTIME,
    litStarTotal: Int = 0,
    syncRealLocation: Boolean = false,
    focusTrailMode: Boolean = false,
    planetMode: Boolean = false,
    activePlanetId: String = "earth",
    focusedConstellationIdx: Int = -1,
    activeCompanionId: String = "cat",
    companionMode: StarCompanionMode = StarCompanionMode.SINGLE,
    onCompanionGreeting: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val textureView = remember(context) {
        StarryEglTextureView(context, initialActive = isActive).also {
            it.setStageVisible(isVisibleOnScreen)
            controller.textureView = it
        }
    }

    // 绑定宿主前后台生命周期，切后台立即 0 FPS 休眠
    DisposableEffect(lifecycleOwner, textureView, isActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> textureView.sceneActive = isActive
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> textureView.sceneActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        textureView.sceneActive =
            isActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            textureView.sceneActive = false
        }
    }

    // 定期更新离线天文星历（每 60 秒）
    LaunchedEffect(syncRealLocation, isActive) {
        if (!isActive) return@LaunchedEffect
        while (true) {
            val loc = AstronomyCalculator.readLocalCoarseLocation(context, syncRealLocation)
            textureView.renderer.ephemeris = AstronomyCalculator.computeSnapshot(observer = loc)
            delay(60_000L)
        }
    }

    AndroidView(
        factory = { textureView },
        modifier = modifier,
        update = { view ->
            view.interactive = interactive
            view.renderer.qualityLevel = qualityLevel
            view.renderer.skyTimeMode = skyTimeMode
            view.renderer.litStarTotal = litStarTotal
            view.renderer.focusTrailMode = focusTrailMode
            view.renderer.planetMode = planetMode
            view.renderer.activeCompanionId = activeCompanionId
            view.renderer.companionMode = companionMode
            view.renderer.onCompanionGreeting = onCompanionGreeting
            if (view.renderer.activePlanetId != activePlanetId) {
                view.renderer.activePlanetId = activePlanetId
            }
            if (focusedConstellationIdx >= 0 &&
                view.renderer.focusedConstellationIdx != focusedConstellationIdx
            ) {
                view.renderer.focusConstellation(focusedConstellationIdx)
            }
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            view.setStageVisible(isVisibleOnScreen)
            view.sceneActive = isActive && resumed
        },
    )
}
