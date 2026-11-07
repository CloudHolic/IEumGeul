package dev.cloudholic.ieumgeul.data

import android.content.Context
import dev.cloudholic.ieumgeul.model.MacroDefaults
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.MacroSlot
import org.json.JSONArray
import org.json.JSONException

/** SharedPreferences-backed storage for macro panel slots. */
class MacroStore(context: Context) {

    companion object {
        private const val PREFERENCES_NAME = "macro_panels"
        private const val KEY_LABEL = "l"
        private const val KEY_BODY = "b"
    }

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Stored slots with defaults merged into every missing or unreadable entry. */
    fun slots(kind: MacroPanelKind): List<MacroSlot> {
        val defaults = MacroDefaults.forKind(kind)
        val raw = preferences.getString(preferencesKey(kind), null) ?: return defaults

        // Corrupt stored payloads must never crash the IME; they degrade to defaults.
        val stored = try {
            parseSlots(raw)
        } catch (_: JSONException) {
            null
        } ?: return defaults

        return List(defaults.size) { index -> stored.getOrNull(index) ?: defaults[index] }
    }

    private fun preferencesKey(kind: MacroPanelKind): String = "macro_${kind.name.lowercase()}"

    private fun parseSlots(raw: String): List<MacroSlot?> {
        val array = JSONArray(raw)
        return List(array.length()) { index ->
            val entry = array.optJSONObject(index) ?: return@List null
            val label = entry.optString(KEY_LABEL, null)
            val body = entry.optString(KEY_BODY, null)

            if (label == null || body == null) null else MacroSlot(label, body)
        }
    }
}