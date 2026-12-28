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

data class AudioPreset(
    val key: String,
    val label: String,
    val resId: Int,
)

/**
 * 离线音频管理器：白噪音循环播放 + 完成提示音/试听 + 震动反馈。
 * 所有 MediaPlayer 操作均用 runCatching 保护，确保模拟器/缺失解码器下零崩溃。
 */
class GlazeAudioManager(private val context: Context) {

    private var bgmPlayer: MediaPlayer? = null
    private var ringPlayer: MediaPlayer? = null
    private var currentBgmKey: String = "none"
    private var currentVolume: Float = 0.6f

    fun startBgm(key: String, customUri: String, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        if (key == "none") {
            stopBgm()
            return
        }
        val effectiveKey = "$key|$customUri"
        if (bgmPlayer != null && currentBgmKey == effectiveKey) {
            setBgmVolume(currentVolume)
            runCatching { if (bgmPlayer?.isPlaying == false) bgmPlayer?.start() }.getOrNull()
            return
        }
        stopBgm()
        currentBgmKey = effectiveKey
        runCatching {
            val player = createPlayer(
                resId = BGM_PRESETS.firstOrNull { it.key == key }?.resId,
                uriStr = if (key == "custom") customUri else "",
                looping = true,
            ) ?: return
            player.setVolume(currentVolume, currentVolume)
            player.start()
            bgmPlayer = player
        }.getOrNull()
    }

    fun pauseBgm() {
        runCatching {
            if (bgmPlayer?.isPlaying == true) bgmPlayer?.pause()
        }.getOrNull()
    }

    fun resumeBgm() {
        runCatching {
            if (bgmPlayer != null && bgmPlayer?.isPlaying == false) bgmPlayer?.start()
        }.getOrNull()
    }

    fun stopBgm() {
        currentBgmKey = "none"
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }.getOrNull()
        bgmPlayer = null
    }

    fun setBgmVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        runCatching { bgmPlayer?.setVolume(currentVolume, currentVolume) }.getOrNull()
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
                runCatching { mp.release() }.getOrNull()
                if (ringPlayer === mp) ringPlayer = null
            }
            player.start()
            ringPlayer = player
        }.getOrNull()
    }

    fun stopRing() {
        runCatching {
            ringPlayer?.stop()
            ringPlayer?.release()
        }.getOrNull()
        ringPlayer = null
    }

    private fun createPlayer(resId: Int?, uriStr: String, looping: Boolean): MediaPlayer? {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val player = when {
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
            else -> return null
        }
        return player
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
        }.getOrNull()
    }

    companion object {
        val BGM_PRESETS = listOf(
            AudioPreset("none", "无声", 0),
            AudioPreset("bonfire", "河边篝火", R.raw.bgm_bonfire),
            AudioPreset("wind_leaf", "秋风落叶", R.raw.bgm_wind_leaf),
            AudioPreset("muyu", "静心木鱼", R.raw.bgm_muyu),
            AudioPreset("piano", "轻柔钢琴", R.raw.bgm_piano),
            AudioPreset("ticking", "时钟滴答", R.raw.bgm_ticking),
            AudioPreset("ticking_soft", "柔和秒针", R.raw.bgm_ticking_soft),
        )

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
