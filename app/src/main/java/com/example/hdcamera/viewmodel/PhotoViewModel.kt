package com.example.hdcamera.viewmodel


import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.cameraUtils.TimerDelay
import com.example.hdcamera.data.PhotoSettings
import com.example.hdcamera.repository.PhotoRepository
import java.io.File


class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PhotoRepository.get(app)
    private val _flash = MutableLiveData(repo.loadFlash())
    val flash: LiveData<FlashState> = _flash

    fun cycleFlash(): FlashState {
        val next = when (_flash.value) {
            FlashState.OFF -> FlashState.ON
            FlashState.ON -> FlashState.AUTO
            else -> FlashState.OFF
        }
        _flash.value = next; repo.saveFlash(next); return next
    }

    fun setFlash(state: FlashState) {
        _flash.value = state; repo.saveFlash(state)
    }

    // ── Aspect Ratio ───────────────────────────────────────────────────────
    private val _aspectRatio = MutableLiveData(AspectRatioOption.FULL)
    val aspectRatio: LiveData<AspectRatioOption> = _aspectRatio

    fun setAspectRatio(r: AspectRatioOption) { _aspectRatio.value = r }

    private val _timer = MutableLiveData(repo.loadTimer())
    val timer: LiveData<TimerDelay> = _timer

    fun cycleTimer(): TimerDelay {
        val next = when (_timer.value) {
            TimerDelay.OFF -> TimerDelay.SEC_3
            TimerDelay.SEC_3 -> TimerDelay.SEC_5
            TimerDelay.SEC_5 -> TimerDelay.SEC_10
            else -> TimerDelay.OFF
        }
        _timer.value = next; repo.saveTimer(next); return next
    }

    fun setTimer(delay: TimerDelay) {
        _timer.value = delay; repo.saveTimer(delay)
    }

    // ── Photo Settings ─────────────────────────────────────────────────────
    private val _photoSettings = MutableLiveData(repo.loadPhotoSettings())
    val photoSettings: LiveData<PhotoSettings> = _photoSettings

    private val _shutterSoundEnabled = MutableLiveData(_photoSettings.value!!.shutterSoundEnabled)
    val shutterSoundEnabled: LiveData<Boolean> = _shutterSoundEnabled

    private val _timestampEnabled = MutableLiveData(_photoSettings.value!!.timestampEnabled)
    val timestampEnabled: LiveData<Boolean> = _timestampEnabled

    private val _gpsEnabled = MutableLiveData(_photoSettings.value!!.gpsLocation)
    val gpsEnabled: LiveData<Boolean> = _gpsEnabled

    /**
     * Called by CameraActivity when SettingActivity finishes (via ActivityResult launcher).
     * Reads the latest values from SharedPrefs and pushes them to all LiveData so that
     * PhotoCameraMode observers react immediately.
     */
    fun reloadSettings() {
        val fresh = repo.loadPhotoSettings()
        _photoSettings.value = fresh
        _shutterSoundEnabled.value = fresh.shutterSoundEnabled
        _timestampEnabled.value = fresh.timestampEnabled
        _gpsEnabled.value = fresh.gpsLocation
    }

    private fun update(block: PhotoSettings.() -> PhotoSettings) {
        val updated = (_photoSettings.value ?: PhotoSettings()).block()
        _photoSettings.value = updated
        repo.savePhotoSettings(updated)
    }

    fun setShutterSound(enabled: Boolean) {
        _shutterSoundEnabled.value = enabled
        update { copy(shutterSoundEnabled = enabled) }
    }

    fun setTimestamp(enabled: Boolean) {
        _timestampEnabled.value = enabled
        update { copy(timestampEnabled = enabled) }
    }

    fun setGpsLocation(enabled: Boolean) {
        _gpsEnabled.value = enabled
        update { copy(gpsLocation = enabled) }
    }

    fun setVolumePressCapture(enabled: Boolean) = update { copy(volumePressCapture = enabled) }
    fun setFaceDetection(enabled: Boolean) = update { copy(faceDetection = enabled) }
    fun setCaptureAfterPreview(enabled: Boolean) = update { copy(captureAfterPreview = enabled) }

    /**
     * Touch-to-capture and Double-tap-to-flip are mutually exclusive.
     * Enabling one automatically disables the other in SharedPrefs + ViewModel.
     */
    fun setTouchToCapture(enabled: Boolean) {
        if (enabled) {
            // Turn off doubleTapToFlip
            update { copy(touchToCapture = true, doubleTapToFlip = false) }
        } else {
            update { copy(touchToCapture = false) }
        }
    }

    fun setDoubleTapToFlip(enabled: Boolean) {
        if (enabled) {
            // Turn off touchToCapture
            update { copy(doubleTapToFlip = true, touchToCapture = false) }
        } else {
            update { copy(doubleTapToFlip = false) }
        }
    }

    // ── Capture State ──────────────────────────────────────────────────────
    private val _isTakingPhoto = MutableLiveData(false)
    val isTakingPhoto: LiveData<Boolean> = _isTakingPhoto

    private val _savedUri = MutableLiveData<Uri?>(null)
    val savedUri: LiveData<Uri?> = _savedUri

    private val _toast = MutableLiveData<String?>(null)
    val toast: LiveData<String?> = _toast

    fun clearToast() {
        _toast.value = null
    }

    fun onPhotoTaking() {
        _isTakingPhoto.value = true
    }

    fun onPhotoFailed() {
        _isTakingPhoto.value = false; _toast.value = "Capture failed ❌"
    }

    fun onPhotoSaved(uri: Uri?) {
        _isTakingPhoto.postValue(false)
        _savedUri.postValue(uri)
        _toast.postValue(if (uri != null) "Photo saved ✅" else "Failed to save photo ❌")
    }

    // ── Gallery Thumbnail ──────────────────────────────────────────────────
    private val _thumbnailBitmap = MutableLiveData<Bitmap?>(null)
    val thumbnailBitmap: LiveData<Bitmap?> = _thumbnailBitmap

    fun updateThumbnailFromFile(file: File) {
        val path = file.absolutePath
        try {
            val exifDegrees = try {
                val exif = ExifInterface(path)
                exifToDegrees(
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                )
            } catch (_: Exception) {
                0
            }

            val opts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                BitmapFactory.decodeFile(path, this)
            }
            val sampleSize = calculateInSampleSize(opts, 200, 200)
            val raw = BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().also { it.inSampleSize = sampleSize }
            ) ?: return

            val corrected = if (exifDegrees != 0) {
                val m = Matrix().apply { postRotate(exifDegrees.toFloat()) }
                val r = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                raw.recycle(); r
            } else raw

            _thumbnailBitmap.postValue(corrected)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun refreshThumbnail() {
        Thread {
            val uri = repo.loadLatestImageUri() ?: return@Thread
            try {
                val exifDegrees = repo.openInputStream(uri)?.use { s ->
                    val exif = ExifInterface(s)
                    exifToDegrees(
                        exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                        )
                    )
                } ?: 0

                val boundsStream = repo.openInputStream(uri) ?: return@Thread
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                    BitmapFactory.decodeStream(boundsStream, null, this)
                    boundsStream.close()
                }
                val sampleSize = calculateInSampleSize(options, 200, 200)
                val decodeStream = repo.openInputStream(uri) ?: return@Thread
                val raw = BitmapFactory.Options().let { o ->
                    o.inSampleSize = sampleSize
                    BitmapFactory.decodeStream(decodeStream, null, o)
                }
                decodeStream.close()
                if (raw == null) return@Thread

                val corrected = if (exifDegrees != 0) {
                    val m = Matrix().apply { postRotate(exifDegrees.toFloat()) }
                    val r = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                    raw.recycle(); r
                } else raw

                _thumbnailBitmap.postValue(corrected)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    // ── Helpers ────────────────────────────────────────────────────────────
    private fun exifToDegrees(o: Int) = when (o) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    private fun calculateInSampleSize(o: BitmapFactory.Options, rW: Int, rH: Int): Int {
        val h = o.outHeight;
        val w = o.outWidth;
        var s = 1
        if (h > rH || w > rW) {
            val hH = h / 2;
            val hW = w / 2
            while (hH / s >= rH && hW / s >= rW) s *= 2
        }
        return s
    }
}
