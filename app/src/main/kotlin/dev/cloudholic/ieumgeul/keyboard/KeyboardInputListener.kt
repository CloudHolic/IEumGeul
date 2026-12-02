package dev.cloudholic.ieumgeul.keyboard

import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind

/** Hangul jamo input and immediate literal commit callbacks. */
interface HangulTypingListener {
    fun onConsonantTap(jamo: Char, timestampMs: Long)
    fun onConsonantFlick(jamo: Char, direction: GestureDirection, release: FlickRelease)
    fun onVowelElementTap(element: VowelElement)
    fun onIeuTap(timestampMs: Long)
    fun onDirectVowelTap(jamo: Char)
    fun onDubeolsikConsonantTap(jamo: Char)
    fun onDubeolsikVowelTap(jamo: Char)
    fun onCommitLiteral(text: String)
}

/** Editor manipulation callbacks (enter, delete, cursor flicks). */
interface TextEditingListener {
    fun onEnterTap()
    fun onBackspaceTap()
    fun onSpaceFlick(direction: GestureDirection)
    fun onEnterFlick(direction: GestureDirection)
    fun onBackspaceFlick(direction: GestureDirection)
}

/** Keyboard mode, shift, and case transition callbacks. */
interface KeyboardModeListener {
    fun onModeSwitchTap()
    fun onModeSwitchFlick(direction: GestureDirection)
    fun onSelectMode(targetMode: KeyboardMode)
    fun onShiftTap(timestampMs: Long)
    fun onEnglishCaseToggle()
    fun onReturnToBaseTap()
}

/** Menu, panel, and hide callbacks for keyboard-level UI. */
interface KeyboardPanelListener {
    fun onOpenSettings()
    fun onSwitchVoiceInput()
    fun onHideKeyboardRequest()
    fun onMenuTap()
    fun onMenuFlick(direction: GestureDirection)
    fun onOpenSymbolBoard()
    fun onOpenMacroPanel(kind: MacroPanelKind)
    fun onEditMacroSlot(kind: MacroPanelKind, index: Int)
}

/** Tactile/audio feedback triggers for key touch-down and flick lock. */
interface KeyFeedbackListener {
    fun onKeyTouchStart()
    fun onFlickEngaged()
}

/** Stateless preview text queries for the active stroke. */
interface PreviewTextResolver {
    fun onPreviewConsonantTap(jamo: Char, timestampMs: Long): String
    fun onPreviewConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ): String
    fun onPreviewVowelElement(element: VowelElement): String
    fun onPreviewIeuTap(timestampMs: Long): String
    fun onPreviewDirectVowel(jamo: Char): String
    fun onPreviewDubeolsikConsonant(jamo: Char): String
    fun onPreviewDubeolsikVowel(jamo: Char): String
}

/** Listener groups dispatched by [KeyboardView] and its stroke components. */
data class KeyboardListeners(
    val typing: HangulTypingListener,
    val editing: TextEditingListener,
    val mode: KeyboardModeListener,
    val panels: KeyboardPanelListener,
    val feedback: KeyFeedbackListener,
    val preview: PreviewTextResolver,
)