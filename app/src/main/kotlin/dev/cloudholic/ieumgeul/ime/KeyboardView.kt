package dev.cloudholic.ieumgeul.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.KeyRole
import dev.cloudholic.ieumgeul.model.KeySpec
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardLayouts

/** Semantic input callbacks emitted by [KeyboardView]. */
interface KeyboardInputListener {
    fun onConsonantTap(jamo: Char, timestampMs: Long)
    fun onConsonantFlick(jamo: Char, direction: GestureDirection, release: FlickRelease)
    fun onVowelElementTap(element: VowelElement)
    fun onCommitLiteral(text: String)
    fun onEnterTap()
    fun onBackspaceTap()
    fun onHideKeyboardRequest()
}

/** Single-canvas keyboard renderer and touch-stroke tracker. */
class KeyboardView(context: Context) : View(context) {

    companion object {
        private const val BACKSPACE_REPEAT_INITIAL_DELAY_MS = 450L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 60L
        private val MODE_TOKENS = arrayOf("1", "A", "가", "★")
        private const val ACTIVE_MODE_INDEX = 2
    }

    private class KeyCell(
        val spec: KeySpec,
        val isUtilityRow: Boolean,
        val hitRect: RectF,
        val drawRect: RectF
    )

    var listener: KeyboardInputListener? = null

    var layout: KeyboardLayout = KeyboardLayouts.cheonjiin6x3
        set(value) {
            if (field != value) {
                field = value
                rebuildCells(width)
                requestLayout()
                invalidate()
            }
        }

    private var themePreset: ThemePreset = ThemePreset.SYSTEM_DYNAMIC
    private var palette: KeyboardPalette = KeyboardTheme.resolve(context, themePreset)
    private var composingActive = false
    private var bottomInsetPx = 0

    private val padHorizontalPx = resources.getDimensionPixelSize(R.dimen.keyboard_padding_horizontal)
    private val padVerticalPx = resources.getDimensionPixelSize(R.dimen.keyboard_padding_vertical)
    private val mainRowHeightPx = resources.getDimensionPixelSize(R.dimen.keyboard_main_row_height)
    private val utilityRowHeightPx = resources.getDimensionPixelSize(R.dimen.keyboard_utility_row_height)
    private val keyInsetPx = resources.getDimension(R.dimen.key_inset)
    private val keyCornerRadiusPx = resources.getDimension(R.dimen.key_corner_radius)
    private val mainTextSizePx = resources.getDimension(R.dimen.key_main_text_size)
    private val utilityTextSizePx = resources.getDimension(R.dimen.key_utility_text_size)
    private val compactTextSizePx = resources.getDimension(R.dimen.key_compact_text_size)
    private val subTextSizePx = resources.getDimension(R.dimen.key_sub_text_size)
    private val flickThresholdPx = resources.getDimension(R.dimen.flick_threshold_normal)
    private val nextSyllableLabel = resources.getString(R.string.key_next_syllable)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }
    private val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        textSize = subTextSizePx
    }

    private val cells = ArrayList<KeyCell>(24)

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var startCell: KeyCell? = null
    private var targetHighlightCell: KeyCell? = null
    private var downX = 0f
    private var downY = 0f
    private var lockedDirection: GestureDirection? = null
    private var leftStartKey = false
    private var backspaceRepeated = false

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (startCell?.spec?.action != KeyAction.Backspace || lockedDirection != null) return

            backspaceRepeated = true
            listener?.onBackspaceTap()
            postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
        }
    }

    fun setComposingActive(active: Boolean) {
        if (composingActive != active) {
            composingActive = active
            invalidate()
        }
    }

    fun refreshTheme(preset: ThemePreset = themePreset) {
        themePreset = preset
        palette = KeyboardTheme.resolve(context, preset)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    override fun onDetachedFromWindow() {
        cancelStroke()
        super.onDetachedFromWindow()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
        if (bottomInsetPx != bottom) {
            bottomInsetPx = bottom
            requestLayout()
        }

        return insets
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val contentHeight = padVerticalPx * 2 + mainRowHeightPx * layout.mainRows.size + utilityRowHeightPx
        val resolvedWidth = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(resolvedWidth, contentHeight + bottomInsetPx)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildCells(w)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(palette.keyboardBackground)

        for (i in cells.indices) {
            drawCell(canvas, cells[i])
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startStroke(event.getPointerId(0), event.x, event.y)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val newIndex = event.actionIndex
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    val prevIndex = event.findPointerIndex(activePointerId)
                    if (prevIndex >= 0) {
                        val prevX = event.getX(prevIndex)
                        val prevY = event.getY(prevIndex)
                        updateStroke(prevX, prevY)
                        finishStroke(prevX, prevY, event.eventTime)
                    } else {
                        cancelStroke()
                    }
                }

                startStroke(
                    event.getPointerId(newIndex),
                    event.getX(newIndex),
                    event.getY(newIndex),
                )
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    updateStroke(event.getX(index), event.getY(index))
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == activePointerId) {
                    val x = event.getX(index)
                    val y = event.getY(index)
                    updateStroke(x, y)
                    finishStroke(x, y, event.eventTime)
                }
            }
            MotionEvent.ACTION_UP -> {
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    val x = event.getX(index)
                    val y = event.getY(index)
                    updateStroke(x, y)
                    finishStroke(x, y, event.eventTime)
                } else {
                    cancelStroke()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelStroke()
            }
        }

        return true
    }

    private fun startStroke(pointerId: Int, x: Float, y: Float) {
        removeCallbacks(backspaceRepeatRunnable)

        val cell = findCellAt(x, y)
        activePointerId = pointerId
        startCell = cell
        targetHighlightCell = null
        downX = x
        downY = y
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false

        if (cell?.spec?.action == KeyAction.Backspace) {
            postDelayed(backspaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }

        invalidate()
    }

    private fun updateStroke(x: Float, y: Float) {
        val origin = startCell ?: return
        if (!origin.hitRect.contains(x, y)) {
            leftStartKey = true
        }

        if (lockedDirection == null) {
            val dx = x - downX
            val dy = y - downY
            lockedDirection = if (origin.spec.action is KeyAction.Consonant) {
                TouchGestureClassifier.classifyEightWay(dx, dy, flickThresholdPx)
            } else {
                TouchGestureClassifier.classifyFourWay(dx, dy, flickThresholdPx)
            }
            if (lockedDirection != null) {
                removeCallbacks(backspaceRepeatRunnable)
            }
        }

        val nextHighlight = if (origin.spec.action is KeyAction.Consonant && lockedDirection != null) {
            val hovered = findCellAt(x, y)
            if (hovered != null && isValidFlickReleaseTarget(hovered, origin)) hovered else null
        } else {
            null
        }

        if (targetHighlightCell !== nextHighlight) {
            targetHighlightCell = nextHighlight
            invalidate()
        }
    }

    private fun finishStroke(upX: Float, upY: Float, eventTimeMs: Long) {
        removeCallbacks(backspaceRepeatRunnable)

        val origin = startCell
        val direction = lockedDirection
        val hadLeftStart = leftStartKey
        val hadBackspaceResult = backspaceRepeated

        activePointerId = MotionEvent.INVALID_POINTER_ID
        startCell = null
        targetHighlightCell = null
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false
        invalidate()

        if (origin == null) return

        when (val action = origin.spec.action) {
            is KeyAction.Consonant -> {
                if (direction == null) {
                    listener?.onConsonantTap(action.jamo, eventTimeMs)
                } else {
                    val release = resolveFlickRelease(findCellAt(upX, upY), hadLeftStart)
                    listener?.onConsonantFlick(action.jamo, direction, release)
                }
            }
            is KeyAction.VowelElementKey -> {
                if (direction == null) {
                    listener?.onVowelElementTap(action.element)
                }
            }
            KeyAction.PunctuationFlick -> {
                val symbol = when(direction) {
                    null, GestureDirection.DOWN -> "."
                    GestureDirection.LEFT -> ","
                    GestureDirection.RIGHT -> "?"
                    GestureDirection.UP -> "!"
                    else -> null
                }
                if (symbol != null) listener?.onCommitLiteral(symbol)
            }
            KeyAction.Menu -> {
                if (direction == GestureDirection.DOWN) {
                    listener?.onHideKeyboardRequest()
                }
            }
            KeyAction.ModeSwitch -> {}
            KeyAction.Space -> {
                if (direction == null) {
                    listener?.onCommitLiteral(" ")
                }
            }
            KeyAction.Enter -> {
                if (direction == null)
                    listener?.onEnterTap()
            }
            KeyAction.Backspace -> {
                if (!hadBackspaceResult && direction == null) {
                    listener?.onBackspaceTap()
                }
            }
        }
    }

    private fun cancelStroke() {
        removeCallbacks(backspaceRepeatRunnable)

        activePointerId = MotionEvent.INVALID_POINTER_ID
        startCell = null
        targetHighlightCell = null
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false

        invalidate()
    }

    private fun isValidFlickReleaseTarget(hovered: KeyCell, origin: KeyCell): Boolean =
        when (hovered.spec.action) {
            is KeyAction.Consonant -> hovered !== origin || leftStartKey
            is KeyAction.VowelElementKey, KeyAction.Enter -> true
            else -> false
        }

    private fun resolveFlickRelease(releaseCell: KeyCell?, hadLeftStart: Boolean): FlickRelease {
        if (releaseCell == null) return FlickRelease.Neutral

        return when (val action = releaseCell.spec.action) {
            is KeyAction.Consonant ->
                if (hadLeftStart) FlickRelease.OnConsonant(action.jamo) else FlickRelease.Neutral
            is KeyAction.VowelElementKey -> FlickRelease.OnVowel(action.element)
            KeyAction.Enter -> FlickRelease.OnNextSyllableKey
            else -> FlickRelease.Neutral
        }
    }

    private fun findCellAt(x: Float, y: Float): KeyCell? {
        for (i in cells.indices) {
            val cell = cells[i]
            if (cell.hitRect.contains(x, y)) return cell
        }

        return null
    }

    private fun rebuildCells(viewWidth: Int) {
        cells.clear()

        if (viewWidth <= 0) return

        val usableWidth = (viewWidth - padHorizontalPx * 2).coerceAtLeast(1).toFloat()
        val leftOrigin = padHorizontalPx.toFloat()
        var currentTop = padVerticalPx.toFloat()

        for (row in layout.mainRows) {
            if (row.isEmpty()) continue

            val cellWidth = usableWidth / row.size
            val rowBottom = currentTop + mainRowHeightPx

            for (col in row.indices) {
                val cellLeft = leftOrigin + col * cellWidth
                val cellRight = cellLeft + cellWidth
                val hit = RectF(cellLeft, currentTop, cellRight, rowBottom)
                val draw = RectF(
                    cellLeft + keyInsetPx,
                    currentTop + keyInsetPx,
                    cellRight - keyInsetPx,
                    rowBottom - keyInsetPx,
                )

                cells.add(KeyCell(row[col], isUtilityRow = false, hitRect = hit, drawRect = draw))
            }

            currentTop = rowBottom
        }

        val utility = layout.utilityRow
        if (utility.isNotEmpty()) {
            val cellWidth = usableWidth / utility.size
            val rowBottom = currentTop + utilityRowHeightPx

            for (col in utility.indices) {
                val cellLeft = leftOrigin + col * cellWidth
                val cellRight = cellLeft + cellWidth
                val hit = RectF(cellLeft, currentTop, cellRight, rowBottom)
                val draw = RectF(
                    cellLeft + keyInsetPx,
                    currentTop + keyInsetPx,
                    cellRight - keyInsetPx,
                    rowBottom - keyInsetPx,
                )

                cells.add(KeyCell(utility[col], isUtilityRow = true, hitRect = hit, drawRect=draw))
            }
        }
    }

    private fun drawCell(canvas: Canvas, cell: KeyCell) {
        val spec = cell.spec
        val isAccentEnter = composingActive && spec.action == KeyAction.Enter
        val isPressed = cell === startCell || cell === targetHighlightCell

        bgPaint.color = when {
            isAccentEnter ->
                if (isPressed) palette.accentKeyPressedBackground else palette.accentKeyBackground
            spec.role == KeyRole.FUNCTION ->
                if (isPressed) palette.functionKeyPressedBackground else palette.functionKeyBackground
            else ->
                if (isPressed) palette.charKeyPressedBackground else palette.charKeyBackground
        }
        canvas.drawRoundRect(cell.drawRect, keyCornerRadiusPx, keyCornerRadiusPx, bgPaint)

        if (spec.action == KeyAction.ModeSwitch) {
            drawModeSwitchTokens(canvas, cell.drawRect)
            return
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

        val sub = spec.subLabel
        if (sub != null) {
            subLabelPaint.color = palette.keySubText
            canvas.drawText(
                sub,
                cell.drawRect.right - keyInsetPx * 2f,
                cell.drawRect.bottom - keyInsetPx * 1.5f - subLabelPaint.descent(),
                subLabelPaint,
            )
        }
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

    private fun drawModeSwitchTokens(canvas: Canvas, rect: RectF) {
        labelPaint.textSize = compactTextSizePx
        val gap = compactTextSizePx * 0.35f
        var totalWidth = gap * (MODE_TOKENS.size - 1)

        for (i in MODE_TOKENS.indices) {
            labelPaint.isFakeBoldText = i == ACTIVE_MODE_INDEX
            totalWidth += labelPaint.measureText(MODE_TOKENS[i])
        }
        labelPaint.textAlign = Paint.Align.LEFT

        var x = rect.centerX() - totalWidth * 0.5f
        val baseline = rect.centerY() - (labelPaint.ascent() + labelPaint.descent()) * 0.5f

        for (i in MODE_TOKENS.indices) {
            val active = i == ACTIVE_MODE_INDEX
            labelPaint.isFakeBoldText = active
            labelPaint.color = if (active) palette.accentHighlight else palette.keySubText
            val token = MODE_TOKENS[i]

            canvas.drawText(token, x, baseline, labelPaint)
            x += labelPaint.measureText(token) + gap
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
    }
}