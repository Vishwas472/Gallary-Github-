package com.example.hdcamera.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.cameraUtils.TimerDelay
import com.example.hdcamera.data.PhotoSettings
import java.io.File
import java.io.InputStream


class PhotoRepository private constructor(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── Flash ──────────────────────────────────────────────────────────────

    fun saveFlash(state: FlashState) =
        prefs.edit().putString(KEY_FLASH, state.name).apply()

    fun loadFlash(): FlashState = try {
        FlashState.valueOf(prefs.getString(KEY_FLASH, FlashState.OFF.name) ?: FlashState.OFF.name)
    } catch (_: Exception) { FlashState.OFF }

    // ── Timer ──────────────────────────────────────────────────────────────

    fun saveTimer(delay: TimerDelay) =
        prefs.edit().putString(KEY_TIMER, delay.name).apply()

    fun loadTimer(): TimerDelay = try {
        TimerDelay.valueOf(prefs.getString(KEY_TIMER, TimerDelay.OFF.name) ?: TimerDelay.OFF.name)
    } catch (_: Exception) { TimerDelay.OFF }

    // ── Aspect Ratio ───────────────────────────────────────────────────────

    fun saveAspectRatio(ratio: AspectRatioOption) =
        prefs.edit().putString(KEY_ASPECT, ratio.name).apply()

    fun loadAspectRatio(): AspectRatioOption = try {
        AspectRatioOption.valueOf(
            prefs.getString(KEY_ASPECT, AspectRatioOption.RATIO_3_4.name)
                ?: AspectRatioOption.RATIO_3_4.name
        )
    } catch (_: Exception) { AspectRatioOption.RATIO_3_4 }

    // ── Photo Settings ─────────────────────────────────────────────────────

    fun savePhotoSettings(settings: PhotoSettings) {
        prefs.edit()
            .putBoolean(KEY_SHUTTER_SOUND,    settings.shutterSoundEnabled)
            .putBoolean(KEY_TIMESTAMP,         settings.timestampEnabled)
            .putBoolean(KEY_GPS,               settings.gpsLocation)
            .putBoolean(KEY_VOLUME_CAPTURE,    settings.volumePressCapture)
            .putBoolean(KEY_FACE_DETECTION,    settings.faceDetection)
            .putBoolean(KEY_CAPTURE_PREVIEW,   settings.captureAfterPreview)
            .putBoolean(KEY_TOUCH_CAPTURE,     settings.touchToCapture)
            .putBoolean(KEY_DOUBLE_TAP_FLIP,   settings.doubleTapToFlip)
            .apply()
    }

    fun loadPhotoSettings(): PhotoSettings = PhotoSettings(
        shutterSoundEnabled  = prefs.getBoolean(KEY_SHUTTER_SOUND,   true),  // Default ON
        timestampEnabled     = prefs.getBoolean(KEY_TIMESTAMP,        false),
        gpsLocation          = prefs.getBoolean(KEY_GPS,              false),
        volumePressCapture   = prefs.getBoolean(KEY_VOLUME_CAPTURE,   false),
        faceDetection        = prefs.getBoolean(KEY_FACE_DETECTION,   false),
        captureAfterPreview  = prefs.getBoolean(KEY_CAPTURE_PREVIEW,  false),
        touchToCapture       = prefs.getBoolean(KEY_TOUCH_CAPTURE,    false),
        doubleTapToFlip      = prefs.getBoolean(KEY_DOUBLE_TAP_FLIP,  false)
    )

    // ── Gallery Save ───────────────────────────────────────────────────────

    fun saveToGallery(srcFile: File): Uri? = try {
        val cv = android.content.ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, srcFile.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_DCIM + "/Camera")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { out ->
                srcFile.inputStream().use { it.copyTo(out) }
            }
        }
        uri
    } catch (e: Exception) { e.printStackTrace(); null }



    fun loadLatestImageUri(): Uri? = try {
        val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_ADDED)
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection, null, null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
                Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString())
            } else null
        }
    } catch (e: Exception) { e.printStackTrace(); null }

    fun openInputStream(uri: Uri): InputStream? =
        try { context.contentResolver.openInputStream(uri) } catch (_: Exception) { null }

    // ── Companion ──────────────────────────────────────────────────────────

    companion object {
        private const val PREFS_NAME           = "photo_prefs"
        private const val KEY_FLASH            = "flash_state"
        private const val KEY_TIMER            = "timer_delay"
        private const val KEY_ASPECT           = "aspect_ratio"
        private const val KEY_SHUTTER_SOUND    = "shutter_sound"
        private const val KEY_TIMESTAMP        = "timestamp_enabled"
        private const val KEY_GPS              = "gps_location"
        private const val KEY_VOLUME_CAPTURE   = "volume_capture"
        private const val KEY_FACE_DETECTION   = "face_detection"
        private const val KEY_CAPTURE_PREVIEW  = "capture_preview"
        private const val KEY_TOUCH_CAPTURE    = "touch_capture"
        private const val KEY_DOUBLE_TAP_FLIP  = "double_tap_flip"   // NEW

        @Volatile private var INSTANCE: PhotoRepository? = null

        fun get(context: Context): PhotoRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: PhotoRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
}
