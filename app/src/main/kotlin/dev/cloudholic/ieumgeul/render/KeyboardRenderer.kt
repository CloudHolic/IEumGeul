package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.KeyRole

/** Stateless-per-frame Canvas renderer for the keyboard surface and keycaps. */
internal class KeyboardRenderer(context: Context) {

    companion object {
        private val MODE_TOKENS = arrayOf("1", "A", "가", "★")
        private val IEU_TOKENS = arrayOf("ㅣ", "ㅡ")
        private val CHEONJIIN_COMPOUND_TOKENS = arrayOf("ㅣ", "·", "ㅡ")
    }

    private val iconContext = context.applicationContext

    private val keyInsetPx = context.resources.getDimension(R.dimen.key_inset)
    private val keyCornerRadiusPx = context.resources.getDimension(R.dimen.key_corner_radius)
    private val mainTextSizePx = context.resources.getDimension(R.dimen.key_main_text_size)
    private val utilityTextSizePx = context.resources.getDimension(R.dimen.key_utility_text_size)
    private val compactTextSizePx = context.resources.getDimension(R.dimen.key_compact_text_size)
    private val subTextSizePx = context.resources.getDimension(R.dimen.key_sub_text_size)
    private val nextSyllableLabel = context.resources.getString(R.string.key_next_syllable)
    private val iconSizePx = context.resources.getDimension(R.dimen.key_icon_size)
    private val subIconSizePx = context.resources.getDimension(R.dimen.key_sub_icon_size)
    private val iconCache = mutableMapOf<Int, Drawable>()

    private val specialKeycaps = SpecialKeycapRenderer(context)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
        enterActionLabel: String? = null,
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
                enterActionLabel = enterActionLabel,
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
        enterActionLabel: String? = null,
    ) {
        val spec = cell.spec
        val isAccentEnter = composingActive && spec.action == KeyAction.Enter
        val isPressed = cell === startCell || cell === targetHighlightCell

        if (slideBarOption != null) {
            bgPaint.color = if (slideBarHovered) palette.charKeyPressedBackground else palette.charKeyBackground
            canvas.drawRoundRect(cell.drawRect, keyCornerRadiusPx, keyCornerRadiusPx, bgPaint)

            labelPaint.color = palette.keyText
            labelPaint.isFakeBoldText = false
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
                specialKeycaps.drawAccentedTokenRow(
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
                specialKeycaps.drawAccentedTokenRow(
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
                specialKeycaps.drawAccentedTokenRow(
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
                    specialKeycaps.drawThreeCharBundle(canvas, cell.drawRect, spec.label, palette)
                    drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                    return
                }
            }

            is KeyAction.SymbolTriplet -> {
                specialKeycaps.drawSymbolTriplet(canvas, cell.drawRect, action, palette)
                drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
                return
            }

            is KeyAction.QwertyShift -> {
                specialKeycaps.drawShiftKey(canvas, cell.drawRect, action.state, palette, spec.icon?.let(::iconFor))
                return
            }

            else -> {}
        }

        val customEnterLabel = if (!isAccentEnter && spec.action == KeyAction.Enter) enterActionLabel else null
        val icon = if (isAccentEnter || customEnterLabel != null) null else spec.icon?.let(::iconFor)
        if (icon != null) {
            drawTintedIcon(
                canvas = canvas,
                icon = icon,
                left = cell.drawRect.centerX() - iconSizePx * 0.5f,
                top = cell.drawRect.centerY() - iconSizePx * 0.5f,
                sizePx = iconSizePx,
                color = palette.keyText,
            )
        } else {
            val displayLabel = when {
                isAccentEnter -> nextSyllableLabel
                customEnterLabel != null -> customEnterLabel
                else -> spec.label
            }
            labelPaint.color = if (isAccentEnter) palette.accentKeyText else palette.keyText
            labelPaint.isFakeBoldText = isAccentEnter || customEnterLabel != null
            labelPaint.textSize = when {
                isAccentEnter -> compactTextSizePx
                customEnterLabel != null -> utilityTextSizePx
                cell.isUtilityRow || spec.label.length >= 3 -> utilityTextSizePx
                else -> mainTextSizePx
            }

            drawCenteredText(canvas, displayLabel, cell.drawRect)
        }

        drawTopRightLabel(canvas, spec.topRightLabel, cell.drawRect, palette)
        drawSubIcon(canvas, spec.subIcon, cell.drawRect, palette)
        drawSubLabel(canvas, spec.subLabel, cell.drawRect, palette)
    }

    private fun iconFor(iconRes: Int): Drawable = iconCache.getOrPut(iconRes) {
        requireNotNull(AppCompatResources.getDrawable(iconContext, iconRes)) { "Missing key icon drawable" }
            .mutate()
    }

    private fun drawSubIcon(canvas: Canvas, iconRes: Int?, rect: RectF, palette: KeyboardPalette) {
        if (iconRes == null) return

        drawTintedIcon(
            canvas = canvas,
            icon = iconFor(iconRes),
            left = rect.right - keyInsetPx * 2f - subIconSizePx,
            top = rect.bottom - keyInsetPx * 1.5f - subIconSizePx,
            sizePx = subIconSizePx,
            color = palette.keySubText,
        )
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
        val maxWidth = (rect.width() - keyInsetPx * 2f).coerceAtLeast(1f)
        val measuredWidth = if (newlineIndex < 0) {
            labelPaint.measureText(text)
        } else {
            maxOf(
                labelPaint.measureText(text, 0, newlineIndex),
                labelPaint.measureText(text, newlineIndex + 1, text.length),
            )
        }
        if (measuredWidth > maxWidth) {
            labelPaint.textSize = (labelPaint.textSize * (maxWidth / measuredWidth)).coerceAtLeast(subTextSizePx)
        }

        val cx = rect.centerX()
        val saved = canvas.save()
        canvas.clipRect(rect)
        try {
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
        } finally {
            canvas.restoreToCount(saved)
        }
    }
}
