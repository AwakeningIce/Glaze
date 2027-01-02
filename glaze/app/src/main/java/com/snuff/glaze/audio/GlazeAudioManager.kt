package com.snuff.glaze.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.snuff.glaze.R
import com.snuff.glaze.audio.spectrum.OfflineSpectrumExtractor
import com.snuff.glaze.data.model.AudioPlayMode
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AudioCategory { STAR_AMBIENT, CLASSIC }

data class AudioPreset(
    val key: String,
    val label: String,
    val resId: Int = 0,
    val assetPath: String? = null,
    val spectrumAssetPath: String? = null,
    val subtitle: String = "",
    val category: AudioCategory = AudioCategory.CLASSIC,
)

/**
 * 离线音频管理器（V5-M2 升级版）：
 * - 支持单曲循环 / 列表循环 / 随机播放与上/下一首；
 * - 接入 [OfflineSpectrumExtractor] 离线 30fps × 6 频段频谱缓存，播放期查表零 FFT CPU 开销；
 * - 所有 MediaPlayer 操作均用 runCatching 保护，确保模拟器/缺失解码器下零崩溃。
 */
class GlazeAudioManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var bgmPlayer: MediaPlayer? = null
    private var ringPlayer: MediaPlayer? = null
    private var currentBgmCompositeKey: String = "none"
    private var currentBgmKey: String = "none"
    private var currentCustomUri: String = ""
    private var currentVolume: Float = 0.6f
    private var playMode: AudioPlayMode = AudioPlayMode.REPEAT_ONE

    private val _isBgmPlaying = MutableStateFlow(false)
    val isBgmPlaying: StateFlow<Boolean> = _isBgmPlaying.asStateFlow()

    private val _activeBgmKey = MutableStateFlow("none")
    val activeBgmKey: StateFlow<String> = _activeBgmKey.asStateFlow()

    private val _activePlayMode = MutableStateFlow(AudioPlayMode.REPEAT_ONE)
    val activePlayMode: StateFlow<AudioPlayMode> = _activePlayMode.asStateFlow()

    @Volatile
    private var activeSpectrum: OfflineSpectrumExtractor.SpectrumData? = null
    private val smoothBands = FloatArray(OfflineSpectrumExtractor.BAND_COUNT)

    fun setPlayMode(mode: AudioPlayMode) {
        playMode = mode
        _activePlayMode.value = mode
        runCatching { bgmPlayer?.isLooping = (mode == AudioPlayMode.REPEAT_ONE) }
    }

    fun startBgm(key: String, customUri: String, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        currentCustomUri = customUri
        if (key == "none") {
            stopBgm()
            return
        }
        val effectiveKey = "$key|$customUri"
        if (bgmPlayer != null && currentBgmCompositeKey == effectiveKey) {
            setBgmVolume(currentVolume)
            runCatching {
                if (bgmPlayer?.isPlaying == false) bgmPlayer?.start()
                _isBgmPlaying.value = bgmPlayer?.isPlaying == true
            }
            return
        }
        stopBgm()
        currentBgmCompositeKey = effectiveKey
        currentBgmKey = key
        _activeBgmKey.value = key

        val preset = findPreset(key)
        val presetResId = preset?.resId?.takeIf { it != 0 }
        val presetAssetPath = preset?.assetPath
        val presetSpectrumPath = preset?.spectrumAssetPath
        loadSpectrumAsync(
            audioKey = effectiveKey,
            resId = presetResId,
            uriStr = if (key == "custom") customUri else "",
            precomputedAssetPath = presetSpectrumPath,
        )

        runCatching {
            val player = createPlayer(
                resId = presetResId,
                assetPath = presetAssetPath,
                uriStr = if (key == "custom") customUri else "",
                looping = (playMode == AudioPlayMode.REPEAT_ONE),
            ) ?: return
            player.setVolume(currentVolume, currentVolume)
            player.setOnCompletionListener {
                if (playMode != AudioPlayMode.REPEAT_ONE) {
                    nextBgm(currentCustomUri, currentVolume)
                }
            }
            player.start()
            bgmPlayer = player
            _isBgmPlaying.value = true
        }.onFailure {
            _isBgmPlaying.value = false
        }
    }

    /** 切换下一首白噪音（遵守当前播放模式：随机/顺序）。 */
    fun nextBgm(customUri: String, volume: Float): String {
        val pool = playableTrackKeys(customUri)
        if (pool.isEmpty()) return "none"
        val nextKey = when {
            playMode == AudioPlayMode.SHUFFLE && pool.size > 1 ->
                pool.filterNot { it == currentBgmKey }.random()
            else -> {
                val curIdx = pool.indexOf(currentBgmKey)
                pool[(curIdx + 1) % pool.size]
            }
        }
        startBgm(nextKey, customUri, volume)
        return nextKey
    }

    /** 切换上一首白噪音。 */
    fun previousBgm(customUri: String, volume: Float): String {
        val pool = playableTrackKeys(customUri)
        if (pool.isEmpty()) return "none"
        val curIdx = pool.indexOf(currentBgmKey).coerceAtLeast(0)
        val prevKey = pool[(curIdx - 1 + pool.size) % pool.size]
        startBgm(prevKey, customUri, volume)
        return prevKey
    }

    private fun playableTrackKeys(customUri: String): List<String> = buildList {
        CLASSIC_BGM_PRESETS.filter { it.key != "none" }.forEach { add(it.key) }
        availableStarBgmPresets(context).forEach { add(it.key) }
        if (customUri.isNotBlank()) add("custom")
    }

    fun pauseBgm() {
        runCatching {
            if (bgmPlayer?.isPlaying == true) bgmPlayer?.pause()
        }
        _isBgmPlaying.value = false
    }

    fun resumeBgm() {
        runCatching {
            if (bgmPlayer != null && bgmPlayer?.isPlaying == false) {
                bgmPlayer?.start()
                _isBgmPlaying.value = true
            }
        }
    }

    fun stopBgm() {
        currentBgmCompositeKey = "none"
        currentBgmKey = "none"
        _activeBgmKey.value = "none"
        _isBgmPlaying.value = false
        activeSpectrum = null
        smoothBands.fill(0f)
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
    }

    fun setBgmVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        runCatching { bgmPlayer?.setVolume(currentVolume, currentVolume) }
    }

    /**
     * 零分配采样当前播放位置对应的 6 频段频谱（带柔和攻/释阻尼）。
     * 返回 true 表示有有效音频正在驱动频谱。
     */
    fun sampleSpectrumBands(out: FloatArray): Boolean {
        val player = bgmPlayer ?: return false
        val sp = activeSpectrum ?: return false
        if (out.size < OfflineSpectrumExtractor.BAND_COUNT || sp.frameCount <= 0) return false
        val playing = runCatching { player.isPlaying }.getOrDefault(false)
        if (!playing) return false
        val posMs = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
        val frameIdx = (((posMs * sp.fps) / 1000L) % sp.frameCount).toInt().coerceIn(0, sp.frameCount - 1)
        val baseOffset = frameIdx * sp.bandCount
        val bytes = sp.bytes
        for (b in 0 until OfflineSpectrumExtractor.BAND_COUNT) {
            val raw = (bytes[baseOffset + b].toInt() and 0xFF) / 255f
            val prev = smoothBands[b]
            val factor = if (raw > prev) 0.42f else 0.16f
            val next = prev + (raw - prev) * factor
            smoothBands[b] = next
            out[b] = next
        }
        return true
    }

    private fun loadSpectrumAsync(
        audioKey: String,
        resId: Int?,
        uriStr: String,
        precomputedAssetPath: String? = null,
    ) {
        activeSpectrum = null
        scope.launch {
            val data = OfflineSpectrumExtractor.loadOrExtract(
                context = context,
                audioKey = audioKey,
                resId = resId,
                uriStr = uriStr,
                precomputedAssetPath = precomputedAssetPath,
            )
            if (currentBgmCompositeKey == audioKey) {
                activeSpectrum = data
            }
        }
    }

    fun playFinishAlert(ringKey: String, customUri: String, vibrate: Boolean) {
        if (vibrate) vibratePulse()
        previewRing(ringKey, customUri)
    }

    fun previewRing(ringKey: String, customUri: String) {
        stopRing()
        if (ringKey == "mute") return
        runCatching {
            val player = createPlayer(
                resId = RING_PRESETS.firstOrNull { it.key == ringKey }?.resId,
                uriStr = if (ringKey == "custom") customUri else "",
                looping = false,
            ) ?: return
            player.setOnCompletionListener { mp ->
                runCatching { mp.release() }
                if (ringPlayer === mp) ringPlayer = null
            }
            player.start()
            ringPlayer = player
        }
    }

    fun stopRing() {
        runCatching {
            ringPlayer?.stop()
            ringPlayer?.release()
        }
        ringPlayer = null
    }

    private fun createPlayer(
        resId: Int?,
        assetPath: String? = null,
        uriStr: String,
        looping: Boolean,
    ): MediaPlayer? {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        return when {
            !assetPath.isNullOrBlank() -> {
                val player = MediaPlayer()
                player.setAudioAttributes(attrs)
                val ok = StarPauseAssetLocator.applyToMediaPlayer(context, assetPath, player)
                if (!ok) {
                    runCatching { player.release() }
                    return null
                }
                player.apply {
                    isLooping = looping
                    prepare()
                }
            }
            resId != null && resId != 0 -> {
                val afd = context.resources.openRawResourceFd(resId) ?: return null
                MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                    isLooping = looping
                    prepare()
                }
            }
            uriStr.isNotBlank() -> {
                MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(context, Uri.parse(uriStr))
                    isLooping = looping
                    prepare()
                }
            }
            else -> null
        }
    }

    private fun vibratePulse() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            val pattern = longArrayOf(0, 220, 120, 220)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    companion object {
        private fun starAmbientPreset(key: String, label: String, fileStem: String, subtitle: String) = AudioPreset(
            key = key,
            label = label,
            assetPath = "focus_audio/$fileStem.ogg",
            spectrumAssetPath = "focus_spectra/$fileStem.u8",
            subtitle = subtitle,
            category = AudioCategory.STAR_AMBIENT,
        )

        val CLASSIC_BGM_PRESETS = listOf(
            AudioPreset("none", "无声", 0),
            AudioPreset("bonfire", "河边篝火", R.raw.bgm_bonfire),
            AudioPreset("wind_leaf", "秋风落叶", R.raw.bgm_wind_leaf),
            AudioPreset("muyu", "静心木鱼", R.raw.bgm_muyu),
            AudioPreset("piano", "轻柔钢琴", R.raw.bgm_piano),
            AudioPreset("ticking", "时钟滴答", R.raw.bgm_ticking),
            AudioPreset("ticking_soft", "柔和秒针", R.raw.bgm_ticking_soft),
        )

        val STAR_BGM_PRESETS = listOf(
            starAmbientPreset("sp_dreamingPiano", "梦境钢琴", "focus_dreamingPiano", "柔和星夜琴音"),
            starAmbientPreset("sp_ambientGuitar", "星空吉他", "focus_ambientGuitar", "舒缓环境原声"),
            starAmbientPreset("sp_softRain", "细雨轻落", "focus_softRain", "绵密轻柔窗雨"),
            starAmbientPreset("sp_rainThunder", "夜雨雷鸣", "focus_rainThunder", "远方低沉雨雷"),
            starAmbientPreset("sp_calmRiver", "静谧溪流", "focus_calmRiver", "清澈缓缓水流"),
            starAmbientPreset("sp_oceanWaves", "深海潮汐", "focus_oceanWaves", "绵长呼吸海浪"),
            starAmbientPreset("sp_campfire", "暖夜篝火", "focus_campfire", "温暖木柴噼啪"),
            starAmbientPreset("sp_silentNight", "寂静星夜", "focus_silentNight", "深夜空灵底噪"),
            starAmbientPreset("sp_cityNight", "城市微夜", "focus_cityNight", "远处轻柔街灯"),
            starAmbientPreset("sp_midnightTravel", "午夜漫游", "focus_midnightTravel", "沉浸低频氛围"),
            starAmbientPreset("sp_rainyDayChillhop", "雨日节拍", "focus_rainyDayChillhop", "微雨松弛律动"),
            starAmbientPreset("sp_nightNoir", "暗夜爵士", "focus_nightNoir", "复古夜幕氛围"),
            starAmbientPreset("sp_chromaticWaves", "极光声浪", "focus_chromaticWaves", "色彩泛音涟漪"),
            starAmbientPreset("sp_coolDown", "舒缓降噪", "focus_coolDown", "平静收敛心神"),
            starAmbientPreset("sp_pureRelaxation", "纯粹松弛", "focus_pureRelaxation", "温润冥想铺底"),
            starAmbientPreset("sp_redNoise", "深红噪音", "focus_redNoise", "厚实低频掩蔽"),
        )

        val BGM_PRESETS = CLASSIC_BGM_PRESETS + STAR_BGM_PRESETS

        fun findPreset(key: String): AudioPreset? = BGM_PRESETS.firstOrNull { it.key == key }

        fun availableStarBgmPresets(context: Context): List<AudioPreset> =
            STAR_BGM_PRESETS.filter { preset ->
                val p = preset.assetPath ?: return@filter false
                StarPauseAssetLocator.exists(context, p)
            }

        val RING_PRESETS = listOf(
            AudioPreset("mute", "静音", 0),
            AudioPreset("ring_complete", "清脆完成", R.raw.ring_complete),
            AudioPreset("ding", "轻响叮咚", R.raw.ring_ding),
            AudioPreset("kanoon", "优美卡农", R.raw.ring_kanoon),
            AudioPreset("music_box", "八音盒", R.raw.ring_music_box),
            AudioPreset("class_1", "下课电铃", R.raw.ring_class_1),
            AudioPreset("class_2", "报时钟声", R.raw.ring_class_2),
        )
    }
}
