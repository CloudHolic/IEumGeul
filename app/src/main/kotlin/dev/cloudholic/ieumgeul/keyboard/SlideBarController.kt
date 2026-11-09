package dev.cloudholic.ieumgeul.keyboard

import android.view.View
import dev.cloudholic.ieumgeul.render.KeyGrid
import dev.cloudholic.ieumgeul.render.KeyPreviewPopup
import dev.cloudholic.ieumgeul.render.KeyboardPalette
import dev.cloudholic.ieumgeul.render.PopupContent

/** Slide-bar state entered by a right flick on the menu key. */
internal class SlideBarController(
    private val host: View,
    private val grid: KeyGrid,
    private val previewPopup: KeyPreviewPopup,
) {

    var isActive = false
        private set
    var hoverIndex = -1
        private set

    fun enter() {
        isActive = true
        hoverIndex = -1
    }

    fun updateHover(x: Float, y: Float, options: List<String>, palette: KeyboardPalette) {
        val utilityCells = grid.cells.filter { it.isUtilityRow }
        val hoveredIndex = grid.findCellAt(x, y)?.let(utilityCells::indexOf) ?: -1
        hoverIndex = if (hoveredIndex in 1..options.size) hoveredIndex - 1 else -1

        if (hoverIndex >= 0) {
            previewPopup.show(
                host,
                utilityCells[hoverIndex + 1].drawRect,
                PopupContent.Single(options[hoverIndex]),
                palette,
            )
        } else {
            previewPopup.dismiss()
        }
    }

    fun reset() {
        isActive = false
        hoverIndex = -1
    }
}