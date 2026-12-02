package dev.cloudholic.ieumgeul.hangul

/** "ㅣㅡ" key tap cycle: ㅣ → ㅡ → ㅢ within the double-tap window. */
internal class IeuKeySequencer {

    internal data class Snapshot(
        val tapAtMs: Long?,
        val streak: Int,
        val cycleActive: Boolean,
    )

    private var tapAtMs: Long? = null
    private var streak = 0
    private var cycleActive = false

    fun tap(composer: SyllableComposer, timestampMs: Long): CompositionResult {
        val commitText: String
        val prevTapAtMs = tapAtMs
        if (cycleActive && prevTapAtMs != null && timestampMs - prevTapAtMs in 0..HangulEngine.DOUBLE_TAP_TIMEOUT_MS) {
            streak += 1
            composer.setVowel(
                when ((streak - 1) % 3) {
                    0 -> 'ㅣ'
                    1 -> 'ㅡ'
                    else -> 'ㅢ'
                },
            )
            commitText = ""
        } else {
            val cycleEligible = !composer.hasMedialState && composer.trail == null
            commitText = composer.inputElement(VowelElement.I)
            streak = 1
            cycleActive = cycleEligible
        }
        tapAtMs = timestampMs
        return CompositionResult(commitText, composer.render())
    }

    fun deactivateCycle() {
        cycleActive = false
    }

    fun clearWindow() {
        tapAtMs = null
        cycleActive = false
    }

    fun snapshot(): Snapshot = Snapshot(tapAtMs, streak, cycleActive)

    fun restore(snapshot: Snapshot) {
        tapAtMs = snapshot.tapAtMs
        streak = snapshot.streak
        cycleActive = snapshot.cycleActive
    }
}
