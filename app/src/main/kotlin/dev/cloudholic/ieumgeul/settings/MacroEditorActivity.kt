package dev.cloudholic.ieumgeul.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.data.MacroStore
import dev.cloudholic.ieumgeul.databinding.ActivityMacroEditorBinding
import dev.cloudholic.ieumgeul.model.MacroDefaults
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.MacroSlot

/** Edits one macro slot: keycap label, commit body, and a Unicode codepoint insert helper. */
class MacroEditorActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_INDEX = "index"

        fun createIntent(context: Context, kind: MacroPanelKind, index: Int): Intent =
            Intent(context, MacroEditorActivity::class.java)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(EXTRA_INDEX, index)
    }

    private lateinit var binding: ActivityMacroEditorBinding
    private lateinit var store: MacroStore
    private lateinit var kind: MacroPanelKind
    private var slotIndex: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        binding = ActivityMacroEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBarsAndIme()
        binding.macroEditorToolbar.setNavigationOnClickListener { finish() }

        val parsedKind = intent.getStringExtra(EXTRA_KIND)
            ?.let { name -> MacroPanelKind.entries.firstOrNull { it.name == name } }
        val parsedIndex = intent.getIntExtra(EXTRA_INDEX, -1)

        if (parsedKind == null || parsedIndex !in 0 until MacroDefaults.SLOT_COUNT) {
            finish()
            return
        }

        store = MacroStore(this)
        kind = parsedKind
        slotIndex = parsedIndex

        binding.macroRestoreButton.setOnClickListener { fillDefaults() }
        binding.macroCancelButton.setOnClickListener { finish() }
        binding.macroSaveButton.setOnClickListener { save() }

        // Rotate recreates the activity; keep what the user already typed.
        if (savedInstanceState == null) {
            val slot = store.slots(kind)[slotIndex]
            binding.macroLabelInput.setText(slot.label)
            binding.macroBodyInput.setText(slot.body)
        }

        binding.macroLabelInput.doAfterTextChanged {
            if (binding.macroLabelLayout.error != null) {
                binding.macroLabelLayout.error = null
            }
        }
        binding.macroCodepointInput.doAfterTextChanged { refreshPreview() }
        refreshPreview()

        binding.macroCodepointInsert.setOnClickListener {
            val ch = previewChar() ?: return@setOnClickListener
            val body = binding.macroBodyInput.text ?: return@setOnClickListener
            val rawStart = binding.macroBodyInput.selectionStart
            val rawEnd = binding.macroBodyInput.selectionEnd
            val start = if (rawStart >= 0 && rawEnd >= 0) minOf(rawStart, rawEnd) else body.length
            val end = if (rawStart >= 0 && rawEnd >= 0) maxOf(rawStart, rawEnd) else body.length

            body.replace(start, end, ch)
            binding.macroBodyInput.setSelection(start + ch.length)
        }
    }

    /** Accepts decimal, bare hex containing A-F, and U+/0x-prefixed hex codepoints. */
    private fun previewChar(): String? {
        val raw = binding.macroCodepointInput.text.toString().trim()
        if (raw.isEmpty()) return null

        val (digits, radix) = when {
            raw.startsWith("U+", ignoreCase = true) || raw.startsWith("0x", ignoreCase = true) ->
                raw.substring(2) to 16
            raw.any { it in 'a'..'f' || it in 'A'..'F' } -> raw to 16
            else -> raw to 10
        }
        val code = digits.toIntOrNull(radix) ?: return null

        if (!Character.isValidCodePoint(code) || code == 0 || code in Character.MIN_SURROGATE.code..Character.MAX_SURROGATE.code) {
            return null
        }

        return String(Character.toChars(code))
    }

    private fun refreshPreview() {
        val ch = previewChar()

        binding.macroCodepointPreview.text = ch ?: ""
        binding.macroCodepointInsert.isEnabled = ch != null
    }

    private fun fillDefaults() {
        val slot = MacroDefaults.forKind(kind)[slotIndex]

        binding.macroLabelLayout.error = null
        binding.macroLabelInput.setText(slot.label)
        binding.macroBodyInput.setText(slot.body)
    }

    private fun save() {
        val label = binding.macroLabelInput.text.toString().trim()
        if (label.isEmpty()) {
            binding.macroLabelLayout.error = getString(R.string.macro_editor_label_empty)
            return
        }

        store.update(kind, slotIndex, MacroSlot(label, binding.macroBodyInput.text.toString()))
        finish()
    }
}