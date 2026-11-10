package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.ShiftState

/** Canvas renderer for composite keycaps: token rows, bundles, symbol triplets, and shift. */
internal class SpecialKeycapRenderer(context: Context) {

    private val keyInsetPx = context.resources.getDimension(R.dimen.key_inset)
    private val keyCornerRadiusPx = context.resources.getDimension(R.dimen.key_corner_radius)
    private val mainTextSizePx = context.resources.getDimension(R.dimen.key_main_text_size)
    private val utilityTextSizePx = context.resources.getDimension(R.dimen.key_utility_text_size)
    private val shiftStrokeWidthPx = context.resources.getDimension(R.dimen.shift_active_stroke_width)
    private val shiftLockDotRadiusPx = context.resources.getDimension(R.dimen.shift_lock_dot_radius)
    private val iconSizePx = context.resources.getDimension(R.dimen.key_icon_size)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shiftStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = shiftStrokeWidthPx
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }

    fun drawAccentedTokenRow(
        canvas: Canvas,
        rect: RectF,
        tokens: Array<String>,
        activeIndex: Int,
        textSizePx: Float,
        accentColor: Int,
        inactiveColor: Int,
        gapRatio: Float,
    ) {
        labelPaint.textSize = textSizePx
        val gap = textSizePx * gapRatio
        var totalWidth = gap * (tokens.size - 1)

        for (i in tokens.indices) {
            labelPaint.isFakeBoldText = i == activeIndex
            totalWidth += labelPaint.measureText(tokens[i])
        }
        labelPaint.textAlign = Paint.Align.LEFT

        var x = rect.centerX() - totalWidth * 0.5f
        val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f

        for (i in tokens.indices) {
            val active = i == activeIndex
            labelPaint.isFakeBoldText = active
            labelPaint.color = if (active) accentColor else inactiveColor
            val token = tokens[i]

            canvas.drawText(token, x, baseline, labelPaint)
            x += labelPaint.measureText(token) + gap
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
    }

    fun drawThreeCharBundle(
        canvas: Canvas,
        rect: RectF,
        label: String,
        palette: KeyboardPalette,
    ) {
        val textSizePx = mainTextSizePx * 0.85f
        val gap = textSizePx * 0.10f
        labelPaint.textSize = textSizePx

        var totalWidth = gap * 2f
        for (i in 0 until 3) {
            labelPaint.isFakeBoldText = i == 1
            totalWidth += labelPaint.measureText(label, i, i + 1)
        }
        labelPaint.textAlign = Paint.Align.LEFT

        var x = rect.centerX() - totalWidth * 0.5f
        val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
        for (i in 0 until 3) {
            val active = i == 1
            labelPaint.isFakeBoldText = active
            labelPaint.color = if (active) palette.accentHighlight else palette.keyText
            canvas.drawText(label, i, i + 1, x, baseline, labelPaint)
            x += labelPaint.measureText(label, i, i + 1) + gap
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
    }

    fun drawSymbolTriplet(
        canvas: Canvas,
        rect: RectF,
        action: KeyAction.SymbolTriplet,
        palette: KeyboardPalette,
    ) {
        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
        labelPaint.textSize = utilityTextSizePx
        labelPaint.color = palette.keyText

        val sideBaseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
        canvas.drawText(action.left, rect.left + rect.width() * 0.22f, sideBaseline, labelPaint)
        canvas.drawText(action.right, rect.left + rect.width() * 0.78f, sideBaseline, labelPaint)

        labelPaint.isFakeBoldText = true
        labelPaint.textSize = mainTextSizePx * 0.85f
        labelPaint.color = palette.accentHighlight

        val centerBaseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
        canvas.drawText(action.center, rect.centerX(), centerBaseline, labelPaint)
        labelPaint.isFakeBoldText = false
    }

    fun drawShiftKey(
        canvas: Canvas,
        rect: RectF,
        state: ShiftState,
        palette: KeyboardPalette,
        icon: Drawable?,
    ) {
        val active = state.isShifted
        if (active) {
            shiftStrokePaint.color = palette.accentHighlight
            canvas.drawRoundRect(rect, keyCornerRadiusPx, keyCornerRadiusPx, shiftStrokePaint)
        }

        if (state == ShiftState.CAPS_LOCK) {
            bgPaint.color = palette.accentHighlight
            canvas.drawCircle(
                rect.left + keyInsetPx * 2.5f,
                rect.top + keyInsetPx * 2.5f,
                shiftLockDotRadiusPx,
                bgPaint,
            )
        }

        val color = if (active) palette.accentHighlight else palette.keyText
        if (icon != null) {
            icon.mutate().setTint(color)

            val left = rect.centerX() - iconSizePx * 0.5f
            val top = rect.centerY() - iconSizePx * 0.5f

            icon.setBounds(
                left.toInt(),
                top.toInt(),
                (left + iconSizePx).toInt(),
                (top + iconSizePx).toInt(),
            )
            icon.draw(canvas)
        } else {
            labelPaint.textAlign = Paint.Align.CENTER
            labelPaint.isFakeBoldText = active
            labelPaint.textSize = mainTextSizePx
            labelPaint.color = color

            drawCenteredText(canvas, "⇧", rect)
            labelPaint.isFakeBoldText = false
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = active
        labelPaint.textSize = mainTextSizePx
        labelPaint.color = if (active) palette.accentHighlight else palette.keyText

        drawCenteredText(canvas, "⇧", rect)
        labelPaint.isFakeBoldText = false
    }

    private fun drawCenteredText(canvas: Canvas, text: String, rect: RectF) {
        val newlineIndex = text.indexOf('\n')
        val cx = rect.centerX()

        if (newlineIndex < 0) {
            val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
            canvas.drawText(text, cx, baseline, labelPaint)
        } else {
            val lineHeight = labelPaint.descent() - labelPaint.ascent()
            val firstCenterY = rect.centerY() - lineHeight * 0.52f
            val secondCenterY = rect.centerY() + lineHeight * 0.52f
            val offset = (labelPaint.ascent() + labelPaint.descent()) * 0.5f

            canvas.drawText(text, 0, newlineIndex, cx, firstCenterY - offset, labelPaint)
            canvas.drawText(
                text,
                newlineIndex + 1,
                text.length,
                cx,
                secondCenterY - offset,
                labelPaint,
            )
        }
    }
}