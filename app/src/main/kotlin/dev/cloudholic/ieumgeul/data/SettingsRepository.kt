package dev.cloudholic.ieumgeul.data

import android.content.Context
import android.content.SharedPreferences
import dev.cloudholic.ieumgeul.model.FeedbackSettings
import dev.cloudholic.ieumgeul.model.FlickSensitivity
import dev.cloudholic.ieumgeul.model.KeySoundTheme
import dev.cloudholic.ieumgeul.model.KeyVibrationLevel
import dev.cloudholic.ieumgeul.model.KeyboardOffset
import dev.cloudholic.ieumgeul.model.KeyboardScale
import dev.cloudholic.ieumgeul.model.PortraitEnglishVariant
import dev.cloudholic.ieumgeul.model.PortraitHangulVariant
import dev.cloudholic.ieumgeul.model.PortraitNumberVariant
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.model.ThemePreset
import dev.cloudholic.ieumgeul.model.UtilityRowOrder

/** All user-adjustable settings. */
data class AppSettings(
    val themePreset: ThemePreset = ThemePreset.SYSTEM_DYNAMIC,
    val jongseongFlickEnabled: Boolean = true,
    val cheonjiinVowelKey: Boolean = false,
    val diagonalFlickEnabled: Boolean = false,
    val qwertyFlickEnabled: Boolean = true,
    val autoRestoreHangul: Boolean = true,
    val previewMode: PreviewMode = PreviewMode.PREVIEW_AND_GUIDE,
    val flickSensitivity: FlickSensitivity = FlickSensitivity.NORMAL,
    val hangulVariant: PortraitHangulVariant = PortraitHangulVariant.CHEONJIIN,
    val englishVariant: PortraitEnglishVariant = PortraitEnglishVariant.ABC,
    val numberVariant: PortraitNumberVariant = PortraitNumberVariant.NUMBER_123,
    val keyboardScale: KeyboardScale = KeyboardScale.NORMAL,
    val keyboardOffset: KeyboardOffset = KeyboardOffset.CENTER,
    val utilityRowOrder: UtilityRowOrder = UtilityRowOrder.MODE_SPACE_ENTER_DELETE,
    val feedback: FeedbackSettings = FeedbackSettings(),
)

/** Reads user settings from SharedPreferences. */
internal class SettingsRepository(context: Context) {

    private companion object {
        const val PREFS_NAME = "ieumgeul_settings"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun snapshot(): AppSettings = AppSettings(
        themePreset = enum("theme", ThemePreset.SYSTEM_DYNAMIC),
        jongseongFlickEnabled = prefs.getBoolean("jongseong_flick", true),
        cheonjiinVowelKey = prefs.getBoolean("cheonjiin_vowel_key", false),
        diagonalFlickEnabled = prefs.getBoolean("diagonal_flick", false),
        qwertyFlickEnabled = prefs.getBoolean("qwerty_flick", true),
        autoRestoreHangul = prefs.getBoolean("auto_restore", true),
        previewMode = enum("preview_mode", PreviewMode.PREVIEW_AND_GUIDE),
        flickSensitivity = enum("flick_sensitivity", FlickSensitivity.NORMAL),
        hangulVariant = enum("hangul_variant", PortraitHangulVariant.CHEONJIIN),
        englishVariant = enum("english_variant", PortraitEnglishVariant.ABC),
        numberVariant = enum("number_variant", PortraitNumberVariant.NUMBER_123),
        keyboardScale = enum("keyboard_scale", KeyboardScale.NORMAL),
        keyboardOffset = enum("keyboard_offset", KeyboardOffset.CENTER),
        utilityRowOrder = enum("utility_row_order", UtilityRowOrder.MODE_SPACE_ENTER_DELETE),
        feedback = FeedbackSettings(
            vibrationLevel = enum("vibration_level", KeyVibrationLevel.NORMAL),
            keyPressSound = prefs.getBoolean("key_press_sound", true),
            keyFlickSound = prefs.getBoolean("key_flick_sound", true),
            soundVolumePercent = prefs.getInt("sound_volume", 50),
            soundTheme = enum("sound_theme", KeySoundTheme.THEME_1),
        ),
    )

    private inline fun <reified E: Enum<E>> enum(key: String, default: E): E {
        val stored = prefs.getString(key, null) ?: return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default
    }
}