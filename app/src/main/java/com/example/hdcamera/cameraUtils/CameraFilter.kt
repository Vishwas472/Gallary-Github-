package com.example.hdcamera.cameraUtils

import com.otaliastudios.cameraview.filter.Filter
import com.otaliastudios.cameraview.filter.NoFilter
import com.otaliastudios.cameraview.filter.OneParameterFilter
import com.otaliastudios.cameraview.filter.TwoParameterFilter
import com.otaliastudios.cameraview.filters.BrightnessFilter
import com.otaliastudios.cameraview.filters.ContrastFilter
import com.otaliastudios.cameraview.filters.GrainFilter
import com.otaliastudios.cameraview.filters.SaturationFilter
import com.otaliastudios.cameraview.filters.TemperatureFilter
import com.otaliastudios.cameraview.filters.VignetteFilter

data class CameraFilter(
    val id: Int,
    val label: String,
    val supportsIntensity: Boolean = true,
    val factory: (intensity: Float) -> Filter
) {
    companion object {

        val ALL = listOf(

            // ── Normal — no effect, no intensity seekbar ──────────────────
            CameraFilter(0, "Normal", supportsIntensity = false) {
                NoFilter()
            },

            // ── Grace — warm sepia tone ───────────────────────────────────
            // Uses custom GLSL blend: 0.0 = original, 1.0 = full sepia
            CameraFilter(1, "Grace") { intensity ->
                ParametricSepiaFilter().also { it.setStrength(intensity) }
            },

            // ── Grayscale — classic desaturated ──────────────────────────
            // Uses custom GLSL blend: 0.0 = original, 1.0 = full grayscale
            CameraFilter(2, "Grayscale") { intensity ->
                ParametricGrayscaleFilter().also { it.setStrength(intensity) }
            },

            // ── Sunshine — brightness boost ───────────────────────────────
            // BrightnessFilter.setParameter1(v): v=0 → internal=1 (neutral)
            //                                    v=1 → internal=2 (doubled)
            // So intensity=0 → param=0 (no change), intensity=1 → param=1 (max)
            CameraFilter(3, "Sunshine") { intensity ->
                BrightnessFilter().also {
                    (it as? OneParameterFilter)?.setParameter1(intensity)
                }
            },

            // ── Afternoon — warm temperature ─────────────────────────────
            // TemperatureFilter.setParameter1(v): v=0.5 → neutral, v=1 → warm
            // Map intensity 0→1 into param 0.5→1.0 so 0=no effect, 1=max warm
            CameraFilter(4, "Afternoon") { intensity ->
                TemperatureFilter().also {
                    (it as? OneParameterFilter)?.setParameter1(0.5f + intensity * 0.5f)
                }
            },

            // ── Vivid — boosted saturation ────────────────────────────────
            // SaturationFilter.setParameter1(v): v=0.5 → neutral, v=1 → max saturated
            // Map intensity 0→1 into param 0.5→1.0 so 0=no effect, 1=max vivid
            CameraFilter(5, "Vivid") { intensity ->
                SaturationFilter().also {
                    (it as? OneParameterFilter)?.setParameter1(0.5f + intensity * 0.5f)
                }
            },

            // ── Country — film grain ──────────────────────────────────────
            // GrainFilter.setParameter1(v): v=0 → no grain, v=1 → heavy grain
            CameraFilter(6, "Country") { intensity ->
                GrainFilter().also {
                    (it as? OneParameterFilter)?.setParameter1(intensity)
                }
            },

            // ── Vintage — vignette dark edges ─────────────────────────────
            // VignetteFilter param1=scale(0..1), param2=shade(0..1)
            // 0 = no vignette, 1 = maximum vignette
            CameraFilter(7, "Vintage") { intensity ->
                VignetteFilter().also {
                    (it as? TwoParameterFilter)?.setParameter1(intensity * 0.85f)
                    (it as? TwoParameterFilter)?.setParameter2(intensity)
                }
            },

            // ── Bake — contrast boost ─────────────────────────────────────
            // ContrastFilter.setParameter1(v): v=0 → internal=1 (neutral)
            //                                  v=1 → internal=2 (doubled contrast)
            // So intensity=0 → param=0 (no change), intensity=1 → param=1 (max)
            CameraFilter(8, "Bake") { intensity ->
                ContrastFilter().also {
                    (it as? OneParameterFilter)?.setParameter1(intensity)
                }
            },

            // ── B&W — pure black and white ───────────────────────────────
            // Uses custom GLSL blend. supportsIntensity=true so seekbar is shown.
            // 0.0 = original colour, 1.0 = full B&W
            CameraFilter(9, "B&W") { intensity ->
                ParametricBWFilter().also { it.setStrength(intensity) }
            },
        )
    }
}
