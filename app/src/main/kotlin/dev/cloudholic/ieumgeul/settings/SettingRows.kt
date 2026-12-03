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
import dev.cloudholic.ieumgeul.render.dp

/** Setting row with a title and a Material switch. */
class SwitchSettingRow(context: Context) : LinearLayout(context) {

    private val titleView = TextView(context).apply { textSize = 16f }

    private val summaryView = TextView(context).apply {
        textSize = 14f
        setTextColor(MaterialColors.getColor(this, android.R.attr.textColorSecondary, 0))
        isVisible = false
    }

    private val switchView = MaterialSwitch(context)

    var onCheckedChange: ((Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(64)
        setPadding(context.dp(20), context.dp(10), context.dp(20), context.dp(10))
        isClickable = true
        isFocusable = true

        val typed = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
        setBackgroundResource(typed.resourceId)

        val textColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(titleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            addView(summaryView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(2)
            })
        }
        addView(textColumn, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(switchView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginStart = context.dp(12)
        })

        setOnClickListener { switchView.toggle() }
        switchView.setOnCheckedChangeListener { _, checked -> onCheckedChange?.invoke(checked) }
    }

    /** Call before assigning [onCheckedChange] to avoid a spurious callback. */
    fun configure(titleRes: Int, checked: Boolean, summaryRes: Int? = null) {
        titleView.setText(titleRes)
        switchView.isChecked = checked
        if (summaryRes != null) {
            summaryView.setText(summaryRes)
            summaryView.isVisible = true
        } else {
            summaryView.text = ""
            summaryView.isVisible = false
        }
    }

    fun setRowEnabled(enabled: Boolean) {
        isEnabled = enabled
        switchView.isEnabled = enabled
        alpha = if (enabled) 1f else 0.38f
    }
}

/** Title-plus-summary row body shared by the rows that react to taps. */
abstract class TitledSettingRow(context: Context) : LinearLayout(context) {

    protected val titleView = TextView(context).apply { textSize = 16f }

    protected val summaryView = TextView(context).apply {
        textSize = 14f
        setTextColor(MaterialColors.getColor(this, android.R.attr.textColorSecondary, 0))
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(64)
        setPadding(context.dp(20), context.dp(12), context.dp(20), context.dp(12))
        isClickable = true
        isFocusable = true

        val typed = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
        setBackgroundResource(typed.resourceId)

        titleView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        addView(titleView)
        addView(summaryView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.dp(2)
        })
    }

    fun setRowEnabled(enabled: Boolean) {
        isEnabled = enabled
        alpha = if (enabled) 1f else 0.38f
    }
}

/** Setting row showing the current selection; opens an M3 single-choice dialog on tap. */
class ChoiceSettingRow(context: Context) : TitledSettingRow(context) {

    private var dialogTitleRes = 0
    private var entries: List<String> = emptyList()
    private var selectedIndex = -1

    var onSelect: ((Int) -> Unit)? = null

    init {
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
}

/** Setting-like row that performs an action on tap (navigation rows in the help section). */
class ActionSettingRow(context: Context) : TitledSettingRow(context) {

    var onAction: (() -> Unit)? = null

    init {
        setOnClickListener { onAction?.invoke() }
    }

    fun configure(titleRes: Int, summary: String? = null) {
        titleView.setText(titleRes)
        summaryView.text = summary.orEmpty()
        summaryView.isVisible = !summary.isNullOrEmpty()
    }
}