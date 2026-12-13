package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import androidx.annotation.StringRes
import androidx.appcompat.widget.AppCompatTextView
import dev.cloudholic.ieumgeul.render.KeyboardPalette
import dev.cloudholic.ieumgeul.render.dp

/** Brief message over the keyboard; the system suppresses toasts an IME shows on top of other apps. */
class KeyboardNotice(context: Context) : AppCompatTextView(context) {

    companion object {
        private const val CORNER_DP = 12
        private const val DURATION_MS = 3500L
    }

    private val card = GradientDrawable().apply {
        cornerRadius = context.dp(CORNER_DP).toFloat()
    }
    private val hideRunnable = Runnable { hide() }

    init {
        visibility = GONE
        background = card
        elevation = context.dp(6).toFloat()
        gravity = Gravity.CENTER
        textSize = 15f
        setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(12))
    }

    fun show(@StringRes messageRes: Int, palette: KeyboardPalette) {
        card.setColor(palette.charKeyBackground)
        card.setStroke(context.dp(1), palette.functionKeyPressedBackground)
        setTextColor(palette.keyText)
        setText(messageRes)
        visibility = VISIBLE

        removeCallbacks(hideRunnable)
        postDelayed(hideRunnable, DURATION_MS)
    }

    fun hide() {
        removeCallbacks(hideRunnable)
        visibility = GONE
    }
}