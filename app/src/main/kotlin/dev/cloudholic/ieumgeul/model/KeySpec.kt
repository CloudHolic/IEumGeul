package dev.cloudholic.ieumgeul.model

import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement

/** Visual tier of a keycap in the flat 3-level hierarchy. */
enum class KeyRole {
    CHARACTER,
    FUNCTION,
}

/** Portrait non-QWERTY Hangul consonant grid variants. */
enum class PortraitHangulVariant {
    CHEONJIIN,
    GANADA,
    QWERTY_COMPACT,
}

/** Semantic behavior bound to a single key slot. */
sealed interface KeyAction {
    data class Consonant(val jamo: Char) : KeyAction
    data class VowelElementKey(val element: VowelElement) : KeyAction
    data class DirectVowel(val jamo: Char) : KeyAction

    data object HangulIeuVowel : KeyAction
    data object HangulCheonjiinCompound : KeyAction

    data object PunctuationFlick : KeyAction {
        fun symbolFor(direction: GestureDirection?): String? = when (direction) {
            null, GestureDirection.DOWN -> "."
            GestureDirection.LEFT -> ","
            GestureDirection.RIGHT -> "?"
            GestureDirection.UP -> "!"
            else -> null
        }
    }

    data object ReturnToBase : KeyAction
    data object Menu : KeyAction
    data object ModeSwitch : KeyAction
    data object Space : KeyAction
    data object Enter : KeyAction
    data object Backspace : KeyAction
}

/** Static visual and behavioral definition of one key slot. */
data class KeySpec(
    val label: String,
    val subLabel: String? = null,
    val role: KeyRole = KeyRole.CHARACTER,
    val action: KeyAction,
)

/** Grid definition pairing the upper character rows with the bottom utility bar. */
data class KeyboardLayout(
    val mainRows: List<List<KeySpec>>,
    val utilityRow: List<KeySpec>,
)

