package dev.cloudholic.ieumgeul.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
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
        const val KEY_THEME = "theme"
        const val KEY_JONGSEONG_FLICK = "jongseong_flick"
        const val KEY_CHEONJIIN_VOWEL_KEY = "cheonjiin_vowel_key"
        const val KEY_DIAGONAL_FLICK = "diagonal_flick"
        const val KEY_QWERTY_FLICK = "qwerty_flick"
        const val KEY_AUTO_RESTORE = "auto_restore"
        const val KEY_PREVIEW_MODE = "preview_mode"
        const val KEY_FLICK_SENSITIVITY = "flick_sensitivity"
        const val KEY_HANGUL_VARIANT = "hangul_variant"
        const val KEY_ENGLISH_VARIANT = "english_variant"
        const val KEY_NUMBER_VARIANT = "number_variant"
        const val KEY_KEYBOARD_SCALE = "keyboard_scale"
        const val KEY_KEYBOARD_OFFSET = "keyboard_offset"
        const val KEY_UTILITY_ROW_ORDER = "utility_row_order"
        const val KEY_VIBRATION_LEVEL = "vibration_level"
        const val KEY_PRESS_SOUND = "key_press_sound"
        const val KEY_FLICK_SOUND = "key_flick_sound"
        const val KEY_SOUND_VOLUME = "sound_volume"
        const val KEY_SOUND_THEME = "sound_theme"
    }

    private val prefs: SharedPreferences =
        context.createDeviceProtectedStorageContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun snapshot(): AppSettings = AppSettings(
        themePreset = enum(KEY_THEME, ThemePreset.SYSTEM_DYNAMIC),
        jongseongFlickEnabled = prefs.getBoolean(KEY_JONGSEONG_FLICK, true),
        cheonjiinVowelKey = prefs.getBoolean(KEY_CHEONJIIN_VOWEL_KEY, false),
        diagonalFlickEnabled = prefs.getBoolean(KEY_DIAGONAL_FLICK, false),
        qwertyFlickEnabled = prefs.getBoolean(KEY_QWERTY_FLICK, true),
        autoRestoreHangul = prefs.getBoolean(KEY_AUTO_RESTORE, true),
        previewMode = enum(KEY_PREVIEW_MODE, PreviewMode.PREVIEW_AND_GUIDE),
        flickSensitivity = enum(KEY_FLICK_SENSITIVITY, FlickSensitivity.NORMAL),
        hangulVariant = enum(KEY_HANGUL_VARIANT, PortraitHangulVariant.CHEONJIIN),
        englishVariant = enum(KEY_ENGLISH_VARIANT, PortraitEnglishVariant.ABC),
        numberVariant = enum(KEY_NUMBER_VARIANT, PortraitNumberVariant.NUMBER_123),
        keyboardScale = enum(KEY_KEYBOARD_SCALE, KeyboardScale.NORMAL),
        keyboardOffset = enum(KEY_KEYBOARD_OFFSET, KeyboardOffset.CENTER),
        utilityRowOrder = enum(KEY_UTILITY_ROW_ORDER, UtilityRowOrder.MODE_SPACE_ENTER_DELETE),
        feedback = FeedbackSettings(
            vibrationLevel = enum(KEY_VIBRATION_LEVEL, KeyVibrationLevel.NORMAL),
            keyPressSound = prefs.getBoolean(KEY_PRESS_SOUND, true),
            keyFlickSound = prefs.getBoolean(KEY_FLICK_SOUND, true),
            soundVolumePercent = prefs.getInt(KEY_SOUND_VOLUME, 50),
            soundTheme = enum(KEY_SOUND_THEME, KeySoundTheme.THEME_1),
        ),
    )

    /** Notifies [listener] on the main thread of every changed setting; callers must keep a strong reference to it. */
    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)


    /** Persists the full snapshot. */
    fun save(settings: AppSettings) {
        prefs.edit {
            putString(KEY_THEME, settings.themePreset.name)
                .putBoolean(KEY_JONGSEONG_FLICK, settings.jongseongFlickEnabled)
                .putBoolean(KEY_CHEONJIIN_VOWEL_KEY, settings.cheonjiinVowelKey)
                .putBoolean(KEY_DIAGONAL_FLICK, settings.diagonalFlickEnabled)
                .putBoolean(KEY_QWERTY_FLICK, settings.qwertyFlickEnabled)
                .putBoolean(KEY_AUTO_RESTORE, settings.autoRestoreHangul)
                .putString(KEY_PREVIEW_MODE, settings.previewMode.name)
                .putString(KEY_FLICK_SENSITIVITY, settings.flickSensitivity.name)
                .putString(KEY_HANGUL_VARIANT, settings.hangulVariant.name)
                .putString(KEY_ENGLISH_VARIANT, settings.englishVariant.name)
                .putString(KEY_NUMBER_VARIANT, settings.numberVariant.name)
                .putString(KEY_KEYBOARD_SCALE, settings.keyboardScale.name)
                .putString(KEY_KEYBOARD_OFFSET, settings.keyboardOffset.name)
                .putString(KEY_UTILITY_ROW_ORDER, settings.utilityRowOrder.name)
                .putString(KEY_VIBRATION_LEVEL, settings.feedback.vibrationLevel.name)
                .putBoolean(KEY_PRESS_SOUND, settings.feedback.keyPressSound)
                .putBoolean(KEY_FLICK_SOUND, settings.feedback.keyFlickSound)
                .putInt(KEY_SOUND_VOLUME, settings.feedback.soundVolumePercent)
                .putString(KEY_SOUND_THEME, settings.feedback.soundTheme.name)
        }
    }

    private inline fun <reified E: Enum<E>> enum(key: String, default: E): E {
        val stored = prefs.getString(key, null) ?: return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default
    }
}