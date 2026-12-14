package dev.cloudholic.ieumgeul.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import dev.cloudholic.ieumgeul.R

/** Canvas renderer for raised keycap surfaces; a pressed key is drawn flat. */
internal class KeycapBackgroundRenderer(context: Context) {

    companion object {
        private const val SHADE_TOP = 0x1FFFFFFF
        private const val SHADE_BOTTOM = 0x1A000000
    }

    private val cornerRadiusPx = context.resources.getDimension(R.dimen.key_corner_radius)
    private val edgeDepthPx = context.resources.getDimension(R.dimen.key_edge_depth)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shadeMatrix = Matrix()
    private val shadeGradient =
        LinearGradient(0f, 0f, 0f, 1f, SHADE_TOP, SHADE_BOTTOM, Shader.TileMode.CLAMP)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = shadeGradient }

    fun draw(canvas: Canvas, rect: RectF, color: Int, edgeColor: Int, isPressed: Boolean) {
        if (isPressed) {
            fillPaint.color = color
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            return
        }

        fillPaint.color = edgeColor
        canvas.drawRoundRect(
            rect.left,
            rect.top + edgeDepthPx,
            rect.right,
            rect.bottom + edgeDepthPx,
            cornerRadiusPx,
            cornerRadiusPx,
            fillPaint,
        )

        fillPaint.color = color
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

        shadeMatrix.setScale(1f, rect.height())
        shadeMatrix.postTranslate(0f, rect.top)
        shadeGradient.setLocalMatrix(shadeMatrix)
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, shadePaint)
    }
}
