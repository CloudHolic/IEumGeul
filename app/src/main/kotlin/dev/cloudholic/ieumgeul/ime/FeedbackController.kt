package dev.cloudholic.ieumgeul.ime

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import dev.cloudholic.ieumgeul.keyboard.KeyFeedbackListener
import dev.cloudholic.ieumgeul.model.FeedbackSettings
import dev.cloudholic.ieumgeul.model.KeySoundTheme
import dev.cloudholic.ieumgeul.model.KeyVibrationLevel

/** Haptic and system sound-effect feedback for key presses and flicks. */
class FeedbackController(context: Context) : KeyFeedbackListener {

    companion object {
        private const val RINGER_MODE_REFRESH_MS = 1000L
    }

    var settings = FeedbackSettings()

    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var ringerModeAllowsSound = false
    private var ringerModeCheckedAtMs = -RINGER_MODE_REFRESH_MS

    override fun onKeyTouchStart() {
        if (settings.vibrationLevel != KeyVibrationLevel.NONE && vibrator?.hasVibrator() == true) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    settings.vibrationLevel.durationMs,
                    VibrationEffect.DEFAULT_AMPLITUDE,
                ),
            )
        }

        if (settings.keyPressSound) {
            playEffect(pressEffect())
        }
    }

    override fun onFlickEngaged() {
        if (settings.keyFlickSound) {
            playEffect(flickEffect())
        }
    }

    private fun pressEffect(): Int = when (settings.soundTheme) {
        KeySoundTheme.THEME_1 -> AudioManager.FX_KEYPRESS_STANDARD
        KeySoundTheme.THEME_2 -> AudioManager.FX_KEY_CLICK
        KeySoundTheme.THEME_3 -> AudioManager.FX_KEYPRESS_RETURN
    }

    private fun flickEffect(): Int = when (settings.soundTheme) {
        KeySoundTheme.THEME_1 -> AudioManager.FX_KEYPRESS_SPACEBAR
        KeySoundTheme.THEME_2 -> AudioManager.FX_KEYPRESS_STANDARD
        KeySoundTheme.THEME_3 -> AudioManager.FX_KEYPRESS_DELETE
    }

    private fun playEffect(effectType: Int) {
        if (!soundAllowedByRingerMode()) return

        val percent = settings.soundVolumePercent.coerceIn(0, 100)
        if (percent == 0) return

        // Map UI percentage onto a perceptual gain curve; 5% stays audible and 50% sits near -11dB.
        val normalized = percent / 100f
        val volume = 0.05f + 0.95f * normalized * normalized
        audioManager?.playSoundEffect(effectType, volume)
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