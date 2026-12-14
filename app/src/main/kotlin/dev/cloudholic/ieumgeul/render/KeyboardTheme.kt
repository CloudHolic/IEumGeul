package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.content.res.Configuration
import dev.cloudholic.ieumgeul.model.ThemePreset

/** Resolved ARGB colors for rendering the keyboard surface and keycaps. */
data class KeyboardPalette(
    val keyboardBackground: Int,
    val charKeyBackground: Int,
    val charKeyPressedBackground: Int,
    val functionKeyBackground: Int,
    val functionKeyPressedBackground: Int,
    val accentKeyBackground: Int,
    val accentKeyPressedBackground: Int,
    val keyEdge: Int,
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
    ): KeyboardPalette {
        val isNight = when (preset) {
            ThemePreset.SYSTEM_DYNAMIC ->
                context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            ThemePreset.LIGHT -> false
            ThemePreset.DARK -> true
        }

        return resolveDynamic(context, isNight)
    }

    private fun resolveDynamic(context: Context, isNight: Boolean): KeyboardPalette = if (isNight) {
        KeyboardPalette(
            keyboardBackground = context.getColor(android.R.color.system_neutral1_1000),
            charKeyBackground = context.getColor(android.R.color.system_neutral1_600),
            charKeyPressedBackground = context.getColor(android.R.color.system_neutral1_500),
            functionKeyBackground = context.getColor(android.R.color.system_neutral2_900),
            functionKeyPressedBackground = context.getColor(android.R.color.system_neutral2_700),
            accentKeyBackground = context.getColor(android.R.color.system_accent1_200),
            accentKeyPressedBackground = context.getColor(android.R.color.system_accent1_300),
            keyEdge = context.getColor(android.R.color.system_neutral1_1000),
            keyText = context.getColor(android.R.color.system_neutral1_50),
            keySubText = context.getColor(android.R.color.system_neutral2_200),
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
            keyEdge = context.getColor(android.R.color.system_neutral2_400),
            keyText = context.getColor(android.R.color.system_neutral1_900),
            keySubText = context.getColor(android.R.color.system_neutral2_600),
            accentKeyText = context.getColor(android.R.color.system_neutral1_0),
            accentHighlight = context.getColor(android.R.color.system_accent1_600),
        )
    }
}
