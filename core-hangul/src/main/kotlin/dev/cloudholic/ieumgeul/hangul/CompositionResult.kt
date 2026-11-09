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