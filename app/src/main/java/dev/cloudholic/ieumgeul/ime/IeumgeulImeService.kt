package dev.cloudholic.ieumgeul.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.view.View
import dev.cloudholic.ieumgeul.R

class IeumgeulImeService : InputMethodService() {

    override fun onCreateInputView(): View {
        return KeyboardView(this).apply {
            setBackgroundColor(getColor(R.color.keyboard_background))
        }
    }
}

private class KeyboardView(context: Context) : View(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = resources.getDimensionPixelSize(R.dimen.keyboard_height)
        val width = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(width, height)
    }
}