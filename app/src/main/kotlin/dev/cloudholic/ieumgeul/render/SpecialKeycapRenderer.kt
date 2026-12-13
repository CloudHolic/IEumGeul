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
    private val shiftStrokeWidthPx =
        context.resources.getDimension(R.dimen.shift_active_stroke_width)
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
        val widths = FloatArray(tokens.size)
        var totalWidth = gap * (tokens.size - 1)

        for (i in tokens.indices) {
            labelPaint.isFakeBoldText = i == activeIndex
            widths[i] = labelPaint.measureText(tokens[i])
            totalWidth += widths[i]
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
            x += widths[i] + gap
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
    }

    /** Draws [tokens] (up, left, right, down) at the side of the key each one is flicked toward. */
    fun drawModeCross(
        canvas: Canvas,
        rect: RectF,
        tokens: Array<String>,
        activeIndex: Int,
        textSizePx: Float,
        palette: KeyboardPalette,
    ) {
        labelPaint.textSize = textSizePx
        val centerBaseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
        val offsetX = rect.width() * 0.27f
        val offsetY = rect.height() * 0.27f

        for (i in tokens.indices) {
            val active = i == activeIndex
            labelPaint.isFakeBoldText = active
            labelPaint.color = if (active) palette.accentHighlight else palette.keySubText

            val x = when (i) {
                1 -> rect.centerX() - offsetX
                2 -> rect.centerX() + offsetX
                else -> rect.centerX()
            }
            val baseline = when (i) {
                0 -> centerBaseline - offsetY
                3 -> centerBaseline + offsetY
                else -> centerBaseline
            }
            canvas.drawText(tokens[i], x, baseline, labelPaint)
        }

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

        val widths = FloatArray(3)
        var totalWidth = gap * 2f

        for (i in 0 until 3) {
            labelPaint.isFakeBoldText = i == 1
            widths[i] = labelPaint.measureText(label, i, i + 1)
            totalWidth += widths[i]
        }
        labelPaint.textAlign = Paint.Align.LEFT

        var x = rect.centerX() - totalWidth * 0.5f
        val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
        for (i in 0 until 3) {
            val active = i == 1
            labelPaint.isFakeBoldText = active
            labelPaint.color = if (active) palette.accentHighlight else palette.keyText
            canvas.drawText(label, i, i + 1, x, baseline, labelPaint)
            x += widths[i] + gap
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
            drawTintedIcon(
                canvas = canvas,
                icon = icon,
                left = rect.centerX() - iconSizePx * 0.5f,
                top = rect.centerY() - iconSizePx * 0.5f,
                sizePx = iconSizePx,
                color = color,
            )
        } else {
            labelPaint.textAlign = Paint.Align.CENTER
            labelPaint.isFakeBoldText = active
            labelPaint.textSize = mainTextSizePx
            labelPaint.color = color

            val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f
            canvas.drawText("⇧", rect.centerX(), baseline, labelPaint)
            labelPaint.isFakeBoldText = false
        }
    }
}

/** Draws a pre-mutated [icon] tinted with [color] in a [sizePx] square at ([left], [top]). */
internal fun drawTintedIcon(
    canvas: Canvas,
    icon: Drawable,
    left: Float,
    top: Float,
    sizePx: Float,
    color: Int,
) {
    icon.setTint(color)
    icon.setBounds(
        left.toInt(),
        top.toInt(),
        (left + sizePx).toInt(),
        (top + sizePx).toInt(),
    )
    icon.draw(canvas)
}