package dev.cloudholic.ieumgeul.keyboard

import dev.cloudholic.ieumgeul.hangul.GestureDirection
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Pure vector-to-direction classifier relative to the touch-down origin.
 * Threshold distance gates tap vs. flick once; drag magnitude beyond the
 * threshold never alters the resolved direction.
 */
object TouchGestureClassifier {

    /** Resolves `(dx, dy)` into 8 octants (`45°` each), or `null` inside [thresholdPx]. */
    fun classifyEightWay(dx: Float, dy: Float, thresholdPx: Float): GestureDirection? {
        if (hypot(dx, dy) < thresholdPx) return null

        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        return when (deg) {
            in -22.5..<22.5 -> GestureDirection.RIGHT
            in 22.5..<67.5 -> GestureDirection.DOWN_RIGHT
            in 67.5..<112.5 -> GestureDirection.DOWN
            in 112.5..<157.5 -> GestureDirection.DOWN_LEFT
            in -67.5..<-22.5 -> GestureDirection.UP_RIGHT
            in -112.5..<-67.5 -> GestureDirection.UP
            in -157.5..<-112.5 -> GestureDirection.UP_LEFT
            else -> GestureDirection.LEFT
        }
    }

    /** Resolves `(dx, dy)` into 4 cardinal quadrants (`90°` each), or `null` inside [thresholdPx]. */
    fun classifyFourWay(dx: Float, dy: Float, thresholdPx: Float): GestureDirection? {
        if (hypot(dx, dy) < thresholdPx) return null

        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        return when (deg) {
            in -45.0..<45.0 -> GestureDirection.RIGHT
            in 45.0..<135.0 -> GestureDirection.DOWN
            in -135.0..<-45.0 -> GestureDirection.UP
            else -> GestureDirection.LEFT
        }
    }
}