package com.example.hdcamera.data

data class PhotoSettings(
    val shutterSoundEnabled : Boolean = true,   // Default ON
    val timestampEnabled    : Boolean = false,
    val gpsLocation         : Boolean = false,
    val volumePressCapture  : Boolean = false,
    val faceDetection       : Boolean = false,
    val captureAfterPreview : Boolean = false,
    val touchToCapture      : Boolean = false,
    val doubleTapToFlip     : Boolean = false   // NEW — mutually exclusive with touchToCapture
)
