package dev.cloudholic.ieumgeul.model

internal const val QWERTY_ROW_WEIGHT = 10f

private const val SIDE_MODIFIER_WEIGHT = 1.5f
private const val SETTINGS_SUB_LABEL = "⚙\uFE0E"
private const val VOICE_SUB_LABEL = "\uD83C\uDFA4"

internal fun buildQwertyUtilityRow(
    firstLabel: String,
    firstTarget: KeyboardMode,
    secondLabel: String,
    secondTarget: KeyboardMode,
): List<KeySpec> = listOf(
    KeySpec(
        label = firstLabel,
        subLabel = SETTINGS_SUB_LABEL,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        action = KeyAction.QwertyModeSwitch(firstTarget),
    ),
    KeySpec(
        label = secondLabel,
        subLabel = VOICE_SUB_LABEL,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        action = KeyAction.QwertyModeSwitch(secondTarget),
    ),
    KeySpec(
        label = ".",
        role = KeyRole.FUNCTION,
        weight = 1f,
        action = KeyAction.CommitText("."),
    ),
    KeySpec(
        label = "␣",
        role = KeyRole.FUNCTION,
        weight = 3.4f,
        action = KeyAction.Space,
    ),
    KeySpec(
        label = ",",
        role = KeyRole.FUNCTION,
        weight = 1f,
        action = KeyAction.CommitText(","),
    ),
    KeySpec(
        label = "↵",
        role = KeyRole.FUNCTION,
        weight = 2f,
        action = KeyAction.Enter,
    ),
)

internal fun shiftKey(state: ShiftState): KeySpec = KeySpec(
    label = "⇧",
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.QwertyShift(state),
)

internal fun backspaceKey(): KeySpec = KeySpec(
    label = "⌫",
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.Backspace,
)

/** Portrait and landscape QWERTY layouts for English and numeric modes. */
object QwertyAlphaLayouts {

    private const val NUMBER_ROW3_CHAR_WEIGHT = 1.4f

    private val portraitEnglishUtility = buildQwertyUtilityRow(
        firstLabel = "1",
        firstTarget = KeyboardMode.NUMBER,
        secondLabel = "가",
        secondTarget = KeyboardMode.HANGUL,
    )
    private val landscapeEnglishUtility = buildQwertyUtilityRow(
        firstLabel = "123",
        firstTarget = KeyboardMode.NUMBER,
        secondLabel = "한글",
        secondTarget = KeyboardMode.HANGUL,
    )
    private val portraitNumberUtility = buildQwertyUtilityRow(
        firstLabel = "A",
        firstTarget = KeyboardMode.ENGLISH_LOWER,
        secondLabel = "가",
        secondTarget = KeyboardMode.HANGUL,
    )
    private val landscapeNumberUtility = buildQwertyUtilityRow(
        firstLabel = "영문",
        firstTarget = KeyboardMode.ENGLISH_LOWER,
        secondLabel = "한글",
        secondTarget = KeyboardMode.HANGUL,
    )
    private val englishPortraits: Map<ShiftState, KeyboardLayout> =
        ShiftState.entries.associateWith { state ->
            KeyboardLayout(
                mainRows = buildEnglishMainRows(state),
                utilityRow = portraitEnglishUtility,
                minRowWeight = QWERTY_ROW_WEIGHT,
            )
        }
    private val englishLandscapes: Map<ShiftState, KeyboardLayout> =
        ShiftState.entries.associateWith { state ->
            KeyboardLayout(
                mainRows = buildEnglishMainRows(state),
                utilityRow = landscapeEnglishUtility,
                minRowWeight = QWERTY_ROW_WEIGHT,
            )
        }
    private val numberPage1Portrait = KeyboardLayout(
        mainRows = buildNumberMainRows(secondPage = false),
        utilityRow = portraitNumberUtility,
        minRowWeight = QWERTY_ROW_WEIGHT,
    )
    private val numberPage2Portrait = KeyboardLayout(
        mainRows = buildNumberMainRows(secondPage = true),
        utilityRow = portraitNumberUtility,
        minRowWeight = QWERTY_ROW_WEIGHT,
    )
    private val numberPage1Landscape = KeyboardLayout(
        mainRows = buildNumberMainRows(secondPage = false),
        utilityRow = landscapeNumberUtility,
        minRowWeight = QWERTY_ROW_WEIGHT,
    )
    private val numberPage2Landscape = KeyboardLayout(
        mainRows = buildNumberMainRows(secondPage = true),
        utilityRow = landscapeNumberUtility,
        minRowWeight = QWERTY_ROW_WEIGHT,
    )

    fun english(shiftState: ShiftState = ShiftState.OFF, landscape: Boolean = false): KeyboardLayout =
        if (landscape) englishLandscapes.getValue(shiftState) else englishPortraits.getValue(shiftState)

    fun number(secondPage: Boolean = false, landscape: Boolean = false): KeyboardLayout = when {
        landscape && secondPage -> numberPage2Landscape
        landscape -> numberPage1Landscape
        secondPage -> numberPage2Portrait
        else -> numberPage1Portrait
    }

    private fun buildEnglishMainRows(shiftState: ShiftState): List<List<KeySpec>> {
        val shifted = shiftState.isShifted
        return listOf(
            listOf(
                englishKey('q', "ㅂ", "1", shifted),
                englishKey('w', "ㅈ", "2", shifted),
                englishKey('e', "ㄷ", "3", shifted),
                englishKey('r', "ㄱ", "4", shifted),
                englishKey('t', "ㅅ", "5", shifted),
                englishKey('y', "ㅛ", "6", shifted),
                englishKey('u', "ㅕ", "7", shifted),
                englishKey('i', "ㅑ", "8", shifted),
                englishKey('o', "ㅐ", "9", shifted),
                englishKey('p', "ㅔ", "0", shifted),
            ),
            listOf(
                englishKey('a', "ㅁ", "-", shifted),
                englishKey('s', "ㄴ", "/", shifted),
                englishKey('d', "ㅇ", ":", shifted),
                englishKey('f', "ㄹ", ";", shifted),
                englishKey('g', "ㅎ", "(", shifted),
                englishKey('h', "ㅗ", ")", shifted),
                englishKey('j', "ㅓ", "&", shifted),
                englishKey('k', "ㅏ", "@", shifted),
                englishKey('l', "ㅣ", "\"", shifted),
            ),
            listOf(
                shiftKey(shiftState),
                englishKey('z', "ㅋ", "?", shifted),
                englishKey('x', "ㅌ", "!", shifted),
                englishKey('c', "ㅊ", "~", shifted),
                englishKey('v', "ㅍ", "#", shifted),
                englishKey('b', "ㅠ", "^", shifted),
                englishKey('n', "ㅜ", "*", shifted),
                englishKey('m', "ㅡ", "'", shifted),
                backspaceKey(),
            ),
        )
    }

    private fun buildNumberMainRows(secondPage: Boolean): List<List<KeySpec>> {
        val row1 = if (secondPage) {
            listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "=")
        } else {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        }
        val row2 = if (secondPage) {
            listOf("_", "\\", "|", "~", "<", ">", "$", "\u20AC", "\uFFE5", "\u2022")
        } else {
            listOf("-", "/", ":", ";", "(", ")", "\uFFE6", "&", "@", "\"")
        }
        val pageIndicator = if (secondPage) ShiftState.CAPS_LOCK else ShiftState.OFF
        return listOf(
            row1.map { literalKey(it) },
            row2.map { literalKey(it) },
            listOf(
                shiftKey(pageIndicator),
                literalKey("♡", weight = NUMBER_ROW3_CHAR_WEIGHT),
                literalKey("☆", weight = NUMBER_ROW3_CHAR_WEIGHT),
                literalKey("?", weight = NUMBER_ROW3_CHAR_WEIGHT),
                literalKey("!", weight = NUMBER_ROW3_CHAR_WEIGHT),
                literalKey("'", weight = NUMBER_ROW3_CHAR_WEIGHT),
                backspaceKey(),
            ),
        )
    }

    private fun englishKey(
        lower: Char,
        hangulLegend: String,
        subSymbol: String,
        shifted: Boolean,
    ): KeySpec {
        val upper = lower.uppercaseChar()
        val primary = if (shifted) upper else lower
        val upFlick = if (shifted) lower else upper
        return KeySpec(
            label = primary.toString(),
            subLabel = subSymbol,
            topRightLabel = if (shifted) null else hangulLegend,
            longPressAction = KeyAction.CommitText(subSymbol),
            action = KeyAction.QwertyEnglishKey(
                primary = primary,
                upFlick = upFlick,
                subSymbol = subSymbol,
            ),
        )
    }

    private fun literalKey(text: String, weight: Float = 1f): KeySpec =
        KeySpec(label = text, weight = weight, action = KeyAction.CommitText(text))
}