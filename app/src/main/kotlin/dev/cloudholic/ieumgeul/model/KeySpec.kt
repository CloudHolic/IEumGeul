package dev.cloudholic.ieumgeul.model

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
    data object PunctuationFlick : KeyAction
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

/** Built-in keyboard layout definitions. */
object KeyboardLayouts {

    private val defaultUtilityRow: List<KeySpec> = listOf(
        KeySpec(label = "≡", role = KeyRole.FUNCTION, action = KeyAction.Menu),
        KeySpec(label = "가", role = KeyRole.FUNCTION, action = KeyAction.ModeSwitch),
        KeySpec(label = "␣", role = KeyRole.FUNCTION, action = KeyAction.Space),
        KeySpec(label = "↵", role = KeyRole.FUNCTION, action = KeyAction.Enter),
        KeySpec(label = "⌫", role = KeyRole.FUNCTION, action = KeyAction.Backspace),
    )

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
        utilityRow = defaultUtilityRow,
    )

    val hangulVowelOnly5x3: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                directVowel('ㅏ'),
                directVowel('ㅑ'),
                directVowel('ㅐ'),
                directVowel('ㅒ'),
                directVowel('ㅣ'),
            ),
            listOf(
                directVowel('ㅓ'),
                directVowel('ㅕ'),
                directVowel('ㅔ'),
                directVowel('ㅖ'),
                directVowel('ㅡ'),
            ),
            listOf(
                directVowel('ㅗ'),
                directVowel('ㅛ'),
                directVowel('ㅜ'),
                directVowel('ㅠ'),
                KeySpec(label = "↺", role = KeyRole.FUNCTION, action = KeyAction.ReturnToBase),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    private val ganada5x3Ieu: KeyboardLayout = buildGanada5x3(cheonjiinVowelKey = false)
    private val ganada5x3Cheonjiin: KeyboardLayout = buildGanada5x3(cheonjiinVowelKey = true)
    private val qwertyCompact5x3Ieu: KeyboardLayout = buildQwertyCompact5x3(cheonjiinVowelKey = false)
    private val qwertyCompact5x3Cheonjiin: KeyboardLayout = buildQwertyCompact5x3(cheonjiinVowelKey = true)

    fun ganada5x3(cheonjiinVowelKey: Boolean = false): KeyboardLayout =
        if (cheonjiinVowelKey) ganada5x3Cheonjiin else ganada5x3Ieu

    fun qwertyCompact5x3(cheonjiinVowelKey: Boolean = false): KeyboardLayout =
        if (cheonjiinVowelKey) qwertyCompact5x3Cheonjiin else qwertyCompact5x3Ieu

    fun hangulConsonantLayout(
        variant: PortraitHangulVariant,
        cheonjiinVowelKey: Boolean = false,
    ): KeyboardLayout = when (variant) {
        PortraitHangulVariant.CHEONJIIN -> cheonjiin6x3
        PortraitHangulVariant.GANADA -> ganada5x3(cheonjiinVowelKey)
        PortraitHangulVariant.QWERTY_COMPACT -> qwertyCompact5x3(cheonjiinVowelKey)
    }

    private fun buildGanada5x3(cheonjiinVowelKey: Boolean): KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                consonant('ㄱ', "^^"),
                consonant('ㄴ', "1"),
                consonant('ㄷ', "2"),
                consonant('ㄹ', "3"),
                consonant('ㅁ', "사용자"),
            ),
            listOf(
                consonant('ㅂ', "ㅠㅠ"),
                consonant('ㅅ', "4"),
                compactVowelKey(cheonjiinVowelKey, subLabel = "5"),
                consonant('ㅇ', "6"),
                consonant('ㅈ', "~"),
            ),
            listOf(
                consonant('ㅊ', "♥"),
                consonant('ㅋ', "7"),
                consonant('ㅌ', "8"),
                consonant('ㅍ', "9"),
                consonant('ㅎ', "0"),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    private fun buildQwertyCompact5x3(cheonjiinVowelKey: Boolean): KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                consonant('ㅂ', "^^"),
                consonant('ㅈ', "1"),
                consonant('ㄷ', "2"),
                consonant('ㄱ', "3"),
                consonant('ㅅ', "사용자"),
            ),
            listOf(
                consonant('ㅁ', "ㅠㅠ"),
                consonant('ㄴ', "4"),
                consonant('ㅇ', "5"),
                consonant('ㄹ', "6"),
                consonant('ㅎ', "~"),
            ),
            listOf(
                consonant('ㅋ', "♥"),
                consonant('ㅌ', "7"),
                consonant('ㅊ', "8"),
                consonant('ㅍ', "9"),
                compactVowelKey(cheonjiinVowelKey, subLabel = "0"),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    private fun consonant(jamo: Char, subLabel: String): KeySpec =
        KeySpec(label = jamo.toString(), subLabel = subLabel, action = KeyAction.Consonant(jamo))

    private fun vowelElement(label: String, element: VowelElement): KeySpec =
        KeySpec(label = label, action = KeyAction.VowelElementKey(element))

    private fun directVowel(jamo: Char): KeySpec =
        KeySpec(label = jamo.toString(), action = KeyAction.DirectVowel(jamo))

    private fun compactVowelKey(cheonjiinVowelKey: Boolean, subLabel: String): KeySpec =
        if (cheonjiinVowelKey) {
            KeySpec(label = "ㅣ·ㅡ", subLabel = subLabel, action = KeyAction.HangulCheonjiinCompound)
        } else {
            KeySpec(label = "ㅣㅡ", subLabel = subLabel, action = KeyAction.HangulIeuVowel)
        }
}
