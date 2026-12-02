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

    /** Returns true when the hovered option index changed and the host must redraw. */
    fun updateHover(
        x: Float,
        y: Float,
        options: List<String>,
        palette: KeyboardPalette,
        showPreview: Boolean,
    ): Boolean {
        val cellIndex = grid.findCellAt(x, y)?.let(grid.utilityCells::indexOf) ?: -1
        val index = if (cellIndex in 1..options.size) cellIndex - 1 else -1
        if (index == hoverIndex) return false

        hoverIndex = index
        if (index >= 0 && showPreview) {
            previewPopup.show(
                host,
                grid.utilityCells[index + 1].drawRect,
                PopupContent.Single(options[index]),
                palette,
            )
        } else {
            previewPopup.dismiss()
        }

        return true
    }

    fun reset() {
        isActive = false
        hoverIndex = -1
    }
}