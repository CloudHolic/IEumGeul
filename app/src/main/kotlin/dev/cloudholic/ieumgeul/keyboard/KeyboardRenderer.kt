package dev.cloudholic.ieumgeul.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.KeyRole
import dev.cloudholic.ieumgeul.model.ShiftState

/** Stateless-per-frame Canvas renderer for the keyboard surface and keycaps. */
internal class KeyboardRenderer(context: Context) {

    companion object {
        private val MODE_TOKENS = arrayOf("1", "A", "가", "★")
        private val IEU_TOKENS = arrayOf("ㅣ", "ㅡ")
        private val CHEONJIIN_COMPOUND_TOKENS = arrayOf("ㅣ", "·", "ㅡ")
    }

    private val keyInsetPx = context.resources.getDimension(R.dimen.key_inset)
    private val keyCornerRadiusPx = context.resources.getDimension(R.dimen.key_corner_radius)
    private val mainTextSizePx = context.resources.getDimension(R.dimen.key_main_text_size)
    private val utilityTextSizePx = context.resources.getDimension(R.dimen.key_utility_text_size)
    private val compactTextSizePx = context.resources.getDimension(R.dimen.key_compact_text_size)
    private val subTextSizePx = context.resources.getDimension(R.dimen.key_sub_text_size)
    private val shiftStrokeWidthPx = context.resources.getDimension(R.dimen.shift_active_stroke_width)
    private val shiftLockDotRadiusPx = context.resources.getDimension(R.dimen.shift_lock_dot_radius)
    private val nextSyllableLabel = context.resources.getString(R.string.key_next_syllable)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shiftStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = shiftStrokeWidthPx
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }
    private val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        textSize = subTextSizePx
    }

    fun draw(
        canvas: Canvas,
        cells: List<KeyCell>,
        palette: KeyboardPalette,
        composingActive: Boolean,
        activeModeIndex: Int,
        startCell: KeyCell?,
        targetHighlightCell: KeyCell?,
        slideBarOptions: List<String>? = null,
        slideBarHoverIndex: Int = -1,
    ) {
        canvas.drawColor(palette.keyboardBackground)

        val utilityStart = if (slideBarOptions != null) cells.indexOfFirst { it.isUtilityRow } else -1

        for (i in cells.indices) {
            val slideIndex =
                if (slideBarOptions != null && i > utilityStart && i <= utilityStart + slideBarOptions.size) {
                    i - utilityStart - 1
                } else {
                    -1
                }

            drawCell(
                canvas = canvas,
                cell = cells[i],
                palette = palette,
                composingActive = composingActive,
                activeModeIndex = activeModeIndex,
                startCell = startCell,
                targetHighlightCell = targetHighlightCell,
                slideBarOption = slideBarOptions?.getOrNull(slideIndex),
                slideBarHovered = slideIndex >= 0 && slideIndex == slideBarHoverIndex,
            )
        }
    }

    private fun drawCell(
        canvas: Canvas,
        cell: KeyCell,
        palette: KeyboardPalette,
        composingActive: Boolean,
        activeModeIndex: Int,
        startCell: KeyCell?,
        targetHighlightCell: KeyCell?,
        slideBarOption: String? = null,
        slideBarHovered: Boolean = false,
    ) {
        val spec = cell.spec
        val isAccentEnter = composingActive && spec.action == KeyAction.Enter
        val isPressed = cell === startCell || cell === targetHighlightCell

        if (slideBarOption != null) {
            bgPaint.color = if (slideBarHovered) palette.charKeyPressedBackground else palette.charKeyBackground
            canvas.drawRoundRect(cell.drawRect, keyCornerRadiusPx, keyCornerRadiusPx, bgPaint)

            labelPaint.color = palette.keyText
            labelPaint.textSize = utilityTextSizePx
            drawCenteredText(canvas, slideBarOption, cell.drawRect)

            return
        }

        bgPaint.color = when {
            isAccentEnter ->
                if (isPressed) palette.accentKeyPressedBackground else palette.accentKeyBackground
            spec.role == KeyRole.FUNCTION ->
                if (isPressed) palette.functionKeyPressedBackground else palette.functionKeyBackground
            else ->
                if (isPressed) palette.charKeyPressedBackground else palette.charKeyBackground
        }
        canvas.drawRoundRect(cell.drawRect, keyCornerRadiusPx, keyCornerRadiusPx, bgPaint)

        when (val action = spec.action) {
            KeyAction.ModeSwitch -> {
                drawAccentedTokenRow(
                    canvas = canvas,
                    rect = cell.drawRect,
                    tokens = MODE_TOKENS,
                    activeIndex = activeModeIndex,
                    textSizePx = compactTextSizePx,
                    accentColor = palette.accentHighlight,
                    inactiveColor = palette.keySubText,
                    gapRatio = 0.35f,
                )
                return
            }

            KeyAction.HangulIeuVowel -> {
                drawAccentedTokenRow(
                    canvas = canvas,
                    rect = cell.drawRect,
                    tokens = IEU_TOKENS,
                    activeIndex = 0,
                    textSizePx = mainTextSizePx,
                    accentColor = palette.accentHighlight,
                    inactiveColor = palette.keyText,
                    gapRatio = 0.12f,
                )
                drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                return
            }

            KeyAction.HangulCheonjiinCompound -> {
                drawAccentedTokenRow(
                    canvas = canvas,
                    rect = cell.drawRect,
                    tokens = CHEONJIIN_COMPOUND_TOKENS,
                    activeIndex = 1,
                    textSizePx = mainTextSizePx * 0.85f,
                    accentColor = palette.accentHighlight,
                    inactiveColor = palette.keyText,
                    gapRatio = 0.08f,
                )
                drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                return
            }

            is KeyAction.NineWayFlick -> {
                if (spec.label.length == 3) {
                    drawThreeCharBundle(canvas, cell.drawRect, spec.label, palette)
                    drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                    return
                }
            }

            is KeyAction.SymbolTriplet -> {
                drawSymbolTriplet(canvas, cell.drawRect, action, palette)
                drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                return
            }

            is KeyAction.QwertyShift -> {
                drawShiftKey(canvas, cell.drawRect, action.state, palette)
                return
            }

            else -> {}
        }

        val displayLabel = if (isAccentEnter) nextSyllableLabel else spec.label
        labelPaint.color = if (isAccentEnter) palette.accentKeyText else palette.keyText
        labelPaint.isFakeBoldText = isAccentEnter
        labelPaint.textSize = when {
            isAccentEnter -> compactTextSizePx
            cell.isUtilityRow || spec.label.length >= 3 -> utilityTextSizePx
            else -> mainTextSizePx
        }

        drawCenteredText(canvas, displayLabel, cell.drawRect)
        drawTopRightLabel(canvas, spec.topRightLabel, cell.drawRect, palette)
        drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
    }

    private fun drawTopRightLabel(
        canvas: Canvas,
        topRightLabel: String?,
        rect: RectF,
        palette: KeyboardPalette,
    ) {
        if (topRightLabel == null) return

        subLabelPaint.color = palette.keySubText
        canvas.drawText(
            topRightLabel,
            rect.right - keyInsetPx * 1.5f,
            rect.top + keyInsetPx * 1.2f - subLabelPaint.ascent(),
            subLabelPaint,
        )
    }

    private fun drawSubLabel(
        canvas: Canvas,
        subLabel: String?,
        rect: RectF,
        palette: KeyboardPalette,
    ) {
        if (subLabel == null) return

        subLabelPaint.color = palette.keySubText
        canvas.drawText(
            subLabel,
            rect.right - keyInsetPx * 2f,
            rect.bottom - keyInsetPx * 1.5f - subLabelPaint.descent(),
            subLabelPaint,
        )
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

    private fun drawAccentedTokenRow(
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

    private fun drawThreeCharBundle(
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

    private fun drawSymbolTriplet(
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

    private fun drawShiftKey(
        canvas: Canvas,
        rect: RectF,
        state: ShiftState,
        palette: KeyboardPalette,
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

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = active
        labelPaint.textSize = mainTextSizePx
        labelPaint.color = if (active) palette.accentHighlight else palette.keyText

        drawCenteredText(canvas, "⇧", rect)
        labelPaint.isFakeBoldText = false
    }
}
