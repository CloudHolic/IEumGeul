package dev.cloudholic.ieumgeul.hangul

/** Input behavior switches mirrored from the app preferences. */
data class HangulEngineSettings(
    /** Enables diagonal consonant flicks (↖/↗ to ㅡ, ↙/↘ to ㅣ); disabled flicks cancel the stroke. */
    val diagonalFlickEnabled: Boolean = false,
    /** Enables attaching a final consonant by releasing a flick stroke over another consonant key. */
    val jongseongFlickEnabled: Boolean = true,
)

/** Text delta plus the composing region to apply after one engine event. */
data class CompositionResult(
    /** Text to commit before setting [composingText] as the new composing region. */
    val commitText: String,
    val composingText: String,
)

sealed interface BackspaceResult {
    /** The composing region changed; apply [composingText] (empty clears it). */
    data class Composing(val composingText: String) : BackspaceResult

    /** Nothing was composing; the caller deletes around the cursor itself. */
    data object NotHandled : BackspaceResult
}

/**
 * Pure composition state machine for consonant-flick Hangul input. The caller
 * resolves raw touches into semantic events; outcomes depend only on gesture
 * directions, never on drag lengths or absolute coordinates
 * (patent-avoidance invariant).
 */
class HangulEngine(var settings: HangulEngineSettings = HangulEngineSettings()) {

    companion object {
        /** Window within which a repeated consonant tap forms its tense counterpart. */
        const val DOUBLE_TAP_TIMEOUT_MS = 500L
    }

    /** Medial build state: cheonjiin dot accumulation or a resolved vowel. */
    private sealed interface Medial {
        data object None : Medial
        data object OneDot : Medial
        data object TwoDots : Medial
        data class Vowel(val jamo: Char) : Medial
    }

    private var lead: Char? = null
    private var medial: Medial = Medial.None
    private var trail: Char? = null
    private var lastTapJamo: Char? = null
    private var lastTapAtMs = Long.MIN_VALUE
    private var ieuTapAtMs = Long.MIN_VALUE
    private var ieuStreak = 0
    private var ieuCycleActive = false

    val isComposing: Boolean get() = lead != null || medial != Medial.None
    val composingText: String get() = renderComposing()

    /** Consonant key tap; [timestampMs] drives the tense double-tap window. */
    fun tapConsonant(jamo: Char, timestampMs: Long): CompositionResult {
        requireKeyConsonant(jamo)
        val commitText = StringBuilder()
        val doubleTap = lastTapJamo == jamo && timestampMs - lastTapAtMs <= DOUBLE_TAP_TIMEOUT_MS
        val currentLead = lead
        val currentMedial = medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(renderComposing())
                lead = jamo
                medial = Medial.None
                trail = null
            }
            currentMedial == Medial.None -> {
                val doubled = HangulConstants.DOUBLE_OF[jamo]
                if (doubleTap && sameKey(currentLead, jamo) && doubled != null) {
                    lead = doubled
                } else {
                    commitText.append(currentLead)
                    lead = jamo
                }
            }
            currentMedial !is Medial.Vowel -> {
                commitText.append(renderComposing())
                lead = jamo
                medial = Medial.None
                trail = null
            }
            trail == null -> {
                if (jamo in HangulConstants.trailIndex) {
                    trail = jamo
                } else {
                    commitText.append(renderComposing())
                    lead = jamo
                    medial = Medial.None
                    trail = null
                }
            }
            else -> {
                val currentTrail = checkNotNull(trail)
                val compound = HangulConstants.COMPOUND_TRAIL_OF[currentTrail to jamo]
                val doubled = HangulConstants.DOUBLE_OF[jamo]
                when {
                    compound != null -> trail = compound
                    doubleTap && currentTrail == jamo && doubled != null -> {
                        if (HangulConstants.trailIndex.containsKey(doubled)) {
                            trail = doubled
                        } else {
                            commitText.append(
                                HangulConstants.composeSyllable(currentLead, currentMedial.jamo, null),
                            )
                            lead = doubled
                            medial = Medial.None
                            trail = null
                        }
                    }
                    else -> {
                        commitText.append(renderComposing())
                        lead = jamo
                        medial = Medial.None
                        trail = null
                    }
                }
            }
        }

        lastTapJamo = jamo
        lastTapAtMs = timestampMs
        ieuCycleActive = false
        return CompositionResult(commitText.toString(), renderComposing())
    }

    /** Consonant key flick, released as described by [release]. */
    fun flickConsonant(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease = FlickRelease.Neutral,
    ): CompositionResult {
        requireKeyConsonant(jamo)
        if (direction.isDiagonal && !settings.diagonalFlickEnabled) {
            clearTransientWindows()
            return CompositionResult("", renderComposing())
        }
        val base = baseVowelOf(direction)
        val suppressCompound = release is FlickRelease.OnNextSyllableKey
        val commitText = StringBuilder()
        val currentLead = lead
        val currentMedial = medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(renderComposing())
                startFresh(jamo, base)
            }
            !suppressCompound && trail == null && sameKey(currentLead, jamo) -> {
                if (currentMedial is Medial.Vowel) {
                    val next = HangulConstants.FLICK_VOWEL_OF[currentMedial.jamo to direction]
                    if (next != null) {
                        medial = Medial.Vowel(next)
                    } else {
                        commitText.append(renderComposing())
                        startFresh(jamo, base)
                    }
                } else {
                    medial = Medial.Vowel(base)
                }
            }
            else -> {
                commitText.append(renderComposing())
                startFresh(jamo, base)
            }
        }

        when (release) {
            is FlickRelease.OnConsonant -> {
                val target = release.jamo
                requireKeyConsonant(target)

                val nowMedial = medial
                if (
                    settings.jongseongFlickEnabled &&
                    trail == null &&
                    nowMedial is Medial.Vowel &&
                    target in HangulConstants.trailIndex
                ) {
                    trail = target
                }
            }
            is FlickRelease.OnVowel -> {
                val next = applyElement(medial, release.element)
                if (trail == null && next != null) medial = next
            }
            FlickRelease.OnNextSyllableKey -> {
                commitText.append(renderComposing())
                clearSyllable()
            }
            FlickRelease.Neutral -> {}
        }

        clearTransientWindows()
        return CompositionResult(commitText.toString(), renderComposing())
    }

    /** Tap of a cheonjiin vowel element key (ㅣ, ㅡ, ·). */
    fun tapVowelElement(element: VowelElement): CompositionResult {
        val commitText = inputElement(element)
        clearTransientWindows()
        return CompositionResult(commitText, renderComposing())
    }

    /** Tap of the "ㅣㅡ" key: cycles ㅣ → ㅡ → ㅢ → ㅣ → … within the double-tap window. */
    fun tapIeuKey(timestampMs: Long): CompositionResult {
        val commitText: String
        if (ieuCycleActive && timestampMs - ieuTapAtMs <= DOUBLE_TAP_TIMEOUT_MS) {
            ieuStreak += 1
            medial = Medial.Vowel(
                when ((ieuStreak - 1) % 3) {
                    0 -> 'ㅣ'
                    1 -> 'ㅡ'
                    else -> 'ㅢ'
                },
            )
            commitText = ""
        } else {
            val cycleEligible = medial == Medial.None && trail == null
            commitText = inputElement(VowelElement.I)
            ieuStreak = 1
            ieuCycleActive = cycleEligible
        }
        ieuTapAtMs = timestampMs
        lastTapJamo = null
        lastTapAtMs = Long.MIN_VALUE
        return CompositionResult(commitText, renderComposing())
    }

    /** Direct vowel input (vowel-only panel keys, "ㅣㅡ" diagonal fix). */
    fun tapVowel(jamo: Char): CompositionResult {
        require(jamo in HangulConstants.vowelIndex) { "Not a Hangul vowel jamo: $jamo" }
        val commitText = StringBuilder()
        if (trail != null) {
            applyLiaison(commitText)
            medial = Medial.Vowel(jamo)
        } else if (medial == Medial.None) {
            medial = Medial.Vowel(jamo)
        } else {
            commitText.append(renderComposing())
            clearSyllable()
            medial = Medial.Vowel(jamo)
        }
        clearTransientWindows()
        return CompositionResult(commitText.toString(), renderComposing())
    }

    /** Standard 2-set (두벌식) consonant input without double-tap tense conversion. */
    fun tapDubeolsikConsonant(jamo: Char): CompositionResult {
        requireKeyConsonant(jamo)

        val commitText = StringBuilder()
        val currentLead = lead
        val currentMedial = medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(renderComposing())

                lead = jamo
                medial = Medial.None
                trail = null
            }
            currentMedial !is Medial.Vowel -> {
                commitText.append(renderComposing())
                lead = jamo
                medial = Medial.None
                trail = null
            }
            trail == null -> {
                if (jamo in HangulConstants.trailIndex) {
                    trail = jamo
                } else {
                    commitText.append(renderComposing())
                    lead = jamo
                    medial = Medial.None
                    trail = null
                }
            }
            else -> {
                val compound = HangulConstants.COMPOUND_TRAIL_OF[checkNotNull(trail) to jamo]
                if (compound != null) {
                    trail = compound
                } else {
                    commitText.append(renderComposing())
                    lead = jamo
                    medial = Medial.None
                    trail = null
                }
            }
        }

        clearTransientWindows()
        return CompositionResult(commitText.toString(), renderComposing())
    }

    /** Standard 2-set (두벌식) vowel input supporting compound vowel pairs (ㅘ, ㅝ, ㅢ, etc.). */
    fun tapDubeolsikVowel(jamo: Char): CompositionResult {
        require(jamo in HangulConstants.vowelIndex) { "Not a Hangul vowel jamo: $jamo" }

        val commitText = StringBuilder()
        val currentMedial = medial

        when {
            trail != null -> {
                applyLiaison(commitText)
                medial = Medial.Vowel(jamo)
            }
            currentMedial == Medial.None -> {
                medial = Medial.Vowel(jamo)
            }
            currentMedial is Medial.Vowel -> {
                val compound = HangulConstants.DUBEOLSIK_COMPOUND_VOWEL_OF[currentMedial.jamo to jamo]
                if (compound != null) {
                    medial = Medial.Vowel(compound)
                } else {
                    commitText.append(renderComposing())
                    clearSyllable()
                    medial = Medial.Vowel(jamo)
                }
            }
            else -> {
                commitText.append(renderComposing())
                clearSyllable()
                medial = Medial.Vowel(jamo)
            }
        }

        clearTransientWindows()
        return CompositionResult(commitText.toString(), renderComposing())
    }

    /** Backspace inside the composing region. */
    fun backspace(): BackspaceResult {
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
            else -> return BackspaceResult.NotHandled
        }
        clearTransientWindows()
        return BackspaceResult.Composing(renderComposing())
    }

    /** Commits the composing text (next-syllable confirm key tap, mode switch, focus loss). */
    fun finishComposing(): CompositionResult {
        val text = renderComposing()
        clearSyllable()
        clearTransientWindows()
        return CompositionResult(text, "")
    }

    /** Non-mutating preview of [tapConsonant]. */
    fun previewTapConsonant(jamo: Char, timestampMs: Long): String =
        previewOutcome { tapConsonant(jamo, timestampMs) }

    /** Non-mutating preview of [flickConsonant]; empty when the stroke cancels. */
    fun previewFlickConsonant(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease = FlickRelease.Neutral,
    ): String {
        requireKeyConsonant(jamo)
        if (direction.isDiagonal && !settings.diagonalFlickEnabled) return ""
        return previewOutcome { flickConsonant(jamo, direction, release) }
    }

    /** Non-mutating preview of [tapVowelElement]. */
    fun previewTapVowelElement(element: VowelElement): String =
        previewOutcome { tapVowelElement(element) }

    /** Non-mutating preview of [tapIeuKey]. */
    fun previewTapIeuKey(timestampMs: Long): String =
        previewOutcome { tapIeuKey(timestampMs) }

    /** Non-mutating preview of [tapVowel]. */
    fun previewTapVowel(jamo: Char): String =
        previewOutcome { tapVowel(jamo) }

    /** Non-mutating preview of [tapDubeolsikConsonant]. */
    fun previewTapDubeolsikConsonant(jamo: Char): String =
        previewOutcome { tapDubeolsikConsonant(jamo) }

    /** Non-mutating preview of [tapDubeolsikVowel]. */
    fun previewTapDubeolsikVowel(jamo: Char): String =
        previewOutcome { tapDubeolsikVowel(jamo) }

    private inline fun previewOutcome(block: () -> CompositionResult): String {
        val savedLead = lead
        val savedMedial = medial
        val savedTrail = trail
        val savedLastTapJamo = lastTapJamo
        val savedLastTapAtMs = lastTapAtMs
        val savedIeuTapAtMs = ieuTapAtMs
        val savedIeuStreak = ieuStreak
        val savedIeuCycleActive = ieuCycleActive

        return try {
            val result = block()
            result.composingText.ifEmpty { result.commitText }
        } finally {
            lead = savedLead
            medial = savedMedial
            trail = savedTrail
            lastTapJamo = savedLastTapJamo
            lastTapAtMs = savedLastTapAtMs
            ieuTapAtMs = savedIeuTapAtMs
            ieuStreak = savedIeuStreak
            ieuCycleActive = savedIeuCycleActive
        }
    }

    private fun startFresh(jamo: Char, vowel: Char) {
        lead = jamo
        medial = Medial.Vowel(vowel)
        trail = null
    }

    private fun clearSyllable() {
        lead = null
        medial = Medial.None
        trail = null
    }

    private fun clearTransientWindows() {
        lastTapJamo = null
        lastTapAtMs = Long.MIN_VALUE
        ieuTapAtMs = Long.MIN_VALUE
        ieuCycleActive = false
    }

    private fun sameKey(composingLead: Char, jamo: Char): Boolean =
        composingLead == jamo || HangulConstants.SINGLE_OF[composingLead] == jamo

    private fun requireKeyConsonant(jamo: Char) {
        require(jamo in HangulConstants.KEY_CONSONANTS) { "Not a Hangul consonant key jamo: $jamo" }
    }

    private fun baseVowelOf(direction: GestureDirection): Char = when (direction) {
        GestureDirection.RIGHT -> 'ㅏ'
        GestureDirection.LEFT -> 'ㅓ'
        GestureDirection.UP -> 'ㅗ'
        GestureDirection.DOWN -> 'ㅜ'
        GestureDirection.UP_LEFT, GestureDirection.UP_RIGHT -> 'ㅡ'
        GestureDirection.DOWN_LEFT, GestureDirection.DOWN_RIGHT -> 'ㅣ'
    }

    private fun renderComposing(): String {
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

    /** Cheonjiin element transition; null when the combination cannot form a vowel. */
    private fun applyElement(current: Medial, element: VowelElement): Medial? = when (current) {
        Medial.None -> when (element) {
            VowelElement.I -> Medial.Vowel('ㅣ')
            VowelElement.EU -> Medial.Vowel('ㅡ')
            VowelElement.DOT -> Medial.OneDot
        }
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

    /** Applies one vowel element, flushing the current composition when the
     *  combination is impossible. Returns the text to commit. */
    private fun inputElement(element: VowelElement): String {
        val commitText = StringBuilder()
        if (trail != null) applyLiaison(commitText)
        val next = applyElement(medial, element)
        if (next != null) {
            medial = next
        } else {
            commitText.append(renderComposing())
            clearSyllable()
            medial = applyElement(Medial.None, element)!!
        }
        return commitText.toString()
    }

    /** Commits the composing syllable without its final consonant and moves the
     *  final (or the second half of a cluster) into the next initial. */
    private fun applyLiaison(commitText: StringBuilder) {
        val currentTrail = checkNotNull(trail)
        check(lead != null && medial is Medial.Vowel) { "Composing trail requires a lead and a vowel" }
        val vowel = (medial as Medial.Vowel).jamo
        val split = HangulConstants.TRAIL_SPLIT_OF[currentTrail]
        commitText.append(HangulConstants.composeSyllable(lead as Char, vowel, split?.first))
        lead = split?.second ?: currentTrail
        medial = Medial.None
        trail = null
    }
}