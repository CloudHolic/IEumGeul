package dev.cloudholic.ieumgeul.ime

import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.data.MacroStore
import dev.cloudholic.ieumgeul.hangul.BackspaceResult
import dev.cloudholic.ieumgeul.hangul.CompositionResult
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.HangulEngine
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.keyboard.KeyboardInputListener
import dev.cloudholic.ieumgeul.keyboard.KeyboardView
import dev.cloudholic.ieumgeul.keyboard.QuickMenuOverlay
import dev.cloudholic.ieumgeul.model.AlphaSymbolLayouts
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.PortraitEnglishVariant
import dev.cloudholic.ieumgeul.model.PortraitHangulVariant
import dev.cloudholic.ieumgeul.model.PortraitNumberVariant
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.model.QwertyLayouts
import dev.cloudholic.ieumgeul.model.ShiftState
import dev.cloudholic.ieumgeul.model.buildMacroPanelLayout
import dev.cloudholic.ieumgeul.settings.MacroEditorActivity

/** Android IME entry point bridging [KeyboardView], [HangulEngine], and [InputConnection]. */
class IeumgeulImeService : InputMethodService(), KeyboardInputListener {

    companion object {
        private const val SHIFT_DOUBLE_TAP_TIMEOUT_MS = 500L
        private const val MAX_LOOKBEHIND_CHARS = 1000
    }

    private val hangulEngine = HangulEngine()

    private val macroStore by lazy { MacroStore(this) }
    private val feedbackController by lazy { FeedbackController(this) }

    private var keyboardView: KeyboardView? = null
    private var quickMenuOverlay: QuickMenuOverlay? = null
    private var composingSpanObserved = false

    private var portraitHangulVariant: PortraitHangulVariant = PortraitHangulVariant.CHEONJIIN
    private var portraitEnglishVariant: PortraitEnglishVariant = PortraitEnglishVariant.ABC
    private var portraitNumberVariant: PortraitNumberVariant = PortraitNumberVariant.NUMBER_123
    private var cheonjiinVowelKey: Boolean = false
    private var qwertyFlickEnabled: Boolean = true
    private var autoRestoreHangul: Boolean = true
    private var previewMode: PreviewMode = PreviewMode.PREVIEW_AND_GUIDE

    private var activeMode: KeyboardMode = KeyboardMode.HANGUL
    private var shiftState: ShiftState = ShiftState.OFF
    private var lastShiftTapAtMs: Long = Long.MIN_VALUE
    private var numberQwertySecondPage: Boolean = false
    private var activeMacroPanel: MacroPanelKind? = null

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val keyboard = KeyboardView(this).also { view ->
            view.listener = this
            keyboardView = view

            syncKeyboardViewState()
        }
        val overlay = QuickMenuOverlay(this).also { quickMenu ->
            quickMenu.onEditPhrases = {
                if (activeMode == KeyboardMode.HANGUL) {
                    onOpenMacroPanel(MacroPanelKind.USER)
                }
            }
            quickMenu.onCloseKeyboard = { requestHideSelf(0) }
        }

        quickMenuOverlay = overlay

        return FrameLayout(this).apply {
            addView(keyboard, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT))
            addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)

        hangulEngine.finishComposing()
        composingSpanObserved = false

        if (activeMode == KeyboardMode.HANGUL_VOWEL ||
            activeMode == KeyboardMode.SYMBOL_BOARD ||
            activeMode == KeyboardMode.MACRO_PANEL) {
            activeMode = KeyboardMode.HANGUL
            activeMacroPanel = null
        }

        if (shiftState == ShiftState.ONE_SHOT) {
            shiftState = ShiftState.OFF
        }

        syncKeyboardViewState()
        keyboardView?.refreshTheme()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboardView?.dismissPopup()
        quickMenuOverlay?.hide()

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

        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            when (activeMode) {
                KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL -> {
                    activeMode = KeyboardMode.HANGUL
                    activeMacroPanel = null
                }
                KeyboardMode.SYMBOL_1 -> {
                    activeMode = KeyboardMode.NUMBER
                    numberQwertySecondPage = false
                }
                KeyboardMode.SYMBOL_2 -> {
                    activeMode = KeyboardMode.NUMBER
                    numberQwertySecondPage = true
                }
                else -> {}
            }
        }

        keyboardView?.refreshTheme()
        syncKeyboardViewState()
    }

    override fun onDestroy() {
        feedbackController.release()
        super.onDestroy()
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

        if (activeMode == KeyboardMode.HANGUL_VOWEL && autoRestoreHangul) {
            activeMode = KeyboardMode.HANGUL
            syncKeyboardViewState()
        }
    }

    override fun onDubeolsikConsonantTap(jamo: Char) {
        applyComposition(hangulEngine.tapDubeolsikConsonant(jamo))
        consumeOneShotShift()
    }

    override fun onDubeolsikVowelTap(jamo: Char) {
        applyComposition(hangulEngine.tapDubeolsikVowel(jamo))
        consumeOneShotShift()
    }

    override fun onCommitLiteral(text: String) {
        val ic = currentInputConnection ?: return
        val flushed = hangulEngine.finishComposing()

        composingSpanObserved = false
        ic.commitText(flushed.commitText + text, 1)
        keyboardView?.setComposingActive(false)
        consumeOneShotShift()

        if ((activeMode == KeyboardMode.SYMBOL_BOARD || activeMode == KeyboardMode.MACRO_PANEL) && autoRestoreHangul) {
            switchToMode(KeyboardMode.HANGUL)
        }
    }

    override fun onModeSwitchTap() {
        switchToMode(activeMode.nextOnTap())
    }

    override fun onModeSwitchFlick(direction: GestureDirection) {
        val nextMode = activeMode.nextOnFlick(direction) ?: return
        switchToMode(nextMode)
    }

    override fun onSelectMode(targetMode: KeyboardMode) {
        switchToMode(targetMode)
    }

    override fun onShiftTap(timestampMs: Long) {
        if (activeMode == KeyboardMode.NUMBER || activeMode == KeyboardMode.SYMBOL_1 || activeMode == KeyboardMode.SYMBOL_2) {
            activeMode = KeyboardMode.NUMBER
            numberQwertySecondPage = !numberQwertySecondPage

            syncKeyboardViewState()
            return
        }

        if (activeMode == KeyboardMode.ENGLISH_UPPER) {
            activeMode = KeyboardMode.ENGLISH_LOWER
            shiftState = ShiftState.OFF
            lastShiftTapAtMs = Long.MIN_VALUE

            syncKeyboardViewState()
            return
        }

        when (shiftState) {
            ShiftState.OFF -> {
                shiftState = ShiftState.ONE_SHOT
                lastShiftTapAtMs = timestampMs
            }
            ShiftState.ONE_SHOT -> {
                shiftState = if (timestampMs - lastShiftTapAtMs <= SHIFT_DOUBLE_TAP_TIMEOUT_MS) {
                    ShiftState.CAPS_LOCK
                } else {
                    ShiftState.OFF
                }
                lastShiftTapAtMs = Long.MIN_VALUE
            }
            ShiftState.CAPS_LOCK -> {
                shiftState = ShiftState.OFF
                lastShiftTapAtMs = Long.MIN_VALUE
            }
        }

        syncKeyboardViewState()
    }

    override fun onEnglishCaseToggle() {
        switchToMode(activeMode.toggleEnglishCase())
    }

    override fun onReturnToBaseTap() {
        when (activeMode) {
            KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL -> switchToMode(KeyboardMode.HANGUL)
            else -> {}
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

    override fun onKeyTouchStart() {
        feedbackController.onKeyPress()
    }

    override fun onFlickEngaged() {
        feedbackController.onKeyFlick()
    }

    override fun onHideKeyboardRequest() {
        requestHideSelf(0)
    }

    override fun onOpenSymbolBoard() {
        if (activeMode == KeyboardMode.HANGUL) {
            switchToMode(KeyboardMode.SYMBOL_BOARD)
        }
    }

    override fun onOpenMacroPanel(kind: MacroPanelKind) {
        if (activeMode == KeyboardMode.HANGUL) {
            activeMacroPanel = kind
            switchToMode(KeyboardMode.MACRO_PANEL)
        }
    }

    override fun onEditMacroSlot(kind: MacroPanelKind, index: Int) {
        startActivity(
            MacroEditorActivity.createIntent(this, kind, index)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onMenuTap() {
        val overlay = quickMenuOverlay ?: return
        if (overlay.isShowing()) overlay.hide() else overlay.show()
    }

    override fun onMenuFlick(direction: GestureDirection) {
        if (direction == GestureDirection.UP) {
            switchToVoiceInput()
        }
    }

    override fun onSpaceFlick(direction: GestureDirection) {
        val keyCode = when (direction) {
            GestureDirection.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
            GestureDirection.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
            GestureDirection.UP -> KeyEvent.KEYCODE_DPAD_UP
            GestureDirection.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
            else -> return
        }
        sendDownUpKeyEvents(keyCode)
    }

    override fun onEnterFlick(direction: GestureDirection) {
        when (direction) {
            GestureDirection.DOWN -> sendKeyChar('\n')
            GestureDirection.UP -> onCommitLiteral(" ")
            GestureDirection.LEFT -> onBackspaceTap()
            GestureDirection.RIGHT -> applyComposition(hangulEngine.finishComposing())
            else -> {}
        }
    }

    override fun onBackspaceFlick(direction: GestureDirection) {
        val ic = currentInputConnection ?: return

        when (direction) {
            GestureDirection.LEFT -> deleteWordBeforeCursor(ic)
            GestureDirection.UP -> deleteLineBeforeCursor(ic)
            GestureDirection.RIGHT -> sendDownUpKeyEvents(KeyEvent.KEYCODE_FORWARD_DEL)
            else -> {}
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SPACE && event?.isShiftPressed == true) {
            switchToMode(if (activeMode.isHangul) KeyboardMode.ENGLISH_LOWER else KeyboardMode.HANGUL)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** Hands control to a system voice IME per spec 4.3; falls back to a guidance toast. */
    private fun switchToVoiceInput() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager

        for (imi in imm.enabledInputMethodList) {
            val voiceSubtype = imm.getEnabledInputMethodSubtypeList(imi, true)
                .firstOrNull { it.mode == "voice" }
            if (voiceSubtype != null) {
                switchInputMethod(imi.id, voiceSubtype)
                return
            }
        }

        val dedicated = imm.enabledInputMethodList.firstOrNull { imi ->
            imi.id.contains("voice", ignoreCase = true) ||
                    imi.loadLabel(packageManager).toString().contains("음성")
        }
        if (dedicated != null) {
            @Suppress("DEPRECATION")
            switchInputMethod(dedicated.id)
            return
        }

        Toast.makeText(this, R.string.voice_input_missing, Toast.LENGTH_SHORT).show()
    }

    private fun deleteWordBeforeCursor(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(MAX_LOOKBEHIND_CHARS, 0)?.toString() ?: return
        if (before.isEmpty()) return

        var end = before.length
        while (end > 0 && before[end - 1].isWhitespace()) end--
        if (end == 0) {
            ic.deleteSurroundingText(before.length, 0)
            return
        }

        var start = end
        while (start > 0 && !before[start - 1].isWhitespace()) start--
        ic.deleteSurroundingText(before.length - start, 0)
    }

    private fun deleteLineBeforeCursor(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(MAX_LOOKBEHIND_CHARS, 0)?.toString() ?: return
        if (before.isEmpty()) return

        val lineStart = before.lastIndexOf('\n') + 1
        ic.deleteSurroundingText(before.length - lineStart, 0)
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

    override fun onPreviewDubeolsikConsonant(jamo: Char): String =
        hangulEngine.previewTapDubeolsikConsonant(jamo)

    override fun onPreviewDubeolsikVowel(jamo: Char): String =
        hangulEngine.previewTapDubeolsikVowel(jamo)

    private fun consumeOneShotShift() {
        if (shiftState == ShiftState.ONE_SHOT) {
            shiftState = ShiftState.OFF
            lastShiftTapAtMs = Long.MIN_VALUE
            syncKeyboardViewState()
        }
    }

    private fun switchToMode(nextMode: KeyboardMode) {
        if (activeMode == nextMode) return

        if (!nextMode.isHangul && hangulEngine.isComposing) {
            val flushed = hangulEngine.finishComposing()
            composingSpanObserved = false
            applyComposition(flushed)
        }

        activeMode = nextMode
        shiftState = ShiftState.OFF
        lastShiftTapAtMs = Long.MIN_VALUE
        numberQwertySecondPage = false

        if (nextMode != KeyboardMode.MACRO_PANEL) {
            activeMacroPanel = null
        }

        syncKeyboardViewState()
    }

    private fun resolveActiveLayout(): KeyboardLayout {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (isLandscape) {
            return when (activeMode) {
                KeyboardMode.HANGUL, KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL ->
                    QwertyLayouts.hangul(shiftState, landscape = true)
                KeyboardMode.ENGLISH_LOWER ->
                    QwertyLayouts.english(shiftState, landscape = true)
                KeyboardMode.ENGLISH_UPPER ->
                    QwertyLayouts.english(ShiftState.CAPS_LOCK, landscape = true)
                KeyboardMode.NUMBER, KeyboardMode.SYMBOL_1 ->
                    QwertyLayouts.number(secondPage = numberQwertySecondPage, landscape = true)
                KeyboardMode.SYMBOL_2 ->
                    QwertyLayouts.number(secondPage = true, landscape = true)
            }
        }

        return when (activeMode) {
            KeyboardMode.HANGUL ->
                HangulLayouts.consonantLayout(portraitHangulVariant, cheonjiinVowelKey, shiftState)
            KeyboardMode.HANGUL_VOWEL -> HangulLayouts.hangulVowelOnly5x3
            KeyboardMode.SYMBOL_BOARD -> HangulLayouts.symbolBoard5x4
            KeyboardMode.MACRO_PANEL -> {
                // activeMacroPanel is always set by onOpenMacroPanel before entering this mode.
                val kind = activeMacroPanel ?: MacroPanelKind.HAPPY
                buildMacroPanelLayout(kind, macroStore.slots(kind))
            }
            KeyboardMode.ENGLISH_LOWER -> when (portraitEnglishVariant) {
                PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcLower5x3
                PortraitEnglishVariant.QWERTY -> QwertyLayouts.english(shiftState, landscape = false)
            }
            KeyboardMode.ENGLISH_UPPER -> when (portraitEnglishVariant) {
                PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcUpper5x3
                PortraitEnglishVariant.QWERTY -> QwertyLayouts.english(ShiftState.CAPS_LOCK, landscape = false)
            }
            KeyboardMode.NUMBER -> when (portraitNumberVariant) {
                PortraitNumberVariant.NUMBER_123 -> AlphaSymbolLayouts.number5x3
                PortraitNumberVariant.QWERTY -> QwertyLayouts.number(secondPage = numberQwertySecondPage, landscape = false)
            }
            KeyboardMode.SYMBOL_1 -> AlphaSymbolLayouts.symbol1_5x3
            KeyboardMode.SYMBOL_2 -> AlphaSymbolLayouts.symbol2_5x3
        }
    }

    private fun syncKeyboardViewState() {
        keyboardView?.let { view ->
            view.previewMode = previewMode
            view.diagonalFlickEnabled = hangulEngine.settings.diagonalFlickEnabled
            view.qwertyFlickEnabled = qwertyFlickEnabled
            view.activeMode = activeMode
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
