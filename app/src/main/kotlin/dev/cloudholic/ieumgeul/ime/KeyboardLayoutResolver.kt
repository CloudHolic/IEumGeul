package dev.cloudholic.ieumgeul.ime

import dev.cloudholic.ieumgeul.data.AppSettings
import dev.cloudholic.ieumgeul.model.AlphaSymbolLayouts
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.MacroSlot
import dev.cloudholic.ieumgeul.model.PortraitEnglishVariant
import dev.cloudholic.ieumgeul.model.PortraitNumberVariant
import dev.cloudholic.ieumgeul.model.QwertyAlphaLayouts
import dev.cloudholic.ieumgeul.model.QwertyHangulLayouts
import dev.cloudholic.ieumgeul.model.ShiftState
import dev.cloudholic.ieumgeul.model.buildMacroPanelLayout

/** Picks the key layout for the active keyboard mode, user settings, and orientation. */
internal object KeyboardLayoutResolver {

    /** Resolves the layout for [mode]; [macroSlots] is queried only while the macro panel is open. */
    fun resolve(
        mode: KeyboardModeState,
        settings: AppSettings,
        landscape: Boolean,
        macroSlots: (MacroPanelKind) -> List<MacroSlot>,
    ): KeyboardLayout {
        val base = if (landscape) landscape(mode) else portrait(mode, settings, macroSlots)
        return base.copy(utilityRow = settings.utilityRowOrder.reorder(base.utilityRow))
    }

    private fun landscape(mode: KeyboardModeState): KeyboardLayout = when (mode.activeMode) {
        KeyboardMode.HANGUL, KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL ->
            QwertyHangulLayouts.hangul(mode.shiftState, landscape = true)
        KeyboardMode.ENGLISH_LOWER -> QwertyAlphaLayouts.english(mode.shiftState, landscape = true)
        KeyboardMode.ENGLISH_UPPER -> QwertyAlphaLayouts.english(ShiftState.CAPS_LOCK, landscape = true)
        KeyboardMode.NUMBER, KeyboardMode.SYMBOL_1 ->
            QwertyAlphaLayouts.number(secondPage = mode.numberQwertySecondPage, landscape = true)
        KeyboardMode.SYMBOL_2 -> QwertyAlphaLayouts.number(secondPage = true, landscape = true)
    }

    private fun portrait(
        mode: KeyboardModeState,
        settings: AppSettings,
        macroSlots: (MacroPanelKind) -> List<MacroSlot>,
    ): KeyboardLayout = when (mode.activeMode) {
        KeyboardMode.HANGUL ->
            HangulLayouts.consonantLayout(settings.hangulVariant, settings.cheonjiinVowelKey, mode.shiftState)
        KeyboardMode.HANGUL_VOWEL -> HangulLayouts.hangulVowelOnly5x3
        KeyboardMode.SYMBOL_BOARD -> HangulLayouts.symbolBoard5x4
        KeyboardMode.MACRO_PANEL -> {
            // activeMacroPanel is always set by openMacroPanel before entering this mode.
            val kind = mode.activeMacroPanel ?: MacroPanelKind.HAPPY
            buildMacroPanelLayout(kind, macroSlots(kind))
        }
        KeyboardMode.ENGLISH_LOWER -> when (settings.englishVariant) {
            PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcLower5x3
            PortraitEnglishVariant.QWERTY -> QwertyAlphaLayouts.english(mode.shiftState, landscape = false)
        }
        KeyboardMode.ENGLISH_UPPER -> when (settings.englishVariant) {
            PortraitEnglishVariant.ABC -> AlphaSymbolLayouts.abcUpper5x3
            PortraitEnglishVariant.QWERTY -> QwertyAlphaLayouts.english(ShiftState.CAPS_LOCK, landscape = false)
        }
        KeyboardMode.NUMBER -> when (settings.numberVariant) {
            PortraitNumberVariant.NUMBER_123 -> AlphaSymbolLayouts.number5x3
            PortraitNumberVariant.QWERTY ->
                QwertyAlphaLayouts.number(secondPage = mode.numberQwertySecondPage, landscape = false)
        }
        KeyboardMode.SYMBOL_1 -> AlphaSymbolLayouts.symbol1_5x3
        KeyboardMode.SYMBOL_2 -> AlphaSymbolLayouts.symbol2_5x3
    }
}