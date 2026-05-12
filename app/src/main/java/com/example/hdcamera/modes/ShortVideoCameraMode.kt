package com.example.hdcamera.modes

import android.os.Environment
import android.view.View
import com.example.hdcamera.activity.CameraActivity
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.databinding.ActivityCameraBinding
import com.example.hdcamera.interfaces.ModeController
import com.otaliastudios.cameraview.CameraView
import com.otaliastudios.cameraview.controls.Flash
import com.otaliastudios.cameraview.controls.Mode
import java.io.File

class ShortVideoCameraMode(
    private val activity: CameraActivity,
    private val binding: ActivityCameraBinding
) : ModeController {

    private var flashState = FlashState.OFF
    // Short video: max 60 seconds
    private val MAX_DURATION_MS = 60_000

    override fun onActivate() {
        // TopBarVideos visibility is managed by CameraActivity.switchTopBar()
        binding.Bottom.visibility    = View.VISIBLE
        binding.zoomGauge.visibility = View.VISIBLE
        binding.RvFilter.visibility  = View.GONE
        binding.imgFilter.visibility = View.GONE

        binding.ImgVideoSettings.setOnClickListener { /* future: open short video settings */ }
        binding.ImgVideoFlash.setOnClickListener { toggleFlash() }

        binding.ImgCapture.setOnClickListener { onRecordButtonClick() }
        binding.imgFlipCamera.setOnClickListener { binding.cameraView.toggleFacing() }
    }

    override fun onDeactivate() {
        binding.ImgCapture.setOnClickListener(null)
        binding.imgFlipCamera.setOnClickListener(null)
        binding.ImgVideoSettings.setOnClickListener(null)
        binding.ImgVideoFlash.setOnClickListener(null)

        if (binding.cameraView.isTakingVideo) {
            binding.cameraView.stopVideo()
        }
    }

    override fun applyCameraMode(cameraView: CameraView) {
        cameraView.mode = Mode.VIDEO
        cameraView.videoMaxDuration = MAX_DURATION_MS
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
        if (binding.cameraView.isTakingVideo) {
            binding.cameraView.stopVideo()
        } else {
            val file = File(
                activity.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                "SHORT_${System.currentTimeMillis()}.mp4"
            )
            binding.cameraView.takeVideo(file)
        }
    }

    private fun applyFlash(state: FlashState) {
        binding.cameraView.flash = when (state) {
            FlashState.ON   -> Flash.TORCH
            FlashState.AUTO -> Flash.AUTO
            FlashState.OFF  -> Flash.OFF
        }
    }
}