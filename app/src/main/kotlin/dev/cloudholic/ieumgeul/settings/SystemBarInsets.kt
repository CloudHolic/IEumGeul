package dev.cloudholic.ieumgeul.settings

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Pads this view by the system bar and cutout insets so content clears the status and navigation bars. */
internal fun View.padForSystemBars() =
    padBy(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

/** Like [padForSystemBars], but also keeps the content above the keyboard while a field is focused. */
internal fun View.padForSystemBarsAndIme() = padBy(
    WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or
            WindowInsetsCompat.Type.ime(),
)

private fun View.padBy(types: Int) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(types)
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        WindowInsetsCompat.CONSUMED
    }
}