package com.example.hdcamera.interfaces

import android.view.MotionEvent
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.cameraUtils.TimerDelay
import com.example.hdcamera.cameraUtils.TimestampMode
import com.otaliastudios.cameraview.CameraOptions
import com.otaliastudios.cameraview.CameraView
import java.io.File

interface ModeController {

    // ── Lifecycle ──────────────────────────────────────────────────────────
    /** Called when the user switches TO this mode. Set up observers, UI. */
    fun onActivate()

    /** Called when the user switches AWAY from this mode. Clean up UI. */
    fun onDeactivate()

    // ── Camera events ──────────────────────────────────────────────────────
    fun onCameraOpened(options: CameraOptions) {}
    fun onVideoRecordingStart() {}
    fun onVideoRecordingEnd() {}
    fun onVideoTaken(file: File) {}
    fun onVideoDiscarded() {}
    fun onZoomChanged(zoom: Float) {}
    fun onDoubleTap(e: MotionEvent) {}

    // ── Camera setup ───────────────────────────────────────────────────────
    /** Set CameraView.mode to PICTURE or VIDEO for this mode. */
    fun applyCameraMode(cameraView: CameraView)

    /** Current aspect ratio for this mode. */
    fun aspectRatio(): AspectRatioOption

    // ── Settings ───────────────────────────────────────────────────────────
    fun toggleFlash(): FlashState
    fun setTimerDelay(delay: TimerDelay) {}
    fun setAspectRatio(ratio: AspectRatioOption) {}
    fun setTimestampMode(mode: TimestampMode) {}
    fun setGrid(grid: com.otaliastudios.cameraview.controls.Grid) {}
    fun setFilterId(id: Int) {}

    // ── Recording buttons ──────────────────────────────────────────────────
    fun onRecordButtonClick() {}
    fun onPauseResumeClick() {}
    fun onTouchRecord() {}

    // ── State helpers ──────────────────────────────────────────────────────
    val isIdle: Boolean get() = true
}