package dev.cloudholic.ieumgeul.ime

import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.keyboard.KeyboardModeListener
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.ShiftState

/** Keyboard mode, shift, and macro panel state with transitions. */
internal class KeyboardModeState(
    private val flushComposition: () -> Unit,
    private val onStateChanged: () -> Unit,
) : KeyboardModeListener {

    companion object {
        private const val SHIFT_DOUBLE_TAP_TIMEOUT_MS = 500L
    }

    var activeMode: KeyboardMode = KeyboardMode.HANGUL
        private set
    var shiftState: ShiftState = ShiftState.OFF
        private set
    var numberQwertySecondPage = false
        private set
    var activeMacroPanel: MacroPanelKind? = null
        private set

    private var lastShiftTapAtMs = Long.MIN_VALUE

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

            onStateChanged()
            return
        }

        if (activeMode == KeyboardMode.ENGLISH_UPPER) {
            activeMode = KeyboardMode.ENGLISH_LOWER
            shiftState = ShiftState.OFF
            lastShiftTapAtMs = Long.MIN_VALUE

            onStateChanged()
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

        onStateChanged()
    }

    override fun onEnglishCaseToggle() {
        switchToMode(activeMode.toggleEnglishCase())
    }

    override fun onReturnToBaseTap() {
        when (activeMode) {
            KeyboardMode.HANGUL_VOWEL, KeyboardMode.SYMBOL_BOARD, KeyboardMode.MACRO_PANEL ->
                switchToMode(KeyboardMode.HANGUL)
            else -> {}
        }
    }

    fun switchToMode(nextMode: KeyboardMode) {
        if (activeMode == nextMode) return

        if (!nextMode.isHangul) {
            flushComposition()
        }

        activeMode = nextMode
        shiftState = ShiftState.OFF
        lastShiftTapAtMs = Long.MIN_VALUE
        numberQwertySecondPage = false

        if (nextMode != KeyboardMode.MACRO_PANEL) {
            activeMacroPanel = null
        }

        onStateChanged()
    }

    fun consumeOneShotShift() {
        if (shiftState == ShiftState.ONE_SHOT) {
            shiftState = ShiftState.OFF
            onStateChanged()
        }
    }

    fun openSymbolBoard() {
        if (activeMode == KeyboardMode.HANGUL) {
            switchToMode(KeyboardMode.SYMBOL_BOARD)
        }
    }

    fun openMacroPanel(kind: MacroPanelKind) {
        if (activeMode == KeyboardMode.HANGUL) {
            activeMacroPanel = kind
            switchToMode(KeyboardMode.MACRO_PANEL)
        }
    }

    fun normalizeForInputStart() {
        if (activeMode == KeyboardMode.HANGUL_VOWEL ||
            activeMode == KeyboardMode.SYMBOL_BOARD ||
            activeMode == KeyboardMode.MACRO_PANEL
        ) {
            activeMode = KeyboardMode.HANGUL
            activeMacroPanel = null
        }

        if (shiftState == ShiftState.ONE_SHOT) {
            shiftState = ShiftState.OFF
        }
    }

    fun normalizeForLandscape() {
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
}