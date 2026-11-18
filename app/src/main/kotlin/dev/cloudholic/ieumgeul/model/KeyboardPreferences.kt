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

/** Flick distance thresholds in dp. */
enum class FlickSensitivity(val thresholdDp: Float) {
    VERY_SLOW(17.5f),
    SLOW(15.5f),
    SLIGHTLY_SLOW(13f),
    NORMAL(10.5f),
    SLIGHTLY_FAST(7.5f),
    FAST(5f),
    VERY_FAST(3f),
}

/** Portrait keyboard width scale. */
enum class KeyboardScale(val ratio: Float) {
    NORMAL(1.0f),
    SLIGHTLY_SMALL(0.88f),
    SMALL(0.76f),
}

/** Portrait horizontal offset in quarter steps of the freed margin. */
enum class KeyboardOffset(val units: Int) {
    FAR_LEFT(-4),
    MOSTLY_LEFT(-3),
    LEFT(-2),
    SLIGHTLY_LEFT(-1),
    CENTER(0),
    SLIGHTLY_RIGHT(1),
    RIGHT(2),
    MOSTLY_RIGHT(3),
    FAR_RIGHT(4),
}

/** Bottom utility row ordering of the 4 non-menu keys. */
enum class UtilityRowOrder {
    MODE_SPACE_ENTER_DELETE,
    DELETE_SPACE_ENTER_MODE,
    MODE_SPACE_DELETE_ENTER,
    ENTER_SPACE_MODE_DELETE,
    ;

    /** Reorders the 5-key utility row. */
    fun reorder(base: List<KeySpec>): List<KeySpec> {
        if (base.size != 5 || base.first().action != KeyAction.Menu) return base

        val byAction = base.drop(1).associateBy { it.action }
        val order = when(this) {
            MODE_SPACE_ENTER_DELETE ->
                listOf(KeyAction.ModeSwitch, KeyAction.Space, KeyAction.Enter, KeyAction.Backspace)
            DELETE_SPACE_ENTER_MODE ->
                listOf(KeyAction.Backspace, KeyAction.Space, KeyAction.Enter,  KeyAction.ModeSwitch)
            MODE_SPACE_DELETE_ENTER ->
                listOf(KeyAction.ModeSwitch, KeyAction.Space, KeyAction.Backspace, KeyAction.Enter)
            ENTER_SPACE_MODE_DELETE ->
                listOf(KeyAction.Enter, KeyAction.Space, KeyAction.ModeSwitch, KeyAction.Backspace)
        }

        return listOf(base.first()) + order.mapNotNull(byAction::get)
    }
}

/** Key feedback settings. */
data class FeedbackSettings(
    val vibrationLevel: KeyVibrationLevel = KeyVibrationLevel.NORMAL,
    val keyPressSound: Boolean = true,
    val keyFlickSound: Boolean = true,
    val soundVolumePercent: Int = 50,
    val soundTheme: KeySoundTheme = KeySoundTheme.THEME_1,
)
