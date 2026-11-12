package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import dev.cloudholic.ieumgeul.R

/**
 * Quick action panel shown above the keyboard. Tips and settings entries are
 * added when their Phase 4 screens exist.
 */
class QuickMenuOverlay(context: Context) : FrameLayout(context) {

    var onEditPhrases: (() -> Unit)? = null
    var onOpenSettings: (() -> Unit)? = null
    var onCloseKeyboard: (() -> Unit)? = null

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(PANEL_BACKGROUND)
            cornerRadius = dp(PANEL_CORNER_DP).toFloat()
        }
        setPadding(0, dp(6f), 0, dp(6f))
        elevation = dp(6f).toFloat()
    }

    init {
        visibility = GONE
        isClickable = true
        setBackgroundColor("#59000000".toColorInt())
        panel.addView(button(R.string.quick_menu_edit_phrases) {
            onEditPhrases?.invoke()
            hide()
        })
        panel.addView(button(R.string.quick_menu_settings) {
            onOpenSettings?.invoke()
            hide()
        })
        panel.addView(button(R.string.quick_menu_close_keyboard) {
            onCloseKeyboard?.invoke()
            hide()
        })
        addView(
            panel,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(12f)
            },
        )
    }

    fun show() {
        visibility = VISIBLE
    }

    fun hide() {
        visibility = GONE
    }

    fun isShowing(): Boolean = isVisible

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            performClick()
            hide()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun button(labelRes: Int, onClick: () -> Unit): Button =
        Button(context, null, android.R.attr.borderlessButtonStyle).apply {
            text = context.getString(labelRes)
            setTextColor(Color.BLACK)
            textSize = 15f
            setPadding(dp(20f), 0, dp(20f), 0)
            setOnClickListener { onClick() }
        }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    companion object {
        private const val PANEL_BACKGROUND = 0xFFF5F5F5.toInt()
        private const val PANEL_CORNER_DP = 12f
    }
}
