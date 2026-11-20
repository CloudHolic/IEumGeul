package dev.cloudholic.ieumgeul.settings

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import dev.cloudholic.ieumgeul.R

/** Setting row with a title and a Material switch. */
class SwitchSettingRow(context: Context) : LinearLayout(context) {

    private val titleView = TextView(context).apply { textSize = 16f }

    private val switchView = MaterialSwitch(context)

    var onCheckedChange: ((Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(20), dp(8), dp(20), dp(8))

        titleView.layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        addView(titleView)
        addView(switchView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        switchView.setOnCheckedChangeListener { _, checked -> onCheckedChange?.invoke(checked) }
    }

    /** Call before assigning [onCheckedChange] to avoid a spurious callback. */
    fun configure(titleRes: Int, checked: Boolean) {
        titleView.setText(titleRes)
        switchView.isChecked = checked
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}

/** Setting row showing the current selection; opens an M3 single-choice dialog on tap. */
class ChoiceSettingRow(context: Context) : LinearLayout(context) {

    private val titleView = TextView(context).apply { textSize = 16f }

    private val summaryView = TextView(context).apply {
        textSize = 14f
        setTextColor(MaterialColors.getColor(this, android.R.attr.textColorSecondary, 0))
    }

    private var dialogTitleRes = 0
    private var entries: List<String> = emptyList()
    private var selectedIndex = -1

    var onSelect: ((Int) -> Unit)? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(20), dp(12), dp(20), dp(12))
        isClickable = true
        isFocusable = true

        val typed = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
        setBackgroundResource(typed.resourceId)

        titleView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        addView(titleView)
        addView(summaryView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(2)
        })
        setOnClickListener { showPicker() }
    }

    /** Call before assigning [onSelect] to avoid a spurious callback. */
    fun configure(titleRes: Int, entries: List<String>, selectedIndex: Int) {
        dialogTitleRes = titleRes
        this.entries = entries
        this.selectedIndex = selectedIndex
        titleView.setText(titleRes)
        updateSummary()
    }

    private fun updateSummary() {
        summaryView.text = entries.getOrNull(selectedIndex).orEmpty()
    }

    private fun showPicker() {
        MaterialAlertDialogBuilder(context)
            .setTitle(dialogTitleRes)
            .setSingleChoiceItems(entries.toTypedArray(), selectedIndex) { dialog, which ->
                selectedIndex = which
                updateSummary()

                onSelect?.invoke(which)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.settings_cancel, null)
            .show()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}

/** Setting-like row that performs an action on tap (navigation rows in the help section). */
class ActionSettingRow(context: Context) : LinearLayout(context) {

    private val titleView = TextView(context).apply { textSize = 16f }

    private val summaryView = TextView(context).apply {
        textSize = 14f
        setTextColor(MaterialColors.getColor(this, android.R.attr.textColorSecondary, 0))
    }

    var onAction: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(20), dp(12), dp(20), dp(12))
        isClickable = true
        isFocusable = true
        val typed = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
        setBackgroundResource(typed.resourceId)

        titleView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        addView(titleView)
        addView(summaryView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(2)
        })
        setOnClickListener { onAction?.invoke() }
    }

    fun configure(titleRes: Int, summary: String? = null) {
        titleView.setText(titleRes)
        summaryView.text = summary.orEmpty()
        summaryView.isVisible = !summary.isNullOrEmpty()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}