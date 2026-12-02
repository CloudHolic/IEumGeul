package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.graphics.RectF
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.model.KeySpec
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import kotlin.math.max

/** Positioned key slot pairing its [KeySpec] with hit-test and visual bounds. */
internal class KeyCell(
    val spec: KeySpec,
    val isUtilityRow: Boolean,
    val hitRect: RectF,
    val drawRect: RectF
)

/** Computes key cell bounds and hit-testing for the active [KeyboardLayout]. */
internal class KeyGrid(private val context: Context) {
    private var padHorizontalPx = 0
    private var padVerticalPx = 0
    private var mainRowHeightPx = 0
    private var utilityRowHeightPx = 0
    private var keyInsetPx = 0f

    val cells: List<KeyCell>
        field = ArrayList<KeyCell>(36)

    /** Width scale applied to the main rows only. */
    var mainGridScale = 1f

    /** Horizontal placement of the freed margin, -4 through 4. */
    var mainGridOffsetUnits = 0

    var leftInsetPx = 0
    var rightInsetPx = 0

    var utilityCells: List<KeyCell> = emptyList()
        private set

    init {
        refreshDimensions()
    }

    fun refreshDimensions() {
        val res = context.resources

        padHorizontalPx = res.getDimensionPixelSize(R.dimen.keyboard_padding_horizontal)
        padVerticalPx = res.getDimensionPixelSize(R.dimen.keyboard_padding_vertical)
        mainRowHeightPx = res.getDimensionPixelSize(R.dimen.keyboard_main_row_height)
        utilityRowHeightPx = res.getDimensionPixelSize(R.dimen.keyboard_utility_row_height)
        keyInsetPx = res.getDimension(R.dimen.key_inset)
    }

    fun measureContentHeight(layout: KeyboardLayout): Int =
        padVerticalPx * 2 + mainRowHeightPx * layout.mainRows.size +
            if (layout.utilityRow.isNotEmpty()) utilityRowHeightPx else 0

    fun rebuild(layout: KeyboardLayout, viewWidth: Int) {
        cells.clear()
        utilityCells = emptyList()

        if (viewWidth <= 0) return

        val usableWidth = (viewWidth - leftInsetPx - rightInsetPx - padHorizontalPx * 2).coerceAtLeast(1).toFloat()
        val leftOrigin = (leftInsetPx + padHorizontalPx).toFloat()

        val mainWidth = usableWidth * mainGridScale
        val mainLeft = leftOrigin + (usableWidth - mainWidth) * (mainGridOffsetUnits + 4) / 8f

        var currentTop = padVerticalPx.toFloat()

        for (row in layout.mainRows) {
            if (row.isEmpty()) continue

            val rowBottom = currentTop + mainRowHeightPx
            appendRowCells(
                row = row,
                isUtilityRow = false,
                minRowWeight = layout.minRowWeight,
                leftOrigin = mainLeft,
                usableWidth = mainWidth,
                top = currentTop,
                bottom = rowBottom,
            )
            currentTop = rowBottom
        }

        val utility = layout.utilityRow
        if (utility.isNotEmpty()) {
            val rowBottom = currentTop + utilityRowHeightPx
            appendRowCells(
                row = utility,
                isUtilityRow = true,
                minRowWeight = layout.minRowWeight,
                leftOrigin = leftOrigin,
                usableWidth = usableWidth,
                top = currentTop,
                bottom = rowBottom,
            )
            utilityCells = cells.filter { it.isUtilityRow }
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
        minRowWeight: Float,
        leftOrigin: Float,
        usableWidth: Float,
        top: Float,
        bottom: Float,
    ) {
        var rowWeightSum = 0f
        for (i in row.indices) {
            rowWeightSum += row[i].weight
        }
        if (rowWeightSum <= 0f) return

        val effectiveTotalWeight = max(rowWeightSum, minRowWeight)
        val unitWidth = usableWidth / effectiveTotalWeight
        var cellLeft = leftOrigin + (usableWidth - rowWeightSum * unitWidth) * 0.5f

        for (col in row.indices) {
            val spec = row[col]
            val cellRight = cellLeft + spec.weight * unitWidth
            val hit = RectF(cellLeft, top, cellRight, bottom)
            val draw = RectF(
                cellLeft + keyInsetPx,
                top + keyInsetPx,
                cellRight - keyInsetPx,
                bottom - keyInsetPx,
            )

            cells.add(KeyCell(row[col], isUtilityRow = isUtilityRow, hitRect = hit, drawRect=draw))
            cellLeft = cellRight
        }
    }
}