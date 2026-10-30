package dev.cloudholic.ieumgeul.hangul

/** Flick direction resolved by the caller from the vector relative to the touch-down point. */
enum class GestureDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN,
    UP_LEFT,
    UP_RIGHT,
    DOWN_LEFT,
    DOWN_RIGHT,
    ;

    val isDiagonal: Boolean
        get() = this == UP_LEFT || this == UP_RIGHT || this == DOWN_LEFT || this == DOWN_RIGHT
}

/** Elemental cheonjiin vowel strokes: ㅣ, ㅡ, and the middle dot. */
enum class VowelElement {
    I,
    EU,
    DOT,
}

/** Where the finger was lifted during a consonant flick stroke. */
sealed interface FlickRelease {
    /** Lifted over the pressed key itself or over no meaningful target. */
    data object Neutral : FlickRelease

    /** Lifted over another consonant key; attaches it as the final consonant when the setting is on. */
    data class OnConsonant(val jamo: Char) : FlickRelease

    /** Lifted over the next-syllable confirm key; commits both syllables without a compound-vowel merge. */
    data object OnNextSyllableKey : FlickRelease

    /** Lifted over a vowel element key; combines the element into the new syllable. */
    data class OnVowel(val element: VowelElement) : FlickRelease
}