package dev.cloudholic.ieumgeul.hangul

/**
 * Pure composition orchestrator for consonant-flick Hangul input, delegating to
 * [SyllableComposer], [ConsonantStrokeResolver], [IeuKeySequencer], and
 * [DubeolsikStrokes].
 */
class HangulEngine(var settings: HangulEngineSettings = HangulEngineSettings()) {

    companion object {
        /** Window within which a repeated consonant tap forms its tense counterpart. */
        const val DOUBLE_TAP_TIMEOUT_MS = 500L
    }

    private val composer = SyllableComposer()
    private val consonantStrokes = ConsonantStrokeResolver()
    private val ieuSequencer = IeuKeySequencer()

    val isComposing: Boolean get() = composer.isComposing
    val composingText: String get() = composer.render()

    /** Consonant key tap; [timestampMs] drives the tense double-tap window. */
    fun tapConsonant(jamo: Char, timestampMs: Long): CompositionResult {
        val result = consonantStrokes.tap(composer, jamo, timestampMs)
        ieuSequencer.deactivateCycle()
        return result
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
            return CompositionResult("", composer.render())
        }

        val result = consonantStrokes.flick(composer, jamo, direction, release, settings.jongseongFlickEnabled)
        clearTransientWindows()
        return result
    }

    /** Tap of a cheonjiin vowel element key (ㅣ, ㅡ, ·). */
    fun tapVowelElement(element: VowelElement): CompositionResult {
        val commitText = composer.inputElement(element)
        clearTransientWindows()
        return CompositionResult(commitText, composer.render())
    }

    /** Tap of the "ㅣㅡ" key: cycles ㅣ → ㅡ → ㅢ → ㅣ → … within the double-tap window. */
    fun tapIeuKey(timestampMs: Long): CompositionResult {
        val result = ieuSequencer.tap(composer, timestampMs)
        consonantStrokes.clearWindow()
        return result
    }

    /** Direct vowel input (vowel-only panel keys, "ㅣㅡ" diagonal fix). */
    fun tapVowel(jamo: Char): CompositionResult {
        require(jamo in HangulConstants.vowelIndex) { "Not a Hangul vowel jamo: $jamo" }
        val commitText = StringBuilder()
        if (composer.trail != null) {
            composer.beginLiaison(commitText)
            composer.setVowel(jamo)
        } else if (!composer.hasMedialState) {
            composer.setVowel(jamo)
        } else {
            commitText.append(composer.render())
            composer.clear()
            composer.setVowel(jamo)
        }
        clearTransientWindows()
        return CompositionResult(commitText.toString(), composer.render())
    }

    /** Standard 2-set (두벌식) consonant input without double-tap tense conversion. */
    fun tapDubeolsikConsonant(jamo: Char): CompositionResult {
        val result = DubeolsikStrokes.tapConsonant(composer, jamo)
        clearTransientWindows()
        return result
    }

    /** Standard 2-set (두벌식) vowel input supporting compound vowel pairs (ㅘ, ㅝ, ㅢ, etc.). */
    fun tapDubeolsikVowel(jamo: Char): CompositionResult {
        val result = DubeolsikStrokes.tapVowel(composer, jamo)
        clearTransientWindows()
        return result
    }

    /** Backspace inside the composing region. */
    fun backspace(): BackspaceResult {
        if (!composer.stepBack()) return BackspaceResult.NotHandled
        clearTransientWindows()
        return BackspaceResult.Composing(composer.render())
    }

    /** Commits the composing text (next-syllable confirm key tap, mode switch, focus loss). */
    fun finishComposing(): CompositionResult {
        val text = composer.render()
        composer.clear()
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
        val composerState = composer.snapshot()
        val strokeState = consonantStrokes.snapshot()
        val sequencerState = ieuSequencer.snapshot()

        return try {
            val result = block()
            result.composingText.ifEmpty { result.commitText }
        } finally {
            composer.restore(composerState)
            consonantStrokes.restore(strokeState)
            ieuSequencer.restore(sequencerState)
        }
    }

    private fun clearTransientWindows() {
        consonantStrokes.clearWindow()
        ieuSequencer.clearWindow()
    }
}