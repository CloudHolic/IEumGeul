package dev.cloudholic.ieumgeul.ime

import android.view.inputmethod.InputConnection

/** Cursor-relative deletion helpers over [InputConnection]. */
internal object InputConnectionHelper {

    private const val MAX_LOOKBEHIND_CHARS = 1000

    fun deleteWordBeforeCursor(ic: InputConnection) {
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

    fun deleteLineBeforeCursor(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(MAX_LOOKBEHIND_CHARS, 0)?.toString() ?: return
        if (before.isEmpty()) return

        val lineStart = before.lastIndexOf('\n') + 1
        ic.deleteSurroundingText(before.length - lineStart, 0)
    }
}