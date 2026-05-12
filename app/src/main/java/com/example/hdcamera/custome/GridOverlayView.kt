package com.example.hdcamera.custome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.example.hdcamera.cameraUtils.GridType

class GridOverlayView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
)
    : View(context, attrs) {

    var gridType: GridType = GridType.OFF
        set(value) {
            field = value
            visibility = if (value == GridType.OFF) GONE else VISIBLE
            invalidate()
        }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(160, 255, 255, 255)
        strokeWidth = 1.2f
        style = Paint.Style.STROKE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (gridType == GridType.OFF) return
        val w = width.toFloat()
        val h = height.toFloat()

        when (gridType) {
            GridType.GRID_3X3 -> drawEvenGrid(canvas, w, h, 3, 3)
            GridType.GRID_4X4 -> drawEvenGrid(canvas, w, h, 4, 4)
            GridType.PHI      -> drawPhiGrid(canvas, w, h)
            else -> {}
        }
    }

    /** Draw an evenly-spaced cols×rows grid. */
    private fun drawEvenGrid(canvas: Canvas, w: Float, h: Float, cols: Int, rows: Int) {
        for (i in 1 until cols) {
            val x = w * i / cols
            canvas.drawLine(x, 0f, x, h, linePaint)
        }
        for (i in 1 until rows) {
            val y = h * i / rows
            canvas.drawLine(0f, y, w, y, linePaint)
        }
    }

    /**
     * Phi (Golden Ratio) grid — two vertical and two horizontal lines placed
     * at 1/φ and (φ-1)/φ fractions (≈ 0.382 and 0.618).
     */
    private fun drawPhiGrid(canvas: Canvas, w: Float, h: Float) {
        val phi = 1.6180339887f
        val a = 1f / phi          // ≈ 0.618
        val b = 1f - a            // ≈ 0.382

        // Vertical lines
        canvas.drawLine(w * b, 0f, w * b, h, linePaint)
        canvas.drawLine(w * a, 0f, w * a, h, linePaint)
        // Horizontal lines
        canvas.drawLine(0f, h * b, w, h * b, linePaint)
        canvas.drawLine(0f, h * a, w, h * a, linePaint)
    }
}