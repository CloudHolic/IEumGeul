package dev.cloudholic.ieumgeul.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.model.ThemePreset


/** Keyboard host view coordinating [KeyGrid], [KeyboardRenderer], and touch strokes. */
class KeyboardView(context: Context) : View(context) {

    companion object {
        private const val BACKSPACE_REPEAT_INITIAL_DELAY_MS = 450L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 60L
    }

    var listener: KeyboardInputListener? = null

    var layout: KeyboardLayout = HangulLayouts.cheonjiin6x3
        set(value) {
            if (field != value) {
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    cancelStroke()
                }

                field = value
                grid.rebuild(value, width)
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

    var qwertyFlickEnabled: Boolean = true

    var activeMode: KeyboardMode = KeyboardMode.HANGUL
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private var themePreset: ThemePreset = ThemePreset.SYSTEM_DYNAMIC
    private var palette: KeyboardPalette = KeyboardTheme.resolve(context, themePreset)
    private var composingActive = false
    private var bottomInsetPx = 0

    private val flickThresholdPx = resources.getDimension(R.dimen.flick_threshold_normal)
    private val grid = KeyGrid(context)
    private val renderer = KeyboardRenderer(context)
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
    private var longPressTriggered = false
    private var spaceRepeated = false
    private var slideBarActive = false
    private var slideBarHoverIndex = -1

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (startCell?.spec?.action != KeyAction.Backspace || lockedDirection != null) return

            backspaceRepeated = true
            listener?.onBackspaceTap()
            postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
        }
    }

    private val spaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (startCell?.spec?.action != KeyAction.Space || lockedDirection != null) return

            spaceRepeated = true
            listener?.onCommitLiteral(" ")
            postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
        }
    }

    private val longPressRunnable = object : Runnable {
        override fun run() {
            val cell = startCell ?: return
            val longPressAction = cell.spec.longPressAction ?: return

            when (cell.spec.action) {
                is KeyAction.QwertyHangulConsonant,
                is KeyAction.QwertyHangulVowel,
                is KeyAction.QwertyEnglishKey,
                -> if (!qwertyFlickEnabled) return
                else -> {}
            }

            longPressTriggered = true
            previewPopup.dismiss()

            when (longPressAction) {
                is KeyAction.CommitText -> listener?.onCommitLiteral(longPressAction.text)
                KeyAction.OpenSymbolBoard -> listener?.onOpenSymbolBoard()
                is KeyAction.OpenMacroPanel -> listener?.onOpenMacroPanel(longPressAction.kind)
                is KeyAction.EditMacroSlot -> listener?.onEditMacroSlot(longPressAction.kind, longPressAction.index)
                else -> {}
            }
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

    fun refreshConfiguration() {
        grid.refreshDimensions()
        grid.rebuild(layout, width)
        refreshTheme()
        requestLayout()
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
        val contentHeight = grid.measureContentHeight(layout)
        val resolvedWidth = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(resolvedWidth, contentHeight + bottomInsetPx)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        grid.rebuild(layout, w)
    }

    override fun onDraw(canvas: Canvas) {
        renderer.draw(
            canvas = canvas,
            cells = grid.cells,
            palette = palette,
            composingActive = composingActive,
            activeModeIndex = activeMode.modeTokenIndex,
            startCell = startCell,
            targetHighlightCell = targetHighlightCell,
            slideBarOptions = if (slideBarActive) activeMode.slideBarOptions else null,
            slideBarHoverIndex = slideBarHoverIndex,
        )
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
        removeCallbacks(spaceRepeatRunnable)
        removeCallbacks(longPressRunnable)

        val cell = grid.findCellAt(x, y)
        activePointerId = pointerId
        startCell = cell
        targetHighlightCell = null
        downX = x
        downY = y
        strokeDownTimeMs = downTimeMs
        lockedDirection = null
        leftStartKey = false

        backspaceRepeated = false
        spaceRepeated = false
        longPressTriggered = false

        slideBarActive = false
        slideBarHoverIndex = -1

        if (cell?.spec?.action == KeyAction.Backspace) {
            postDelayed(backspaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }
        if (cell?.spec?.action == KeyAction.Space) {
            postDelayed(spaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }
        if (cell?.spec?.longPressAction != null) {
            postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
        }

        if (cell != null) {
            listener?.onKeyTouchStart()
        }

        refreshPopup()
        invalidate()
    }

    private fun updateStroke(x: Float, y: Float) {
        if (longPressTriggered) return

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
                is KeyAction.Consonant, KeyAction.HangulIeuVowel, is KeyAction.NineWayFlick ->
                    TouchGestureClassifier.classifyEightWay(dx, dy, flickThresholdPx)
                is KeyAction.QwertyHangulConsonant, is KeyAction.QwertyHangulVowel, is KeyAction.QwertyEnglishKey ->
                    if (qwertyFlickEnabled) {
                        TouchGestureClassifier.classifyFourWay(dx, dy, flickThresholdPx)
                    } else {
                        null
                    }
                else -> TouchGestureClassifier.classifyFourWay(dx, dy, flickThresholdPx)
            }

            if (lockedDirection == GestureDirection.RIGHT && origin.spec.action == KeyAction.Menu) {
                slideBarActive = true
            }

            if (lockedDirection != null) {
                removeCallbacks(backspaceRepeatRunnable)
                removeCallbacks(spaceRepeatRunnable)
                removeCallbacks(longPressRunnable)

                listener?.onFlickEngaged()
            }
        }

        if (slideBarActive) {
            val utilityCells = grid.cells.filter { it.isUtilityRow }
            val hoveredIndex = grid.findCellAt(x, y)?.let(utilityCells::indexOf) ?: -1
            slideBarHoverIndex = if (hoveredIndex in 1..4) hoveredIndex - 1 else -1

            if (slideBarHoverIndex >= 0) {
                previewPopup.show(
                    this,
                    utilityCells[slideBarHoverIndex + 1].drawRect,
                    PopupContent.Single(activeMode.slideBarOptions[slideBarHoverIndex]),
                    palette,
                )
            } else {
                previewPopup.dismiss()
            }

            invalidate()
            return
        }

        val nextHighlight = if (origin.spec.action is KeyAction.Consonant && lockedDirection != null) {
            val hovered = grid.findCellAt(x, y)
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
        removeCallbacks(spaceRepeatRunnable)
        removeCallbacks(longPressRunnable)

        val origin = startCell
        val direction = lockedDirection
        val hadLeftStart = leftStartKey
        val hadBackspaceResult = backspaceRepeated
        val hadSpaceResult = spaceRepeated
        val hadLongPressResult = longPressTriggered
        val hasSlideBar = slideBarActive
        val slideBarReleaseIndex = slideBarHoverIndex

        activePointerId = MotionEvent.INVALID_POINTER_ID
        startCell = null
        targetHighlightCell = null
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false
        spaceRepeated = false
        longPressTriggered = false
        slideBarActive = false
        slideBarHoverIndex = -1

        previewPopup.dismiss()
        invalidate()

        if (origin == null) return
        if (hadLongPressResult) return
        if (hasSlideBar) {
            slideBarReleaseIndex
                .takeIf { it >= 0 }
                ?.let { activeMode.slideBarOptions.getOrNull(it) }
                ?.let { listener?.onCommitLiteral(it) }

            return
        }

        when (val action = origin.spec.action) {
            is KeyAction.Consonant -> {
                if (direction == null) {
                    listener?.onConsonantTap(action.jamo, eventTimeMs)
                } else {
                    val release = resolveFlickRelease(grid.findCellAt(upX, upY), hadLeftStart)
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
                val symbol = KeyAction.PunctuationFlick.symbolFor(direction)
                if (symbol != null) listener?.onCommitLiteral(symbol)
            }
            is KeyAction.CommitText -> {
                if (direction == null) {
                    listener?.onCommitLiteral(action.text)
                }
            }
            is KeyAction.NineWayFlick -> {
                listener?.onCommitLiteral(action.symbolFor(direction))
            }
            is KeyAction.CaseTogglePunctuation -> {
                when (direction) {
                    null -> listener?.onCommitLiteral(action.symbol)
                    GestureDirection.UP -> listener?.onEnglishCaseToggle()
                    else -> {}
                }
            }
            is KeyAction.SymbolTriplet -> {
                val symbol = action.symbolFor(direction)
                if (symbol != null) listener?.onCommitLiteral(symbol)
            }
            is KeyAction.QwertyHangulConsonant -> {
                when (direction) {
                    null -> listener?.onDubeolsikConsonantTap(action.normal)
                    GestureDirection.UP -> listener?.onDubeolsikConsonantTap(action.shifted)
                    GestureDirection.DOWN -> listener?.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyHangulVowel -> {
                when (direction) {
                    null -> listener?.onDubeolsikVowelTap(action.normal)
                    GestureDirection.UP -> listener?.onDubeolsikVowelTap(action.shifted)
                    GestureDirection.DOWN -> listener?.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyEnglishKey -> {
                when (direction) {
                    null -> listener?.onCommitLiteral(action.primary.toString())
                    GestureDirection.UP -> listener?.onCommitLiteral(action.upFlick.toString())
                    GestureDirection.DOWN -> listener?.onCommitLiteral(action.subSymbol)
                    else -> {}
                }
            }
            is KeyAction.QwertyShift -> {
                if (direction == null) {
                    listener?.onShiftTap(eventTimeMs)
                }
            }
            is KeyAction.QwertyModeSwitch -> {
                when (direction) {
                    null -> listener?.onSelectMode(action.targetMode)
                    GestureDirection.DOWN -> listener?.onHideKeyboardRequest()
                    else -> {}
                }
            }
            KeyAction.ReturnToBase -> {
                if (direction == null) {
                    listener?.onReturnToBaseTap()
                }
            }
            KeyAction.Menu -> when (direction) {
                null -> listener?.onMenuTap()
                GestureDirection.DOWN -> listener?.onHideKeyboardRequest()
                GestureDirection.UP -> listener?.onMenuFlick(GestureDirection.UP)
                else -> {}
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
                    if (!hadSpaceResult) listener?.onCommitLiteral(" ")
                } else {
                    listener?.onSpaceFlick(direction)
                }
            }
            KeyAction.Enter -> {
                if (direction == null) {
                    listener?.onEnterTap()
                } else {
                    listener?.onEnterFlick(direction)
                }
            }
            KeyAction.Backspace -> {
                if (direction == null) {
                    if (!hadBackspaceResult) listener?.onBackspaceTap()
                } else {
                    listener?.onBackspaceFlick(direction)
                }
            }
            KeyAction.OpenSymbolBoard, is KeyAction.OpenMacroPanel, is KeyAction.EditMacroSlot -> {}
        }
    }

    private fun cancelStroke() {
        removeCallbacks(backspaceRepeatRunnable)
        removeCallbacks(spaceRepeatRunnable)
        removeCallbacks(longPressRunnable)

        activePointerId = MotionEvent.INVALID_POINTER_ID
        startCell = null
        targetHighlightCell = null
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false
        spaceRepeated = false
        longPressTriggered = false
        slideBarActive = false
        slideBarHoverIndex = -1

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
            PopupContentResolver.resolvePress(
                action = origin.spec.action,
                previewMode = previewMode,
                diagonalFlickEnabled = diagonalFlickEnabled,
                qwertyFlickEnabled = qwertyFlickEnabled,
                strokeDownTimeMs = strokeDownTimeMs,
                listener = currentListener,
            )
        } else {
            if (origin.spec.action is KeyAction.Consonant) {
                anchorRect = (targetHighlightCell ?: origin).drawRect
            }

            val release = resolveFlickRelease(targetHighlightCell, leftStartKey)
            PopupContentResolver.resolveFlick(
                action = origin.spec.action,
                direction = direction,
                release = release,
                listener = currentListener,
            )
        }

        if (content == null) {
            previewPopup.dismiss()
        } else {
            previewPopup.show(this, anchorRect, content, palette)
        }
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
}
