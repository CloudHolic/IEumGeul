package dev.cloudholic.ieumgeul.ime

import android.view.inputmethod.InputConnection
import dev.cloudholic.ieumgeul.hangul.BackspaceResult
import dev.cloudholic.ieumgeul.hangul.CompositionResult
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.HangulEngine
import dev.cloudholic.ieumgeul.hangul.HangulEngineSettings
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.keyboard.PreviewTextResolver

/** Bridges [HangulEngine] outcomes to the [InputConnection] and tracks the composing span. */
internal class CompositionSession(
    private val inputConnection: () -> InputConnection?,
    private val onComposingChanged: (Boolean) -> Unit,
) : PreviewTextResolver {

    private val engine = HangulEngine()
    private var composingSpanObserved = false

    val isComposing: Boolean
        get() = engine.isComposing

    val diagonalFlickEnabled: Boolean
        get() = engine.settings.diagonalFlickEnabled

    fun updateEngineSettings(settings: HangulEngineSettings) {
        engine.settings = settings
    }

    fun tapConsonant(jamo: Char, timestampMs: Long) =
        applyComposition(engine.tapConsonant(jamo, timestampMs))

    fun flickConsonant(jamo: Char, direction: GestureDirection, release: FlickRelease) =
        applyComposition(engine.flickConsonant(jamo, direction, release))

    fun tapVowelElement(element: VowelElement) =
        applyComposition(engine.tapVowelElement(element))

    fun tapIeuKey(timestampMs: Long) =
        applyComposition(engine.tapIeuKey(timestampMs))

    fun tapVowel(jamo: Char) =
        applyComposition(engine.tapVowel(jamo))

    fun tapDubeolsikConsonant(jamo: Char) =
        applyComposition(engine.tapDubeolsikConsonant(jamo))

    fun tapDubeolsikVowel(jamo: Char) =
        applyComposition(engine.tapDubeolsikVowel(jamo))

    fun commitLiteral(text: String) {
        val ic = inputConnection() ?: return
        val flushed = engine.finishComposing()

        composingSpanObserved = false
        ic.commitText(flushed.commitText + text, 1)
        onComposingChanged(false)
    }

    fun finishComposing() =
        applyComposition(engine.finishComposing())

    /** Engine-aware backspace; returns false when the caller must delete around the cursor itself. */
    fun backspace(): Boolean {
        val ic = inputConnection() ?: return true

        return when (val result = engine.backspace()) {
            is BackspaceResult.Composing -> {
                if (result.composingText.isEmpty()) {
                    composingSpanObserved = false
                    ic.commitText("", 1)
                } else {
                    ic.setComposingText(result.composingText, 1)
                }

                onComposingChanged(engine.isComposing)
                true
            }
            BackspaceResult.NotHandled -> false
        }
    }

    fun flushForModeSwitch() {
        if (engine.isComposing) {
            applyComposition(engine.finishComposing())
        }
        composingSpanObserved = false
    }

    fun resetForInputStart() {
        engine.finishComposing()
        composingSpanObserved = false
    }

    fun finishForInputEnd() {
        if (engine.isComposing) {
            engine.finishComposing()
            composingSpanObserved = false
            inputConnection()?.finishComposingText()
            onComposingChanged(false)
        }
    }

    fun onSelectionChanged(
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        if (!engine.isComposing) {
            composingSpanObserved = false
            return
        }

        val movedOutsideComposing = if (candidatesStart != -1 && candidatesEnd != -1) {
            composingSpanObserved = true
            newSelStart != candidatesEnd || newSelEnd != candidatesEnd
        } else {
            composingSpanObserved || newSelStart != newSelEnd
        }

        if (movedOutsideComposing) {
            engine.finishComposing()
            composingSpanObserved = false
            inputConnection()?.finishComposingText()
            onComposingChanged(false)
        }
    }

    override fun onPreviewConsonantTap(jamo: Char, timestampMs: Long): String =
        engine.previewTapConsonant(jamo, timestampMs)

    override fun onPreviewConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ): String = engine.previewFlickConsonant(jamo, direction, release)

    override fun onPreviewVowelElement(element: VowelElement): String =
        engine.previewTapVowelElement(element)

    override fun onPreviewIeuTap(timestampMs: Long): String =
        engine.previewTapIeuKey(timestampMs)

    override fun onPreviewDirectVowel(jamo: Char): String =
        engine.previewTapVowel(jamo)

    override fun onPreviewDubeolsikConsonant(jamo: Char): String =
        engine.previewTapDubeolsikConsonant(jamo)

    override fun onPreviewDubeolsikVowel(jamo: Char): String =
        engine.previewTapDubeolsikVowel(jamo)

    private fun applyComposition(result: CompositionResult) {
        val ic = inputConnection() ?: return
        if (result.commitText.isEmpty() && result.composingText.isEmpty()) {
            onComposingChanged(engine.isComposing)
            return
        }
        if (result.composingText.isEmpty()) {
            composingSpanObserved = false
        }

        val commitText = result.commitText
        val composingText = result.composingText
        val batched = commitText.isNotEmpty() && composingText.isNotEmpty()
        if (batched) ic.beginBatchEdit()

        try {
            if (commitText.isNotEmpty()) {
                ic.commitText(commitText, 1)
            }

            if (composingText.isNotEmpty()) {
                ic.setComposingText(composingText, 1)
            }
        } finally {
            if (batched) ic.endBatchEdit()
        }

        onComposingChanged(engine.isComposing)
    }
}