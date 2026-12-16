package dev.cloudholic.ieumgeul.hangul

/** Consonant tap/flick semantics plus the tense double-tap window state. */
internal class ConsonantStrokeResolver {

    internal data class Snapshot(
        val lastTapJamo: Char?,
        val lastTapAtMs: Long?,
    )

    private var lastTapJamo: Char? = null
    private var lastTapAtMs: Long? = null

    /** Consonant key tap; [timestampMs] drives the tense double-tap window. */
    fun tap(composer: SyllableComposer, jamo: Char, timestampMs: Long): CompositionResult {
        requireKeyConsonant(jamo)
        val commitText = StringBuilder()
        val prevTapAtMs = lastTapAtMs
        val doubleTap = lastTapJamo == jamo && prevTapAtMs != null && timestampMs - prevTapAtMs in 0..HangulEngine.DOUBLE_TAP_TIMEOUT_MS
        val currentLead = composer.lead
        val currentMedial = composer.medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(composer.render())
                composer.restartWith(jamo)
            }
            currentMedial == Medial.None -> {
                val doubled = HangulConstants.DOUBLE_OF[jamo]
                if (doubleTap && currentLead == jamo && doubled != null) {
                    composer.setLead(doubled)
                } else {
                    commitText.append(currentLead)
                    composer.setLead(jamo)
                }
            }
            currentMedial !is Medial.Vowel -> {
                commitText.append(composer.render())
                composer.restartWith(jamo)
            }
            composer.trail == null -> {
                if (jamo in HangulConstants.trailIndex) {
                    composer.setTrail(jamo)
                } else {
                    commitText.append(composer.render())
                    composer.restartWith(jamo)
                }
            }
            else -> {
                val currentTrail = checkNotNull(composer.trail)
                val compound = HangulConstants.COMPOUND_TRAIL_OF[currentTrail to jamo]
                val doubled = HangulConstants.DOUBLE_OF[jamo]
                val split = HangulConstants.TRAIL_SPLIT_OF[currentTrail]

                when {
                    compound != null -> composer.setTrail(compound)
                    doubleTap && split?.second == jamo && doubled != null -> {
                        commitText.append(HangulConstants.composeSyllable(currentLead, currentMedial.jamo, split.first))
                        composer.restartWith(doubled)
                    }
                    doubleTap && currentTrail == jamo && doubled != null -> {
                        if (HangulConstants.trailIndex.containsKey(doubled)) {
                            composer.setTrail(doubled)
                        } else {
                            commitText.append(
                                HangulConstants.composeSyllable(currentLead, currentMedial.jamo, null),
                            )
                            composer.restartWith(doubled)
                        }
                    }
                    else -> {
                        commitText.append(composer.render())
                        composer.restartWith(jamo)
                    }
                }
            }
        }

        lastTapJamo = jamo
        lastTapAtMs = timestampMs
        return CompositionResult(commitText.toString(), composer.render())
    }

    /** Consonant key flick, released as described by [release]. */
    fun flick(
        composer: SyllableComposer,
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
        jongseongFlickEnabled: Boolean,
    ): CompositionResult {
        requireKeyConsonant(jamo)
        val base = baseVowelOf(direction)
        val suppressCompound = release is FlickRelease.OnNextSyllableKey
        val commitText = StringBuilder()
        val currentLead = composer.lead
        val currentMedial = composer.medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(composer.render())
                composer.startFresh(jamo, base)
            }
            !suppressCompound && composer.trail == null && sameKey(currentLead, jamo) -> {
                if (currentMedial is Medial.Vowel) {
                    val next = HangulConstants.FLICK_VOWEL_OF[currentMedial.jamo to direction]
                    if (next != null) {
                        composer.setVowel(next)
                    } else {
                        commitText.append(composer.render())
                        composer.startFresh(jamo, base)
                    }
                } else {
                    composer.setVowel(base)
                }
            }
            !suppressCompound && HangulConstants.SINGLE_OF[composer.trail] == jamo -> {
                composer.beginLiaison(commitText)
                composer.setVowel(base)
            }
            else -> {
                commitText.append(composer.render())
                composer.startFresh(jamo, base)
            }
        }

        when (release) {
            is FlickRelease.OnConsonant -> {
                val target = release.jamo
                requireKeyConsonant(target)

                val nowMedial = composer.medial
                if (
                    jongseongFlickEnabled &&
                    composer.trail == null &&
                    nowMedial is Medial.Vowel &&
                    target in HangulConstants.trailIndex
                ) {
                    composer.setTrail(target)
                }
            }
            is FlickRelease.OnVowel -> composer.applyElementIfOpen(release.element)
            FlickRelease.OnNextSyllableKey -> {
                commitText.append(composer.render())
                composer.clear()
            }
            FlickRelease.Neutral -> {}
        }

        return CompositionResult(commitText.toString(), composer.render())
    }

    fun clearWindow() {
        lastTapJamo = null
        lastTapAtMs = null
    }

    fun snapshot(): Snapshot = Snapshot(lastTapJamo, lastTapAtMs)

    fun restore(snapshot: Snapshot) {
        lastTapJamo = snapshot.lastTapJamo
        lastTapAtMs = snapshot.lastTapAtMs
    }

    private fun sameKey(composingLead: Char, jamo: Char): Boolean =
        composingLead == jamo || HangulConstants.SINGLE_OF[composingLead] == jamo

    private fun baseVowelOf(direction: GestureDirection): Char = when (direction) {
        GestureDirection.RIGHT -> 'ㅏ'
        GestureDirection.LEFT -> 'ㅓ'
        GestureDirection.UP -> 'ㅗ'
        GestureDirection.DOWN -> 'ㅜ'
        GestureDirection.UP_LEFT, GestureDirection.UP_RIGHT -> 'ㅡ'
        GestureDirection.DOWN_LEFT, GestureDirection.DOWN_RIGHT -> 'ㅣ'
    }
}

internal fun requireKeyConsonant(jamo: Char) {
    require(jamo in HangulConstants.KEY_CONSONANTS) { "Not a Hangul consonant key jamo: $jamo" }
}