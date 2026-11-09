package dev.cloudholic.ieumgeul.model

import dev.cloudholic.ieumgeul.hangul.GestureDirection

/** Active input mode of the soft keyboard. */
enum class KeyboardMode(val modeTokenIndex: Int) {
    HANGUL(2),
    HANGUL_VOWEL(2),
    SYMBOL_BOARD(2),
    MACRO_PANEL(2),
    ENGLISH_LOWER(1),
    ENGLISH_UPPER(1),
    NUMBER(0),
    SYMBOL_1(3),
    SYMBOL_2(3),
    ;

    val isHangul: Boolean
        get() = this == HANGUL || this == HANGUL_VOWEL || this == SYMBOL_BOARD || this == MACRO_PANEL

    val slideBarOptions: List<String>
        get() = if (this == ENGLISH_LOWER || this == ENGLISH_UPPER) {
            listOf("www.", ".com", ".co.kr", ".net")
        } else {
            listOf(".", ",", "?", "!")
        }

    fun nextOnTap(): KeyboardMode = when (this) {
        HANGUL, HANGUL_VOWEL, SYMBOL_BOARD, MACRO_PANEL -> ENGLISH_LOWER
        ENGLISH_LOWER, ENGLISH_UPPER -> NUMBER
        NUMBER -> SYMBOL_1
        SYMBOL_1, SYMBOL_2 -> HANGUL
    }

    fun nextOnFlick(direction: GestureDirection): KeyboardMode? = when (direction) {
        GestureDirection.RIGHT -> if (this == HANGUL) HANGUL_VOWEL else HANGUL
        GestureDirection.LEFT -> when (this) {
            ENGLISH_LOWER -> ENGLISH_UPPER
            ENGLISH_UPPER -> ENGLISH_LOWER
            else -> ENGLISH_LOWER
        }
        GestureDirection.UP -> NUMBER
        GestureDirection.DOWN -> when (this) {
            SYMBOL_1 -> SYMBOL_2
            SYMBOL_2 -> SYMBOL_1
            else -> SYMBOL_1
        }
        else -> null
    }

    fun toggleEnglishCase(): KeyboardMode = when (this) {
        ENGLISH_LOWER -> ENGLISH_UPPER
        ENGLISH_UPPER -> ENGLISH_LOWER
        else -> this
    }
}

/** Portrait Hangul layout variants. */
enum class PortraitHangulVariant {
    CHEONJIIN,
    GANADA,
    QWERTY_COMPACT,
    QWERTY,
}

/** Portrait English layout variants. */
enum class PortraitEnglishVariant {
    ABC,
    QWERTY,
}

/** Portrait numeric layout variants. */
enum class PortraitNumberVariant {
    NUMBER_123,
    QWERTY,
}

/** Shift state shared by Hangul and English QWERTY keyboards. */
enum class ShiftState {
    OFF,
    ONE_SHOT,
    CAPS_LOCK,
    ;

    val isShifted: Boolean
        get() = this != OFF
}

/** Selectable keyboard color themes. */
enum class ThemePreset {
    SYSTEM_DYNAMIC,
    LIGHT,
    DARK,
    PURPLE,
}

/** User preference modes controlling key press visual feedback. */
enum class PreviewMode {
    NONE,
    PREVIEW_ONLY,
    PREVIEW_AND_GUIDE,
}

/** Key press vibration strength. */
enum class KeyVibrationLevel(val durationMs: Long) {
    NONE(0),
    SHORT(20),
    NORMAL(40),
    LONG(80),
}

/** Key click sound theme. */
enum class KeySoundTheme {
    THEME_1,
    THEME_2,
    THEME_3,
}

/** Key feedback settings. */
data class FeedbackSettings(
    val vibrationLevel: KeyVibrationLevel = KeyVibrationLevel.NORMAL,
    val keyPressSound: Boolean = true,
    val keyFlickSound: Boolean = true,
    val soundVolumePercent: Int = 50,
    val soundTheme: KeySoundTheme = KeySoundTheme.THEME_1,
)