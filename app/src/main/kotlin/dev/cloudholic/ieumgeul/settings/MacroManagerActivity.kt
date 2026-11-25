package dev.cloudholic.ieumgeul.settings

import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.data.MacroStore
import dev.cloudholic.ieumgeul.databinding.ActivityMacroManagerBinding
import dev.cloudholic.ieumgeul.model.MacroDefaults
import dev.cloudholic.ieumgeul.model.MacroPanelKind

/** Lists the 56 macro slots for the four panels; taps open the slot editor. */
class MacroManagerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMacroManagerBinding
    private lateinit var store: MacroStore
    private var currentKind: MacroPanelKind = MacroPanelKind.HAPPY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMacroManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.macroManagerScroll) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        store = MacroStore(this)
        MacroPanelKind.entries.forEach { kind ->
            binding.panelButtons.addView(panelButton(kind))
        }
        binding.panelButtons.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) selectPanel(MacroPanelKind.entries[checkedId - 1])
        }
        binding.panelButtons.check(MacroPanelKind.HAPPY.ordinal + 1)

        binding.restoreAllButton.setOnClickListener { confirmRestoreAll() }
    }

    private fun panelButton(kind: MacroPanelKind): MaterialButton =
        MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = kind.ordinal + 1
            text = kind.label
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

    private fun selectPanel(kind: MacroPanelKind) {
        currentKind = kind
        rebuildSlots()
    }

    private fun rebuildSlots() {
        val list = binding.slotList
        list.removeAllViews()
        store.slots(currentKind).forEachIndexed { index, slot ->
            list.addView(slotRow(index, slot.label, slot.body))
        }
    }

    private fun slotRow(index: Int, label: String, body: String): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            isClickable = true
            isFocusable = true
            val typed = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, typed, true)
            setBackgroundResource(typed.resourceId)
            setOnClickListener {
                startActivity(
                    MacroEditorActivity.createIntent(this@MacroManagerActivity, currentKind, index)
                )
            }

            val showsBody = body != label
            val labelWeight = if (showsBody) 0.35f else 1f
            addView(
                TextView(this@MacroManagerActivity).apply {
                    text = label
                    textSize = 16f
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, labelWeight),
            )
            if (showsBody) {
                addView(
                    TextView(this@MacroManagerActivity).apply {
                        text = body
                        textSize = 14f
                        setPadding(dp(12), 0, 0, 0)
                        setTextColor(
                            MaterialColors.getColor(
                                this,
                                com.google.android.material.R.attr.colorOnSurfaceVariant,
                                0,
                            ),
                        )
                        isSingleLine = true
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.65f),
                )
            }
        }

    private fun confirmRestoreAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.macro_manager_restore_all)
            .setMessage(R.string.macro_manager_restore_all_message)
            .setPositiveButton(R.string.macro_manager_restore) { _, _ ->
                MacroDefaults.forKind(currentKind).forEachIndexed { index, slot ->
                    store.update(currentKind, index, slot)
                }
                rebuildSlots()
            }
            .setNegativeButton(R.string.settings_cancel, null)
            .show()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
