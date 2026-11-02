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
import dev.cloudholic.ieumgeul.keyboard.KeyboardInputListener
import dev.cloudholic.ieumgeul.keyboard.KeyboardView
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.PortraitHangulVariant
import dev.cloudholic.ieumgeul.model.PreviewMode

/** Android IME entry point bridging [KeyboardView], [HangulEngine], and [InputConnection]. */
class IeumgeulImeService : InputMethodService(), KeyboardInputListener {

    private val hangulEngine = HangulEngine()
    private var keyboardView: KeyboardView? = null
    private var composingSpanObserved = false

    private var portraitHangulVariant: PortraitHangulVariant = PortraitHangulVariant.CHEONJIIN
    private var cheonjiinVowelKey: Boolean = false
    private var autoRestoreHangul: Boolean = true
    private var previewMode: PreviewMode = PreviewMode.PREVIEW_AND_GUIDE
    private var showingVowelOnlyPanel: Boolean = false

    override fun onCreateInputView(): View {
        return KeyboardView(this).also { view ->
            view.listener = this
            keyboardView = view
            syncKeyboardViewState()
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)

        hangulEngine.finishComposing()
        composingSpanObserved = false
        showingVowelOnlyPanel = false
        syncKeyboardViewState()
        keyboardView?.refreshTheme()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboardView?.dismissPopup()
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
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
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

    override fun onConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ) {
        applyComposition(hangulEngine.flickConsonant(jamo, direction, release))
    }

    override fun onVowelElementTap(element: VowelElement) {
        applyComposition(hangulEngine.tapVowelElement(element))
    }

    override fun onIeuTap(timestampMs: Long) {
        applyComposition(hangulEngine.tapIeuKey(timestampMs))
    }

    override fun onDirectVowelTap(jamo: Char) {
        applyComposition(hangulEngine.tapVowel(jamo))
        if (showingVowelOnlyPanel && autoRestoreHangul) {
            showingVowelOnlyPanel = false
            syncKeyboardViewState()
        }
    }

    override fun onCommitLiteral(text: String) {
        val ic = currentInputConnection ?: return
        val flushed = hangulEngine.finishComposing()

        composingSpanObserved = false
        ic.commitText(flushed.commitText + text, 1)
        keyboardView?.setComposingActive(false)
    }

    override fun onModeSwitchTap() {
        if (showingVowelOnlyPanel) {
            showingVowelOnlyPanel = false
            syncKeyboardViewState()
        }
    }

    override fun onModeSwitchFlick(direction: GestureDirection) {
        if (direction == GestureDirection.RIGHT) {
            showingVowelOnlyPanel = !showingVowelOnlyPanel
            syncKeyboardViewState()
        }
    }

    override fun onReturnToBaseTap() {
        if (showingVowelOnlyPanel) {
            showingVowelOnlyPanel = false
            syncKeyboardViewState()
        }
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

    override fun onPreviewConsonantTap(jamo: Char, timestampMs: Long): String =
        hangulEngine.previewTapConsonant(jamo, timestampMs)

    override fun onPreviewConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ): String = hangulEngine.previewFlickConsonant(jamo, direction, release)

    override fun onPreviewVowelElement(element: VowelElement): String =
        hangulEngine.previewTapVowelElement(element)

    override fun onPreviewIeuTap(timestampMs: Long): String =
        hangulEngine.previewTapIeuKey(timestampMs)

    override fun onPreviewDirectVowel(jamo: Char): String =
        hangulEngine.previewTapVowel(jamo)

    private fun resolveActiveLayout(): KeyboardLayout =
        if (showingVowelOnlyPanel) {
            HangulLayouts.hangulVowelOnly5x3
        } else {
            HangulLayouts.consonantLayout(portraitHangulVariant, cheonjiinVowelKey)
        }

    private fun syncKeyboardViewState() {
        keyboardView?.let { view ->
            view.previewMode = previewMode
            view.diagonalFlickEnabled = hangulEngine.settings.diagonalFlickEnabled
            view.layout = resolveActiveLayout()
            view.setComposingActive(hangulEngine.isComposing)
        }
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
