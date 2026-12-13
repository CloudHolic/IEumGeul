package dev.cloudholic.ieumgeul.ime

import android.text.InputType
import android.view.KeyEvent
import dev.cloudholic.ieumgeul.model.KeyboardMode

/** Input from a physical keyboard. */
internal class PhysicalKeyboardInput(
    private val compositionSession: CompositionSession,
    private val modeState: KeyboardModeState,
) {

    companion object {
        // Indexed by keycode, from KEYCODE_A to KEYCODE_Z.
        private const val JAMO = "ㅁㅠㅊㅇㄷㄹㅎㅗㅑㅓㅏㅣㅡㅜㅐㅔㅂㄱㄴㅅㅕㅍㅈㅌㅛㅋ"
        private const val SHIFTED_JAMO = "ㅁㅠㅊㅇㄸㄹㅎㅗㅑㅓㅏㅣㅡㅜㅒㅖㅃㄲㄴㅆㅕㅍㅉㅌㅛㅋ"
    }

    /** Returns false when the app should receive the key. */
    fun onKeyDown(event: KeyEvent, inputType: Int): Boolean {
        if (inputType == InputType.TYPE_NULL) return false

        val keyCode = event.keyCode
        // Korean keyboards send the 한/영 key as either of these.
        if (keyCode == KeyEvent.KEYCODE_KANA || keyCode == KeyEvent.KEYCODE_ALT_RIGHT) {
            if (event.repeatCount == 0) {
                modeState.switchToMode(if(modeState.activeMode.isHangul) KeyboardMode.ENGLISH_LOWER else KeyboardMode.HANGUL)
            }
            return true
        }
        if (event.isSystem || KeyEvent.isModifierKey(keyCode)) return false

        // Fast typing presses the next key before the right Alt toggle is released.
        val isToggleHeld = event.metaState and KeyEvent.META_ALT_RIGHT_ON != 0
        val isShortcut = event.isCtrlPressed || event.isMetaPressed || (event.isAltPressed && !isToggleHeld)
        if (!isShortcut) {
            if (keyCode == KeyEvent.KEYCODE_DEL && compositionSession.isComposing) {
                return compositionSession.backspace()
            }
            if (modeState.activeMode.isHangul && keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) {
                tapJamo((if (event.isShiftPressed) SHIFTED_JAMO else JAMO)[keyCode - KeyEvent.KEYCODE_A])
                return true
            }
            if (isToggleHeld) {
                val char = event.getUnicodeChar(event.metaState and KeyEvent.META_ALT_MASK.inv())
                if (char != 0) {
                    compositionSession.commitLiteral(char.toChar().toString())
                    return true
                }
            }
        }

        // The app handles this key next, so the syllable must be committed first.
        compositionSession.flushForModeSwitch()
        return false
    }

    private fun tapJamo(jamo: Char) {
        if (jamo in 'ㅏ'..'ㅣ') {
            compositionSession.tapDubeolsikVowel(jamo)
        } else {
            compositionSession.tapDubeolsikConsonant(jamo)
        }
    }
}