package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.graphics.RectF
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.model.KeySpec
import dev.cloudholic.ieumgeul.model.KeyboardLayout

/** Positioned key slot pairing its [KeySpec] with hit-test and visual bounds. */
internal class KeyCell(
    val spec: KeySpec,
    val isUtilityRow: Boolean,
    val hitRect: RectF,
    val drawRect: RectF
)

/** Computes key cell bounds and hit-testing for the active [KeyboardLayout]. */
internal class KeyGrid(context: Context) {
    private val padHorizontalPx =
        context.resources.getDimensionPixelSize(R.dimen.keyboard_padding_horizontal)
    private val padVerticalPx =
        context.resources.getDimensionPixelSize(R.dimen.keyboard_padding_vertical)
    private val mainRowHeightPx =
        context.resources.getDimensionPixelSize(R.dimen.keyboard_main_row_height)
    private val utilityRowHeightPx =
        context.resources.getDimensionPixelSize(R.dimen.keyboard_utility_row_height)
    private val keyInsetPx = context.resources.getDimension(R.dimen.key_inset)

    val cells: List<KeyCell>
        field = ArrayList<KeyCell>(24)

    fun measureContentHeight(layout: KeyboardLayout): Int =
        padVerticalPx * 2 + mainRowHeightPx * layout.mainRows.size + utilityRowHeightPx

    fun rebuild(layout: KeyboardLayout, viewWidth: Int) {
        cells.clear()

        if (viewWidth <= 0) return

        val usableWidth = (viewWidth - padHorizontalPx * 2).coerceAtLeast(1).toFloat()
        val leftOrigin = padHorizontalPx.toFloat()
        var currentTop = padVerticalPx.toFloat()

        for (row in layout.mainRows) {
            if (row.isEmpty()) continue

            val rowBottom = currentTop + mainRowHeightPx
            appendRowCells(row, isUtilityRow = false, leftOrigin, usableWidth, currentTop, rowBottom)
            currentTop = rowBottom
        }

        val utility = layout.utilityRow
        if (utility.isNotEmpty()) {
            val rowBottom = currentTop + utilityRowHeightPx
            appendRowCells(utility, isUtilityRow = true, leftOrigin, usableWidth, currentTop, rowBottom)
        }
    }

    fun findCellAt(x: Float, y: Float): KeyCell? {
        for (i in cells.indices) {
            val cell = cells[i]
            if (cell.hitRect.contains(x, y)) return cell
        }

        return null
    }

    private fun appendRowCells(
        row: List<KeySpec>,
        isUtilityRow: Boolean,
        leftOrigin: Float,
        usableWidth: Float,
        top: Float,
        bottom: Float,
    ) {
        val cellWidth = usableWidth / row.size

        for (col in row.indices) {
            val cellLeft = leftOrigin + col * cellWidth
            val cellRight = cellLeft + cellWidth
            val hit = RectF(cellLeft, top, cellRight, bottom)
            val draw = RectF(
                cellLeft + keyInsetPx,
                top + keyInsetPx,
                cellRight - keyInsetPx,
                bottom - keyInsetPx,
            )

            cells.add(KeyCell(row[col], isUtilityRow = isUtilityRow, hitRect = hit, drawRect=draw))
        }
    }
}