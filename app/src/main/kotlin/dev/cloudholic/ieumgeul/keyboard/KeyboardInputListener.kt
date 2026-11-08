package dev.cloudholic.ieumgeul.keyboard

import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind

/** Semantic input and stateless preview callbacks emitted by [KeyboardView]. */
interface KeyboardInputListener {
    fun onConsonantTap(jamo: Char, timestampMs: Long)
    fun onConsonantFlick(jamo: Char, direction: GestureDirection, release: FlickRelease)
    fun onVowelElementTap(element: VowelElement)
    fun onIeuTap(timestampMs: Long)
    fun onDirectVowelTap(jamo: Char)
    fun onDubeolsikConsonantTap(jamo: Char)
    fun onDubeolsikVowelTap(jamo: Char)
    fun onCommitLiteral(text: String)
    fun onModeSwitchTap()
    fun onModeSwitchFlick(direction: GestureDirection)
    fun onSelectMode(targetMode: KeyboardMode)
    fun onShiftTap(timestampMs: Long)
    fun onEnglishCaseToggle()
    fun onReturnToBaseTap()
    fun onEnterTap()
    fun onBackspaceTap()
    fun onHideKeyboardRequest()
    fun onOpenSymbolBoard()
    fun onOpenMacroPanel(kind: MacroPanelKind)
    fun onEditMacroSlot(kind: MacroPanelKind, index: Int)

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