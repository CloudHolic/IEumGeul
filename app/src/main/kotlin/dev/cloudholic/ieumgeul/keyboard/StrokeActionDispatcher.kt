package dev.cloudholic.ieumgeul.keyboard

import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.render.KeyCell

/** Pure dispatch of a finished stroke to the [KeyboardListeners] groups. */
internal object StrokeActionDispatcher {

    fun dispatch(
        action: KeyAction,
        direction: GestureDirection?,
        releaseCell: KeyCell?,
        hadLeftStart: Boolean,
        hadBackspaceResult: Boolean,
        hadSpaceResult: Boolean,
        eventTimeMs: Long,
        listeners: KeyboardListeners,
    ) {
        when (action) {
            is KeyAction.Consonant -> {
                if (direction == null) {
                    listeners.typing.onConsonantTap(action.jamo, eventTimeMs)
                } else {
                    val release = resolveFlickRelease(releaseCell, hadLeftStart)
                    listeners.typing.onConsonantFlick(action.jamo, direction, release)
                }
            }
            is KeyAction.VowelElementKey -> {
                if (direction == null) {
                    listeners.typing.onVowelElementTap(action.element)
                }
            }
            KeyAction.HangulIeuVowel -> {
                when (direction) {
                    null -> listeners.typing.onIeuTap(eventTimeMs)
                    GestureDirection.UP, GestureDirection.DOWN ->
                        listeners.typing.onVowelElementTap(VowelElement.I)
                    GestureDirection.LEFT, GestureDirection.RIGHT ->
                        listeners.typing.onVowelElementTap(VowelElement.EU)
                    GestureDirection.UP_LEFT, GestureDirection.UP_RIGHT,
                    GestureDirection.DOWN_LEFT, GestureDirection.DOWN_RIGHT ->
                        listeners.typing.onDirectVowelTap('ㅢ')
                }
            }
            KeyAction.HangulCheonjiinCompound -> {
                when (direction) {
                    null -> listeners.typing.onVowelElementTap(VowelElement.DOT)
                    GestureDirection.UP, GestureDirection.DOWN ->
                        listeners.typing.onVowelElementTap(VowelElement.I)
                    GestureDirection.LEFT, GestureDirection.RIGHT ->
                        listeners.typing.onVowelElementTap(VowelElement.EU)
                    else -> {}
                }
            }
            is KeyAction.DirectVowel -> {
                if (direction == null) {
                    listeners.typing.onDirectVowelTap(action.jamo)
                }
            }
            KeyAction.PunctuationFlick -> {
                val symbol = KeyAction.PunctuationFlick.symbolFor(direction)
                if (symbol != null) listeners.typing.onCommitLiteral(symbol)
            }
            is KeyAction.CommitText -> {
                if (direction == null) {
                    listeners.typing.onCommitLiteral(action.text)
                }
            }
            is KeyAction.NineWayFlick -> {
                listeners.typing.onCommitLiteral(action.symbolFor(direction))
            }
            is KeyAction.CaseTogglePunctuation -> {
                when (direction) {
                    null -> listeners.typing.onCommitLiteral(action.symbol)
                    GestureDirection.UP -> listeners.mode.onEnglishCaseToggle()
                    else -> {}
                }
            }
            is KeyAction.SymbolTriplet -> {
                val symbol = action.symbolFor(direction)
                if (symbol != null) listeners.typing.onCommitLiteral(symbol)
            }
            is KeyAction.QwertyHangulConsonant -> {
                when (direction) {
                    null -> listeners.typing.onDubeolsikConsonantTap(action.normal)
                    GestureDirection.UP -> listeners.typing.onDubeolsikConsonantTap(action.shifted)
                    GestureDirection.DOWN -> listeners.typing.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyHangulVowel -> {
                when (direction) {
                    null -> listeners.typing.onDubeolsikVowelTap(action.normal)
                    GestureDirection.UP -> listeners.typing.onDubeolsikVowelTap(action.shifted)
                    GestureDirection.DOWN -> listeners.typing.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyEnglishKey -> {
                when (direction) {
                    null -> listeners.typing.onCommitLiteral(action.primary.toString())
                    GestureDirection.UP -> listeners.typing.onCommitLiteral(action.upFlick.toString())
                    GestureDirection.DOWN -> listeners.typing.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyShift -> {
                if (direction == null) {
                    listeners.mode.onShiftTap(eventTimeMs)
                }
            }
            is KeyAction.QwertyModeSwitch -> {
                when (direction) {
                    null -> listeners.mode.onSelectMode(action.targetMode)
                    GestureDirection.DOWN -> listeners.panels.onHideKeyboardRequest()
                    else -> {}
                }
            }
            KeyAction.ReturnToBase -> {
                if (direction == null) {
                    listeners.mode.onReturnToBaseTap()
                }
            }
            KeyAction.Menu -> when (direction) {
                null -> listeners.panels.onMenuTap()
                GestureDirection.DOWN -> listeners.panels.onHideKeyboardRequest()
                GestureDirection.UP -> listeners.panels.onMenuFlick(GestureDirection.UP)
                GestureDirection.LEFT -> listeners.panels.onMenuFlick(GestureDirection.LEFT)
                else -> {}
            }
            KeyAction.ModeSwitch -> {
                if (direction == null) {
                    listeners.mode.onModeSwitchTap()
                } else {
                    listeners.mode.onModeSwitchFlick(direction)
                }
            }
            KeyAction.Space -> {
                if (direction == null) {
                    if (!hadSpaceResult) listeners.typing.onCommitLiteral(" ")
                } else {
                    listeners.editing.onSpaceFlick(direction)
                }
            }
            KeyAction.Enter -> {
                if (direction == null) {
                    listeners.editing.onEnterTap()
                } else {
                    listeners.editing.onEnterFlick(direction)
                }
            }
            KeyAction.Backspace -> {
                if (direction == null) {
                    if (!hadBackspaceResult) listeners.editing.onBackspaceTap()
                } else {
                    listeners.editing.onBackspaceFlick(direction)
                }
            }
            // Long-press-only actions; dispatched from [dispatchLongPress].
            KeyAction.OpenSettings,
            KeyAction.SwitchVoiceInput,
            KeyAction.OpenSymbolBoard,
            is KeyAction.OpenMacroPanel,
            is KeyAction.EditMacroSlot
                -> {}
        }
    }

    /** Dispatches the long-press action of a key. */
    fun dispatchLongPress(action: KeyAction, listeners: KeyboardListeners) {
        when (action) {
            is KeyAction.CommitText -> listeners.typing.onCommitLiteral(action.text)
            KeyAction.OpenSettings -> listeners.panels.onOpenSettings()
            KeyAction.SwitchVoiceInput -> listeners.panels.onSwitchVoiceInput()
            KeyAction.OpenSymbolBoard -> listeners.panels.onOpenSymbolBoard()
            is KeyAction.OpenMacroPanel -> listeners.panels.onOpenMacroPanel(action.kind)
            is KeyAction.EditMacroSlot -> listeners.panels.onEditMacroSlot(action.kind, action.index)
            else -> {}
        }
    }

    fun isValidFlickReleaseTarget(hovered: KeyCell, origin: KeyCell, leftStartKey: Boolean): Boolean =
        when (hovered.spec.action) {
            is KeyAction.Consonant -> hovered !== origin || leftStartKey
            is KeyAction.VowelElementKey,
            KeyAction.HangulIeuVowel,
            KeyAction.HangulCheonjiinCompound,
            KeyAction.Enter,
                -> true
            else -> false
        }

    fun resolveFlickRelease(releaseCell: KeyCell?, hadLeftStart: Boolean): FlickRelease {
        if (releaseCell == null) return FlickRelease.Neutral

        return when (val action = releaseCell.spec.action) {
            is KeyAction.Consonant ->
                if (hadLeftStart) FlickRelease.OnConsonant(action.jamo) else FlickRelease.Neutral
            is KeyAction.VowelElementKey -> FlickRelease.OnVowel(action.element)
            KeyAction.HangulIeuVowel -> FlickRelease.OnVowel(VowelElement.I)
            KeyAction.HangulCheonjiinCompound -> FlickRelease.OnVowel(VowelElement.DOT)
            KeyAction.Enter -> FlickRelease.OnNextSyllableKey
            else -> FlickRelease.Neutral
        }
    }
}