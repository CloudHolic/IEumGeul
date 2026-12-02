package dev.cloudholic.ieumgeul.model

import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.hangul.VowelElement

internal val defaultUtilityRow: List<KeySpec> = listOf(
    KeySpec(label = "≡", icon = R.drawable.ic_key_menu, role = KeyRole.FUNCTION, action = KeyAction.Menu),
    KeySpec(label = "가", role = KeyRole.FUNCTION, action = KeyAction.ModeSwitch),
    KeySpec(label = "␣", icon = R.drawable.ic_key_space, role = KeyRole.FUNCTION, action = KeyAction.Space),
    KeySpec(label = "↵", icon = R.drawable.ic_key_enter, role = KeyRole.FUNCTION, action = KeyAction.Enter),
    KeySpec(label = "⌫", icon = R.drawable.ic_key_backspace, role = KeyRole.FUNCTION, action = KeyAction.Backspace),
)

/** Portrait non-QWERTY Hangul and vowel-only keyboard layouts. */
object HangulLayouts {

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
                KeySpec(
                    label = ".,?!",
                    subLabel = "0",
                    longPressAction = KeyAction.CommitText("0"),
                    action = KeyAction.PunctuationFlick,
                ),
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
                KeySpec(label = "↺", icon = R.drawable.ic_key_return_to_base, role = KeyRole.FUNCTION, action = KeyAction.ReturnToBase),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    val symbolBoard5x4: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                symbol("-"),
                symbol("_"),
                symbol(":"),
                symbol(";"),
                symbol("~"),
            ),
            listOf(
                symbol("("),
                symbol(")"),
                symbol("^"),
                symbol("*"),
                KeySpec(label = "↺", icon=R.drawable.ic_key_return_to_base, role = KeyRole.FUNCTION, action = KeyAction.ReturnToBase),
            ),
            listOf(
                symbol("'"),
                symbol("\""),
                symbol("&"),
                symbol("@"),
                symbol("#"),
            ),
            listOf(
                symbol("/"),
                symbol("."),
                symbol(","),
                symbol("?"),
                symbol("!"),
            ),
        ),
        utilityRow = emptyList(),
    )

    private val ganada5x3Ieu: KeyboardLayout = buildGanada5x3(cheonjiinVowelKey = false)
    private val ganada5x3Cheonjiin: KeyboardLayout = buildGanada5x3(cheonjiinVowelKey = true)
    private val qwertyCompact5x3Ieu: KeyboardLayout = buildQwertyCompact5x3(cheonjiinVowelKey = false)
    private val qwertyCompact5x3Cheonjiin: KeyboardLayout = buildQwertyCompact5x3(cheonjiinVowelKey = true)

    fun ganada5x3(cheonjiinVowelKey: Boolean = false): KeyboardLayout =
        if (cheonjiinVowelKey) ganada5x3Cheonjiin else ganada5x3Ieu

    fun qwertyCompact5x3(cheonjiinVowelKey: Boolean = false): KeyboardLayout =
        if (cheonjiinVowelKey) qwertyCompact5x3Cheonjiin else qwertyCompact5x3Ieu

    fun consonantLayout(
        variant: PortraitHangulVariant,
        cheonjiinVowelKey: Boolean = false,
        shiftState: ShiftState = ShiftState.OFF,
    ): KeyboardLayout = when (variant) {
        PortraitHangulVariant.CHEONJIIN -> cheonjiin6x3
        PortraitHangulVariant.GANADA -> ganada5x3(cheonjiinVowelKey)
        PortraitHangulVariant.QWERTY_COMPACT -> qwertyCompact5x3(cheonjiinVowelKey)
        PortraitHangulVariant.QWERTY -> QwertyHangulLayouts.hangul(shiftState, landscape = false)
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
        KeySpec(
            label = jamo.toString(),
            subLabel = subLabel,
            longPressAction = longPressActionFor(subLabel),
            action = KeyAction.Consonant(jamo),
        )

    private fun vowelElement(label: String, element: VowelElement): KeySpec =
        KeySpec(label = label, action = KeyAction.VowelElementKey(element))

    private fun directVowel(jamo: Char): KeySpec =
        KeySpec(label = jamo.toString(), action = KeyAction.DirectVowel(jamo))

    private fun compactVowelKey(cheonjiinVowelKey: Boolean, subLabel: String): KeySpec =
        if (cheonjiinVowelKey) {
            KeySpec(
                label = "ㅣ·ㅡ",
                subLabel = subLabel,
                longPressAction = longPressActionFor(subLabel),
                action = KeyAction.HangulCheonjiinCompound,
            )
        } else {
            KeySpec(
                label = "ㅣㅡ",
                subLabel = subLabel,
                longPressAction = longPressActionFor(subLabel),
                action = KeyAction.HangulIeuVowel,
            )
        }

    private fun longPressActionFor(subLabel: String): KeyAction? = when {
        subLabel.length == 1 && subLabel[0] in '0'..'9' -> KeyAction.CommitText(subLabel)
        subLabel == "~" -> KeyAction.OpenSymbolBoard
        subLabel == "^^" -> KeyAction.OpenMacroPanel(MacroPanelKind.HAPPY)
        subLabel == "ㅠㅠ" -> KeyAction.OpenMacroPanel(MacroPanelKind.SAD)
        subLabel == "♥" -> KeyAction.OpenMacroPanel(MacroPanelKind.HEART)
        subLabel == "사용자" -> KeyAction.OpenMacroPanel(MacroPanelKind.USER)
        else -> null
    }

    private fun symbol(text: String): KeySpec =
        KeySpec(label = text, action = KeyAction.CommitText(text))
}
