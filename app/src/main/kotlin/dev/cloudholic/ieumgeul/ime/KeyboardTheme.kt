package dev.cloudholic.ieumgeul.ime

import android.content.Context
import android.content.res.Configuration

/** Selectable keyboard color themes. */
enum class ThemePreset {
    SYSTEM_DYNAMIC,
    LIGHT,
    DARK,
    PURPLE,
}

/** Resolved ARGB colors for rendering the keyboard surface and keycaps. */
data class KeyboardPalette(
    val keyboardBackground: Int,
    val charKeyBackground: Int,
    val charKeyPressedBackground: Int,
    val functionKeyBackground: Int,
    val functionKeyPressedBackground: Int,
    val accentKeyBackground: Int,
    val accentKeyPressedBackground: Int,
    val keyText: Int,
    val keySubText: Int,
    val accentKeyText: Int,
    val accentHighlight: Int,
)

/** Resolves [ThemePreset] into a concrete [KeyboardPalette] for the current configuration. */
object KeyboardTheme {

    fun resolve(
        context: Context,
        preset: ThemePreset = ThemePreset.SYSTEM_DYNAMIC,
    ): KeyboardPalette = when(preset) {
        ThemePreset.SYSTEM_DYNAMIC -> resolveDynamic(context)
        ThemePreset.LIGHT -> LIGHT_PALETTE
        ThemePreset.DARK -> DARK_PALETTE
        ThemePreset.PURPLE -> PURPLE_PALETTE
    }

    private fun resolveDynamic(context: Context): KeyboardPalette {
        val nightMode =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isNight = nightMode == Configuration.UI_MODE_NIGHT_YES

        return if (isNight) {
            KeyboardPalette(
                keyboardBackground = context.getColor(android.R.color.system_neutral1_900),
                charKeyBackground = context.getColor(android.R.color.system_neutral1_700),
                charKeyPressedBackground = context.getColor(android.R.color.system_neutral1_600),
                functionKeyBackground = context.getColor(android.R.color.system_neutral2_800),
                functionKeyPressedBackground = context.getColor(android.R.color.system_neutral2_700),
                accentKeyBackground = context.getColor(android.R.color.system_accent1_200),
                accentKeyPressedBackground = context.getColor(android.R.color.system_accent1_300),
                keyText = context.getColor(android.R.color.system_neutral1_50),
                keySubText = context.getColor(android.R.color.system_neutral2_300),
                accentKeyText = context.getColor(android.R.color.system_accent1_900),
                accentHighlight = context.getColor(android.R.color.system_accent1_200),
            )
        } else {
            KeyboardPalette(
                keyboardBackground = context.getColor(android.R.color.system_neutral1_100),
                charKeyBackground = context.getColor(android.R.color.system_neutral1_0),
                charKeyPressedBackground = context.getColor(android.R.color.system_neutral1_200),
                functionKeyBackground = context.getColor(android.R.color.system_neutral2_200),
                functionKeyPressedBackground = context.getColor(android.R.color.system_neutral2_300),
                accentKeyBackground = context.getColor(android.R.color.system_accent1_600),
                accentKeyPressedBackground = context.getColor(android.R.color.system_accent1_700),
                keyText = context.getColor(android.R.color.system_neutral1_900),
                keySubText = context.getColor(android.R.color.system_neutral2_600),
                accentKeyText = context.getColor(android.R.color.system_neutral1_0),
                accentHighlight = context.getColor(android.R.color.system_accent1_600),
            )
        }
    }

    private val LIGHT_PALETTE = KeyboardPalette(
        keyboardBackground = 0xFFE8EAEE.toInt(),
        charKeyBackground = 0xFFFFFFFF.toInt(),
        charKeyPressedBackground = 0xFFD5D9E0.toInt(),
        functionKeyBackground = 0xFFD8DCE3.toInt(),
        functionKeyPressedBackground = 0xFFC5CAD4.toInt(),
        accentKeyBackground = 0xFF1A73E8.toInt(),
        accentKeyPressedBackground = 0xFF1558B0.toInt(),
        keyText = 0xFF1B1C1E.toInt(),
        keySubText = 0xFF5F6368.toInt(),
        accentKeyText = 0xFFFFFFFF.toInt(),
        accentHighlight = 0xFF1A73E8.toInt(),
    )

    private val DARK_PALETTE = KeyboardPalette(
        keyboardBackground = 0xFF1B1C1E.toInt(),
        charKeyBackground = 0xFF33353A.toInt(),
        charKeyPressedBackground = 0xFF474A51.toInt(),
        functionKeyBackground = 0xFF26282C.toInt(),
        functionKeyPressedBackground = 0xFF3A3D43.toInt(),
        accentKeyBackground = 0xFF7FD8BE.toInt(),
        accentKeyPressedBackground = 0xFF63BEA3.toInt(),
        keyText = 0xFFF1F3F5.toInt(),
        keySubText = 0xFF9AA0A6.toInt(),
        accentKeyText = 0xFF0A3328.toInt(),
        accentHighlight = 0xFF7FD8BE.toInt(),
    )

    private val PURPLE_PALETTE = KeyboardPalette(
        keyboardBackground = 0xFF1F1A29.toInt(),
        charKeyBackground = 0xFF352D46.toInt(),
        charKeyPressedBackground = 0xFF4B4063.toInt(),
        functionKeyBackground = 0xFF292238.toInt(),
        functionKeyPressedBackground = 0xFF3E3454.toInt(),
        accentKeyBackground = 0xFFD0BCFF.toInt(),
        accentKeyPressedBackground = 0xFFB69DF8.toInt(),
        keyText = 0xFFF4EFFA.toInt(),
        keySubText = 0xFFB5A9C9.toInt(),
        accentKeyText = 0xFF381E72.toInt(),
        accentHighlight = 0xFFD0BCFF.toInt(),
    )
}
