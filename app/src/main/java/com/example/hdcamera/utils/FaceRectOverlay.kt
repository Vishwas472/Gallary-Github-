package com.example.hdcamera.utils

import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.google.mlkit.vision.face.Face
import kotlin.div
import kotlin.math.ceil
import kotlin.text.toFloat


class FaceRectOverlay(
    private val overlay: GraphicOverlay<*>,
    private val face: Face,
    private val frameWidth: Int,
    private val frameHeight: Int,
    private val isCapturing: Boolean = false
)
    : GraphicOverlay.Graphic(overlay) {

    private val color = if (isCapturing) Color.parseColor("#FF6600") else Color.parseColor("#FF9500")

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = this@FaceRectOverlay.color
        style       = Paint.Style.STROKE
        strokeWidth = if (isCapturing) 6f else 4f
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color          = this@FaceRectOverlay.color
        textSize       = 36f
        isFakeBoldText = true
    }

    override fun draw(canvas: Canvas) {
        val rect = calculateRect(overlay, frameWidth.toFloat(), frameHeight.toFloat(), face.boundingBox)
        canvas.drawRect(rect, boxPaint)

    }

    private fun calculateRect(
        overlay: GraphicOverlay<*>,
        frameWidth: Float,
        frameHeight: Float,
        boundingBox: Rect
    ): RectF {
        val isLandscape =
            overlay.context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val effectiveWidth  = if (isLandscape) frameWidth  else frameHeight
        val effectiveHeight = if (isLandscape) frameHeight else frameWidth

        val scaleX = overlay.width.toFloat()  / effectiveWidth
        val scaleY = overlay.height.toFloat() / effectiveHeight
        val scale  = maxOf(scaleX, scaleY)

        val offsetX = (overlay.width.toFloat()  - ceil(effectiveWidth  * scale)) / 2f
        val offsetY = (overlay.height.toFloat() - ceil(effectiveHeight * scale)) / 2f

        val mappedBox = RectF(
            boundingBox.right  * scale + offsetX,
            boundingBox.top    * scale + offsetY,
            boundingBox.left   * scale + offsetX,
            boundingBox.bottom * scale + offsetY
        )

        // Mirror for front-facing camera
        if (overlay.isFrontFacing) {
            val centerX = overlay.width / 2f
            mappedBox.apply {
                val newLeft  = centerX + (centerX - left)
                val newRight = centerX - (right - centerX)
                left  = newLeft
                right = newRight
            }
        }

        return mappedBox
    }
}

