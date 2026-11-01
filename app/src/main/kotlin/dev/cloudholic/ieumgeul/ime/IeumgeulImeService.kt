package dev.cloudholic.ieumgeul.ime

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import dev.cloudholic.ieumgeul.hangul.BackspaceResult
import dev.cloudholic.ieumgeul.hangul.CompositionResult
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.HangulEngine
import dev.cloudholic.ieumgeul.hangul.VowelElement

/** Android IME entry point bridging [KeyboardView], [HangulEngine], and [InputConnection]. */
class IeumgeulImeService : InputMethodService(), KeyboardInputListener {

    private val hangulEngine = HangulEngine()
    private var keyboardView: KeyboardView? = null
    private var composingSpanObserved = false

    override fun onCreateInputView(): View {
        return KeyboardView(this).also { view ->
            view.listener = this
            view.setComposingActive(hangulEngine.isComposing)
            keyboardView = view
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)

        hangulEngine.finishComposing()
        composingSpanObserved = false
        keyboardView?.let { view ->
            view.setComposingActive(false)
            view.refreshTheme()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (hangulEngine.isComposing) {
            hangulEngine.finishComposing()
            composingSpanObserved = false
            currentInputConnection?.finishComposingText()
            keyboardView?.setComposingActive(false)
        }

        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd
        )

        if (!hangulEngine.isComposing) {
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
            hangulEngine.finishComposing()
            composingSpanObserved = false
            currentInputConnection?.finishComposingText()
            keyboardView?.setComposingActive(false)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        keyboardView?.refreshTheme()
    }

    override fun onConsonantTap(jamo: Char, timestampMs: Long) {
        applyComposition(hangulEngine.tapConsonant(jamo, timestampMs))
    }

    override fun onConsonantFlick(jamo: Char, direction: GestureDirection, release: FlickRelease) {
        applyComposition(hangulEngine.flickConsonant(jamo, direction, release))
    }

    override fun onVowelElementTap(element: VowelElement) {
        applyComposition(hangulEngine.tapVowelElement(element))
    }

    override fun onCommitLiteral(text: String) {
        val ic = currentInputConnection ?: return
        val flushed = hangulEngine.finishComposing()

        composingSpanObserved = false
        ic.commitText(flushed.commitText + text, 1)
        keyboardView?.setComposingActive(false)
    }

    override fun onEnterTap() {
        if (hangulEngine.isComposing) {
            applyComposition(hangulEngine.finishComposing())
            return
        }

        if (!sendDefaultEditorAction(true)) {
            sendKeyChar('\n')
        }
    }

    override fun onBackspaceTap() {
        val ic = currentInputConnection ?: return

        when (val result = hangulEngine.backspace()) {
            is BackspaceResult.Composing -> {
                if (result.composingText.isEmpty()) {
                    composingSpanObserved = false
                    ic.commitText("", 1)
                } else {
                    ic.setComposingText(result.composingText, 1)
                }

                keyboardView?.setComposingActive(hangulEngine.isComposing)
            }

            BackspaceResult.NotHandled -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) {
                    ic.commitText("", 1)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                }
            }
        }
    }

    override fun onHideKeyboardRequest() {
        requestHideSelf(0)
    }

    private fun applyComposition(result: CompositionResult) {
        val ic = currentInputConnection ?: return
        if (result.commitText.isEmpty() && result.composingText.isEmpty()) {
            keyboardView?.setComposingActive(hangulEngine.isComposing)
            return
        }
        if (result.composingText.isEmpty()) {
            composingSpanObserved = false
        }

        ic.beginBatchEdit()

        try {
            if (result.commitText.isNotEmpty()) {
                ic.commitText(result.commitText, 1)
            }

            if (result.composingText.isNotEmpty()) {
                ic.setComposingText(result.composingText, 1)
            }
        } finally {
            ic.endBatchEdit()
        }

        keyboardView?.setComposingActive(hangulEngine.isComposing)
    }
}
