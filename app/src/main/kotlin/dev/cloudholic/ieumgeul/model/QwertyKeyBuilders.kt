package dev.cloudholic.ieumgeul.model

import dev.cloudholic.ieumgeul.R

internal const val QWERTY_ROW_WEIGHT = 10f

private const val SIDE_MODIFIER_WEIGHT = 1.5f

internal fun buildQwertyUtilityRow(
    firstLabel: String,
    firstTarget: KeyboardMode,
    secondLabel: String,
    secondTarget: KeyboardMode,
): List<KeySpec> = listOf(
    KeySpec(
        label = firstLabel,
        subIcon = R.drawable.ic_key_settings,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        longPressAction = KeyAction.OpenSettings,
        action = KeyAction.QwertyModeSwitch(firstTarget),
    ),
    KeySpec(
        label = secondLabel,
        subIcon = R.drawable.ic_key_voice,
        role = KeyRole.FUNCTION,
        weight = 1.3f,
        longPressAction = KeyAction.SwitchVoiceInput,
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
        icon = R.drawable.ic_key_space,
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
        icon = R.drawable.ic_key_enter,
        role = KeyRole.FUNCTION,
        weight = 2f,
        action = KeyAction.Enter,
    ),
)

internal fun shiftKey(state: ShiftState): KeySpec = KeySpec(
    label = "⇧",
    icon = R.drawable.ic_key_shift,
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.QwertyShift(state),
)

internal fun backspaceKey(): KeySpec = KeySpec(
    label = "⌫",
    icon = R.drawable.ic_key_backspace,
    role = KeyRole.FUNCTION,
    weight = SIDE_MODIFIER_WEIGHT,
    action = KeyAction.Backspace,
)