package com.example.hdcamera.cameraUtils
import android.opengl.GLES20
import com.otaliastudios.cameraview.filter.BaseFilter
import com.otaliastudios.cameraview.filter.OneParameterFilter

class GaussianBlurFilter : BaseFilter(), OneParameterFilter {

    private var blurRadius: Float = 0.6f

    private var mWidth  = 1
    private var mHeight = 1

    private var mBlurStepXLocation    = -1
    private var mBlurStepYLocation    = -1
    private var mAspectRatioLocation  = -1
    private var mCircleRadiusLocation = -1
    private var mFeatherLocation      = -1

    companion object {
        const val CIRCLE_RADIUS_UV = 0.42f

        private val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES sTexture;
            uniform float blurStepX;
            uniform float blurStepY;
            uniform float aspectRatio;
            uniform float circleRadius;
            uniform float featherWidth;
            varying vec2 $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME;

            void main() {
                vec2 uv = $DEFAULT_FRAGMENT_TEXTURE_COORDINATE_NAME;
                vec4 sharp = texture2D(sTexture, uv);
                vec4 blurH = vec4(0.0);
                blurH += texture2D(sTexture, uv + vec2(-4.0*blurStepX,  0.0)) * 0.0270;
                blurH += texture2D(sTexture, uv + vec2(-3.0*blurStepX,  0.0)) * 0.0648;
                blurH += texture2D(sTexture, uv + vec2(-2.0*blurStepX,  0.0)) * 0.1209;
                blurH += texture2D(sTexture, uv + vec2(-1.0*blurStepX,  0.0)) * 0.1760;
                blurH += texture2D(sTexture, uv)                                * 0.2026;
                blurH += texture2D(sTexture, uv + vec2( 1.0*blurStepX,  0.0)) * 0.1760;
                blurH += texture2D(sTexture, uv + vec2( 2.0*blurStepX,  0.0)) * 0.1209;
                blurH += texture2D(sTexture, uv + vec2( 3.0*blurStepX,  0.0)) * 0.0648;
                blurH += texture2D(sTexture, uv + vec2( 4.0*blurStepX,  0.0)) * 0.0270;

                vec4 blurV = vec4(0.0);
                blurV += texture2D(sTexture, uv + vec2(0.0, -4.0*blurStepY)) * 0.0270;
                blurV += texture2D(sTexture, uv + vec2(0.0, -3.0*blurStepY)) * 0.0648;
                blurV += texture2D(sTexture, uv + vec2(0.0, -2.0*blurStepY)) * 0.1209;
                blurV += texture2D(sTexture, uv + vec2(0.0, -1.0*blurStepY)) * 0.1760;
                blurV += texture2D(sTexture, uv)                               * 0.2026;
                blurV += texture2D(sTexture, uv + vec2(0.0,  1.0*blurStepY)) * 0.1760;
                blurV += texture2D(sTexture, uv + vec2(0.0,  2.0*blurStepY)) * 0.1209;
                blurV += texture2D(sTexture, uv + vec2(0.0,  3.0*blurStepY)) * 0.0648;
                blurV += texture2D(sTexture, uv + vec2(0.0,  4.0*blurStepY)) * 0.0270;

                vec4 blurred = (blurH + blurV) * 0.5;

                vec2 diff = uv - vec2(0.5, 0.5);
                diff.y *= aspectRatio;
                float dist = length(diff);
                float blendFactor = smoothstep(
                    circleRadius - featherWidth,
                    circleRadius + featherWidth,
                    dist
                );
                gl_FragColor = mix(sharp, blurred, blendFactor);
            }
        """.trimIndent()
    }

    override fun getFragmentShader(): String = FRAGMENT_SHADER

    override fun setSize(width: Int, height: Int) {
        super.setSize(width, height)
        mWidth = width
        mHeight = height
    }

    override fun onCreate(programHandle: Int) {
        super.onCreate(programHandle)
        mBlurStepXLocation = GLES20.glGetUniformLocation(programHandle, "blurStepX")
        mBlurStepYLocation = GLES20.glGetUniformLocation(programHandle, "blurStepY")
        mAspectRatioLocation = GLES20.glGetUniformLocation(programHandle, "aspectRatio")
        mCircleRadiusLocation = GLES20.glGetUniformLocation(programHandle, "circleRadius")
        mFeatherLocation = GLES20.glGetUniformLocation(programHandle, "featherWidth")
    }

    override fun onDestroy() {
        super.onDestroy()
        mBlurStepXLocation = -1
        mBlurStepYLocation = -1
        mAspectRatioLocation = -1
        mCircleRadiusLocation = -1
        mFeatherLocation = -1
    }

    override fun onPreDraw(timestampUs: Long, transformMatrix: FloatArray) {
        super.onPreDraw(timestampUs, transformMatrix)

        val stepX = blurRadius * 18.0f / mWidth.toFloat()
        val stepY = blurRadius * 18.0f / mHeight.toFloat()
        GLES20.glUniform1f(mBlurStepXLocation, stepX)
        GLES20.glUniform1f(mBlurStepYLocation, stepY)

        val aspect = if (mHeight > 0) mWidth.toFloat() / mHeight.toFloat() else 1f
        GLES20.glUniform1f(mAspectRatioLocation, aspect)

        val circleRadius = CIRCLE_RADIUS_UV
        GLES20.glUniform1f(mCircleRadiusLocation, circleRadius)
        GLES20.glUniform1f(mFeatherLocation, circleRadius * 0.12f)
    }

    override fun setParameter1(value: Float) { blurRadius = value.coerceIn(0f, 1f) }
    override fun getParameter1(): Float = blurRadius

    override fun onCopy(): BaseFilter = GaussianBlurFilter().also { it.blurRadius = blurRadius }
}