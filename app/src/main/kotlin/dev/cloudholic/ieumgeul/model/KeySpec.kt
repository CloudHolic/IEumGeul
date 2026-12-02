package dev.cloudholic.ieumgeul.model

import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement

/** Visual tier of a keycap in the flat 3-level hierarchy. */
enum class KeyRole {
    CHARACTER,
    FUNCTION,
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

    data class CommitText(val text: String) : KeyAction

    /** 3x3 9-way flick key in row-major order (↖ ↑ ↗ / ← tap → / ↙ ↓ ↘). */
    data class NineWayFlick(val cells: List<String>) : KeyAction {
        init {
            require(cells.size == 9) { "NineWayFlick requires 9 cells" }
        }

        fun symbolFor(direction: GestureDirection?): String = when (direction) {
            GestureDirection.UP_LEFT -> cells[0]
            GestureDirection.UP -> cells[1]
            GestureDirection.UP_RIGHT -> cells[2]
            GestureDirection.LEFT -> cells[3]
            null -> cells[4]
            GestureDirection.RIGHT -> cells[5]
            GestureDirection.DOWN_LEFT -> cells[6]
            GestureDirection.DOWN -> cells[7]
            GestureDirection.DOWN_RIGHT -> cells[8]
        }
    }

    /** Outer punctuation key on `ABC 5x3` whose ↑ flick toggles English case. */
    data class CaseTogglePunctuation(val symbol: String) : KeyAction

    /** Symbol key mapping ← = [left], tap = [center], → = [right], and optional ↓ = [down].  */
    data class SymbolTriplet(
        val left: String,
        val center: String,
        val right: String,
        val down: String? = null,
    ) : KeyAction {
        fun symbolFor(direction: GestureDirection?): String? = when (direction) {
            null -> center
            GestureDirection.LEFT -> left
            GestureDirection.RIGHT -> right
            GestureDirection.DOWN -> down
            else -> null
        }
    }

    data class QwertyHangulConsonant(
        val normal: Char,
        val shifted: Char,
        val subSymbol: String,
    ) : KeyAction

    data class QwertyHangulVowel(
        val normal: Char,
        val shifted: Char,
        val subSymbol: String,
    ) : KeyAction

    data class QwertyEnglishKey(
        val primary: Char,
        val upFlick: Char,
        val subSymbol: String,
    ) : KeyAction

    data class QwertyShift(val state: ShiftState) : KeyAction

    data class QwertyModeSwitch(val targetMode: KeyboardMode) : KeyAction

    data object OpenSymbolBoard : KeyAction

    data class OpenMacroPanel(val kind: MacroPanelKind) : KeyAction
    data class EditMacroSlot(val kind: MacroPanelKind, val index: Int) : KeyAction

    data object OpenSettings : KeyAction
    data object SwitchVoiceInput : KeyAction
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
    val topRightLabel: String? = null,
    val icon: Int? = null,
    val subIcon: Int? = null,
    val role: KeyRole = KeyRole.CHARACTER,
    val weight: Float = 1f,
    val action: KeyAction,
    val longPressAction: KeyAction? = null,
)

/** Grid definition pairing the upper character rows with the bottom utility bar. */
data class KeyboardLayout(
    val mainRows: List<List<KeySpec>>,
    val utilityRow: List<KeySpec>,
    val minRowWeight: Float = 0f,
)

