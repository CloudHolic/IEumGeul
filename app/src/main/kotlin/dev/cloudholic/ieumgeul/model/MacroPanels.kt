package dev.cloudholic.ieumgeul.model

import androidx.core.view.children
import dev.cloudholic.ieumgeul.R

/** Kind of a macro panel plus its fixed ↺ cell (1-based row/column). */
enum class MacroPanelKind(val returnRow: Int, val returnColumn: Int, val label: String) {
    HAPPY(returnRow = 1, returnColumn = 1, label = "^^"),
    SAD(returnRow = 2, returnColumn = 1, label = "ㅠㅠ"),
    HEART(returnRow = 3, returnColumn = 1, label = "♥"),
    USER(returnRow = 1, returnColumn = 5, label = "사용자"),
}

/** One macro slot: [label] is drawn on the keycap and [body] is committed on tap. */
data class MacroSlot(val label: String, val body: String)

/** Default slot tables, listed row-major with the ↺ cell skipped. */
object MacroDefaults {

    const val SLOT_COUNT = 14

    private const val EDIT_GUIDANCE = "!!! 버튼을 길게 누르면 편집 가능합니다. !!!"

    val happy: List<MacroSlot> = emoticon(
        "^^", "^.^", "^_^", "^___^",
        "*^^*", "*^_^*", "*^o^*", "^ㅇ^v", "ㅋㅋㅋ",
        "^^;;", "^.~", ":)", "~_~\";", "=^.^=",
    )

    val sad: List<MacroSlot> = emoticon(
        "ㅠㅠ", "ㅠ.ㅠ", "ㅠ.ㅜ", "ㅠ.ㅜ\"", "OTL",
        ";_;", ">_<", "-ㅁ-", "-ㅅ-",
        "@_@", "-.-", "-_-;;", "-_-a", "(-.-;)a\"",
    )

    val heart: List<MacroSlot> = emoticon(
        "♥", "♡.♡", "♬\"", "ㅇㅅㅇ", "ㅇ_ㅇ",
        "(“)(”)", "+_+", "ㄴ_ㄴ", "=ㅁ=;;", "ㅁㅅㅁ",
        "-_-*", "(_ _)", "(*_*)", "(*-.-)a",
    )

    val user: List<MacroSlot> = listOf(
        MacroSlot("안녕", "안녕하세요?"),
        MacroSlot("미팅", "지금은 미팅중입니다."),
        MacroSlot("운전", "지금은 운전중입니다."),
        MacroSlot("연락", "나중에 연락드리겠습니다."),
        MacroSlot("메일", "메일 보내드렸으니 확인 바랍니다."),
        MacroSlot("약속", "약속시간보다 조금 늦을 것 같습니다."),
        MacroSlot("전화", "전화 부탁드립니다."),
        MacroSlot("수고", "수고하세요."),
        MacroSlot("감사", "감사합니다."),
        MacroSlot("주소", EDIT_GUIDANCE),
        MacroSlot("Email", EDIT_GUIDANCE),
        MacroSlot("ID", EDIT_GUIDANCE),
        MacroSlot("Bank", EDIT_GUIDANCE),
        MacroSlot("URL", EDIT_GUIDANCE),
    )

    fun forKind(kind: MacroPanelKind): List<MacroSlot> = when (kind) {
        MacroPanelKind.HAPPY -> happy
        MacroPanelKind.SAD -> sad
        MacroPanelKind.HEART -> heart
        MacroPanelKind.USER -> user
    }

    private fun emoticon(vararg bodies: String): List<MacroSlot> = bodies.map { MacroSlot(it, it) }
}

/** Builds the 5×3 macro panel: ↺ sits at the kind's fixed cell, slots fill the rest. */
fun buildMacroPanelLayout(kind: MacroPanelKind, slots: List<MacroSlot>): KeyboardLayout {
    require(slots.size == MacroDefaults.SLOT_COUNT) {
        "Macro panel requires ${MacroDefaults.SLOT_COUNT} slots but got ${slots.size}"
    }

    var slotIndex = 0
    val mainRows = (1..3).map { row ->
        (1..5).map { column ->
            if (row == kind.returnRow && column == kind.returnColumn) {
                KeySpec(label = "↺", icon = R.drawable.ic_key_return_to_base, role = KeyRole.FUNCTION, action = KeyAction.ReturnToBase)
            } else {
                val index = slotIndex++
                KeySpec(
                    label = slots[index].label,
                    action = KeyAction.CommitText(slots[index].body),
                    longPressAction = KeyAction.EditMacroSlot(kind, index),
                )
            }
        }
    }
    return KeyboardLayout(mainRows = mainRows, utilityRow = defaultUtilityRow)
}