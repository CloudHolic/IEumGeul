package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.util.TypedValue

/** Converts [value] from dp to pixels for this context's display density. */
internal fun Context.dp(value: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()