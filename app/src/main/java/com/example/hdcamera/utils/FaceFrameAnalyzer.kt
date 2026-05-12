package com.example.hdcamera.utils

import android.annotation.SuppressLint
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.otaliastudios.cameraview.frame.Frame
import com.otaliastudios.cameraview.frame.FrameProcessor

/**
 * CameraView [FrameProcessor] that feeds each frame into MLKit Face Detection
 * and draws results on [graphicOverlay].
 *
 * Works for both FRONT and BACK camera — set [isFrontFacing] to match.
 */
class FaceFrameAnalyzer(
    private val graphicOverlay: GraphicOverlay<FaceRectOverlay>
)
    : FrameProcessor {

    /** Mirror for front camera. Managed externally when camera switches. */
    @Volatile var isFrontFacing: Boolean = true

    /**
     * Set true before capture so the next detection cycle draws ORANGE boxes.
     * Auto-resets to false after one cycle.
     */
    @Volatile var isCapturing: Boolean = false

    private val detectorOptions = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
        .setMinFaceSize(0.12f)
        .enableTracking()
        .build()

    private val detector = FaceDetection.getClient(detectorOptions)

    @SuppressLint("UnsafeOptInUsageError")
    override fun process(frame: Frame) {
        val data     = frame.getData<ByteArray>() ?: return
        val width    = frame.size.width
        val height   = frame.size.height
        val rotation = frame.rotationToUser

        graphicOverlay.setCameraInfo(width, height, isFrontFacing)

        val inputImage = InputImage.fromByteArray(
            data, width, height, rotation,
            InputImage.IMAGE_FORMAT_NV21
        )

        detector.process(inputImage)
            .addOnSuccessListener { faces: List<Face> -> onFaces(faces, width, height) }
            .addOnFailureListener { e -> Log.e(TAG, "Face detection failed: $e") }
    }

    private fun onFaces(faces: List<Face>, frameWidth: Int, frameHeight: Int) {
        val capturing = isCapturing
        if (capturing) isCapturing = false

        graphicOverlay.clear()
        for (face in faces) {
            graphicOverlay.add(
                FaceRectOverlay(
                    overlay     = graphicOverlay,
                    face        = face,
                    frameWidth  = frameWidth,
                    frameHeight = frameHeight,
                    isCapturing = capturing
                )
            )
        }
        graphicOverlay.postInvalidate()
    }

    fun release() {
        try { detector.close() } catch (e: Exception) { Log.e(TAG, "release: $e") }
    }

    companion object { private const val TAG = "FaceFrameAnalyzer" }
}
