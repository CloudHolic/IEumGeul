package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.PopupWindow
import dev.cloudholic.ieumgeul.R

/** Visual payload rendered inside [KeyPreviewPopup]. */
sealed interface PopupContent {
    data class Single(val text: String) : PopupContent

    /** 3x3 directional hint grid in row-major order. */
    class GuideGrid(val cells: Array<String?>) : PopupContent {
        init {
            require(cells.size == 9) { "GuideGrid requires 9 cells" }
        }
    }
}

/** Purely visual floating preview and directional guide window. */
class KeyPreviewPopup(context: Context) {

    private val singleMinWidthPx =
        context.resources.getDimensionPixelSize(R.dimen.preview_single_min_width)
    private val singleHeightPx =
        context.resources.getDimensionPixelSize(R.dimen.preview_single_height)
    private val guideSizePx =
        context.resources.getDimensionPixelSize(R.dimen.preview_guide_size)
    private val verticalGapPx =
        context.resources.getDimensionPixelSize(R.dimen.preview_vertical_gap)
    private val edgeMarginPx =
        context.resources.getDimensionPixelSize(R.dimen.preview_edge_margin)

    private val cardView = PopupCardView(context)
    private val popupWindow = PopupWindow(cardView, singleMinWidthPx, singleHeightPx, false).apply {
        isTouchable = false
        isFocusable = false
        isClippingEnabled = false
        animationStyle = 0
        setBackgroundDrawable(null)
    }
    private val windowLocation = IntArray(2)

    fun show(
        anchorView: View,
        anchorKeyRect: RectF,
        content: PopupContent,
        palette: KeyboardPalette,
    ) {
        if (!anchorView.isAttachedToWindow || anchorView.windowToken == null) return

        val popupWidth: Int
        val popupHeight: Int

        when (content) {
            is PopupContent.Single -> {
                val maxSingleWidthPx = minOf(
                    (singleMinWidthPx * 2.8f).toInt(),
                    (anchorView.width - edgeMarginPx * 2).coerceAtLeast(singleMinWidthPx),
                )
                popupWidth = cardView.measureSingleWidth(content.text, singleMinWidthPx, maxSingleWidthPx)
                popupHeight = singleHeightPx
            }
            is PopupContent.GuideGrid -> {
                popupWidth = guideSizePx
                popupHeight = guideSizePx
            }
        }

        anchorView.getLocationInWindow(windowLocation)
        val windowLeft = windowLocation[0]
        val windowTop = windowLocation[1]

        val rawX = windowLeft + (anchorKeyRect.centerX() - popupWidth * 0.5f).toInt()
        val minX = windowLeft + edgeMarginPx
        val maxX = (windowLeft + anchorView.width - popupWidth - edgeMarginPx).coerceAtLeast(minX)
        val x = rawX.coerceIn(minX, maxX)
        val y = (windowTop + anchorKeyRect.top.toInt() - popupHeight - verticalGapPx).coerceAtLeast(0)

        cardView.bind(content, palette)
        if (popupWindow.isShowing) {
            popupWindow.update(x, y, popupWidth, popupHeight)
        } else {
            popupWindow.width = popupWidth
            popupWindow.height = popupHeight
            popupWindow.showAtLocation(anchorView, Gravity.NO_GRAVITY, x, y)
        }
    }

    fun dismiss() {
        if (popupWindow.isShowing) {
            popupWindow.dismiss()
        }
    }

    private class PopupCardView(context: Context) : View(context) {

        private val cornerRadiusPx = resources.getDimension(R.dimen.preview_corner_radius)
        private val strokeWidthPx = resources.getDimension(R.dimen.preview_stroke_width)
        private val singleTextSizePx = resources.getDimension(R.dimen.preview_single_text_size)
        private val singleCompactTextSizePx =
            resources.getDimension(R.dimen.preview_single_compact_text_size)
        private val guideTextSizePx = resources.getDimension(R.dimen.preview_guide_text_size)
        private val guideCenterTextSizePx =
            resources.getDimension(R.dimen.preview_guide_center_text_size)
        private val singleHorizontalPaddingPx = context.dp(10)

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx
        }
        private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT
        }

        private val cardRect = RectF()
        private val centerCellRect = RectF()

        private var content: PopupContent? = null
        private var palette: KeyboardPalette? = null

        fun bind(nextContent: PopupContent, nextPalette: KeyboardPalette) {
            content = nextContent
            palette = nextPalette
            invalidate()
        }

        fun measureSingleWidth(text: String, minWidthPx: Int, maxWidthPx: Int): Int {
            val display = sanitizeSingle(text)
            textPaint.isFakeBoldText = true
            textPaint.textSize = if (display.length >= 2) singleCompactTextSizePx else singleTextSizePx
            val desired = (textPaint.measureText(display) + singleHorizontalPaddingPx * 2f).toInt()
            return desired.coerceIn(minWidthPx, maxWidthPx)
        }

        override fun onDraw(canvas: Canvas) {
            val currentContent = content ?: return
            val currentPalette = palette ?: return
            val inset = strokeWidthPx * 0.5f
            cardRect.set(inset, inset, width - inset, height - inset)

            fillPaint.color = currentPalette.charKeyBackground
            canvas.drawRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, fillPaint)

            strokePaint.color = currentPalette.functionKeyPressedBackground
            canvas.drawRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, strokePaint)

            when (currentContent) {
                is PopupContent.Single -> drawSingle(canvas, currentContent.text, currentPalette)
                is PopupContent.GuideGrid -> drawGuideGrid(canvas, currentContent.cells, currentPalette)
            }
        }

        private fun drawSingle(canvas: Canvas, text: String, currentPalette: KeyboardPalette) {
            val display = sanitizeSingle(text)
            textPaint.color = currentPalette.keyText
            textPaint.isFakeBoldText = true
            textPaint.textSize = if (display.length >= 2) singleCompactTextSizePx else singleTextSizePx

            val availWidth = (width - singleHorizontalPaddingPx * 2f).coerceAtLeast(1f)
            val ellipsized = TextUtils.ellipsize(display, textPaint, availWidth, TextUtils.TruncateAt.END)
            val baseline = height * 0.5f - (textPaint.ascent() + textPaint.descent()) * 0.5f
            canvas.drawText(ellipsized, 0, ellipsized.length, width * 0.5f, baseline, textPaint)
        }

        private fun drawGuideGrid(
            canvas: Canvas,
            cells: Array<String?>,
            currentPalette: KeyboardPalette,
        ) {
            val cellW = width / 3f
            val cellH = height / 3f

            centerCellRect.set(cellW, cellH, cellW * 2f, cellH * 2f)
            fillPaint.color = currentPalette.functionKeyBackground
            val innerRadius = cornerRadiusPx * 0.6f
            canvas.drawRoundRect(centerCellRect, innerRadius, innerRadius, fillPaint)

            for (index in 0 until 9) {
                val token = cells[index] ?: continue
                val row = index / 3
                val col = index % 3
                val isCenter = index == 4

                textPaint.isFakeBoldText = isCenter
                textPaint.textSize = if (isCenter) guideCenterTextSizePx else guideTextSizePx
                textPaint.color =
                    if (isCenter) currentPalette.accentHighlight else currentPalette.keyText

                val cx = (col + 0.5f) * cellW
                val cy = (row + 0.5f) * cellH
                val baseline = cy - (textPaint.ascent() + textPaint.descent()) * 0.5f
                canvas.drawText(token, cx, baseline, textPaint)
            }
        }

        private fun sanitizeSingle(text: String): String =
            if ('\n' in text || '\r' in text) text.replace('\r', ' ').replace('\n', ' ').trim() else text
    }
}