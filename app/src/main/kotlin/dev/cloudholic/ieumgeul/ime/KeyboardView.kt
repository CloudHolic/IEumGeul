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

/** Semantic input and stateless preview callbacks emitted by [KeyboardView]. */
interface KeyboardInputListener {
    fun onConsonantTap(jamo: Char, timestampMs: Long)
    fun onConsonantFlick(jamo: Char, direction: GestureDirection, release: FlickRelease)
    fun onVowelElementTap(element: VowelElement)
    fun onIeuTap(timestampMs: Long)
    fun onDirectVowelTap(jamo: Char)
    fun onCommitLiteral(text: String)
    fun onModeSwitchTap()
    fun onModeSwitchFlick(direction: GestureDirection)
    fun onReturnToBaseTap()
    fun onEnterTap()
    fun onBackspaceTap()
    fun onHideKeyboardRequest()

    fun onPreviewConsonantTap(jamo: Char, timestampMs: Long): String
    fun onPreviewConsonantFlick(
        jamo: Char,
        direction: GestureDirection,
        release: FlickRelease,
    ): String
    fun onPreviewVowelElement(element: VowelElement): String
    fun onPreviewIeuTap(timestampMs: Long): String
    fun onPreviewDirectVowel(jamo: Char): String
}

/** Single-canvas keyboard renderer and touch-stroke tracker. */
class KeyboardView(context: Context) : View(context) {

    companion object {
        private const val BACKSPACE_REPEAT_INITIAL_DELAY_MS = 450L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 60L
        private val MODE_TOKENS = arrayOf("1", "A", "가", "★")
        private const val ACTIVE_MODE_INDEX = 2
        private val IEU_TOKENS = arrayOf("ㅣ", "ㅡ")
        private val CHEONJIIN_COMPOUND_TOKENS = arrayOf("ㅣ", "·", "ㅡ")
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
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    cancelStroke()
                }

                field = value
                rebuildCells(width)
                requestLayout()
                invalidate()
            }
        }

    var previewMode: PreviewMode = PreviewMode.PREVIEW_AND_GUIDE
        set(value) {
            if (field != value) {
                field = value
                refreshPopup()
            }
        }

    var diagonalFlickEnabled: Boolean = false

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
    private val previewPopup = KeyPreviewPopup(context)

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var startCell: KeyCell? = null
    private var targetHighlightCell: KeyCell? = null
    private var downX = 0f
    private var downY = 0f
    private var strokeDownTimeMs = 0L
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
        refreshPopup()
        invalidate()
    }

    fun dismissPopup() {
        previewPopup.dismiss()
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
                startStroke(event.getPointerId(0), event.x, event.y, event.eventTime)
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
                    event.eventTime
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

    private fun startStroke(pointerId: Int, x: Float, y: Float, downTimeMs: Long) {
        removeCallbacks(backspaceRepeatRunnable)

        val cell = findCellAt(x, y)
        activePointerId = pointerId
        startCell = cell
        targetHighlightCell = null
        downX = x
        downY = y
        strokeDownTimeMs = downTimeMs
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false

        if (cell?.spec?.action == KeyAction.Backspace) {
            postDelayed(backspaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }

        refreshPopup()
        invalidate()
    }

    private fun updateStroke(x: Float, y: Float) {
        val origin = startCell ?: return
        val prevDirection = lockedDirection
        val prevHighlight = targetHighlightCell

        if (!origin.hitRect.contains(x, y)) {
            leftStartKey = true
        }

        if (lockedDirection == null) {
            val dx = x - downX
            val dy = y - downY
            lockedDirection = when (origin.spec.action) {
                is KeyAction.Consonant, KeyAction.HangulIeuVowel ->
                    TouchGestureClassifier.classifyEightWay(dx, dy, flickThresholdPx)
                else -> TouchGestureClassifier.classifyFourWay(dx, dy, flickThresholdPx)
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

        targetHighlightCell = nextHighlight
        if (lockedDirection != prevDirection || targetHighlightCell !== prevHighlight) {
            refreshPopup()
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

        previewPopup.dismiss()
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
            KeyAction.HangulIeuVowel -> {
                when (direction) {
                    null -> listener?.onIeuTap(eventTimeMs)
                    GestureDirection.UP, GestureDirection.DOWN ->
                        listener?.onVowelElementTap(VowelElement.I)
                    GestureDirection.LEFT, GestureDirection.RIGHT ->
                        listener?.onVowelElementTap(VowelElement.EU)
                    GestureDirection.UP_LEFT, GestureDirection.UP_RIGHT,
                    GestureDirection.DOWN_LEFT, GestureDirection.DOWN_RIGHT ->
                        listener?.onDirectVowelTap('ㅢ')
                }
            }
            KeyAction.HangulCheonjiinCompound -> {
                when (direction) {
                    null -> listener?.onVowelElementTap(VowelElement.DOT)
                    GestureDirection.UP, GestureDirection.DOWN ->
                        listener?.onVowelElementTap(VowelElement.I)
                    GestureDirection.LEFT, GestureDirection.RIGHT ->
                        listener?.onVowelElementTap(VowelElement.EU)
                    else -> {}
                }
            }
            is KeyAction.DirectVowel -> {
                if (direction == null) {
                    listener?.onDirectVowelTap(action.jamo)
                }
            }
            KeyAction.PunctuationFlick -> {
                val symbol = punctuationSymbolFor(direction)
                if (symbol != null) listener?.onCommitLiteral(symbol)
            }
            KeyAction.ReturnToBase -> {
                if (direction == null) {
                    listener?.onReturnToBaseTap()
                }
            }
            KeyAction.Menu -> {
                if (direction == GestureDirection.DOWN) {
                    listener?.onHideKeyboardRequest()
                }
            }
            KeyAction.ModeSwitch -> {
                if (direction == null) {
                    listener?.onModeSwitchTap()
                } else {
                    listener?.onModeSwitchFlick(direction)
                }
            }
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

        previewPopup.dismiss()
        invalidate()
    }

    private fun refreshPopup() {
        val origin = startCell
        val currentListener = listener

        if (previewMode == PreviewMode.NONE || origin == null || currentListener == null) {
            previewPopup.dismiss()
            return
        }

        val direction = lockedDirection
        var anchorRect = origin.drawRect
        val content: PopupContent? = if (direction == null) {
            resolvePressPopupContent(origin.spec.action, currentListener)
        } else {
            if (origin.spec.action is KeyAction.Consonant) {
                anchorRect = (targetHighlightCell ?: origin).drawRect
            }

            resolveFlickPopupContent(origin.spec.action, direction, currentListener)
        }

        if (content == null) {
            previewPopup.dismiss()
        } else {
            previewPopup.show(this, anchorRect, content, palette)
        }
    }

    private fun resolvePressPopupContent(
        action: KeyAction,
        currentListener: KeyboardInputListener,
    ): PopupContent? {
        val showGuide = previewMode == PreviewMode.PREVIEW_AND_GUIDE
        return when (action) {
            is KeyAction.Consonant -> if (showGuide) {
                val diagTop = if (diagonalFlickEnabled) "ㅡ" else null
                val diagBottom = if (diagonalFlickEnabled) "ㅣ" else null
                PopupContent.GuideGrid(
                    arrayOf(
                        diagTop, "ㅗ", diagTop,
                        "ㅓ", action.jamo.toString(), "ㅏ",
                        diagBottom, "ㅜ", diagBottom,
                    ),
                )
            } else {
                singleOrNull(currentListener.onPreviewConsonantTap(action.jamo, strokeDownTimeMs))
            }
            KeyAction.HangulIeuVowel -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        "ㅢ", "ㅣ", "ㅢ",
                        "ㅡ", "ㅣ", "ㅡ",
                        "ㅢ", "ㅣ", "ㅢ",
                    ),
                )
            } else {
                singleOrNull(currentListener.onPreviewIeuTap(strokeDownTimeMs))
            }
            KeyAction.HangulCheonjiinCompound -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, "ㅣ", null,
                        "ㅡ", "·", "ㅡ",
                        null, "ㅣ", null,
                    ),
                )
            } else {
                singleOrNull(currentListener.onPreviewVowelElement(VowelElement.DOT))
            }
            KeyAction.PunctuationFlick -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, "!", null,
                        ",", ".", "?",
                        null, ".", null,
                    ),
                )
            } else {
                PopupContent.Single(".")
            }
            is KeyAction.VowelElementKey ->
                singleOrNull(currentListener.onPreviewVowelElement(action.element))
            is KeyAction.DirectVowel ->
                singleOrNull(currentListener.onPreviewDirectVowel(action.jamo))
            else -> null
        }
    }


    private fun resolveFlickPopupContent(
        action: KeyAction,
        direction: GestureDirection,
        currentListener: KeyboardInputListener,
    ): PopupContent? = when (action) {
        is KeyAction.Consonant -> {
            val release = resolveFlickRelease(targetHighlightCell, leftStartKey)
            singleOrNull(
                currentListener.onPreviewConsonantFlick(action.jamo, direction, release),
            )
        }
        KeyAction.HangulIeuVowel -> {
            val text = when (direction) {
                GestureDirection.UP,
                GestureDirection.DOWN,
                    -> currentListener.onPreviewVowelElement(VowelElement.I)
                GestureDirection.LEFT,
                GestureDirection.RIGHT,
                    -> currentListener.onPreviewVowelElement(VowelElement.EU)
                GestureDirection.UP_LEFT,
                GestureDirection.UP_RIGHT,
                GestureDirection.DOWN_LEFT,
                GestureDirection.DOWN_RIGHT,
                    -> currentListener.onPreviewDirectVowel('ㅢ')
            }
            singleOrNull(text)
        }
        KeyAction.HangulCheonjiinCompound -> {
            val text = when (direction) {
                GestureDirection.UP,
                GestureDirection.DOWN,
                    -> currentListener.onPreviewVowelElement(VowelElement.I)
                GestureDirection.LEFT,
                GestureDirection.RIGHT,
                    -> currentListener.onPreviewVowelElement(VowelElement.EU)
                else -> ""
            }
            singleOrNull(text)
        }
        KeyAction.PunctuationFlick -> punctuationSymbolFor(direction)?.let(PopupContent::Single)
        else -> null
    }

    private fun singleOrNull(text: String): PopupContent.Single? =
        if (text.isEmpty()) null else PopupContent.Single(text)

    private fun punctuationSymbolFor(direction: GestureDirection?): String? = when (direction) {
        null, GestureDirection.DOWN -> "."
        GestureDirection.LEFT -> ","
        GestureDirection.RIGHT -> "?"
        GestureDirection.UP -> "!"
        else -> null
    }

    private fun isValidFlickReleaseTarget(hovered: KeyCell, origin: KeyCell): Boolean =
        when (hovered.spec.action) {
            is KeyAction.Consonant -> hovered !== origin || leftStartKey
            is KeyAction.VowelElementKey,
            KeyAction.HangulIeuVowel,
            KeyAction.HangulCheonjiinCompound,
            KeyAction.Enter,
            -> true
            else -> false
        }

    private fun resolveFlickRelease(releaseCell: KeyCell?, hadLeftStart: Boolean): FlickRelease {
        if (releaseCell == null) return FlickRelease.Neutral

        return when (val action = releaseCell.spec.action) {
            is KeyAction.Consonant ->
                if (hadLeftStart) FlickRelease.OnConsonant(action.jamo) else FlickRelease.Neutral
            is KeyAction.VowelElementKey -> FlickRelease.OnVowel(action.element)
            KeyAction.HangulIeuVowel -> FlickRelease.OnVowel(VowelElement.I)
            KeyAction.HangulCheonjiinCompound -> FlickRelease.OnVowel(VowelElement.DOT)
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

        when (spec.action) {
            KeyAction.ModeSwitch -> {
                drawAccentedTokenRow(
                    canvas = canvas,
                    rect = cell.drawRect,
                    tokens = MODE_TOKENS,
                    activeIndex = ACTIVE_MODE_INDEX,
                    textSizePx = compactTextSizePx,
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
                    inactiveColor = palette.keyText,
                    gapRatio = 0.12f,
                )
                drawSubLabel(canvas, spec.subLabel, cell.drawRect)
                return
            }

            KeyAction.HangulCheonjiinCompound -> {
                drawAccentedTokenRow(
                    canvas = canvas,
                    rect = cell.drawRect,
                    tokens = CHEONJIIN_COMPOUND_TOKENS,
                    activeIndex = 1,
                    textSizePx = mainTextSizePx * 0.85f,
                    inactiveColor = palette.keyText,
                    gapRatio = 0.08f,
                )
                drawSubLabel(canvas, spec.subLabel, cell.drawRect)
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
        drawSubLabel(canvas, spec.subLabel, cell.drawRect)
    }

    private fun drawSubLabel(canvas: Canvas, subLabel: String?, rect: RectF) {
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
            labelPaint.color = if (active) palette.accentHighlight else inactiveColor
            val token = tokens[i]

            canvas.drawText(token, x, baseline, labelPaint)
            x += labelPaint.measureText(token) + gap
        }

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.isFakeBoldText = false
    }
}
