package dev.cloudholic.ieumgeul.keyboard

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.render.KeyCell
import dev.cloudholic.ieumgeul.render.KeyGrid
import dev.cloudholic.ieumgeul.render.KeyboardPalette

/** Touch stroke state machine: repeats, direction lock, slide bar, and dispatch. */
internal class KeyStrokeTracker(
    private val grid: KeyGrid,
    private val slideBar: SlideBarController,
    private val visuals: Visuals,
    private val slideBarOptions: () -> List<String>,
    private val palette: () -> KeyboardPalette,
    private val showSlideBarPreview: () -> Boolean,
    initialFlickThresholdPx: Float,
) {

    /** Visual reactions the host view performs for stroke state changes. */
    interface Visuals {
        fun onStrokeVisualsChanged()
        fun onStrokeInvalidated()
        fun onPopupDismissed()
    }

    companion object {
        private const val BACKSPACE_REPEAT_INITIAL_DELAY_MS = 450L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 60L
    }

    var listeners: KeyboardListeners? = null

    var diagonalFlickEnabled = false

    var qwertyFlickEnabled = true

    var flickThresholdPx = initialFlickThresholdPx

    private val handler = Handler(Looper.getMainLooper())

    var startCell: KeyCell? = null
        private set
    var targetHighlightCell: KeyCell? = null
        private set
    var lockedDirection: GestureDirection? = null
        private set
    var leftStartKey = false
        private set
    var strokeDownTimeMs = 0L
        private set

    val hasActiveStroke: Boolean
        get() = activePointerId != MotionEvent.INVALID_POINTER_ID

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private var backspaceRepeated = false
    private var spaceRepeated = false
    private var longPressTriggered = false

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (startCell?.spec?.action != KeyAction.Backspace || lockedDirection != null) return

            backspaceRepeated = true
            listeners?.editing?.onBackspaceTap()
            handler.postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
        }
    }

    private val spaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (startCell?.spec?.action != KeyAction.Space || lockedDirection != null) return

            spaceRepeated = true
            listeners?.typing?.onCommitLiteral(" ")
            handler.postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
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
            visuals.onPopupDismissed()

            val l = listeners ?: return
            StrokeActionDispatcher.dispatchLongPress(longPressAction, l)
        }
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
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
                        cancel()
                    }
                }

                startStroke(
                    event.getPointerId(newIndex),
                    event.getX(newIndex),
                    event.getY(newIndex),
                    event.eventTime,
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
                    cancel()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                cancel()
            }
        }

        return true
    }

    fun cancel() {
        handler.removeCallbacks(backspaceRepeatRunnable)
        handler.removeCallbacks(spaceRepeatRunnable)
        handler.removeCallbacks(longPressRunnable)

        resetStrokeState()
        visuals.onPopupDismissed()
    }

    private fun startStroke(pointerId: Int, x: Float, y: Float, downTimeMs: Long) {
        handler.removeCallbacks(backspaceRepeatRunnable)
        handler.removeCallbacks(spaceRepeatRunnable)
        handler.removeCallbacks(longPressRunnable)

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
        slideBar.reset()

        if (cell?.spec?.action == KeyAction.Backspace) {
            handler.postDelayed(backspaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }
        if (cell?.spec?.action == KeyAction.Space) {
            handler.postDelayed(spaceRepeatRunnable, BACKSPACE_REPEAT_INITIAL_DELAY_MS)
        }
        if (cell?.spec?.longPressAction != null) {
            handler.postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
        }

        if (cell != null) {
            listeners?.feedback?.onKeyTouchStart()
        }

        visuals.onStrokeVisualsChanged()
    }

    private fun updateStroke(x: Float, y: Float) {
        if (longPressTriggered) return

        val origin = startCell ?: return
        val prevDirection = lockedDirection
        val prevHighlight = targetHighlightCell

        if (!origin.hitRect.contains(x, y)) {
            leftStartKey = true
        }

        var enteredSlideBar = false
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

            val locked = lockedDirection
            if (locked == GestureDirection.RIGHT && origin.spec.action == KeyAction.Menu) {
                slideBar.enter()
                enteredSlideBar = true
            }

            if (locked != null) {
                handler.removeCallbacks(backspaceRepeatRunnable)
                handler.removeCallbacks(spaceRepeatRunnable)
                handler.removeCallbacks(longPressRunnable)

                val canceledDiagonal = origin.spec.action is KeyAction.Consonant && locked.isDiagonal && !diagonalFlickEnabled
                if (!canceledDiagonal) {
                    listeners?.feedback?.onFlickEngaged()
                }
            }
        }

        if (slideBar.isActive) {
            val hoverChanged = slideBar.updateHover(x, y, slideBarOptions(), palette(), showSlideBarPreview())
            if (enteredSlideBar || hoverChanged) {
                visuals.onStrokeInvalidated()
            }

            return
        }

        val nextHighlight = if (origin.spec.action is KeyAction.Consonant && lockedDirection != null) {
            val hovered = grid.findCellAt(x, y)
            if (hovered != null && StrokeActionDispatcher.isValidFlickReleaseTarget(hovered, origin, leftStartKey)) hovered else null
        } else {
            null
        }

        targetHighlightCell = nextHighlight
        if (lockedDirection != prevDirection || targetHighlightCell !== prevHighlight) {
            visuals.onStrokeVisualsChanged()
        }
    }

    private fun finishStroke(upX: Float, upY: Float, eventTimeMs: Long) {
        handler.removeCallbacks(backspaceRepeatRunnable)
        handler.removeCallbacks(spaceRepeatRunnable)
        handler.removeCallbacks(longPressRunnable)

        val origin = startCell
        val direction = lockedDirection
        val hadLeftStart = leftStartKey
        val hadBackspaceResult = backspaceRepeated
        val hadSpaceResult = spaceRepeated
        val hadLongPressResult = longPressTriggered
        val hasSlideBar = slideBar.isActive
        val slideBarReleaseIndex = slideBar.hoverIndex

        resetStrokeState()
        visuals.onPopupDismissed()

        if (origin == null) return
        if (hadLongPressResult) return

        val l = listeners ?: return

        if (hasSlideBar) {
            slideBarOptions().getOrNull(slideBarReleaseIndex)?.let { l.typing.onCommitLiteral(it) }
            return
        }

        StrokeActionDispatcher.dispatch(
            action = origin.spec.action,
            direction = direction,
            releaseCell = grid.findCellAt(upX, upY),
            hadLeftStart = hadLeftStart,
            hadBackspaceResult = hadBackspaceResult,
            hadSpaceResult = hadSpaceResult,
            eventTimeMs = eventTimeMs,
            listeners = l,
        )
    }

    private fun resetStrokeState() {
        activePointerId = MotionEvent.INVALID_POINTER_ID
        startCell = null
        targetHighlightCell = null
        lockedDirection = null
        leftStartKey = false
        backspaceRepeated = false
        spaceRepeated = false
        longPressTriggered = false
        slideBar.reset()
    }
}