package dev.cloudholic.ieumgeul.hangul

/** Unicode Hangul syllable block tables and jamo lookup maps the engine is
 *  defined on. Precomposed syllables (U+AC00...U+D7A3) only; no conjoining jamo. */
internal object HangulConstants {

    private const val SYLLABLE_BASE = 0xAC00

    val BASIC_CONSONANTS: Set<Char> = setOf(
        'ㄱ', 'ㄴ', 'ㄷ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅅ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ',
    )

    val KEY_CONSONANTS: Set<Char> = BASIC_CONSONANTS + setOf('ㄲ', 'ㄸ', 'ㅃ', 'ㅆ', 'ㅉ')

    val leadIndex: Map<Char, Int> =
        "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ".mapIndexed { index, jamo -> jamo to index }.toMap()

    val vowelIndex: Map<Char, Int> =
        "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ".mapIndexed { index, jamo -> jamo to index }.toMap()

    val trailIndex: Map<Char, Int> =
        "ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ".mapIndexed { index, jamo -> jamo to index + 1 }.toMap()

    /** Compose a precomposed syllable from compatibility jamo. */
    fun composeSyllable(lead: Char, vowel: Char, trail: Char?): Char {
        val leadOrdinal = leadIndex.getValue(lead)
        val vowelOrdinal = vowelIndex.getValue(vowel)
        val trailOrdinal = if (trail == null) 0 else trailIndex.getValue(trail)
        return (SYLLABLE_BASE + (leadOrdinal * 21 + vowelOrdinal) * 28 + trailOrdinal).toChar()
    }

    val DOUBLE_OF: Map<Char, Char> = mapOf(
        'ㄱ' to 'ㄲ',
        'ㄷ' to 'ㄸ',
        'ㅂ' to 'ㅃ',
        'ㅅ' to 'ㅆ',
        'ㅈ' to 'ㅉ',
    )

    val SINGLE_OF: Map<Char, Char> = mapOf(
        'ㄲ' to 'ㄱ',
        'ㄸ' to 'ㄷ',
        'ㅃ' to 'ㅂ',
        'ㅆ' to 'ㅅ',
        'ㅉ' to 'ㅈ',
    )

    val COMPOUND_TRAIL_OF: Map<Pair<Char, Char>, Char> = mapOf(
        ('ㄱ' to 'ㅅ') to 'ㄳ',
        ('ㄴ' to 'ㅈ') to 'ㄵ',
        ('ㄴ' to 'ㅎ') to 'ㄶ',
        ('ㄹ' to 'ㄱ') to 'ㄺ',
        ('ㄹ' to 'ㅁ') to 'ㄻ',
        ('ㄹ' to 'ㅂ') to 'ㄼ',
        ('ㄹ' to 'ㅅ') to 'ㄽ',
        ('ㄹ' to 'ㅌ') to 'ㄾ',
        ('ㄹ' to 'ㅍ') to 'ㄿ',
        ('ㄹ' to 'ㅎ') to 'ㅀ',
        ('ㅂ' to 'ㅅ') to 'ㅄ',
    )

    val TRAIL_SPLIT_OF: Map<Char, Pair<Char, Char>> =
        COMPOUND_TRAIL_OF.entries.associate { (key, value) -> value to key }

    val BACKSPACE_VOWEL_OF: Map<Char, Char> = mapOf(
        'ㅘ' to 'ㅗ',
        'ㅙ' to 'ㅗ',
        'ㅚ' to 'ㅗ',
        'ㅝ' to 'ㅜ',
        'ㅞ' to 'ㅜ',
        'ㅟ' to 'ㅜ',
        'ㅢ' to 'ㅡ',
    )

    val FLICK_VOWEL_OF: Map<Pair<Char, GestureDirection>, Char> = mapOf(
        ('ㅏ' to GestureDirection.RIGHT) to 'ㅑ',
        ('ㅏ' to GestureDirection.DOWN) to 'ㅐ',
        ('ㅑ' to GestureDirection.DOWN) to 'ㅒ',
        ('ㅓ' to GestureDirection.LEFT) to 'ㅕ',
        ('ㅓ' to GestureDirection.DOWN) to 'ㅔ',
        ('ㅕ' to GestureDirection.DOWN) to 'ㅖ',
        ('ㅗ' to GestureDirection.UP) to 'ㅛ',
        ('ㅗ' to GestureDirection.RIGHT) to 'ㅘ',
        ('ㅗ' to GestureDirection.DOWN) to 'ㅚ',
        ('ㅘ' to GestureDirection.DOWN) to 'ㅙ',
        ('ㅜ' to GestureDirection.DOWN) to 'ㅠ',
        ('ㅜ' to GestureDirection.LEFT) to 'ㅝ',
        ('ㅜ' to GestureDirection.UP) to 'ㅟ',
        ('ㅝ' to GestureDirection.DOWN) to 'ㅞ',
    )

    val DUBEOLSIK_COMPOUND_VOWEL_OF: Map<Pair<Char, Char>, Char> = mapOf(
        ('ㅗ' to 'ㅏ') to 'ㅘ',
        ('ㅗ' to 'ㅐ') to 'ㅙ',
        ('ㅗ' to 'ㅣ') to 'ㅚ',
        ('ㅜ' to 'ㅓ') to 'ㅝ',
        ('ㅜ' to 'ㅔ') to 'ㅞ',
        ('ㅜ' to 'ㅣ') to 'ㅟ',
        ('ㅡ' to 'ㅣ') to 'ㅢ',
    )
}