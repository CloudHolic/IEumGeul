package dev.cloudholic.ieumgeul.hangul

/** Standard 2-set (두벌식) tap semantics over a [SyllableComposer]. */
internal object DubeolsikStrokes {

    /** Consonant input without double-tap tense conversion. */
    fun tapConsonant(composer: SyllableComposer, jamo: Char): CompositionResult {
        requireKeyConsonant(jamo)

        val commitText = StringBuilder()
        val currentLead = composer.lead
        val currentMedial = composer.medial

        when {
            currentLead == null -> {
                if (currentMedial != Medial.None) commitText.append(composer.render())

                composer.restartWith(jamo)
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
                val compound = HangulConstants.COMPOUND_TRAIL_OF[checkNotNull(composer.trail) to jamo]
                if (compound != null) {
                    composer.setTrail(compound)
                } else {
                    commitText.append(composer.render())
                    composer.restartWith(jamo)
                }
            }
        }

        return CompositionResult(commitText.toString(), composer.render())
    }

    /** Vowel input supporting compound vowel pairs (ㅘ, ㅝ, ㅢ, etc.). */
    fun tapVowel(composer: SyllableComposer, jamo: Char): CompositionResult {
        require(jamo in HangulConstants.vowelIndex) { "Not a Hangul vowel jamo: $jamo" }

        val commitText = StringBuilder()
        val currentMedial = composer.medial

        when {
            composer.trail != null -> {
                composer.beginLiaison(commitText)
                composer.setVowel(jamo)
            }
            currentMedial == Medial.None -> {
                composer.setVowel(jamo)
            }
            currentMedial is Medial.Vowel -> {
                val compound = HangulConstants.DUBEOLSIK_COMPOUND_VOWEL_OF[currentMedial.jamo to jamo]
                if (compound != null) {
                    composer.setVowel(compound)
                } else {
                    commitText.append(composer.render())
                    composer.clear()
                    composer.setVowel(jamo)
                }
            }
            else -> {
                commitText.append(composer.render())
                composer.clear()
                composer.setVowel(jamo)
            }
        }

        return CompositionResult(commitText.toString(), composer.render())
    }
}