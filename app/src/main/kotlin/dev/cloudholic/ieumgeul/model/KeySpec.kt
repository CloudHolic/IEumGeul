package dev.cloudholic.ieumgeul.model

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
    data object PunctuationFlick : KeyAction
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

/** Built-in keyboard layout definitions. */
object KeyboardLayouts {

    val cheonjiin6x3: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                consonant('ㄱ', "^^"),
                consonant('ㄴ', "1"),
                consonant('ㄷ', "2"),
                consonant('ㄹ', "3"),
                consonant('ㅁ', "사용자"),
                vowelElement("ㅣ", VowelElement.I),
            ),
            listOf(
                consonant('ㅂ', "ㅠㅠ"),
                consonant('ㅅ', "4"),
                consonant('ㅇ', "5"),
                consonant('ㅈ', "6"),
                consonant('ㅊ', "~"),
                vowelElement("·", VowelElement.DOT),
            ),
            listOf(
                consonant('ㅋ', "♥"),
                consonant('ㅌ', "7"),
                consonant('ㅍ', "8"),
                consonant('ㅎ', "9"),
                KeySpec(label = ".,?!", subLabel = "0", action = KeyAction.PunctuationFlick),
                vowelElement("ㅡ", VowelElement.EU),
            ),
        ),
        utilityRow = listOf(
            KeySpec(label = "≡", role = KeyRole.FUNCTION, action = KeyAction.Menu),
            KeySpec(label = "가", role = KeyRole.FUNCTION, action = KeyAction.ModeSwitch),
            KeySpec(label = "␣", role = KeyRole.FUNCTION, action = KeyAction.Space),
            KeySpec(label = "↵", role = KeyRole.FUNCTION, action = KeyAction.Enter),
            KeySpec(label = "⌫", role = KeyRole.FUNCTION, action = KeyAction.Backspace),
        ),
    )

    private fun consonant(jamo: Char, subLabel: String): KeySpec =
        KeySpec(label = jamo.toString(), subLabel = subLabel, action = KeyAction.Consonant(jamo))

    private fun vowelElement(label: String, element: VowelElement): KeySpec =
        KeySpec(label = label, action = KeyAction.VowelElementKey(element))
}
