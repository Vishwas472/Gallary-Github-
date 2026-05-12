package com.example.hdcamera.modes

import android.view.View
import com.example.hdcamera.activity.CameraActivity
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.databinding.ActivityCameraBinding
import com.example.hdcamera.interfaces.ModeController
import com.otaliastudios.cameraview.CameraView
import com.otaliastudios.cameraview.controls.Facing
import com.otaliastudios.cameraview.controls.Flash
import com.otaliastudios.cameraview.controls.Mode



class BeautyCameraMode(
    private val activity: CameraActivity,
    private val binding: ActivityCameraBinding
) : ModeController {

    private var flashState = FlashState.OFF

    override fun onActivate() {
        // No top bar for Beauty mode — CameraActivity.switchTopBar() hides both bars
        binding.Bottom.visibility    = View.VISIBLE
        binding.zoomGauge.visibility = View.VISIBLE
        binding.RvFilter.visibility  = View.GONE
        binding.imgFilter.visibility = View.GONE

        binding.ImgCapture.setOnClickListener { onRecordButtonClick() }
        binding.imgFlipCamera.setOnClickListener { binding.cameraView.toggleFacing() }

        // Beauty mode defaults to front camera
        if (binding.cameraView.facing != Facing.FRONT) {
            binding.cameraView.facing = Facing.FRONT
        }
    }

    override fun onDeactivate() {
        binding.ImgCapture.setOnClickListener(null)
        binding.imgFlipCamera.setOnClickListener(null)
    }

    override fun applyCameraMode(cameraView: CameraView) {
        cameraView.mode = Mode.PICTURE
        applyFlash(flashState)
    }

    override fun aspectRatio(): AspectRatioOption = AspectRatioOption.RATIO_9_16

    override fun toggleFlash(): FlashState {
        flashState = when (flashState) {
            FlashState.OFF  -> FlashState.ON
            FlashState.ON   -> FlashState.OFF
            FlashState.AUTO -> FlashState.OFF
        }
        applyFlash(flashState)
        return flashState
    }

    override fun onRecordButtonClick() {
        binding.cameraView.takePictureSnapshot()
    }

    private fun applyFlash(state: FlashState) {
        binding.cameraView.flash = when (state) {
            FlashState.ON   -> Flash.ON
            FlashState.AUTO -> Flash.AUTO
            FlashState.OFF  -> Flash.OFF
        }
    }
}