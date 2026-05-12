package com.example.hdcamera.activity

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.example.hdcamera.adapter.ModeBarAdapter
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.databinding.ActivityCameraBinding
import com.example.hdcamera.interfaces.ModeController
import com.example.hdcamera.modes.BeautyCameraMode
import com.example.hdcamera.modes.PhotoCameraMode
import com.example.hdcamera.modes.ProCameraMode
import com.example.hdcamera.modes.ShortVideoCameraMode
import com.example.hdcamera.modes.VideoCameraMode
import com.example.hdcamera.viewmodel.PhotoViewModel
import com.example.hdcamera.viewmodel.VideoViewModel
import com.otaliastudios.cameraview.size.AspectRatio
import com.otaliastudios.cameraview.size.SizeSelectors




class CameraActivity : BaseActivity() {
    lateinit var binding: ActivityCameraBinding
    private lateinit var modes: List<ModeController>
    private var activeModeIndex = 2
    var currentZoom = 0f
    private var previewResizeAnimator: ValueAnimator? = null

    val activeMode get() = modes[activeModeIndex]
    private lateinit var modeBarAdapter: ModeBarAdapter
    private lateinit var modeBarLM: LinearLayoutManager
    private lateinit var modeBarSnap: LinearSnapHelper
    private var modeBarSidePad = 0
    private var modeBarItemW = 0
    private val MODE_LABELS = listOf("Beauty", "Pro", "Photo", "Video", "Short")

    private val videoVm: VideoViewModel by viewModels()

    val photoVm: PhotoViewModel by viewModels()

    // ── SettingActivity launcher — reloads settings when returning ─────────
    private val settingLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        photoVm.reloadSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCameraBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setStatusBar(lightIcons = true)

        binding.cameraView.setLifecycleOwner(this)

        modes = listOf(
            BeautyCameraMode(this, binding),
            ProCameraMode(this, binding),
            PhotoCameraMode(this, binding),
            ShortVideoCameraMode(this, binding),
            VideoCameraMode(this, binding, videoVm)
        )

        setupModeBar()
        setupZoomGauge()

        switchToMode(activeModeIndex, animate = false)

        binding.ImgSettings.setOnClickListener {
            settingLauncher.launch(Intent(this, SettingActivity::class.java))
        }
    }

    // ── Volume Key → Photo Capture ─────────────────────────────────────────
    // When Photo mode is active and Volume-Press-Capture is enabled in Settings,
    // pressing Volume Up or Volume Down triggers a photo capture.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val photoMode = modes.getOrNull(activeModeIndex) as? PhotoCameraMode
            if (photoMode != null) {
                val settings = photoVm.photoSettings.value
                if (settings?.volumePressCapture == true) {
                    photoMode.onRecordButtonClick()
                    return true  // consume the key event (no volume change)
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun setupZoomGauge() {
        binding.zoomGauge.activeChipColor = Color.parseColor("#66000000")
        binding.zoomGauge.inactiveChipColor = Color.parseColor("#66000000")
        binding.zoomGauge.onZoomChanged = { applyZoom(it, fromPinch = false) }
        binding.zoomGauge.onExpandedChanged = { isExpanded ->
            binding.imgFilter.visibility = if (isExpanded) View.GONE else View.VISIBLE
        }

        // Bridge CameraView native pinch-zoom → ZoomGaugeView so the gauge
        // tracks two-finger scale gestures in real time.
        binding.cameraView.addCameraListener(object : com.otaliastudios.cameraview.CameraListener() {
            override fun onZoomChanged(
                newValue: Float,
                bounds: FloatArray,
                fingers: Array<out android.graphics.PointF>?
            ) {
                currentZoom = newValue
                binding.zoomGauge.onPinchZoom(newValue)
                activeMode.onZoomChanged(newValue)
            }
        })
    }

    fun applyZoom(zoom: Float, fromPinch: Boolean) {
        currentZoom = zoom; binding.cameraView.zoom = zoom; activeMode.onZoomChanged(zoom)
        if (fromPinch) binding.zoomGauge.onPinchZoom(zoom) else binding.zoomGauge.zoom = zoom
    }

    override fun onResume() {
        super.onResume()
        binding.rvModeBar.post {
            centerItem(activeModeIndex, smooth = false)
        }
    }

    override fun onBackPressed() {
        super.onBackPressed()
    }

    @Deprecated("Use registerForActivityResult instead in future", level = DeprecationLevel.WARNING)
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PhotoCameraMode.GPS_PERMISSION_REQUEST_CODE) {
            val granted = grantResults.isNotEmpty() &&
                    grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            val photoMode = modes.getOrNull(2) as? PhotoCameraMode
            photoMode?.onLocationPermissionResult(granted)
        }
    }

    // ── Mode Bar Setup ─────────────────────────────────────────────────────
    private fun setupModeBar() {
        modeBarLM = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        modeBarSnap = LinearSnapHelper()

        modeBarAdapter = ModeBarAdapter(MODE_LABELS, activeModeIndex) { tappedPos ->
            if (tappedPos != activeModeIndex) switchToMode(tappedPos)
            scrollModeCenter(tappedPos, smooth = true)
        }

        binding.rvModeBar.apply {
            layoutManager = modeBarLM
            adapter = modeBarAdapter
            clipToPadding = false

            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) return
                    val sv = modeBarSnap.findSnapView(modeBarLM) ?: return
                    val pos = modeBarLM.getPosition(sv)
                    if (pos < 0) return
                    if (pos != activeModeIndex) switchToMode(pos, animate = true)
                }
            })

            viewTreeObserver.addOnGlobalLayoutListener(
                object : ViewTreeObserver.OnGlobalLayoutListener {
                    override fun onGlobalLayout() {
                        viewTreeObserver.removeOnGlobalLayoutListener(this)
                        val rvW = width
                        if (rvW == 0) return

                        modeBarItemW = rvW / MODE_LABELS.size
                        modeBarSidePad = (rvW - modeBarItemW) / 2

                        modeBarAdapter.setItemWidth(modeBarItemW)
                        setPadding(modeBarSidePad, 0, modeBarSidePad, 0)

                        post {
                            scrollToPosition(activeModeIndex)
                            post {
                                centerItem(activeModeIndex, smooth = false)
                                post { modeBarSnap.attachToRecyclerView(this@apply) }
                            }
                        }
                    }
                }
            )
        }
    }

    // ── Mode Switching ─────────────────────────────────────────────────────
    private var hasActivatedOnce = false

    fun switchToMode(index: Int, animate: Boolean = true) {
        if (index == activeModeIndex && animate) return
        val prevIndex = activeModeIndex
        if (hasActivatedOnce) modes[prevIndex].onDeactivate()
        hasActivatedOnce = true
        activeModeIndex = index
        modeBarAdapter.setActivePosition(index)
        scrollModeCenter(index, smooth = animate)
        switchTopBar(prevIndex, index, animate)
        switchCaptureButton(index, animate)  // ← Add this line
        modes[activeModeIndex].onActivate()
        modes[activeModeIndex].applyCameraMode(binding.cameraView)
    }

    private fun switchCaptureButton(toIndex: Int, animate: Boolean) {
        val isVideoMode = toIndex == 3 || toIndex == 4  // Short=3, Video=4
        val duration = if (animate) 220L else 0L

        if (isVideoMode) {
            // Show video capture button, hide photo capture button
            binding.ImgCapture.animate()
                .alpha(0f)
                .setDuration(duration)
                .withEndAction { binding.ImgCapture.visibility = View.GONE }
                .start()

            binding.imgVideoCapture.alpha = 0f
            binding.imgVideoCapture.visibility = View.VISIBLE
            binding.imgVideoCapture.animate()
                .alpha(1f)
                .setDuration(duration)
                .start()
        } else {
            // Show photo capture button, hide video capture button
            binding.imgVideoCapture.animate()
                .alpha(0f)
                .setDuration(duration)
                .withEndAction { binding.imgVideoCapture.visibility = View.GONE }
                .start()

            binding.ImgCapture.alpha = 0f
            binding.ImgCapture.visibility = View.VISIBLE
            binding.ImgCapture.animate()
                .alpha(1f)
                .setDuration(duration)
                .start()
        }
    }
    private fun switchTopBar(fromIndex: Int, toIndex: Int, animate: Boolean) {
        val isPhotoMode = toIndex == 2
        val isVideoMode = toIndex == 3 || toIndex == 4

        val showBar = if (isPhotoMode) binding.TopBarPhotoes
        else if (isVideoMode) binding.TopBarVideos
        else null
        val hideBar = if (isPhotoMode) binding.TopBarVideos
        else if (isVideoMode) binding.TopBarPhotoes
        else null

        val duration = if (animate) 220L else 0L

        // If switching to Beauty/Pro, hide whichever bar is showing
        if (!isPhotoMode && !isVideoMode) {
            listOf(binding.TopBarPhotoes, binding.TopBarVideos).forEach { bar ->
                if (bar.visibility == View.VISIBLE) {
                    if (animate) {
                        bar.animate().alpha(0f).setDuration(duration)
                            .withEndAction { bar.visibility = View.GONE }.start()
                    } else { bar.alpha = 0f; bar.visibility = View.GONE }
                }
            }
            return
        }

        // Fade out the outgoing bar
        hideBar?.let { bar ->
            if (bar.visibility == View.VISIBLE) {
                if (animate) {
                    bar.animate().alpha(0f).setDuration(duration / 2)
                        .withEndAction { bar.visibility = View.GONE }.start()
                } else { bar.alpha = 0f; bar.visibility = View.GONE }
            }
        }

        // Fade in the incoming bar
        showBar?.let { bar ->
            bar.alpha = 0f
            bar.visibility = View.VISIBLE
            if (animate) {
                bar.animate().alpha(1f).setDuration(duration).start()
            } else {
                bar.alpha = 1f
            }
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────
    private fun scrollModeCenter(pos: Int, smooth: Boolean) = centerItem(pos, smooth)

    private fun centerItem(pos: Int, smooth: Boolean) {        val rv = binding.rvModeBar
        rv.post {
            val view = modeBarLM.findViewByPosition(pos)
            if (view != null) {
                val rvCenter = rv.width / 2
                val viewCenter = (view.left + view.right) / 2
                val dx = viewCenter - rvCenter
                if (smooth) rv.smoothScrollBy(dx, 0) else rv.scrollBy(dx, 0)
            } else {
                rv.scrollToPosition(pos)
                rv.post { centerItem(pos, smooth) }
            }
        }
    }

    // ── Aspect Ratio ───────────────────────────────────────────────────────

    fun applyAspectRatio(ratio: AspectRatioOption) {
        applyPreviewCrop(ratio)
        applyRecordingSize(ratio)
    }

    private fun applyPreviewCrop(ratio: AspectRatioOption) {
        val container = binding.cameraContainer
        if (container.width == 0 || container.height == 0) {
            container.post { applyPreviewCrop(ratio) }
            return
        }
        val cw = container.width
        val ch = container.height

        val (w, h) = when (ratio) {
            AspectRatioOption.RATIO_9_16 -> {
                val h2 = (cw * 16f / 9f).toInt().coerceAtMost(ch)
                Pair((h2 * 9f / 16f).toInt(), h2)
            }
            AspectRatioOption.RATIO_1_1 -> {
                val s = minOf(cw, ch); Pair(s, s)
            }
            AspectRatioOption.RATIO_3_4 -> {
                val h2 = (cw * 4f / 3f).toInt().coerceAtMost(ch)
                Pair((h2 * 3f / 4f).toInt(), h2)
            }
            AspectRatioOption.RATIO_16_9 -> {
                val h2 = (cw * 9f / 16f).toInt().coerceAtMost(ch)
                Pair((h2 * 16f / 9f).toInt(), h2)
            }
            AspectRatioOption.FULL -> Pair(cw, ch)
        }

        val lp = binding.cameraView.layoutParams as FrameLayout.LayoutParams
        if (lp.width == w && lp.height == h) return

        previewResizeAnimator?.cancel()

        // Animate only in Photo mode (index 2), immediate for other modes
        if (activeModeIndex != 2) {
            lp.width = w; lp.height = h; lp.gravity = Gravity.CENTER
            binding.cameraView.layoutParams = lp
            return
        }

        val startW = lp.width.takeIf { it > 0 } ?: binding.cameraView.width
        val startH = lp.height.takeIf { it > 0 } ?: binding.cameraView.height
        if (startW <= 0 || startH <= 0) {
            lp.width = w; lp.height = h; lp.gravity = Gravity.CENTER
            binding.cameraView.layoutParams = lp
            return
        }

        previewResizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 120L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                val curW = (startW + (w - startW) * t).toInt()
                val curH = (startH + (h - startH) * t).toInt()
                val curLp = binding.cameraView.layoutParams as FrameLayout.LayoutParams
                curLp.width = curW; curLp.height = curH; curLp.gravity = Gravity.CENTER
                binding.cameraView.layoutParams = curLp
            }
            start()
        }
    }

    private fun applyRecordingSize(ratio: AspectRatioOption) {
        val ar = when (ratio) {
            AspectRatioOption.RATIO_9_16 -> AspectRatio.of(9, 16)
            AspectRatioOption.RATIO_1_1  -> AspectRatio.of(1, 1)
            AspectRatioOption.RATIO_3_4  -> AspectRatio.of(3, 4)
            AspectRatioOption.RATIO_16_9 -> AspectRatio.of(16, 9)
            AspectRatioOption.FULL       -> AspectRatio.of(16, 9)
        }
        binding.cameraView.setPictureSize(
            SizeSelectors.or(
                SizeSelectors.and(SizeSelectors.aspectRatio(ar, 0.01f), SizeSelectors.biggest()),
                SizeSelectors.and(SizeSelectors.aspectRatio(ar, 0.05f), SizeSelectors.biggest()),
                SizeSelectors.and(SizeSelectors.aspectRatio(ar, 0.10f), SizeSelectors.biggest()),
                SizeSelectors.biggest()
            )
        )
    }
}

