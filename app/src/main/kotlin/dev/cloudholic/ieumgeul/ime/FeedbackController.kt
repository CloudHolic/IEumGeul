package dev.cloudholic.ieumgeul.ime

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import dev.cloudholic.ieumgeul.keyboard.KeyFeedbackListener
import dev.cloudholic.ieumgeul.model.FeedbackSettings
import dev.cloudholic.ieumgeul.model.KeySoundTheme
import dev.cloudholic.ieumgeul.model.KeyVibrationLevel

/** Haptic and sound feedback for key presses and flicks. */
class FeedbackController(context: Context) : KeyFeedbackListener {

    companion object {
        private const val RINGER_MODE_REFRESH_MS = 1000L
    }

    var settings = FeedbackSettings()

    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var toneGenerator: ToneGenerator? = null
    private var toneVolumePercent = -1
    private var ringerModeAllowsSound = false
    private var ringerModeCheckedAtMs = -RINGER_MODE_REFRESH_MS

    private data class ToneSpec(val toneType: Int, val durationMs: Int)

    override fun onKeyTouchStart() {
        if (settings.vibrationLevel != KeyVibrationLevel.NONE) {
            vibrator?.vibrate(
                VibrationEffect.createOneShot(
                    settings.vibrationLevel.durationMs,
                    VibrationEffect.DEFAULT_AMPLITUDE,
                ),
            )
        }

        if (settings.keyPressSound) {
            playTone(pressTone())
        }
    }

    override fun onFlickEngaged() {
        if (settings.keyFlickSound) {
            playTone(flickTone())
        }
    }

    fun release() {
        toneGenerator?.release()
        toneGenerator = null
    }

    private fun pressTone(): ToneSpec = when (settings.soundTheme) {
        KeySoundTheme.THEME_1 -> ToneSpec(ToneGenerator.TONE_PROP_BEEP, 50)
        KeySoundTheme.THEME_2 -> ToneSpec(ToneGenerator.TONE_PROP_ACK, 110)
        KeySoundTheme.THEME_3 -> ToneSpec(ToneGenerator.TONE_CDMA_KEYPAD_VOLUME_KEY_LITE, 130)
    }

    private fun flickTone(): ToneSpec = when (settings.soundTheme) {
        KeySoundTheme.THEME_1 -> ToneSpec(ToneGenerator.TONE_CDMA_PIP, 110)
        KeySoundTheme.THEME_2 -> ToneSpec(ToneGenerator.TONE_PROP_BEEP2, 280)
        KeySoundTheme.THEME_3 -> ToneSpec(ToneGenerator.TONE_SUP_CONFIRM, 250)
    }

    private fun playTone(spec: ToneSpec) {
        if (!soundAllowedByRingerMode()) return

        val volume = settings.soundVolumePercent.coerceIn(ToneGenerator.MIN_VOLUME, ToneGenerator.MAX_VOLUME)
        if (toneGenerator == null || toneVolumePercent != volume) {
            toneGenerator?.release()
            toneGenerator = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, volume)
            } catch (e: RuntimeException) {
                // Construction fails when audio resources are exhausted; run without sound.
                null
            }

            toneVolumePercent = volume
        }

        toneGenerator?.startTone(spec.toneType, spec.durationMs)
    }

    private fun soundAllowedByRingerMode(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - ringerModeCheckedAtMs >= RINGER_MODE_REFRESH_MS) {
            ringerModeCheckedAtMs = now
            ringerModeAllowsSound = audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL
        }

        return ringerModeAllowsSound
    }
}