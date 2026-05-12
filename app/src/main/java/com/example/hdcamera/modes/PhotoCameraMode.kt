package com.example.hdcamera.modes

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.media.ExifInterface
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build
import android.os.CountDownTimer
import android.os.Looper
import android.view.View
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.hdcamera.adapter.CameraFilterAdapter
import com.example.hdcamera.R
import com.example.hdcamera.activity.CameraActivity
import com.example.hdcamera.cameraUtils.AspectRatioOption
import com.example.hdcamera.cameraUtils.CameraFilter
import com.example.hdcamera.cameraUtils.FlashState
import com.example.hdcamera.cameraUtils.GaussianBlurFilter
import com.example.hdcamera.cameraUtils.GridType
import com.example.hdcamera.cameraUtils.TimerDelay
import com.example.hdcamera.data.PhotoSettings
import com.example.hdcamera.databinding.ActivityCameraBinding
import com.example.hdcamera.interfaces.ModeController
import com.example.hdcamera.viewmodel.PhotoViewModel
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.otaliastudios.cameraview.CameraListener
import com.otaliastudios.cameraview.CameraView
import com.otaliastudios.cameraview.PictureResult
import com.otaliastudios.cameraview.controls.Facing
import com.otaliastudios.cameraview.controls.Flash
import com.otaliastudios.cameraview.controls.Mode
import android.os.Handler
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.example.hdcamera.utils.FaceFrameAnalyzer
import com.example.hdcamera.utils.FaceRectOverlay
import com.example.hdcamera.utils.GraphicOverlay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale



class PhotoCameraMode(
    private val activity: CameraActivity,
    private val binding: ActivityCameraBinding
)
    : ModeController {

    private val vm: PhotoViewModel get() = activity.photoVm

    private var isMorePopupVisible = false
    private var isGridPopupVisible = false
    private var ratioPopOpen = false
    private var lastAppliedAspectRatio: com.example.hdcamera.cameraUtils.AspectRatioOption? = null
    private var currentGridType: GridType = GridType.OFF
    private var countDownTimer: CountDownTimer? = null
    var isCountingDown = false
    private var isBlurActive    = false
    private var blurFilter: GaussianBlurFilter? = null
    private var isStraightenActive = false
    private val cameraFilters = CameraFilter.ALL
    private var selectedFilterPosition = 0
    private val defaultFilterIntensity = 1f
    private val filterAdapter: CameraFilterAdapter by lazy {
        CameraFilterAdapter(activity, cameraFilters) { position, filter ->
            selectedFilterPosition = position
            (binding.RvFilter.adapter as? CameraFilterAdapter)?.setSelectedPosition(position)
            applySelectedFilter(filter)
        }
    }
    private val sensorManager: SensorManager by lazy {
        activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    private val accelerometer: Sensor? by lazy {
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    private val gravity = FloatArray(3) { 0f }
    private val ALPHA = 0.15f

    private val straightenSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            gravity[0] = ALPHA * event.values[0] + (1 - ALPHA) * gravity[0]
            gravity[1] = ALPHA * event.values[1] + (1 - ALPHA) * gravity[1]
            gravity[2] = ALPHA * event.values[2] + (1 - ALPHA) * gravity[2]
            val rollDeg = -Math.toDegrees(
                Math.atan2(gravity[0].toDouble(), gravity[1].toDouble())
            ).toFloat()
            activity.runOnUiThread { binding.straightenLevelView.setRoll(rollDeg) }
        }
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
    }

    private fun startStraightenSensor() {
        accelerometer?.let {
            sensorManager.registerListener(straightenSensorListener, it, SensorManager.SENSOR_DELAY_UI)
        }
        binding.straightenLevelView.visibility = View.VISIBLE
    }

    private fun stopStraightenSensor() {
        sensorManager.unregisterListener(straightenSensorListener)
        binding.straightenLevelView.visibility = View.GONE
    }

    // ── Shutter Sound ─────────────────────────────────────────────────────
    private var shutterSoundInstance: MediaActionSound? = null
    private fun ensureShutterSound() {
        if (shutterSoundInstance == null)
            shutterSoundInstance = MediaActionSound().also { it.load(MediaActionSound.SHUTTER_CLICK) }
    }

    // ── GPS / Location ────────────────────────────────────────────────────
    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(activity)
    }
    private var lastKnownLocation: Location? = null
    private var lastPlaceName: String? = null
    private var locationCallback: LocationCallback? = null

    companion object {
        const val GPS_PERMISSION_REQUEST_CODE = 1001
    }

    // ── Face Detection ────────────────────────────────────────────────────
    private var faceAnalyzer: FaceFrameAnalyzer? = null
    private var faceDetectionEnabled = false

    // ── Capture After Preview ─────────────────────────────────────────────
    private var capturePreviewOverlay: FrameLayout? = null

    // ── Double Tap to Flip & Touch to Capture gesture detector ────────────
    private var cameraGestureDetector: GestureDetector? = null


    private val cameraListener = object : CameraListener() {
        override fun onPictureTaken(result: PictureResult) {
            // ── All LiveData reads MUST happen here on the MAIN thread ──
            // LiveData.value returns null when read from a background thread.
            val settings      = vm.photoSettings.value ?: PhotoSettings()
            val tsEnabled     = settings.timestampEnabled
            val gpsEnabled    = settings.gpsLocation && lastKnownLocation != null

            if (settings.shutterSoundEnabled) {
                try { ensureShutterSound(); shutterSoundInstance?.play(MediaActionSound.SHUTTER_CLICK) }
                catch (_: Exception) {}
            }

            val capLoc   = if (gpsEnabled) lastKnownLocation else null
            val capPlace = lastPlaceName
            val name     = "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
            val tempFile = File(activity.cacheDir, name)

            result.toFile(tempFile) { savedFile ->
                if (savedFile == null || !savedFile.exists()) {
                    activity.runOnUiThread { vm.onPhotoFailed() }
                    return@toFile
                }
                val snapBlurActive = isBlurActive

                Thread {
                    // No aspect ratio cropping — photo mode always saves full frame.
                    val croppedFile = savedFile

                    // Step 1b – apply portrait blur to the photo if blur is active
                    // This matches the live OpenGL preview so the saved photo looks
                    // identical to what was shown on-screen.
                    // Blur mode now follows the same strategy as your reference
                    // project: capture snapshot with GPU filter already applied.
                    // So no extra CPU blur pass is required here.
                    val blurredFile = croppedFile

                    // Step 2 – bake timestamp / GPS overlays if needed
                    val finalFile = if (tsEnabled || gpsEnabled) {
                        bakeOverlaysOntoPhoto(blurredFile, tsEnabled, capLoc, capPlace) ?: blurredFile
                    } else blurredFile

                    // Step 3 – decode thumbnail
                    vm.updateThumbnailFromFile(finalFile)

                    // Step 4 – save to gallery and notify UI
                    val uri = saveToGallery(finalFile)

                    // Step 5 – show capture preview or restore UI
                    val captureSettings = vm.photoSettings.value ?: PhotoSettings()
                    val previewOn = captureSettings.captureAfterPreview
                    val previewBitmap = if (previewOn) {
                        val raw = BitmapFactory.decodeFile(finalFile.absolutePath)
                        if (raw != null) rotateBitmapIfRequired(raw, finalFile) else null
                    } else null

                    activity.runOnUiThread {
                        vm.onPhotoSaved(uri)
                        if (previewOn && previewBitmap != null) {
                            // Hide camera UI and show preview
                            binding.TopBarPhotoes.visibility = View.GONE
                            binding.Bottom.visibility        = View.GONE
                            binding.zoomGauge.visibility     = View.GONE
                            showCapturePreview(previewBitmap)
                        }
                    }

                    // Step 6 – clean up temp files
                    if (finalFile   != blurredFile) finalFile.delete()
                    if (blurredFile != croppedFile) blurredFile.delete()
                    if (croppedFile != savedFile)   croppedFile.delete()
                    savedFile.delete()
                }.start()
            }
        }
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────

    override fun onActivate() {
        // TopBarPhotoes visibility is managed by CameraActivity.switchTopBar()
        binding.Bottom.visibility        = View.VISIBLE
        binding.cameraView.addCameraListener(cameraListener)
        // Restore flash visibility based on current facing
        val isFront = binding.cameraView.facing == Facing.FRONT
        binding.btnFlash.visibility = if (isFront) View.INVISIBLE else View.VISIBLE

        ensureShutterSound()
        setupFilterList()
        setupTopBarClicks()
        setupMoreOptionsPopup()
        setupGridOptionClicks()
        setupBottomBarClicks()
        observeViewModel()

        val currentFlash = vm.flash.value ?: FlashState.OFF
        val currentTimer = vm.timer.value ?: TimerDelay.OFF
        applyFlashToCamera(currentFlash)
        updateFlashIcon(currentFlash, currentTimer)
        updateTimerIcon(currentTimer)


        syncTimestampOverlay(vm.timestampEnabled.value ?: false)

        if (vm.gpsEnabled.value == true && hasLocationPermission()) {
            startLocationUpdates()
        }

        // Restore face detection if previously enabled in Settings
        val settings = vm.photoSettings.value ?: PhotoSettings()
        if (settings.faceDetection) {
            Handler(Looper.getMainLooper()).postDelayed({ startFaceDetection() }, 400L)
        }

        showDefaultThumbnail()
        vm.refreshThumbnail()

        // Sync overlay bounds to camera preview area on every activation
        binding.cameraView.post { syncPreviewOverlayBounds() }

        // ── Double Tap to Flip / Touch to Capture ─────────────────────────
        setupDoubleTapAndTouchCapture()
    }

    override fun onDeactivate() {
        cancelCountdown()
        stopLocationUpdates()
        // Always restore flash button visibility when leaving Photo mode
        binding.btnFlash.visibility = View.VISIBLE
        capturePreviewHandler.removeCallbacks(capturePreviewDismissRunnable)

        if (isStraightenActive) { stopStraightenSensor(); isStraightenActive = false }

        try { shutterSoundInstance?.release() } catch (_: Exception) {}
        shutterSoundInstance = null

        if (isMorePopupVisible) hideMorePopupImmediate()
        if (isGridPopupVisible) hideGridPopupImmediate()
        // Close aspect ratio popup
        ratioPopOpen = false
        binding.photoRatioPop.visibility = View.GONE
        lastAppliedAspectRatio = null
        if (isBlurActive) { disableBlur(); isBlurActive = false }
        updateBlurAppearance(false)
        binding.cameraView.removeCameraListener(cameraListener)

        // Stop face detection silently (no toast on mode-switch)
        stopFaceDetectionSilent()
        // Dismiss any showing capture preview
        dismissCapturePreview()
        vm.flash.removeObservers(activity)
        vm.timer.removeObservers(activity)
        vm.thumbnailBitmap.removeObservers(activity)
        vm.toast.removeObservers(activity)
        vm.isTakingPhoto.removeObservers(activity)
        vm.timestampEnabled.removeObservers(activity)
        vm.gpsEnabled.removeObservers(activity)
        vm.photoSettings.removeObservers(activity)
        vm.aspectRatio.removeObservers(activity)

        binding.cameraView.clipBounds   = null
        binding.cameraView.translationY = 0f
        binding.cameraView.translationX = 0f
        // Reset camera preview to full size when leaving photo mode
        val lp = binding.cameraView.layoutParams as? android.widget.FrameLayout.LayoutParams
        if (lp != null) {
            lp.width  = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            lp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            lp.gravity = android.view.Gravity.CENTER
            binding.cameraView.layoutParams = lp
        }

        binding.btnFlash.setOnClickListener(null)
        binding.btnTimer.setOnClickListener(null)
        binding.btnMore.setOnClickListener(null)
        binding.btnAspect.setOnClickListener(null)
        binding.ImgCapture.setOnClickListener(null)
        binding.imgFlipCamera.setOnClickListener(null)
        binding.imgLastImage.setOnClickListener(null)
        binding.dimOverlay.setOnClickListener(null)
        binding.optGrid.setOnClickListener(null)
        binding.optBlur.setOnClickListener(null)
        binding.optStraighten.setOnClickListener(null)
        binding.optHdr.setOnClickListener(null)
        binding.optVignette.setOnClickListener(null)
        binding.optionGridOff.setOnClickListener(null)
        binding.optionGrid3x3.setOnClickListener(null)
        binding.optionGrid4x4.setOnClickListener(null)
        binding.optionGridPhi.setOnClickListener(null)
        binding.imgFilter.setOnClickListener(null)
        // Reset grid overlay when mode deactivates
        binding.gridOverlayView.gridType = GridType.OFF
        binding.cameraView.setOnTouchListener(null)
        cameraGestureDetector = null
        // Hide filter list, ensure ZoomGauge is visible for other modes
        binding.RvFilter.visibility  = View.GONE
        binding.zoomGauge.visibility = View.VISIBLE

    }

    override fun applyCameraMode(cameraView: CameraView) {
        cameraView.mode = Mode.PICTURE
        applyFlashToCamera(vm.flash.value ?: FlashState.OFF)
    }

    override fun aspectRatio() = vm.aspectRatio.value ?: com.example.hdcamera.cameraUtils.AspectRatioOption.FULL

    // ── Timestamp overlay ─────────────────────────────────────────────────

    private fun syncTimestampOverlay(enabled: Boolean) {
        try { binding.timestampView.visibility = if (enabled) View.VISIBLE else View.GONE }
        catch (_: Exception) {}
    }

    // ── GPS / Location ────────────────────────────────────────────────────

    private fun hasLocationPermission(): Boolean =
        ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    private fun isLocationServiceEnabled(): Boolean {
        val lm = activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    fun requestLocationPermissionFromActivity() {
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            GPS_PERMISSION_REQUEST_CODE
        )
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (!granted) {
            vm.setGpsLocation(false)
            Toast.makeText(activity, "Location permission denied", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isLocationServiceEnabled()) { vm.setGpsLocation(false); showLocationServiceDialog(); return }
        lastKnownLocation = null; lastPlaceName = null
        startLocationUpdates()
        Toast.makeText(activity, "GPS Location ON ✅", Toast.LENGTH_SHORT).show()
    }

    private fun showLocationServiceDialog() {
        android.app.AlertDialog.Builder(activity)
            .setTitle("Location Service Disabled")
            .setMessage("Please enable Location Services in Settings to use GPS tagging.")
            .setPositiveButton("Open Settings") { _, _ ->
                activity.startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton("Cancel") { _, _ -> vm.setGpsLocation(false) }
            .show()
    }

    @Suppress("MissingPermission")
    private fun startLocationUpdates() {
        if (!hasLocationPermission()) return
        if (!isLocationServiceEnabled()) { showLocationServiceDialog(); return }
        val req = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(1000L).build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                lastKnownLocation = loc; reverseGeocodeAsync(loc)
            }
        }
        locationCallback = cb
        fusedLocationClient.requestLocationUpdates(req, cb, Looper.getMainLooper())
        fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) { lastKnownLocation = loc; reverseGeocodeAsync(loc) }
            else fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { fresh ->
                    if (fresh != null) { lastKnownLocation = fresh; reverseGeocodeAsync(fresh) }
                }
        }
    }

    private fun stopLocationUpdates() {
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        locationCallback = null
    }

    private fun reverseGeocodeAsync(loc: Location) {
        Thread {
            try {
                val geocoder = Geocoder(activity, Locale.getDefault())
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    var result: List<android.location.Address>? = null
                    geocoder.getFromLocation(loc.latitude, loc.longitude, 1) { list -> result = list }
                    Thread.sleep(600); result
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                }
                val addr = addresses?.firstOrNull()
                lastPlaceName = when {
                    addr == null -> null
                    !addr.locality.isNullOrBlank() -> addr.locality
                    !addr.subAdminArea.isNullOrBlank() -> addr.subAdminArea
                    !addr.adminArea.isNullOrBlank() -> addr.adminArea
                    !addr.countryName.isNullOrBlank() -> addr.countryName
                    else -> null
                }
            } catch (_: Exception) { lastPlaceName = null }
        }.start()
    }

    // ── Overlay Baking ────────────────────────────────────────────────────

    private fun bakeOverlaysOntoPhoto(
        srcFile: File, timestampEnabled: Boolean, location: Location?, placeName: String?
    ): File? {
        return try {
            val rawBitmap = BitmapFactory.decodeFile(srcFile.absolutePath) ?: return null
            val original  = rotateBitmapIfRequired(rawBitmap, srcFile)
            val w = original.width; val h = original.height

            val result = original.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(result)

            val textSizePx = (w * 0.035f).coerceIn(28f, 52f)
            val padX = textSizePx; val padY = textSizePx; val rowH = textSizePx * 1.8f

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCC000000.toInt(); style = Paint.Style.FILL
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = textSizePx
                typeface = android.graphics.Typeface.MONOSPACE; style = Paint.Style.FILL
                setShadowLayer(2f, 1f, 1f, Color.BLACK)
            }

            val baseY = h - padY; val corner = 8f; val minGap = padX * 0.8f

            fun fitText(src: String, maxW: Float): String {
                if (maxW <= 0f) return ""
                if (textPaint.measureText(src) <= maxW) return src
                val dots = "..."; val dotsW = textPaint.measureText(dots)
                var s = src
                while (s.isNotEmpty() && textPaint.measureText(s) + dotsW > maxW) s = s.dropLast(1)
                return if (s.isEmpty()) dots else s + dots
            }

            val tsText = if (timestampEnabled)
                SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.getDefault()).format(Date()) else null
            val tsBoxW = if (tsText != null) textPaint.measureText(tsText) + padX * 2 else 0f
            val tsLeft = if (tsText != null) w - tsBoxW - padX else 0f
            val tsTop  = baseY - rowH

            if (tsText != null) {
                canvas.drawRoundRect(RectF(tsLeft, tsTop, tsLeft + tsBoxW, tsTop + rowH), corner, corner, bgPaint)
                canvas.drawText(tsText, tsLeft + padX, tsTop + rowH * 0.72f, textPaint)
            }

            if (location != null) {
                val label = if (!placeName.isNullOrBlank()) placeName
                else String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
                val rawGpsText = "📍 $label"
                val maxGpsW = if (tsText != null) (tsLeft - padX - minGap - padX * 2).coerceAtLeast(0f)
                else (w - padX * 4).coerceAtLeast(0f)
                var gpsText = fitText(rawGpsText, maxGpsW)
                var gpsBoxW = textPaint.measureText(gpsText) + padX * 2
                var gpsTop  = baseY - rowH
                val gpsLeft = padX
                if (tsText != null && (gpsLeft + gpsBoxW + minGap > tsLeft)) {
                    gpsText = fitText(rawGpsText, (w - padX * 4).coerceAtLeast(0f))
                    gpsBoxW = textPaint.measureText(gpsText) + padX * 2
                    gpsTop  = baseY - (rowH * 2f) - (padY * 0.35f)
                }
                canvas.drawRoundRect(RectF(gpsLeft, gpsTop, gpsLeft + gpsBoxW, gpsTop + rowH), corner, corner, bgPaint)
                canvas.drawText(gpsText, gpsLeft + padX, gpsTop + rowH * 0.72f, textPaint)
            }

            val outFile = File(srcFile.parent, "BAKED_${srcFile.name}")
            outFile.outputStream().use { out -> result.compress(Bitmap.CompressFormat.JPEG, 95, out) }
            original.recycle(); result.recycle()
            outFile
        } catch (e: Exception) { e.printStackTrace(); null }
    }
    private fun saveToGallery(file: File): Uri? = try {
        val cv = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DCIM + "/Camera")
        }
        val resolver = activity.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
        if (uri != null) resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        uri
    } catch (e: Exception) { e.printStackTrace(); null }

    private fun rotateBitmapIfRequired(bitmap: Bitmap, file: File): Bitmap {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val ori  = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val m = Matrix()
            when (ori) {
                ExifInterface.ORIENTATION_ROTATE_90  -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        } catch (_: Exception) { bitmap }
    }
    private fun capturePhoto() {
        vm.onPhotoTaking()
        // Signal face analyzer to show orange boxes at capture moment
        val settings = vm.photoSettings.value ?: PhotoSettings()
        if (settings.faceDetection) {
            faceAnalyzer?.isCapturing = true
        }
        if (isBlurActive) {
            binding.cameraView.takePictureSnapshot()
        } else {
            binding.cameraView.takePicture()
        }
    }


    private fun syncPreviewOverlayBounds(retryCount: Int = 0) {
        binding.cameraContainer.post {
            val cv = binding.cameraView
            if (cv.width <= 0 || cv.height <= 0) {
                if (retryCount < 6) {
                    Handler(android.os.Looper.getMainLooper()).postDelayed(
                        { syncPreviewOverlayBounds(retryCount + 1) }, 32L
                    )
                }
                return@post
            }

            // If a clip rect is set (aspect ratio active), use its dimensions.
            // Otherwise the full CameraView dimensions are the visible area.
            val clip   = cv.clipBounds
            val visW   = clip?.width()  ?: cv.width
            val visH   = clip?.height() ?: cv.height

            // The CameraView centres the clip inside itself, so the overlay
            // must be translated by the same offset to align with the visible area.
            val transX = (cv.width  - visW) / 2f
            val transY = (cv.height - visH) / 2f

            val overlayViews = listOf(binding.blurCircleOverlay, binding.faceOverlayView)
            overlayViews.forEach { overlay ->
                val lp = overlay.layoutParams as FrameLayout.LayoutParams
                lp.width   = visW
                lp.height  = visH
                lp.gravity = android.view.Gravity.TOP or android.view.Gravity.START
                overlay.layoutParams = lp
                overlay.translationX = transX
                overlay.translationY = transY
                overlay.requestLayout()
            }
        }
    }

    /**
     * Starts MLKit face detection via a [FaceFrameAnalyzer] FrameProcessor.
     * Works for both FRONT and BACK cameras.
     */
    @Suppress("UNCHECKED_CAST")
    private fun startFaceDetection() {
        if (faceAnalyzer != null) return    // already running
        faceDetectionEnabled = true

        val overlay = binding.faceOverlayView as GraphicOverlay<FaceRectOverlay>
        val isFront = binding.cameraView.facing == Facing.FRONT
        overlay.isFrontFacing = isFront

        val analyzer = FaceFrameAnalyzer(overlay)
        analyzer.isFrontFacing = isFront
        faceAnalyzer = analyzer

        binding.cameraView.addFrameProcessor(analyzer)
        binding.faceOverlayView.visibility = View.VISIBLE
        syncPreviewOverlayBounds()   // match overlay size to actual camera preview area

        Toast.makeText(activity, "Face Detection ON ✅", Toast.LENGTH_SHORT).show()
    }

    @Suppress("UNCHECKED_CAST")
    private fun stopFaceDetection() {
        faceDetectionEnabled = false
        faceAnalyzer?.let { analyzer ->
            try { binding.cameraView.removeFrameProcessor(analyzer) } catch (_: Exception) {}
            analyzer.release()
            faceAnalyzer = null
        }
        binding.faceOverlayView.visibility = View.GONE
        (binding.faceOverlayView as? GraphicOverlay<FaceRectOverlay>)?.clear()
        Toast.makeText(activity, "Face Detection OFF", Toast.LENGTH_SHORT).show()
    }

    /** Stops face detection without showing a Toast (used internally on mode switch). */
    @Suppress("UNCHECKED_CAST")
    private fun stopFaceDetectionSilent() {
        faceDetectionEnabled = false
        faceAnalyzer?.let { analyzer ->
            try { binding.cameraView.removeFrameProcessor(analyzer) } catch (_: Exception) {}
            analyzer.release()
            faceAnalyzer = null
        }
        binding.faceOverlayView.visibility = View.GONE
        (binding.faceOverlayView as? GraphicOverlay<FaceRectOverlay>)?.clear()
    }

    /**
     * Called by CameraActivity when the camera is flipped — keeps face detection
     * mirroring in sync with front/back facing.
     */
    @Suppress("UNCHECKED_CAST")
    fun onCameraFacingChanged(facing: Facing) {
        val isFront = facing == Facing.FRONT
        faceAnalyzer?.isFrontFacing = isFront
        (binding.faceOverlayView as? GraphicOverlay<FaceRectOverlay>)?.isFrontFacing = isFront
    }

    // ── Capture After Preview ─────────────────────────────────────────────

    private val capturePreviewHandler = Handler(Looper.getMainLooper())
    private val capturePreviewDismissRunnable = Runnable { dismissCapturePreview() }

    private fun showCapturePreview(bitmap: android.graphics.Bitmap) {
        dismissCapturePreview()
        val fl = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        val iv = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(bitmap)
        }
        val closeBtn = TextView(activity).apply {
            text = "\u2715"
            textSize = 26f
            setTextColor(android.graphics.Color.WHITE)
            val pad = dpToPx(14)
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xAA000000.toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = android.view.Gravity.TOP or android.view.Gravity.END
                topMargin = dpToPx(52); marginEnd = dpToPx(16)
            }
            setOnClickListener { dismissCapturePreview() }
        }
        fl.addView(iv); fl.addView(closeBtn)
        capturePreviewOverlay = fl
        val root = activity.window.decorView.rootView as android.view.ViewGroup
        root.addView(fl)
        fl.bringToFront()
        // ── Auto-dismiss after 5 seconds ──────────────────────────────────
        capturePreviewHandler.removeCallbacks(capturePreviewDismissRunnable)
        capturePreviewHandler.postDelayed(capturePreviewDismissRunnable, 5000L)
    }

    private fun dismissCapturePreview() {
        capturePreviewHandler.removeCallbacks(capturePreviewDismissRunnable)
        capturePreviewOverlay?.let { ov ->
            (activity.window.decorView.rootView as? android.view.ViewGroup)?.removeView(ov)
        }
        capturePreviewOverlay = null
        binding.ImgCapture.isEnabled = true
        restorePhotoUI()
    }

    private fun restorePhotoUI() {
        binding.TopBarPhotoes.visibility = View.VISIBLE
        binding.Bottom.visibility        = View.VISIBLE
        binding.zoomGauge.visibility     = View.VISIBLE
    }

    private fun dpToPx(dp: Int): Int = (dp * activity.resources.displayMetrics.density).toInt()

    // ── Circle Thumbnail ──────────────────────────────────────────────────

    private fun showDefaultThumbnail() {
        val thumb = binding.imgLastImage.findViewById<android.widget.ImageView>(R.id.imgLastImageThumb)
        thumb?.apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            setPadding(12, 12, 12, 12)
            setImageResource(R.drawable.ic_roatate)
        }
    }

    private fun showCircleThumbnail(bitmap: Bitmap) {
        val thumb = binding.imgLastImage
            .findViewById<android.widget.ImageView>(R.id.imgLastImageThumb) ?: return
        thumb.setPadding(0, 0, 0, 0)
        val size = minOf(bitmap.width, bitmap.height)
        val xOff = (bitmap.width  - size) / 2
        val yOff = (bitmap.height - size) / 2
        val sq   = Bitmap.createBitmap(bitmap, xOff, yOff, size, size)
        val cb   = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv   = Canvas(cb)
        val p    = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(sq, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        cv.drawCircle(size / 2f, size / 2f, size / 2f, p)
        thumb.scaleType = android.widget.ImageView.ScaleType.FIT_XY
        thumb.setImageBitmap(cb)
    }

    private fun showThumbnailProgress() {
        binding.imgLastImage.findViewById<android.widget.ProgressBar>(R.id.progressThumbnail)
            ?.visibility = View.VISIBLE
        binding.imgLastImage.alpha = 0.5f
        binding.imgLastImage.isClickable = false
    }

    private fun hideThumbnailProgress() {
        binding.imgLastImage.findViewById<android.widget.ProgressBar>(R.id.progressThumbnail)
            ?.visibility = View.GONE
        binding.imgLastImage.alpha = 1.0f
        binding.imgLastImage.isClickable = true
    }

    // ── Observers ─────────────────────────────────────────────────────────

    private fun observeViewModel() {
        vm.flash.observe(activity) { state ->
            applyFlashToCamera(state)
            updateFlashIcon(state, vm.timer.value ?: TimerDelay.OFF)
        }
        vm.timer.observe(activity)  { delay -> updateTimerIcon(delay) }
        vm.thumbnailBitmap.observe(activity) { bitmap ->
            hideThumbnailProgress()
            if (bitmap != null) { showCircleThumbnail(bitmap); binding.imgLastImage.isClickable = true }
            else showDefaultThumbnail()
        }
        vm.toast.observe(activity) { message ->
            if (!message.isNullOrEmpty()) {
                Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
                vm.clearToast()
            }
        }
        vm.isTakingPhoto.observe(activity) { isTaking ->
            binding.ImgCapture.isEnabled = !isTaking
            if (isTaking) showThumbnailProgress()
        }
        vm.timestampEnabled.observe(activity) { enabled -> syncTimestampOverlay(enabled) }
        vm.gpsEnabled.observe(activity) { enabled ->
            if (enabled) {
                if (hasLocationPermission()) startLocationUpdates()
                else requestLocationPermissionFromActivity()
            } else {
                stopLocationUpdates(); lastKnownLocation = null; lastPlaceName = null
            }
        }
        // ── React to Settings changes (e.g. Face Detection toggled from SettingActivity) ──
        vm.photoSettings.observe(activity) { settings ->
            if (settings == null) return@observe
            when {
                settings.faceDetection && faceAnalyzer == null -> {
                    // User turned Face Detection ON in Settings → start it
                    startFaceDetection()
                }
                !settings.faceDetection && faceAnalyzer != null -> {
                    // User turned Face Detection OFF in Settings → stop it
                    stopFaceDetectionSilent()
                }
            }
        }
    }

    // ── Top Bar ───────────────────────────────────────────────────────────

    private fun setupTopBarClicks() {
        binding.btnFlash.setOnClickListener  { vm.cycleFlash() }
        binding.btnTimer.setOnClickListener  { vm.cycleTimer() }
        binding.btnMore.setOnClickListener   { if (isMorePopupVisible) hideMorePopup() else showMorePopup() }
        setupAspectRatioButton()
    }

    // ── Aspect Ratio ──────────────────────────────────────────────────────

    private fun applyAspectRatioSmooth(ratio: com.example.hdcamera.cameraUtils.AspectRatioOption) {
        if (lastAppliedAspectRatio == ratio) return
        lastAppliedAspectRatio = ratio
        activity.applyAspectRatio(ratio)
        updateAspectIcon(ratio)
    }

    private fun updateAspectIcon(ratio: com.example.hdcamera.cameraUtils.AspectRatioOption) {
        val resId = when (ratio) {
            com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_1_1  -> com.example.hdcamera.R.drawable.ic_accpat_ratio_1_1
            com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_9_16 -> com.example.hdcamera.R.drawable.ic_asspect_ratio_9_16
            com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_3_4  -> com.example.hdcamera.R.drawable.ic_asspect_ratio_3_4
            com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_16_9 -> com.example.hdcamera.R.drawable.ic_asspect_ratio_full
            com.example.hdcamera.cameraUtils.AspectRatioOption.FULL       -> com.example.hdcamera.R.drawable.ic_ratio_photoes_mode
        }
        binding.btnAspect.setImageResource(resId)
    }

    private fun setupAspectRatioButton() {
        // Pairs: (TextView in popup) to (AspectRatioOption)
        val ratioPairs = listOf(
            binding.photoRatio43   to com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_1_1,
            binding.photoRatio11   to com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_9_16,
            binding.photoRatio169  to com.example.hdcamera.cameraUtils.AspectRatioOption.RATIO_3_4,
            binding.photoRatioFull to com.example.hdcamera.cameraUtils.AspectRatioOption.FULL
        )

        fun refreshRatioColors(sel: com.example.hdcamera.cameraUtils.AspectRatioOption) =
            ratioPairs.forEach { (tv, r) ->
                tv.setTextColor(if (r == sel) 0xFFFF9500.toInt() else 0xFFFFFFFF.toInt())
            }

        // Set initial state
        val initial = vm.aspectRatio.value ?: com.example.hdcamera.cameraUtils.AspectRatioOption.FULL
        refreshRatioColors(initial)
        updateAspectIcon(initial)

        // Observe ViewModel changes (from outside or restore)
        vm.aspectRatio.observe(activity) { ratio ->
            applyAspectRatioSmooth(ratio)
            refreshRatioColors(ratio)
        }

        // Toggle popup on btnAspect click
        binding.btnAspect.setOnClickListener {
            ratioPopOpen = !ratioPopOpen
            if (ratioPopOpen) {
                if (isMorePopupVisible) hideMorePopupImmediate()
                if (isGridPopupVisible) hideGridPopupImmediate()
            }
            binding.photoRatioPop.visibility = if (ratioPopOpen) View.VISIBLE else View.GONE
        }

        // Each ratio option click
        ratioPairs.forEach { (tv, ratio) ->
            tv.setOnClickListener {
                vm.setAspectRatio(ratio)
                refreshRatioColors(ratio)
                ratioPopOpen = false
                binding.photoRatioPop.visibility = View.GONE
            }
        }
    }

    private fun setupFilterList() {
        if (binding.RvFilter.adapter == null) {
            binding.RvFilter.layoutManager =
                LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false)
            binding.RvFilter.adapter = filterAdapter
        }

        selectedFilterPosition = 0
        binding.RvFilter.visibility = View.GONE
        filterAdapter.setSelectedPosition(selectedFilterPosition)
        applySelectedFilter(cameraFilters[selectedFilterPosition])

        binding.imgFilter.setOnClickListener {
            val isVisible = binding.RvFilter.visibility == View.VISIBLE
            if (isVisible) {
                // Hide filter list → show ZoomGauge
                binding.RvFilter.visibility = View.GONE
                binding.zoomGauge.visibility = View.VISIBLE
            } else {
                // Show filter list → hide ZoomGauge
                binding.RvFilter.visibility = View.VISIBLE
                binding.zoomGauge.visibility = View.GONE
            }
        }
    }

    private fun applySelectedFilter(filter: CameraFilter) {
        val intensity = if (filter.supportsIntensity) defaultFilterIntensity else 0f
        binding.cameraView.filter = filter.factory(intensity)
        // After a filter is selected, close the filter strip and restore ZoomGauge
        binding.RvFilter.visibility  = View.GONE
        binding.zoomGauge.visibility = View.VISIBLE
    }

    override fun toggleFlash(): FlashState = vm.cycleFlash()

    private fun applyFlashToCamera(state: FlashState) {
        binding.cameraView.flash = when (state) {
            FlashState.OFF  -> Flash.OFF
            FlashState.ON   -> Flash.ON
            FlashState.AUTO -> Flash.AUTO
        }
    }

    private fun updateFlashIcon(state: FlashState, currentTimer: TimerDelay) {
        binding.btnFlash.setImageResource(when (state) {
            FlashState.OFF  -> R.drawable.ic_flash_off
            FlashState.ON   -> R.drawable.ic_flash_on
            FlashState.AUTO -> R.drawable.ic_flash_auto
        })
        if (state != FlashState.OFF)
            binding.btnFlash.setColorFilter(Color.parseColor("#FFD60A"), PorterDuff.Mode.SRC_ATOP)
        else binding.btnFlash.clearColorFilter()
    }

    override fun setTimerDelay(delay: TimerDelay) = vm.setTimer(delay)

    private fun updateTimerIcon(delay: TimerDelay) {
        binding.btnTimer.setImageResource(when (delay) {
            TimerDelay.OFF    -> R.drawable.ic_timer_off
            TimerDelay.SEC_3  -> R.drawable.ic_timer_3
            TimerDelay.SEC_5  -> R.drawable.ic_timer_5_sec
            TimerDelay.SEC_10 -> R.drawable.ic_timer_10
        })
        if (delay != TimerDelay.OFF)
            binding.btnTimer.setColorFilter(Color.parseColor("#FFD60A"), PorterDuff.Mode.SRC_ATOP)
        else binding.btnTimer.clearColorFilter()
    }

    // ── More Options Popup ────────────────────────────────────────────────

    private fun setupMoreOptionsPopup() {
        binding.dimOverlay.setOnClickListener  { hideMorePopup(); hideGridPopupImmediate() }
        binding.optBlur.setOnClickListener     { hideMorePopup() }
        binding.optHdr.setOnClickListener      { hideMorePopup() }
        binding.optVignette.setOnClickListener { hideMorePopup() }
        binding.optStraighten.setOnClickListener {
            isStraightenActive = !isStraightenActive
            updateStraightenAppearance(isStraightenActive)
            if (isStraightenActive) startStraightenSensor() else stopStraightenSensor()
            hideMorePopup()
        }

        binding.optGrid.setOnClickListener {
            hideMorePopupImmediate()
            showGridPopup()
        }
        binding.optBlur.setOnClickListener {
            hideMorePopupImmediate()
            toggleBlur()
        }
        updateStraightenAppearance(isStraightenActive)
        updateGridOptionColors(currentGridType)
    }

    private fun toggleBlur() {
        isBlurActive = !isBlurActive
        updateBlurAppearance(isBlurActive)
        if (isBlurActive) {
            enableBlur()
        } else {
            disableBlur()
        }
    }
    private fun enableBlur() {
        val filter = GaussianBlurFilter().also { it.setParameter1(0.65f) }


        blurFilter = filter
        binding.cameraView.filter = filter
        binding.blurCircleOverlay.visibility = View.VISIBLE
    }
    private fun disableBlur() {
        blurFilter = null
        binding.cameraView.filter = com.otaliastudios.cameraview.filter.NoFilter()
        binding.blurCircleOverlay.visibility = View.GONE
        binding.cameraView.setOnTouchListener(null)
    }
    private fun showGridPopup() {
        // ── Mutual exclusion: close more options popup if open ────────────
        if (isMorePopupVisible) hideMorePopupImmediate()
        isGridPopupVisible = true
        binding.dimOverlay.visibility = View.VISIBLE
        binding.popupGridOptions.apply {
            visibility = View.VISIBLE
            startAnimation(AnimationUtils.loadAnimation(activity, R.anim.popup_slide_down))
        }
        updateGridOptionColors(currentGridType)
    }
    private fun updateBlurAppearance(active: Boolean) {
        if (active) {
            binding.icBlur.setColorFilter(Color.parseColor("#FFD60A"), PorterDuff.Mode.SRC_ATOP)
        } else {
            binding.icBlur.clearColorFilter()
        }
    }
    private fun hideGridPopup() {
        isGridPopupVisible = false
        val anim = AnimationUtils.loadAnimation(activity, R.anim.popup_slide_up)
        anim.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(a: Animation?) {}
            override fun onAnimationRepeat(a: Animation?) {}
            override fun onAnimationEnd(a: Animation?) {
                binding.popupGridOptions.visibility = View.GONE
                binding.dimOverlay.visibility       = View.GONE
            }
        })
        binding.popupGridOptions.startAnimation(anim)
    }

    private fun hideGridPopupImmediate() {
        isGridPopupVisible = false
        binding.popupGridOptions.clearAnimation()
        binding.popupGridOptions.visibility = View.GONE
        binding.dimOverlay.clearAnimation()
        binding.dimOverlay.visibility = View.GONE
    }

    /** Apply selected grid type: update colors + overlay + hide popup. */
    private fun selectGrid(type: GridType) {
        currentGridType = type
        updateGridOptionColors(type)
        binding.gridOverlayView.gridType = type
        hideGridPopup()
    }

    /** Yellow for selected option, white for the rest. */
    private fun updateGridOptionColors(selected: GridType) {
        val yellow = Color.parseColor("#FFD600")
        val white  = Color.WHITE
        binding.optionGridOff.setTextColor( if (selected == GridType.OFF)       yellow else white)
        binding.optionGrid3x3.setTextColor( if (selected == GridType.GRID_3X3)  yellow else white)
        binding.optionGrid4x4.setTextColor( if (selected == GridType.GRID_4X4)  yellow else white)
        binding.optionGridPhi.setTextColor( if (selected == GridType.PHI)       yellow else white)
    }

    private fun setupGridOptionClicks() {
        binding.optionGridOff.setOnClickListener  { selectGrid(GridType.OFF) }
        binding.optionGrid3x3.setOnClickListener  { selectGrid(GridType.GRID_3X3) }
        binding.optionGrid4x4.setOnClickListener  { selectGrid(GridType.GRID_4X4) }
        binding.optionGridPhi.setOnClickListener  { selectGrid(GridType.PHI) }
    }

    private fun updateStraightenAppearance(active: Boolean) {
        val color = if (active) Color.parseColor("#FFD60A") else Color.WHITE
        binding.icStraighten.apply {
            if (active) setColorFilter(Color.parseColor("#FFD60A"), PorterDuff.Mode.SRC_ATOP)
            else clearColorFilter()
        }
        binding.tvStraighten.setTextColor(color)
    }

    private fun showMorePopup() {
        // ── Mutual exclusion: close grid popup if open ────────────────────
        if (isGridPopupVisible) hideGridPopupImmediate()
        isMorePopupVisible = true
        binding.dimOverlay.visibility = View.VISIBLE
        binding.popupMoreOptions.apply {
            visibility = View.VISIBLE
            startAnimation(AnimationUtils.loadAnimation(activity, R.anim.popup_slide_down))
        }
        updateStraightenAppearance(isStraightenActive)
    }

    private fun hideMorePopup() {
        isMorePopupVisible = false
        val anim = AnimationUtils.loadAnimation(activity, R.anim.popup_slide_up)
        anim.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(a: Animation?) {}
            override fun onAnimationRepeat(a: Animation?) {}
            override fun onAnimationEnd(a: Animation?) {
                binding.popupMoreOptions.visibility = View.GONE
                binding.dimOverlay.visibility       = View.GONE
            }
        })
        binding.popupMoreOptions.startAnimation(anim)
    }

    private fun hideMorePopupImmediate() {
        isMorePopupVisible = false
        binding.popupMoreOptions.clearAnimation(); binding.popupMoreOptions.visibility = View.GONE
        binding.dimOverlay.clearAnimation();       binding.dimOverlay.visibility       = View.GONE
    }

    // ── Double Tap to Flip / Touch to Capture ─────────────────────────────
    //
    // Both features attach to the CameraView's touch listener via a single
    // GestureDetector so they share the same touch stream.
    //
    // Rules (enforced by SettingActivity + ViewModel):
    //   • Only one of the two can be ON at a time.
    //   • Double Tap: two fast taps on preview → toggle front/back camera.
    //   • Touch to Capture: confirmed single tap on preview → take photo.
    //
    // We re-read photoSettings at gesture time so the feature responds to
    // the latest SharedPrefs value without needing a mode restart.
    // ─────────────────────────────────────────────────────────────────────

    private fun setupDoubleTapAndTouchCapture() {
        cameraGestureDetector = GestureDetector(
            activity,
            object : GestureDetector.SimpleOnGestureListener() {

                // ── Double tap → flip camera ───────────────────────────────
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val s = vm.photoSettings.value ?: return false
                    if (!s.doubleTapToFlip) return false
                    binding.cameraView.toggleFacing()
                    Handler(Looper.getMainLooper()).postDelayed({
                        val isFront = binding.cameraView.facing == Facing.FRONT
                        binding.btnFlash.visibility = if (isFront) View.INVISIBLE else View.VISIBLE
                        onCameraFacingChanged(binding.cameraView.facing)
                    }, 350L)
                    return true
                }

                // ── Single confirmed tap → capture photo ───────────────────
                // onSingleTapConfirmed fires only when no double-tap follows,
                // so it won't conflict with the double-tap flip.
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    val s = vm.photoSettings.value ?: return false
                    if (!s.touchToCapture) return false
                    onRecordButtonClick()
                    return true
                }

                // Required so GestureDetector receives subsequent events after
                // the ACTION_DOWN (returning true means "I'm interested").
                override fun onDown(e: MotionEvent): Boolean = true
            }
        )

        binding.cameraView.setOnTouchListener { _, event ->
            // Pass every touch event to the gesture detector.
            // Return false so CameraView keeps handling pinch-zoom.
            cameraGestureDetector?.onTouchEvent(event)
            false
        }
    }

    // ── Bottom Bar ────────────────────────────────────────────────────────

    private fun setupBottomBarClicks() {
        binding.ImgCapture.setOnClickListener    { onRecordButtonClick() }
        binding.imgFlipCamera.setOnClickListener {
            // Smooth 360° Y-axis flip animation on the flip button
            binding.imgFlipCamera.animate()
                .rotationYBy(360f)
                .setDuration(300L)
                .setInterpolator(DecelerateInterpolator())
                .start()
            binding.cameraView.toggleFacing()
            // After camera settles: update face detection mirroring + hide flash on front camera
            Handler(Looper.getMainLooper()).postDelayed({
                val isFront = binding.cameraView.facing == Facing.FRONT
                // Flash is not available on front camera — hide the button
                binding.btnFlash.visibility = if (isFront) View.INVISIBLE else View.VISIBLE
                onCameraFacingChanged(binding.cameraView.facing)
            }, 350L)
        }
        binding.imgLastImage.isClickable = false
        binding.imgLastImage.setOnClickListener {
            val uri = vm.savedUri.value
            if (uri != null) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "image/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try { activity.startActivity(intent) } catch (_: Exception) { openGenericGallery() }
            } else openGenericGallery()
        }
    }

    private fun openGenericGallery() {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                type = "image/*"; flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (_: Exception) {
            Toast.makeText(activity, "No gallery app found", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRecordButtonClick() {
        if (isCountingDown) { cancelCountdown(); return }
        val delay = vm.timer.value ?: TimerDelay.OFF
        if (delay == TimerDelay.OFF) capturePhoto() else startCountdownCapture(delay)
    }

    // ── Countdown ─────────────────────────────────────────────────────────

    private fun startCountdownCapture(delay: TimerDelay) {
        isCountingDown = true; hideUIForCountdown()
        binding.tvCountdown.text       = delay.seconds.toString()
        binding.tvCountdown.visibility = View.VISIBLE
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(delay.seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) { binding.tvCountdown.text = (ms / 1000L + 1).toString() }
            override fun onFinish() {
                isCountingDown = false
                binding.tvCountdown.visibility = View.GONE
                restoreUIFromCountdown(); capturePhoto()
            }
        }.start()
    }

    private fun cancelCountdown() {
        countDownTimer?.cancel(); countDownTimer = null
        isCountingDown = false
        binding.tvCountdown.visibility = View.GONE
        restoreUIFromCountdown()
    }

    private fun hideUIForCountdown() {
        if (isMorePopupVisible) hideMorePopupImmediate()
        if (isGridPopupVisible) hideGridPopupImmediate()
        binding.TopBarPhotoes.visibility = View.INVISIBLE
        binding.Bottom.visibility        = View.INVISIBLE
        binding.zoomGauge.visibility     = View.INVISIBLE   // ← NEW
        if (isBlurActive) binding.blurCircleOverlay.visibility = View.INVISIBLE  // ← NEW
    }

    private fun restoreUIFromCountdown() {
        binding.TopBarPhotoes.visibility = View.VISIBLE
        binding.Bottom.visibility        = View.VISIBLE
        binding.zoomGauge.visibility     = View.VISIBLE     // ← NEW
        if (isBlurActive) binding.blurCircleOverlay.visibility = View.VISIBLE  // ← NEW
    }


}




