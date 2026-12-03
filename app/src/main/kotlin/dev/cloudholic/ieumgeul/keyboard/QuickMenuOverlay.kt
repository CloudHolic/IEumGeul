package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.render.KeyboardPalette
import dev.cloudholic.ieumgeul.render.KeyboardTheme
import dev.cloudholic.ieumgeul.render.dp

/** Quick action panel shown above the keyboard. */
class QuickMenuOverlay(context: Context) : FrameLayout(context) {

    companion object {
        private const val PANEL_CORNER_DP = 12
    }

    var onOpenTips: (() -> Unit)? = null
    var onEditPhrases: (() -> Unit)? = null
    var onOpenSettings: (() -> Unit)? = null
    var onCloseKeyboard: (() -> Unit)? = null

    private val panelBackground = GradientDrawable().apply {
        cornerRadius = context.dp(PANEL_CORNER_DP).toFloat()
    }
    private val icons = mutableListOf<ImageView>()
    private val labels = mutableListOf<TextView>()

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = panelBackground
        setPadding(0, context.dp(6), 0, context.dp(6))
        elevation = context.dp(6).toFloat()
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

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(panel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }

        addView(
            scroll,
            LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            ).apply {
                topMargin = context.dp(12)
                bottomMargin = context.dp(12)
            },
        )

        applyPalette(KeyboardTheme.resolve(context))
    }

    fun applyPalette(palette: KeyboardPalette) {
        panelBackground.setColor(palette.charKeyBackground)
        panelBackground.setStroke(context.dp(1), palette.functionKeyPressedBackground)

        val iconTint = ColorStateList.valueOf(palette.keySubText)
        icons.forEach { it.imageTintList = iconTint }
        labels.forEach { it.setTextColor(palette.keyText) }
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
            setPadding(context.dp(20), context.dp(10), context.dp(28), context.dp(10))

            isClickable = true
            isFocusable = true

            val typed = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
            setBackgroundResource(typed.resourceId)
            setOnClickListener { onClick() }

            val iconView = ImageView(context).apply {
                setImageResource(iconRes)
            }
            icons.add(iconView)
            addView(
                iconView,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
            )

            val labelView = TextView(context).apply {
                setText(labelRes)
                textSize = 15f
                setPadding(context.dp(14), 0, 0, 0)
            }
            labels.add(labelView)
            addView(
                labelView,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
            )
        }
}
