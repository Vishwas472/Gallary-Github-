package com.example.hdcamera.cameraUtils

import androidx.annotation.NonNull
import com.otaliastudios.cameraview.filter.BaseFilter
import com.otaliastudios.cameraview.filter.BaseFilter.DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME

class ParametricSepiaFilter : BaseFilter() {

    private var strength: Float = 1f

    fun setStrength(value: Float) {
        strength = value.coerceIn(0f, 1f)
    }

    @NonNull
    override fun getFragmentShader(): String {
        val s = strength
        return """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME;
            uniform samplerExternalOES sTexture;
            void main() {
                vec4 color = texture2D(sTexture, $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME);
                float r = color.r; float g = color.g; float b = color.b;
                float sr = min((r * 0.393) + (g * 0.769) + (b * 0.189), 1.0);
                float sg = min((r * 0.349) + (g * 0.686) + (b * 0.168), 1.0);
                float sb = min((r * 0.272) + (g * 0.534) + (b * 0.131), 1.0);
                gl_FragColor = vec4(
                    mix(r, sr, $s),
                    mix(g, sg, $s),
                    mix(b, sb, $s),
                    color.a);
            }
        """.trimIndent()
    }
}

/**
 * Grayscale filter with a blend strength parameter (0..1).
 *   0.0 → original colour (no effect)
 *   1.0 → full grayscale
 */
class ParametricGrayscaleFilter : BaseFilter() {

    private var strength: Float = 1f

    fun setStrength(value: Float) {
        strength = value.coerceIn(0f, 1f)
    }

    @NonNull
    override fun getFragmentShader(): String {
        val s = strength
        return """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME;
            uniform samplerExternalOES sTexture;
            void main() {
                vec4 color = texture2D(sTexture, $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME);
                float grey = dot(color.rgb, vec3(0.299, 0.587, 0.114));
                gl_FragColor = vec4(
                    mix(color.r, grey, $s),
                    mix(color.g, grey, $s),
                    mix(color.b, grey, $s),
                    color.a);
            }
        """.trimIndent()
    }
}

/**
 * Black & White filter with a blend strength parameter (0..1).
 *   0.0 → original colour (no effect)
 *   1.0 → pure black & white (simple average)
 */
class ParametricBWFilter : BaseFilter() {

    private var strength: Float = 1f

    fun setStrength(value: Float) {
        strength = value.coerceIn(0f, 1f)
    }

    @NonNull
    override fun getFragmentShader(): String {
        val s = strength
        return """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME;
            uniform samplerExternalOES sTexture;
            void main() {
                vec4 color = texture2D(sTexture, $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME);
                float bw = (color.r + color.g + color.b) / 3.0;
                gl_FragColor = vec4(
                    mix(color.r, bw, $s),
                    mix(color.g, bw, $s),
                    mix(color.b, bw, $s),
                    color.a);
            }
        """.trimIndent()
    }
}
