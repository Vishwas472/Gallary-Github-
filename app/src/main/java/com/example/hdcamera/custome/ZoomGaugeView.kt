package com.example.hdcamera.custome


import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.OverScroller
import kotlin.math.abs
import kotlin.math.roundToInt

class ZoomGaugeView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null, defStyle: Int = 0
)
    : View(ctx, attrs, defStyle) {

    // --- Public API ---
    var maxZoomMultiplier: Float = 10f
    var onZoomChanged: ((Float) -> Unit)? = null
    var onExpandedChanged: ((Boolean) -> Unit)? = null

    // Chip Colors (Collapsed State) - #66000000
    var activeChipColor: Int = Color.parseColor("#66000000")
    var inactiveChipColor: Int = Color.parseColor("#66000000")

    private val barHeight = dp(45f) // Height of the dark horizontal bar
    private val barBgColor = Color.parseColor("#99000000")

    var zoom: Float = 0f
        set(v) {
            val c = v.coerceIn(0f, 1f)
            if (field != c) {
                field = c
                syncScrollFromZoom()
                invalidate()
            }
        }

    // --- State Management ---
    private var expanded = false
    private var expandFrac = 0f // 0 = Chips, 1 = Bar
    private var selectedMult = 3.0f
    private var rulerScrollX = 0f
    private var maxScrollX = 0f
    private val scroller = OverScroller(ctx)
    private var velTracker: VelocityTracker? = null
    private var lastTouchX = 0f
    private var isDragging = false

    // --- 3-Second Auto-Hide Logic ---
    private val hideHandler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable { collapse() }

    private fun scheduleHide() {
        hideHandler.removeCallbacks(hideRunnable)
        hideHandler.postDelayed(hideRunnable, 2000) // 3 Seconds
    }

    // --- UI Values ---
    private val PREFERRED_HEIGHT = dp(96f)
    private val pillWidth = dp(60f)
    private val pillHeight = dp(34f)
    private val pillGap = dp(14f)
    private val tickSpacing = dp(12f)
    private val yellowColor = 0xFFFFD600.toInt()

    private val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = barBgColor }
    private val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = yellowColor; strokeWidth = dp(2.5f); strokeCap = Paint.Cap.ROUND }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = sp(13f) }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#44FFFFFF") }
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), PREFERRED_HEIGHT.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        maxScrollX = ((maxZoomMultiplier - 1f) * 10f) * tickSpacing
        syncScrollFromZoom()
    }

    fun onPinchZoom(newZoom: Float) {
        zoom = newZoom
        if (getMultiplier() > 1.1f) selectedMult = getMultiplier()
        syncScrollFromZoom()
        expand()
        scheduleHide()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f

        // ADJUSTMENT: Calculate cy so that the bottom of the bar is exactly at the bottom of the view
        // View height is 96dp, barHeight is 45dp.
        // This places the center of the bar at (96 - 22.5) = 73.5dp
        val cy = height - (barHeight / 2f)

        // 1. Draw the Horizontal Background Bar (Expanded State)
        if (expandFrac > 0.01f) {
            barBgPaint.alpha = (expandFrac * Color.alpha(barBgColor)).toInt()

            val barTop = cy - (barHeight / 2f)
            // Make sure the bottom goes all the way to the end of the view
            val barBottom = height.toFloat()

            canvas.drawRect(0f, barTop, width.toFloat(), barBottom, barBgPaint)
        }

        // 2. Draw Two Chips (Collapsed State)
        if (expandFrac < 0.99f) {
            val alpha = (1f - expandFrac)
            val m = getMultiplier()
            val totalW = (pillWidth * 2) + pillGap
            var startX = cx - (totalW / 2f)

            // Keep the buttons centered in the middle of the 96dp height
            val chipCy = height / 2f

            drawChip(canvas, startX, chipCy, "1X", m < 1.05f, alpha)
            startX += pillWidth + pillGap
            val label = if (m > 1.05f) fmtZoom(m) else fmtZoom(selectedMult)
            drawChip(canvas, startX, chipCy, label, m >= 1.05f, alpha)
        }

        // 3. Draw Ruler & Floating Zoom Chip
        if (expandFrac > 0.01f) {
            drawRulerMode(canvas, cx, cy, expandFrac)
        }
    }

    private fun drawChip(canvas: Canvas, x: Float, cy: Float, text: String, active: Boolean, alpha: Float) {
        val rect = RectF(x, cy - pillHeight/2f, x + pillWidth, cy + pillHeight/2f)
        pillPaint.color = if (active) activeChipColor else inactiveChipColor
        pillPaint.alpha = (alpha * Color.alpha(pillPaint.color)).toInt()
        canvas.drawRoundRect(rect, pillHeight/2f, pillHeight/2f, pillPaint)

        labelPaint.color = if (active) yellowColor else Color.WHITE
        labelPaint.alpha = (alpha * 255).toInt()
        canvas.drawText(text, rect.centerX(), cy + (labelPaint.textSize / 3f), labelPaint)
    }


    private fun drawRulerMode(canvas: Canvas, cx: Float, cy: Float, alpha: Float) {
        val paintAlpha = (alpha * 255).toInt()
        val currentMult = getMultiplier()
        val labelStr = fmtZoom(currentMult)

        val barTop = cy - (barHeight / 2f)

        // --- ZOOM CHIP (Floating above) ---
        labelPaint.textSize = sp(14f)
        val textWidth = labelPaint.measureText(labelStr)
        val chipW = textWidth + dp(22f)
        val chipH = dp(28f)
        val chipBottom = barTop - dp(8f)
        val chipRect = RectF(cx - chipW/2, chipBottom - chipH, cx + chipW/2, chipBottom)

        bubblePaint.color = Color.parseColor("#AA111111") // Slightly darker for contrast
        bubblePaint.alpha = (alpha * 200).toInt()
        canvas.drawRoundRect(chipRect, chipH/2, chipH/2, bubblePaint)

        labelPaint.color = yellowColor
        labelPaint.alpha = paintAlpha
        canvas.drawText(labelStr, cx, chipRect.centerY() + (labelPaint.textSize / 3f), labelPaint)

        // --- TICKS ---
        val first = ((rulerScrollX - cx) / tickSpacing).toInt().coerceAtLeast(0)
        val last = ((rulerScrollX + cx) / tickSpacing).toInt().coerceAtMost(((maxZoomMultiplier - 1f) * 10f).toInt())

        for (i in first..last) {
            val x = cx + (i * tickSpacing) - rulerScrollX
            val isMaj = i % 10 == 0
            tickPaint.alpha = (paintAlpha * 0.8f).toInt()
            tickPaint.strokeWidth = if (isMaj) dp(1.5f) else dp(1f)

            // Draw ticks from the center of the bar
            val h = if (isMaj) dp(16f) else dp(8f)
            canvas.drawLine(x, cy - h/2, x, cy + h/2, tickPaint)
        }

        // --- YELLOW INDICATOR ---
        indicatorPaint.alpha = paintAlpha
        // Extend line from top of bar to bottom of view
        canvas.drawLine(cx, barTop, cx, height.toFloat(), indicatorPaint)
    }


    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (velTracker == null) velTracker = VelocityTracker.obtain()
        velTracker?.addMovement(event)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                hideHandler.removeCallbacks(hideRunnable) // Stop hide timer
                scroller.forceFinished(true)
                isDragging = false
                lastTouchX = event.x
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = lastTouchX - event.x
                if (!isDragging && abs(dx) > dp(5f)) {
                    isDragging = true
                    expand()
                }
                if (isDragging) {
                    rulerScrollX = (rulerScrollX + dx).coerceIn(0f, maxScrollX)
                    zoom = (rulerScrollX / maxScrollX).coerceIn(0f, 1f)
                    onZoomChanged?.invoke(zoom)
                }
                lastTouchX = event.x
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) {
                    handleTap(event.x, event.y)
                } else {
                    velTracker?.computeCurrentVelocity(1000)

                    scroller.fling(
                        rulerScrollX.toInt(),
                        0,
                        (-(velTracker?.xVelocity ?: 0f)).toInt(),
                        0,
                        0,
                        maxScrollX.toInt(),
                        0,
                        0
                    )

                    postInvalidateOnAnimation()

                    if (getMultiplier() > 1.1f) {
                        selectedMult = getMultiplier()
                    }
                }

                isDragging = false   // ✅ IMPORTANT FIX

                scheduleHide()

                velTracker?.recycle()
                velTracker = null
            }
        }
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        val totalW = (pillWidth * 2) + pillGap
        val startX = (width / 2f) - (totalW / 2f)
        val cy = height / 2f
        if (y in (cy - pillHeight)..(cy + pillHeight)) {
            if (x in startX..(startX + pillWidth)) animateToZoom(0f)
            else if (x in (startX + pillWidth + pillGap)..(startX + totalW)) {
                animateToZoom((selectedMult - 1f) / (maxZoomMultiplier - 1f))
            }
        }
        scheduleHide()
    }

    private fun animateToZoom(target: Float) {
        ValueAnimator.ofFloat(zoom, target).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                zoom = it.animatedValue as Float
                onZoomChanged?.invoke(zoom)
                if (zoom > 0.01f) expand()
            }
            start()
        }
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            rulerScrollX = scroller.currX.toFloat()
            zoom = (rulerScrollX / maxScrollX).coerceIn(0f, 1f)
            onZoomChanged?.invoke(zoom)
            postInvalidateOnAnimation()
            if (scroller.isFinished) scheduleHide() // Start timer after fling finishes
        }
    }

    private fun expand() {
        if (!expanded) {
            expanded = true
            onExpandedChanged?.invoke(true)
            animateFrac(1f)
        }
    }

    private fun collapse() {
        if (expanded && !isDragging) {
            expanded = false
            onExpandedChanged?.invoke(false)
            animateFrac(0f)
        }
    }

    private fun animateFrac(target: Float) {
        ValueAnimator.ofFloat(expandFrac, target).apply {
            duration = 250
            addUpdateListener { expandFrac = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun getMultiplier() = 1f + zoom * (maxZoomMultiplier - 1f)
    private fun syncScrollFromZoom() { rulerScrollX = zoom * maxScrollX }
    private fun fmtZoom(m: Float) = if (m >= 10f) "${m.roundToInt()}X" else "${String.format("%.1f", m)}X".replace(".0", "")
    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        hideHandler.removeCallbacks(hideRunnable)
    }
}

