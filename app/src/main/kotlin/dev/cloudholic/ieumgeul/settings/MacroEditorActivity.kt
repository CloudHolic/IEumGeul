package dev.cloudholic.ieumgeul.settings

import android.content.Context
import android.content.Intent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputLayout
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.data.MacroStore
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

    private lateinit var store: MacroStore
    private lateinit var kind: MacroPanelKind
    private var slotIndex: Int = -1

    private lateinit var labelLayout: TextInputLayout
    private lateinit var labelInput: EditText
    private lateinit var bodyInput: EditText
    private lateinit var codepointInput: EditText
    private lateinit var previewText: TextView
    private lateinit var insertButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_macro_editor)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.macro_editor_scroll)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )

            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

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

        labelLayout = findViewById(R.id.macro_label_layout)
        labelInput = findViewById(R.id.macro_label_input)
        bodyInput = findViewById(R.id.macro_body_input)
        codepointInput = findViewById(R.id.macro_codepoint_input)
        previewText = findViewById(R.id.macro_codepoint_preview)
        insertButton = findViewById(R.id.macro_codepoint_insert)

        findViewById<Button>(R.id.macro_restore_button).setOnClickListener { fillDefaults() }
        findViewById<Button>(R.id.macro_cancel_button).setOnClickListener { finish() }
        findViewById<Button>(R.id.macro_save_button).setOnClickListener { save() }

        // Rotate recreates the activity; keep what the user already typed.
        if (savedInstanceState == null) {
            val slot = store.slots(kind)[slotIndex]
            labelInput.setText(slot.label)
            bodyInput.setText(slot.body)
        }

        codepointInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = refreshPreview()
        })
        refreshPreview()

        insertButton.setOnClickListener {
            val ch = previewChar() ?: return@setOnClickListener
            val at = bodyInput.selectionStart.takeIf { it >= 0 } ?: bodyInput.length()

            bodyInput.text.insert(at, ch)
            bodyInput.setSelection(at + ch.length)
        }
    }

    /** Accepts decimal, bare hex containing A-F, and U+/0x-prefixed hex codepoints. */
    private fun previewChar(): String? {
        val raw = codepointInput.text.toString().trim()
        if (raw.isEmpty()) return null

        val (digits, radix) = when {
            raw.startsWith("U+", ignoreCase = true) || raw.startsWith("0x", ignoreCase = true) ->
                raw.substring(2) to 16
            raw.any { it in 'a'..'f' || it in 'A'..'F' } -> raw to 16
            else -> raw to 10
        }
        val code = digits.toIntOrNull(radix) ?: return null

        if (!Character.isValidCodePoint(code)) return null

        return String(Character.toChars(code))
    }

    private fun refreshPreview() {
        val ch = previewChar()
        previewText.text = ch ?: ""
        insertButton.isEnabled = ch != null
    }

    private fun fillDefaults() {
        val slot = MacroDefaults.forKind(kind)[slotIndex]
        labelLayout.error = null
        labelInput.setText(slot.label)
        bodyInput.setText(slot.body)
    }

    private fun save() {
        val label = labelInput.text.toString().trim()
        if (label.isEmpty()) {
            labelLayout.error = getString(R.string.macro_editor_label_empty)
            return
        }

        store.update(kind, slotIndex, MacroSlot(label, bodyInput.text.toString()))
        finish()
    }
}