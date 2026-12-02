package dev.cloudholic.ieumgeul.ime

import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import dev.cloudholic.ieumgeul.R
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
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.settings.MacroEditorActivity
import dev.cloudholic.ieumgeul.settings.MacroManagerActivity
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
    private var enterActionLabel: String? = null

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
            quickMenu.applyPalette(keyboard.currentPalette)
            keyboard.onPaletteChanged = { quickMenu.applyPalette(it) }

            quickMenu.onOpenTips = { startAppActivity(Intent(this, UsageTipsActivity::class.java)) }
            quickMenu.onEditPhrases = { startAppActivity(Intent(this, MacroManagerActivity::class.java) )}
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
        if (!restarting && editorInfo != null) {
            modeState.applyEditorInputType(editorInfo.inputType)
        }
        enterActionLabel = resolveEnterActionLabel(editorInfo)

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

        syncKeyboardViewState()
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
            GestureDirection.DOWN -> {
                compositionSession.finishComposing()
                sendKeyChar('\n')
            }
            GestureDirection.UP -> onCommitLiteral(" ")
            GestureDirection.LEFT -> onBackspaceTap()
            GestureDirection.RIGHT -> compositionSession.finishComposing()
            else -> {}
        }
    }

    override fun onBackspaceFlick(direction: GestureDirection) {
        val ic = currentInputConnection ?: return

        when (direction) {
            GestureDirection.LEFT -> {
                compositionSession.finishComposing()
                InputConnectionHelper.deleteWordBeforeCursor(ic)
            }
            GestureDirection.UP -> {
                compositionSession.finishComposing()
                InputConnectionHelper.deleteLineBeforeCursor(ic)
            }
            GestureDirection.RIGHT -> {
                compositionSession.finishComposing()
                sendDownUpKeyEvents(KeyEvent.KEYCODE_FORWARD_DEL)
            }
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
        startAppActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun onSwitchVoiceInput() {
        VoiceImeSwitcher.switch(this)
    }

    override fun onMenuFlick(direction: GestureDirection) {
        when (direction) {
            GestureDirection.UP -> VoiceImeSwitcher.switch(this)
            GestureDirection.LEFT -> startAppActivity(Intent(this, UsageTipsActivity::class.java))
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
        startAppActivity(MacroEditorActivity.createIntent(this, kind, index))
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

    private fun startAppActivity(intent: Intent) {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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

    private fun resolveActiveLayout(): KeyboardLayout = KeyboardLayoutResolver.resolve(
        mode = modeState,
        settings = appSettings,
        landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
        macroSlots = { macroStore.slots(it) },
    )

    private fun resolveEnterActionLabel(editorInfo: EditorInfo?): String? {
        if (editorInfo == null) return null
        if (editorInfo.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return null

        return when (editorInfo.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> getString(R.string.key_enter_go)
            EditorInfo.IME_ACTION_SEARCH -> getString(R.string.key_enter_search)
            EditorInfo.IME_ACTION_SEND -> getString(R.string.key_enter_send)
            EditorInfo.IME_ACTION_NEXT -> getString(R.string.key_enter_next)
            EditorInfo.IME_ACTION_DONE -> getString(R.string.key_enter_done)
            else -> null
        }
    }

    private fun syncKeyboardViewState() {
        keyboardView?.let { view ->
            view.previewMode = appSettings.previewMode
            view.diagonalFlickEnabled = compositionSession.diagonalFlickEnabled
            view.qwertyFlickEnabled = appSettings.qwertyFlickEnabled
            view.activeMode = modeState.activeMode
            view.enterActionLabel = enterActionLabel
            view.layout = resolveActiveLayout()
            view.setComposingActive(compositionSession.isComposing)
        }
    }
}