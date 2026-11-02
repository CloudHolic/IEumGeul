package dev.cloudholic.ieumgeul.model

/** Portrait non-QWERTY Hangul consonant grid variants. */
enum class PortraitHangulVariant {
    CHEONJIIN,
    GANADA,
    QWERTY_COMPACT,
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
