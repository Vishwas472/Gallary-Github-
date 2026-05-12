package com.example.hdcamera.cameraUtils

enum class AspectRatioOption(val label: String, val widthRatio: Int, val heightRatio: Int) {
    RATIO_3_4("3:4",   3,  4),   // Photo-only
    RATIO_1_1("1:1",   1,  1),
    RATIO_16_9("16:9", 16, 9),   // Photo-only
    FULL("Full",       0,  0),
    RATIO_9_16("9:16", 9,  16)
}