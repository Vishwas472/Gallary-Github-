package com.example.hdcamera.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class FaceOverlayView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null, defStyle: Int = 0
)
    : View(ctx, attrs, defStyle) {

    private val density = resources.displayMetrics.density
    private val cornerRadiusPx = 10f * density   // 10 dp → px
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.parseColor("#FFD60A")   // orange
        style       = Paint.Style.STROKE
        strokeWidth = 2f * density                  // 2 dp stroke
    }

    data class FaceBox(val rect: RectF)

    private var faces: List<FaceBox> = emptyList()

    fun setFaces(newFaces: List<FaceBox>) {
        faces = newFaces
        invalidate()
    }

    fun clearFaces() {
        faces = emptyList()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (face in faces) {
            canvas.drawRoundRect(face.rect, cornerRadiusPx, cornerRadiusPx, boxPaint)
        }
    }
}