package dev.cloudholic.ieumgeul.model

/** Portrait and landscape QWERTY layouts for Hangul (두벌식 쿼티). */
object QwertyHangulLayouts {

    private val portraitUtility = buildQwertyUtilityRow(
        firstLabel = "1",
        firstTarget = KeyboardMode.NUMBER,
        secondLabel = "A",
        secondTarget = KeyboardMode.ENGLISH_LOWER,
    )
    private val landscapeUtility = buildQwertyUtilityRow(
        firstLabel = "123",
        firstTarget = KeyboardMode.NUMBER,
        secondLabel = "영문",
        secondTarget = KeyboardMode.ENGLISH_LOWER,
    )
    private val portraits: Map<ShiftState, KeyboardLayout> =
        ShiftState.entries.associateWith { state ->
            KeyboardLayout(
                mainRows = buildHangulMainRows(state),
                utilityRow = portraitUtility,
                minRowWeight = QWERTY_ROW_WEIGHT,
            )
        }
    private val landscapes: Map<ShiftState, KeyboardLayout> =
        ShiftState.entries.associateWith { state ->
            KeyboardLayout(
                mainRows = buildHangulMainRows(state),
                utilityRow = landscapeUtility,
                minRowWeight = QWERTY_ROW_WEIGHT,
            )
        }

    fun hangul(shiftState: ShiftState = ShiftState.OFF, landscape: Boolean = false): KeyboardLayout =
        if (landscape) landscapes.getValue(shiftState) else portraits.getValue(shiftState)

    private fun buildHangulMainRows(shiftState: ShiftState): List<List<KeySpec>> {
        val shifted = shiftState.isShifted
        return listOf(
            listOf(
                hangulConsonant('ㅂ', 'ㅃ', "1", shifted),
                hangulConsonant('ㅈ', 'ㅉ', "2", shifted),
                hangulConsonant('ㄷ', 'ㄸ', "3", shifted),
                hangulConsonant('ㄱ', 'ㄲ', "4", shifted),
                hangulConsonant('ㅅ', 'ㅆ', "5", shifted),
                hangulVowel('ㅛ', 'ㅛ', "6", shifted),
                hangulVowel('ㅕ', 'ㅕ', "7", shifted),
                hangulVowel('ㅑ', 'ㅑ', "8", shifted),
                hangulVowel('ㅐ', 'ㅒ', "9", shifted),
                hangulVowel('ㅔ', 'ㅖ', "0", shifted),
            ),
            listOf(
                hangulConsonant('ㅁ', 'ㅁ', "-", shifted),
                hangulConsonant('ㄴ', 'ㄴ', "/", shifted),
                hangulConsonant('ㅇ', 'ㅇ', ":", shifted),
                hangulConsonant('ㄹ', 'ㄹ', ";", shifted),
                hangulConsonant('ㅎ', 'ㅎ', "(", shifted),
                hangulVowel('ㅗ', 'ㅗ', ")", shifted),
                hangulVowel('ㅓ', 'ㅓ', "&", shifted),
                hangulVowel('ㅏ', 'ㅏ', "@", shifted),
                hangulVowel('ㅣ', 'ㅣ', "\"", shifted),
            ),
            listOf(
                shiftKey(shiftState),
                hangulConsonant('ㅋ', 'ㅋ', "?", shifted),
                hangulConsonant('ㅌ', 'ㅌ', "!", shifted),
                hangulConsonant('ㅊ', 'ㅊ', "~", shifted),
                hangulConsonant('ㅍ', 'ㅍ', "#", shifted),
                hangulVowel('ㅠ', 'ㅠ', "^", shifted),
                hangulVowel('ㅜ', 'ㅜ', "*", shifted),
                hangulVowel('ㅡ', 'ㅡ', "'", shifted),
                backspaceKey(),
            ),
        )
    }

    private fun hangulConsonant(
        base: Char,
        tense: Char,
        subSymbol: String,
        shifted: Boolean,
    ): KeySpec {
        val active = if (shifted) tense else base
        return KeySpec(
            label = active.toString(),
            subLabel = subSymbol,
            longPressAction = KeyAction.CommitText(subSymbol),
            action = KeyAction.QwertyHangulConsonant(
                normal = active,
                shifted = tense,
                subSymbol = subSymbol,
            ),
        )
    }

    private fun hangulVowel(
        base: Char,
        shiftedVowel: Char,
        subSymbol: String,
        shifted: Boolean,
    ): KeySpec {
        val active = if (shifted) shiftedVowel else base
        return KeySpec(
            label = active.toString(),
            subLabel = subSymbol,
            longPressAction = KeyAction.CommitText(subSymbol),
            action = KeyAction.QwertyHangulVowel(
                normal = active,
                shifted = shiftedVowel,
                subSymbol = subSymbol,
            ),
        )
    }
}