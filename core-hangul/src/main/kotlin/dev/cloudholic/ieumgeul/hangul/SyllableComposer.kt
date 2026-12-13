package dev.cloudholic.ieumgeul.hangul

/** Medial build state: cheonjiin dot accumulation or a resolved vowel. */
internal sealed interface Medial {
    data object None : Medial
    data object OneDot : Medial
    data object TwoDots : Medial
    data class Vowel(val jamo: Char) : Medial
}

/** Sole owner of the composing syllable state (lead, medial, trail). */
internal class SyllableComposer {

    internal data class Snapshot(val lead: Char?, val medial: Medial, val trail: Char?)

    var lead: Char? = null
        private set
    var medial: Medial = Medial.None
        private set
    var trail: Char? = null
        private set

    val isComposing: Boolean
        get() = lead != null || medial != Medial.None

    val hasMedialState: Boolean
        get() = medial != Medial.None

    fun render(): String {
        val currentLead = lead
        val currentMedial = medial
        return when {
            currentLead == null -> when (currentMedial) {
                Medial.None -> ""
                Medial.OneDot -> "·"
                Medial.TwoDots -> "··"
                is Medial.Vowel -> currentMedial.jamo.toString()
            }
            currentMedial == Medial.None -> currentLead.toString()
            currentMedial is Medial.Vowel ->
                HangulConstants.composeSyllable(currentLead, currentMedial.jamo, trail).toString()
            else -> currentLead.toString() + if (currentMedial == Medial.TwoDots) "··" else "·"
        }
    }

    fun startFresh(newLead: Char, vowel: Char) {
        lead = newLead
        medial = Medial.Vowel(vowel)
        trail = null
    }

    fun restartWith(newLead: Char) {
        lead = newLead
        medial = Medial.None
        trail = null
    }

    fun setLead(jamo: Char) {
        lead = jamo
    }

    fun setVowel(jamo: Char) {
        medial = Medial.Vowel(jamo)
    }

    fun setTrail(jamo: Char) {
        trail = jamo
    }

    fun clear() {
        lead = null
        medial = Medial.None
        trail = null
    }

    /** Applies one vowel element, flushing the current composition when the
     *  combination is impossible. Returns the text to commit. */
    fun inputElement(element: VowelElement): String {
        val commitText = StringBuilder()
        if (trail != null) beginLiaison(commitText)
        val next = applyElement(medial, element)
        if (next != null) {
            medial = next
        } else {
            commitText.append(render())
            clear()
            medial = elementFromNone(element)
        }
        return commitText.toString()
    }

    /** "ㅣㅡ" key press: cycles an open ㅣ → ㅡ → ㅢ → ㅣ, and adds ㅣ to anything else. Returns the text to commit. */
    fun inputIeuKey(): String {
        val openVowel = if (trail == null) (medial as? Medial.Vowel)?.jamo else null
        val next = when (openVowel) {
            'ㅣ' -> 'ㅡ'
            'ㅡ' -> 'ㅢ'
            'ㅢ' -> 'ㅣ'
            else -> return inputElement(VowelElement.I)
        }
        setVowel(next)
        return ""
    }

    /** Combines [element] into the current medial when the trail is open and a combination exists. */
    fun applyElementIfOpen(element: VowelElement): Boolean {
        val next = applyElement(medial, element)
        if (trail == null && next != null) {
            medial = next
            return true
        }
        return false
    }

    /** Backspace reduction inside the composing region; false when nothing is composing. */
    fun stepBack(): Boolean {
        val currentTrail = trail
        val currentMedial = medial
        when {
            currentTrail != null -> {
                val split = HangulConstants.TRAIL_SPLIT_OF[currentTrail]
                trail = split?.first
            }
            currentMedial is Medial.Vowel -> {
                val reduced = HangulConstants.BACKSPACE_VOWEL_OF[currentMedial.jamo]
                medial = if (reduced != null) Medial.Vowel(reduced) else Medial.None
            }
            currentMedial == Medial.TwoDots -> medial = Medial.OneDot
            currentMedial == Medial.OneDot -> medial = Medial.None
            lead != null -> lead = null
            else -> return false
        }
        return true
    }

    /** Commits the composing syllable without its final consonant and moves the
     *  final (or the second half of a cluster) into the next initial. */
    fun beginLiaison(commitText: StringBuilder) {
        val currentTrail = checkNotNull(trail)
        check(lead != null && medial is Medial.Vowel) { "Composing trail requires a lead and a vowel" }
        val vowel = (medial as Medial.Vowel).jamo
        val split = HangulConstants.TRAIL_SPLIT_OF[currentTrail]
        commitText.append(HangulConstants.composeSyllable(lead as Char, vowel, split?.first))
        lead = split?.second ?: currentTrail
        medial = Medial.None
        trail = null
    }

    fun snapshot(): Snapshot = Snapshot(lead, medial, trail)

    fun restore(snapshot: Snapshot) {
        lead = snapshot.lead
        medial = snapshot.medial
        trail = snapshot.trail
    }

    /** Cheonjiin element transition; null when the combination cannot form a vowel. */
    private fun applyElement(current: Medial, element: VowelElement): Medial? = when (current) {
        Medial.None -> elementFromNone(element)
        Medial.OneDot -> when (element) {
            VowelElement.I -> Medial.Vowel('ㅓ')
            VowelElement.EU -> Medial.Vowel('ㅗ')
            VowelElement.DOT -> Medial.TwoDots
        }
        Medial.TwoDots -> when (element) {
            VowelElement.I -> Medial.Vowel('ㅕ')
            VowelElement.EU -> Medial.Vowel('ㅛ')
            VowelElement.DOT -> Medial.OneDot
        }
        is Medial.Vowel -> when (element) {
            VowelElement.DOT -> when (current.jamo) {
                'ㅣ' -> Medial.Vowel('ㅏ')
                'ㅏ' -> Medial.Vowel('ㅑ')
                'ㅑ' -> Medial.Vowel('ㅏ')
                'ㅓ' -> Medial.Vowel('ㅕ')
                'ㅕ' -> Medial.Vowel('ㅓ')
                'ㅗ' -> Medial.Vowel('ㅛ')
                'ㅛ' -> Medial.Vowel('ㅗ')
                'ㅚ' -> Medial.Vowel('ㅘ')
                'ㅜ' -> Medial.Vowel('ㅠ')
                'ㅠ' -> Medial.Vowel('ㅜ')
                'ㅡ' -> Medial.Vowel('ㅜ')
                else -> null
            }
            VowelElement.I -> when (current.jamo) {
                'ㅏ' -> Medial.Vowel('ㅐ')
                'ㅑ' -> Medial.Vowel('ㅒ')
                'ㅓ' -> Medial.Vowel('ㅔ')
                'ㅕ' -> Medial.Vowel('ㅖ')
                'ㅗ' -> Medial.Vowel('ㅚ')
                'ㅘ' -> Medial.Vowel('ㅙ')
                'ㅡ' -> Medial.Vowel('ㅢ')
                'ㅜ' -> Medial.Vowel('ㅟ')
                'ㅠ' -> Medial.Vowel('ㅝ')
                'ㅝ' -> Medial.Vowel('ㅞ')
                else -> null
            }
            VowelElement.EU -> when (current.jamo) {
                'ㅣ' -> Medial.Vowel('ㅢ')
                'ㅏ' -> Medial.Vowel('ㅒ')
                'ㅓ' -> Medial.Vowel('ㅖ')
                'ㅗ' -> Medial.Vowel('ㅘ')
                'ㅜ' -> Medial.Vowel('ㅝ')
                else -> null
            }
        }
    }

    /** First element applied to an empty medial; total for every [VowelElement]. */
    private fun elementFromNone(element: VowelElement): Medial = when (element) {
        VowelElement.I -> Medial.Vowel('ㅣ')
        VowelElement.EU -> Medial.Vowel('ㅡ')
        VowelElement.DOT -> Medial.OneDot
    }
}