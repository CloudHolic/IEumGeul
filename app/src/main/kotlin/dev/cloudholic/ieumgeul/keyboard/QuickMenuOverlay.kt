package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors
import dev.cloudholic.ieumgeul.R

/** Quick action panel shown above the keyboard. */
class QuickMenuOverlay(context: Context) : FrameLayout(context) {

    companion object {
        private const val PANEL_CORNER_DP = 12f
    }

    var onOpenTips: (() -> Unit)? = null
    var onEditPhrases: (() -> Unit)? = null
    var onOpenSettings: (() -> Unit)? = null
    var onCloseKeyboard: (() -> Unit)? = null

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(MaterialColors.getColor(context, MaterialR.attr.colorSurfaceContainer, 0xFFF5F5F5.toInt()))
            cornerRadius = dp(PANEL_CORNER_DP).toFloat()
        }
        setPadding(0, dp(6f), 0, dp(6f))
        elevation = dp(6f).toFloat()
    }

    init {
        visibility = GONE
        isClickable = true
        setBackgroundColor("#59000000".toColorInt())

        panel.addView(button(R.string.quick_menu_tips, R.drawable.ic_menu_book) {
            onOpenTips?.invoke()
            hide()
        })
        panel.addView(button(R.string.quick_menu_edit_phrases, R.drawable.ic_edit_note) {
            onEditPhrases?.invoke()
            hide()
        })
        panel.addView(button(R.string.quick_menu_settings, R.drawable.ic_key_settings) {
            onOpenSettings?.invoke()
            hide()
        })
        panel.addView(button(R.string.quick_menu_close_keyboard, R.drawable.ic_keyboard_hide) {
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

    private fun button(labelRes: Int, iconRes: Int, onClick: () -> Unit): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20f), dp(10f), dp(28f), dp(10f))

            isClickable = true
            isFocusable = true

            val typed = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
            setBackgroundResource(typed.resourceId)
            setOnClickListener { onClick() }

            addView(
                ImageView(context).apply {
                    setImageResource(iconRes)
                    imageTintList = android.content.res.ColorStateList.valueOf(
                        MaterialColors.getColor(this, MaterialR.attr.colorSurfaceVariant, 0xFF000000.toInt()),
                    )
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
            )

            addView(
                TextView(context).apply {
                    setText(labelRes)
                    textSize = 15f
                    setTextColor(
                        MaterialColors.getColor(this, MaterialR.attr.colorOnSurface, 0xFF000000.toInt()),
                    )
                    setPadding(dp(14f), 0, 0, 0)
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
            )
        }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

}
