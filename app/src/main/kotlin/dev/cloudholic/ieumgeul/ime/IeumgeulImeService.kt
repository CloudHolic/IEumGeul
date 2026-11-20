package dev.cloudholic.ieumgeul.ime

import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import dev.cloudholic.ieumgeul.data.AppSettings
import dev.cloudholic.ieumgeul.data.MacroStore
import dev.cloudholic.ieumgeul.data.SettingsRepository
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.HangulEngineSettings
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.keyboard.HangulTypingListener
import dev.cloudholic.ieumgeul.keyboard.KeyboardListeners
import dev.cloudholic.ieumgeul.keyboard.KeyboardPanelListener
import dev.cloudholic.ieumgeul.keyboard.KeyboardView
import dev.cloudholic.ieumgeul.keyboard.QuickMenuOverlay
import dev.cloudholic.ieumgeul.keyboard.TextEditingListener
import dev.cloudholic.ieumgeul.model.AlphaSymbolLayouts
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.PortraitEnglishVariant
import dev.cloudholic.ieumgeul.model.PortraitNumberVariant
import dev.cloudholic.ieumgeul.model.QwertyAlphaLayouts
import dev.cloudholic.ieumgeul.model.QwertyHangulLayouts
import dev.cloudholic.ieumgeul.model.ShiftState
import dev.cloudholic.ieumgeul.model.buildMacroPanelLayout
import dev.cloudholic.ieumgeul.settings.MacroEditorActivity
import dev.cloudholic.ieumgeul.settings.SettingsActivity
import dev.cloudholic.ieumgeul.settings.UsageTipsActivity

/** Android IME entry point bridging [KeyboardView], [CompositionSession], and [KeyboardModeState]. */
class IeumgeulImeService : InputMethodService(),
    HangulTypingListener,
    TextEditingListener,
    KeyboardPanelListener {

    private val macroStore by lazy { MacroStore(this) }
    private val feedbackController by lazy { FeedbackController(this) }
    private val settingsRepository by lazy { SettingsRepository(this) }

    private val compositionSession = CompositionSession(
        inputConnection = { currentInputConnection },
        onComposingChanged = { active -> keyboardView?.setComposingActive(active) },
    )
    private val modeState = KeyboardModeState(
        flushComposition = { compositionSession.flushForModeSwitch() },
        onStateChanged = { syncKeyboardViewState() },
    )

    private var appSettings = AppSettings()

    private var keyboardView: KeyboardView? = null
    private var quickMenuOverlay: QuickMenuOverlay? = null

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreate() {
        super.onCreate()

        appSettings = settingsRepository.snapshot()
        applySessionSettings()
    }

    override fun onCreateInputView(): View {
        val keyboard = KeyboardView(this).also { view ->
            view.listeners = KeyboardListeners(
                typing = this,
                editing = this,
                mode = modeState,
                panels = this,
                feedback = feedbackController,
                preview = compositionSession,
            )
            keyboardView = view

            applyKeyboardSettings()
            syncKeyboardViewState()
        }
        val overlay = QuickMenuOverlay(this).also { quickMenu ->
            quickMenu.onOpenTips = {
                startActivity(
                    Intent(this, UsageTipsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }

            quickMenu.onEditPhrases = {
                if (modeState.activeMode == KeyboardMode.HANGUL) {
                    modeState.openMacroPanel(MacroPanelKind.USER)
                }
            }

            quickMenu.onOpenSettings = { onOpenSettings() }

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

        appSettings = settingsRepository.snapshot()
        applySessionSettings()

        compositionSession.resetForInputStart()
        modeState.normalizeForInputStart()

        applyKeyboardSettings()
        syncKeyboardViewState()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboardView?.dismissPopup()
        quickMenuOverlay?.hide()
        compositionSession.finishForInputEnd()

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

        compositionSession.onSelectionChanged(newSelStart, newSelEnd, candidatesStart, candidatesEnd)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            modeState.normalizeForLandscape()
        }

        keyboardView?.refreshTheme()
        syncKeyboardViewState()
    }

    override fun onDestroy() {
        feedbackController.release()
        super.onDestroy()
    }

    override fun onConsonantTap(jamo: Char, timestampMs: Long) =
        compositionSession.tapConsonant(jamo, timestampMs)

    override fun onConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ) = compositionSession.flickConsonant(jamo, direction, release)

    override fun onVowelElementTap(element: VowelElement) =
        compositionSession.tapVowelElement(element)

    override fun onIeuTap(timestampMs: Long) =
        compositionSession.tapIeuKey(timestampMs)

    override fun onDirectVowelTap(jamo: Char) {
        compositionSession.tapVowel(jamo)

        if (modeState.activeMode == KeyboardMode.HANGUL_VOWEL && appSettings.autoRestoreHangul) {
            modeState.switchToMode(KeyboardMode.HANGUL)
        }
    }

    override fun onDubeolsikConsonantTap(jamo: Char) {
        compositionSession.tapDubeolsikConsonant(jamo)
        modeState.consumeOneShotShift()
    }

    override fun onDubeolsikVowelTap(jamo: Char) {
        compositionSession.tapDubeolsikVowel(jamo)
        modeState.consumeOneShotShift()
    }

    override fun onCommitLiteral(text: String) {
        compositionSession.commitLiteral(text)
        modeState.consumeOneShotShift()

        if ((modeState.activeMode == KeyboardMode.SYMBOL_BOARD || modeState.activeMode == KeyboardMode.MACRO_PANEL) && appSettings.autoRestoreHangul) {
            modeState.switchToMode(KeyboardMode.HANGUL)
        }
    }

    override fun onEnterTap() {
        if (compositionSession.isComposing) {
            compositionSession.finishComposing()
            return
        }

        if (!sendDefaultEditorAction(true)) {
            sendKeyChar('\n')
        }
    }

    override fun onBackspaceTap() {
        if (compositionSession.backspace()) return

        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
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
            GestureDirection.RIGHT -> compositionSession.finishComposing()
            else -> {}
        }
    }

    override fun onBackspaceFlick(direction: GestureDirection) {
        val ic = currentInputConnection ?: return

        when (direction) {
            GestureDirection.LEFT -> InputConnectionHelper.deleteWordBeforeCursor(ic)
            GestureDirection.UP -> InputConnectionHelper.deleteLineBeforeCursor(ic)
            GestureDirection.RIGHT -> sendDownUpKeyEvents(KeyEvent.KEYCODE_FORWARD_DEL)
            else -> {}
        }
    }

    override fun onHideKeyboardRequest() {
        requestHideSelf(0)
    }

    override fun onMenuTap() {
        val overlay = quickMenuOverlay ?: return
        if (overlay.isShowing()) overlay.hide() else overlay.show()
    }

    override fun onOpenSettings() {
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onMenuFlick(direction: GestureDirection) {
        when (direction) {
            GestureDirection.UP -> VoiceImeSwitcher.switch(this)
            GestureDirection.LEFT ->
                startActivity(
                    Intent(this, UsageTipsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            else -> {}
        }
    }

    override fun onOpenSymbolBoard() {
        modeState.openSymbolBoard()
    }

    override fun onOpenMacroPanel(kind: MacroPanelKind) {
        modeState.openMacroPanel(kind)
    }

    override fun onEditMacroSlot(kind: MacroPanelKind, index: Int) {
        startActivity(
            MacroEditorActivity.createIntent(this, kind, index)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SPACE && event?.isShiftPressed == true) {
            modeState.switchToMode(
                if (modeState.activeMode.isHangul) KeyboardMode.ENGLISH_LOWER else KeyboardMode.HANGUL
            )
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun applySessionSettings() {
        compositionSession.updateEngineSettings(
            HangulEngineSettings(
                diagonalFlickEnabled = appSettings.diagonalFlickEnabled,
                jongseongFlickEnabled = appSettings.jongseongFlickEnabled,
            )
        )
        feedbackController.settings = appSettings.feedback
    }

    private fun applyKeyboardSettings() {
        keyboardView?.applyFlickSensitivity(appSettings.flickSensitivity)
        keyboardView?.applyLayoutScale(appSettings.keyboardScale, appSettings.keyboardOffset)
        keyboardView?.refreshTheme(appSettings.themePreset)
    }

    private fun resolveActiveLayout(): KeyboardLayout {
        val base = resolveBaseLayout()
        return base.copy(utilityRow = appSettings.utilityRowOrder.reorder(base.utilityRow))
    }

    private fun resolveBaseLayout(): KeyboardLayout {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (isLandscape) {
            return when (modeState.activeMode) {
                KeyboardMode.HANGUL, KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL ->
                    QwertyHangulLayouts.hangul(modeState.shiftState, landscape = true)
                KeyboardMode.ENGLISH_LOWER ->
                    QwertyAlphaLayouts.english(modeState.shiftState, landscape = true)
                KeyboardMode.ENGLISH_UPPER ->
                    QwertyAlphaLayouts.english(ShiftState.CAPS_LOCK, landscape = true)
                KeyboardMode.NUMBER, KeyboardMode.SYMBOL_1 ->
                    QwertyAlphaLayouts.number(secondPage = modeState.numberQwertySecondPage, landscape = true)
                KeyboardMode.SYMBOL_2 ->
                    QwertyAlphaLayouts.number(secondPage = true, landscape = true)
            }
        }

        return when (modeState.activeMode) {
            KeyboardMode.HANGUL ->
                HangulLayouts.consonantLayout(appSettings.hangulVariant, appSettings.cheonjiinVowelKey, modeState.shiftState)
            KeyboardMode.HANGUL_VOWEL -> HangulLayouts.hangulVowelOnly5x3
            KeyboardMode.SYMBOL_BOARD -> HangulLayouts.symbolBoard5x4
            KeyboardMode.MACRO_PANEL -> {
                // activeMacroPanel is always set by openMacroPanel before entering this mode.
                val kind = modeState.activeMacroPanel ?: MacroPanelKind.HAPPY
                buildMacroPanelLayout(kind, macroStore.slots(kind))
            }
            KeyboardMode.ENGLISH_LOWER -> when (appSettings.englishVariant) {
                PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcLower5x3
                PortraitEnglishVariant.QWERTY -> QwertyAlphaLayouts.english(modeState.shiftState, landscape = false)
            }
            KeyboardMode.ENGLISH_UPPER -> when (appSettings.englishVariant) {
                PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcUpper5x3
                PortraitEnglishVariant.QWERTY -> QwertyAlphaLayouts.english(ShiftState.CAPS_LOCK, landscape = false)
            }
            KeyboardMode.NUMBER -> when (appSettings.numberVariant) {
                PortraitNumberVariant.NUMBER_123 -> AlphaSymbolLayouts.number5x3
                PortraitNumberVariant.QWERTY -> QwertyAlphaLayouts.number(secondPage = modeState.numberQwertySecondPage, landscape = false)
            }
            KeyboardMode.SYMBOL_1 -> AlphaSymbolLayouts.symbol1_5x3
            KeyboardMode.SYMBOL_2 -> AlphaSymbolLayouts.symbol2_5x3
        }
    }

    private fun syncKeyboardViewState() {
        keyboardView?.let { view ->
            view.previewMode = appSettings.previewMode
            view.diagonalFlickEnabled = compositionSession.diagonalFlickEnabled
            view.qwertyFlickEnabled = appSettings.qwertyFlickEnabled
            view.activeMode = modeState.activeMode
            view.layout = resolveActiveLayout()
            view.setComposingActive(compositionSession.isComposing)
        }
    }
}