package dev.cloudholic.ieumgeul.data

import android.content.Context
import androidx.core.content.edit
import dev.cloudholic.ieumgeul.model.MacroDefaults
import dev.cloudholic.ieumgeul.model.MacroPanelKind
import dev.cloudholic.ieumgeul.model.MacroSlot
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** SharedPreferences-backed storage for macro panel slots. */
class MacroStore(context: Context) {

    companion object {
        private const val PREFERENCES_NAME = "macro_panels"
        private const val KEY_LABEL = "l"
        private const val KEY_BODY = "b"

        // The IME and the settings activities each own an instance, so the cache is process-wide.
        private val slotCache = mutableMapOf<MacroPanelKind, List<MacroSlot>>()
    }

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Stored slots with defaults merged into every missing or unreadable entry. */
    fun slots(kind: MacroPanelKind): List<MacroSlot> = slotCache.getOrPut(kind) { load(kind) }

    fun update(kind: MacroPanelKind, index: Int, slot: MacroSlot) {
        require(index in 0 until MacroDefaults.SLOT_COUNT) { "Macro slot index out of range: $index" }

        val merged = slots(kind).toMutableList()
        merged[index] = slot
        preferences.edit { putString(preferencesKey(kind), serialize(merged)) }
        slotCache.remove(kind)
    }

    /** Clears stored overrides for [kind], reverting all slots in that panel to defaults. */
    fun resetPanel(kind: MacroPanelKind) {
        preferences.edit { remove(preferencesKey(kind)) }
        slotCache.remove(kind)
    }

    private fun load(kind: MacroPanelKind): List<MacroSlot> {
        val defaults = MacroDefaults.forKind(kind)
        val raw = preferences.getString(preferencesKey(kind), null) ?: return defaults

        // Corrupt stored payloads must never crash the IME; the degrade to defaults.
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
            val label = if (entry.has(KEY_LABEL)) entry.getString(KEY_LABEL) else null
            val body = if (entry.has(KEY_BODY)) entry.optString(KEY_BODY) else null

            if (label == null || body == null) null else MacroSlot(label, body)
        }
    }

    private fun serialize(slots: List<MacroSlot>): String {
        val array = JSONArray()

        for ((label, body) in slots) {
            array.put(JSONObject().put(KEY_LABEL, label).put(KEY_BODY, body))
        }

        return array.toString()
    }
}