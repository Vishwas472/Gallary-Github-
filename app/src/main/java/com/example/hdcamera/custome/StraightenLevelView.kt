package com.example.hdcamera.custome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.example.hdcamera.R
import kotlin.math.abs

class StraightenLevelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val LOCK_THRESHOLD = 1.5f

        private val COLOR_LEVEL = Color.WHITE
        private val COLOR_TILTED = Color.parseColor("#FFD60A")
        private val COLOR_LINE = Color.parseColor("#CCFFFFFF")
        private val COLOR_BG = Color.parseColor("#AA000000")

        // PHONE SMALL SIZE
        private const val PHONE_W_PORTRAIT = 42f
        private const val PHONE_H_PORTRAIT = 72f

        private const val PHONE_W_LAND = 72f
        private const val PHONE_H_LAND = 42f
    }

    private var rollDeg = 0f

    private val phoneDrawable =
        ContextCompat.getDrawable(context, R.drawable.ic_phone)?.mutate()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_LINE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BG
        style = Paint.Style.FILL
    }

    fun setRoll(degrees: Float) {
        rollDeg = degrees
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f || phoneDrawable == null) return

        val cx = w / 2f
        val cy = h / 2f
        val dp = resources.displayMetrics.density

        val isLandscape = w > h

        val isLevel = kotlin.math.abs(rollDeg) <= LOCK_THRESHOLD
        val angle = if (isLevel) 0f else rollDeg
        val color = if (isLevel) COLOR_LEVEL else COLOR_TILTED

        linePaint.strokeWidth = 2.5f * dp
        dotPaint.color = color

        if (isLandscape) {
            drawLandscapeLines(canvas, cx, cy, dp)
        } else {
            drawPortraitLines(canvas, cx, cy, dp)
        }

        drawPhone(canvas, cx, cy, dp, angle, color, isLandscape)

        canvas.drawCircle(cx, cy, 4f * dp, dotPaint)

        drawAngleText(canvas, cx, cy, dp, isLevel)
    }

    private fun drawPortraitLines(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        dp: Float
    ) {
        val phoneW = PHONE_W_PORTRAIT * dp
        val phoneH = PHONE_H_PORTRAIT * dp

        // SHORT LEFT / RIGHT LINE
        val hGap = phoneW / 2f + 10f * dp
        val hLen = 95f * dp      // before 150f

        canvas.drawLine(cx - hGap - hLen, cy, cx - hGap, cy, linePaint)
        canvas.drawLine(cx + hGap, cy, cx + hGap + hLen, cy, linePaint)

        // SHORT TOP / BOTTOM LINE
        val vGap = phoneH / 2f + 10f * dp
        val vLen = 70f * dp      // before 75f

        canvas.drawLine(cx, cy - vGap - vLen, cx, cy - vGap, linePaint)
        canvas.drawLine(cx, cy + vGap, cx, cy + vGap + vLen, linePaint)
    }


    private fun drawLandscapeLines(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        dp: Float
    ) {
        val phoneW = PHONE_W_LAND * dp
        val phoneH = PHONE_H_LAND * dp

        // SHORT TOP BOTTOM LINE
        val vGap = phoneH / 2f + 12f * dp
        val vLen = 65f * dp   // before 100f

        canvas.drawLine(cx, cy - vGap - vLen, cx, cy - vGap, linePaint)
        canvas.drawLine(cx, cy + vGap, cx, cy + vGap + vLen, linePaint)

        // SHORT LEFT RIGHT LINE
        val hGap = phoneW / 2f + 12f * dp
        val hLen = 28f * dp   // before 45f

        canvas.drawLine(cx - hGap - hLen, cy, cx - hGap, cy, linePaint)
        canvas.drawLine(cx + hGap, cy, cx + hGap + hLen, cy, linePaint)
    }

    private fun drawPhone(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        dp: Float,
        angle: Float,
        color: Int,
        isLandscape: Boolean
    ) {
        val phoneW =
            if (isLandscape) PHONE_W_LAND * dp else PHONE_W_PORTRAIT * dp

        val phoneH =
            if (isLandscape) PHONE_H_LAND * dp else PHONE_H_PORTRAIT * dp

        canvas.save()

        if (isLandscape) {
            canvas.rotate(90f + angle, cx, cy)
        } else {
            canvas.rotate(angle, cx, cy)
        }

        phoneDrawable?.setBounds(
            (cx - phoneW / 2f).toInt(),
            (cy - phoneH / 2f).toInt(),
            (cx + phoneW / 2f).toInt(),
            (cy + phoneH / 2f).toInt()
        )

        DrawableCompat.setTint(phoneDrawable!!, color)
        phoneDrawable.draw(canvas)

        canvas.restore()
    }

    private fun drawAngleText(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        dp: Float,
        isLevel: Boolean
    ) {
        if (isLevel) return

        val text = "${String.format("%.1f", kotlin.math.abs(rollDeg))}°"

        textPaint.textSize = 12f * dp

        val tw = textPaint.measureText(text)
        val pad = 8f * dp
        val y = cy + 85f * dp

        val rect = RectF(
            cx - tw / 2f - pad,
            y - 18f * dp,
            cx + tw / 2f + pad,
            y + 8f * dp
        )

        canvas.drawRoundRect(rect, 6f * dp, 6f * dp, bgPaint)
        canvas.drawText(text, cx, y, textPaint)
    }
}
