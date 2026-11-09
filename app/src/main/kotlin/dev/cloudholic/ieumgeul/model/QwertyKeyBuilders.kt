package dev.cloudholic.ieumgeul.model

internal const val QWERTY_ROW_WEIGHT = 10f

private const val SIDE_MODIFIER_WEIGHT = 1.5f
private const val SETTINGS_SUB_LABEL = "⚙\uFE0E"
private const val VOICE_SUB_LABEL = "\uD83C\uDFA4"

internal fun buildQwertyUtilityRow(
    firstLabel: String,
    firstTarget: KeyboardMode,
    secondLabel: String,
    secondTarget: KeyboardMode,
): List<KeySpec> = listOf(
    KeySpec(
        label = firstLabel,
        subLabel = SETTINGS_SUB_LABEL,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        action = KeyAction.QwertyModeSwitch(firstTarget),
    ),
    KeySpec(
        label = secondLabel,
        subLabel = VOICE_SUB_LABEL,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        action = KeyAction.QwertyModeSwitch(secondTarget),
    ),
    KeySpec(
        label = ".",
        role = KeyRole.FUNCTION,
        weight = 1f,
        action = KeyAction.CommitText("."),
    ),
    KeySpec(
        label = "␣",
        role = KeyRole.FUNCTION,
        weight = 3.4f,
        action = KeyAction.Space,
    ),
    KeySpec(
        label = ",",
        role = KeyRole.FUNCTION,
        weight = 1f,
        action = KeyAction.CommitText(","),
    ),
    KeySpec(
        label = "↵",
        role = KeyRole.FUNCTION,
        weight = 2f,
        action = KeyAction.Enter,
    ),
)

internal fun shiftKey(state: ShiftState): KeySpec = KeySpec(
    label = "⇧",
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.QwertyShift(state),
)

internal fun backspaceKey(): KeySpec = KeySpec(
    label = "⌫",
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.Backspace,
)