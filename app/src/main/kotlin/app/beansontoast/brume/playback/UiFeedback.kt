package app.beansontoast.brume.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf
import app.beansontoast.brume.core.sound.ZenChime
import java.util.concurrent.Executors

/**
 * Quiet tactile feedback combining a soft haptic micro-vibration and a velvety wooden/bell
 * micro-tone synthesised in `:core`. Respects the user's "Soft sounds & haptics" setting,
 * device silent/vibrate ringer mode, and never touches the system volume.
 */
class UiFeedback(
    context: Context,
    private val rate: Int = 48_000,
    private val enabled: () -> Boolean = { true },
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val vibrator: Vibrator? = (
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
        )?.takeIf { it.hasVibrator() }

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "brume-feedback").apply { isDaemon = true }
    }
    @Volatile private var tapWave: FloatArray? = null
    @Volatile private var confirmWave: FloatArray? = null
    @Volatile private var settleWave: FloatArray? = null

    private enum class Chime { TAP, CONFIRM, SETTLE }

    /** Gentle stone-tap haptic + soft micro-tone for cards, tiles and navigation. */
    fun tap() {
        if (!enabled()) return
        vibrateSoft(confirm = false)
        playChime(Chime.TAP)
    }

    /** Slightly warmer fifth micro-chime + gentle haptic for starting a session or confirming. */
    fun confirm() {
        if (!enabled()) return
        vibrateSoft(confirm = true)
        playChime(Chime.CONFIRM)
    }

    /** Warm descending fourth micro-chime + soft haptic for gently pausing an ambience. */
    fun settle() {
        if (!enabled()) return
        vibrateSoft(confirm = false)
        playChime(Chime.SETTLE)
    }

    private fun vibrateSoft(confirm: Boolean) {
        val v = vibrator ?: return
        runCatching {
            val effect = when {
                Build.VERSION.SDK_INT >= 29 -> VibrationEffect.createPredefined(
                    if (confirm) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK,
                )
                v.hasAmplitudeControl() -> VibrationEffect.createOneShot(if (confirm) 16 else 10, if (confirm) 48 else 32)
                else -> VibrationEffect.createOneShot(if (confirm) 14 else 9, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            v.vibrate(effect)
        }
    }

    private fun playChime(chime: Chime) {
        if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        executor.execute {
            val samples = when (chime) {
                Chime.TAP -> tapWave ?: ZenChime.renderTap(rate, gain = 0.11f).also { tapWave = it }
                Chime.CONFIRM -> confirmWave ?: ZenChime.renderConfirm(rate, gain = 0.14f).also { confirmWave = it }
                Chime.SETTLE -> settleWave ?: ZenChime.renderSettle(rate, gain = 0.12f).also { settleWave = it }
            }
            val sleepMs = when (chime) {
                Chime.TAP -> 95L
                Chime.CONFIRM -> 180L
                Chime.SETTLE -> 240L
            }
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(samples.size * 4)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED } ?: return@execute
            try {
                runCatching {
                    track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    track.play()
                    Thread.sleep(sleepMs)
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }
}

/** Current tactile feedback instance; null in preview/tests where no feedback is needed. */
val LocalFeedback = staticCompositionLocalOf<UiFeedback?> { null }
