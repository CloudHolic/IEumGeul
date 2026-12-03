package dev.cloudholic.ieumgeul.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import dev.cloudholic.ieumgeul.model.FlickSensitivity
import dev.cloudholic.ieumgeul.model.HangulLayouts
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.KeyboardLayout
import dev.cloudholic.ieumgeul.model.KeyboardMode
import dev.cloudholic.ieumgeul.model.KeyboardOffset
import dev.cloudholic.ieumgeul.model.KeyboardScale
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.model.ThemePreset
import dev.cloudholic.ieumgeul.render.KeyGrid
import dev.cloudholic.ieumgeul.render.KeyPreviewPopup
import dev.cloudholic.ieumgeul.render.KeyboardPalette
import dev.cloudholic.ieumgeul.render.KeyboardRenderer
import dev.cloudholic.ieumgeul.render.KeyboardTheme
import dev.cloudholic.ieumgeul.render.PopupContent

/** Keyboard host view coordinating [KeyStrokeTracker], [KeyGrid], and [KeyboardRenderer]. */
class KeyboardView(context: Context) : View(context), KeyStrokeTracker.Visuals {

    var listeners: KeyboardListeners?
        get() = tracker.listeners
        set(value) {
            tracker.listeners = value
        }

    var layout: KeyboardLayout = HangulLayouts.cheonjiin6x3
        set(value) {
            if (field != value) {
                if (tracker.hasActiveStroke) {
                    tracker.cancel()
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

    var diagonalFlickEnabled: Boolean
        get() = tracker.diagonalFlickEnabled
        set(value) {
            tracker.diagonalFlickEnabled = value
        }

    var qwertyFlickEnabled: Boolean
        get() = tracker.qwertyFlickEnabled
        set(value) {
            tracker.qwertyFlickEnabled = value
        }

    var activeMode: KeyboardMode = KeyboardMode.HANGUL
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var enterActionLabel: String? = null
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var onPaletteChanged: ((KeyboardPalette) -> Unit)? = null

    val currentPalette: KeyboardPalette
        get() = palette

    private var themePreset: ThemePreset = ThemePreset.SYSTEM_DYNAMIC
    private var palette: KeyboardPalette = KeyboardTheme.resolve(context, themePreset)
    private var composingActive = false
    private var bottomInsetPx = 0

    private val grid = KeyGrid(context)
    private val renderer = KeyboardRenderer(context)
    private val previewPopup = KeyPreviewPopup(context)
    private val slideBar = SlideBarController(this, grid, previewPopup)
    private val tracker = KeyStrokeTracker(
        grid = grid,
        slideBar = slideBar,
        visuals = this,
        slideBarOptions = { activeMode.slideBarOptions },
        palette = { palette },
        showSlideBarPreview = { previewMode != PreviewMode.NONE },
        initialFlickThresholdPx = FlickSensitivity.NORMAL.thresholdDp * resources.displayMetrics.density,
    )

    override fun onStrokeVisualsChanged() {
        refreshPopup()
        invalidate()
    }

    override fun onStrokeInvalidated() {
        invalidate()
    }

    override fun onPopupDismissed() {
        previewPopup.dismiss()
        invalidate()
    }

    fun setComposingActive(active: Boolean) {
        if (composingActive != active) {
            composingActive = active
            invalidate()
        }
    }

    fun applyFlickSensitivity(sensitivity: FlickSensitivity) {
        tracker.flickThresholdPx = sensitivity.thresholdDp * resources.displayMetrics.density
    }

    fun applyLayoutScale(scale: KeyboardScale, offset: KeyboardOffset) {
        grid.mainGridScale = scale.ratio
        grid.mainGridOffsetUnits = offset.units
        grid.rebuild(layout, width)

        requestLayout()
        invalidate()
    }

    fun refreshTheme(preset: ThemePreset = themePreset) {
        themePreset = preset
        palette = KeyboardTheme.resolve(context, preset)
        onPaletteChanged?.invoke(palette)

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
        tracker.cancel()
        super.onDetachedFromWindow()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val bars = insets.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout())
        var changed = false

        if (bottomInsetPx != bars.bottom) {
            bottomInsetPx = bars.bottom
            changed = true
        }

        if (grid.leftInsetPx != bars.left || grid.rightInsetPx != bars.right) {
            grid.leftInsetPx = bars.left
            grid.rightInsetPx = bars.right
            grid.rebuild(layout, width)
            changed = true
        }

        if (changed) {
            requestLayout()
            post { requestLayout() }
            invalidate()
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
            startCell = tracker.startCell,
            targetHighlightCell = tracker.targetHighlightCell,
            slideBarOptions = if (slideBar.isActive) activeMode.slideBarOptions else null,
            slideBarHoverIndex = slideBar.hoverIndex,
            enterActionLabel = enterActionLabel,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = tracker.onTouchEvent(event)

    private fun refreshPopup() {
        val origin = tracker.startCell
        val preview = listeners?.preview

        if (previewMode == PreviewMode.NONE || origin == null || preview == null) {
            previewPopup.dismiss()
            return
        }

        val direction = tracker.lockedDirection
        var anchorRect = origin.drawRect
        val content: PopupContent? = if (direction == null) {
            PopupContentResolver.resolvePress(
                action = origin.spec.action,
                label = origin.spec.label,
                previewMode = previewMode,
                diagonalFlickEnabled = diagonalFlickEnabled,
                qwertyFlickEnabled = qwertyFlickEnabled,
                strokeDownTimeMs = tracker.strokeDownTimeMs,
                preview = preview,
            )
        } else {
            if (origin.spec.action is KeyAction.Consonant) {
                anchorRect = (tracker.targetHighlightCell ?: origin).drawRect
            }

            val release = StrokeActionDispatcher.resolveFlickRelease(
                tracker.targetHighlightCell,
                tracker.leftStartKey,
            )
            PopupContentResolver.resolveFlick(
                action = origin.spec.action,
                direction = direction,
                release = release,
                preview = preview,
            )
        }

        if (content == null) {
            previewPopup.dismiss()
        } else {
            previewPopup.show(this, anchorRect, content, palette)
        }
    }
}